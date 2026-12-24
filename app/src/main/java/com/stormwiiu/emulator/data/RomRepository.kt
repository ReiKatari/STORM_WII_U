package com.stormwiiu.emulator.data

import com.stormwiiu.emulator.utils.StormUserStorage
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.documentfile.provider.DocumentFile
import com.stormwiiu.emulator.R
import com.stormwiiu.emulator.StormWiiUApplication
import com.stormwiiu.emulator.model.RomEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import ru.stormgames.wiiu.NativeCore
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipInputStream

object RomRepository {
    private val ROM_EXTENSIONS = setOf("wud", "wux", "wua", "wuhb", "rpx", "elf", "iso", "tmd", "m3u", "m3u8")
    private val ARCHIVE_EXTENSIONS = setOf("zip", "7z")
    private val AUTO_DISCOVERY_SUBDIRS = listOf(
        "CONSOLES/Nintendo Wii U",
        "CONSOLES/Nintendo Wii U (Shop)",
        "CONSOLES/Nintendo Wii U (Homebrew)",
        "CONSOLES/Wii U (Shop)",
        "CONSOLES/Wii U (Homebrew)",
        "CONSOLES/Nintendo Wii U eShop",
        "CONSOLES/Nintendo Wii U Homebrew",
        "CONSOLES/Wii U",
        "Nintendo Wii U",
        "Nintendo Wii U (Shop)",
        "Nintendo Wii U (Homebrew)",
        "Wii U",
        "WiiU",
    )

    internal fun resolvePlatformFromPath(
        pathOrUri: String,
        detectedPlatform: Int,
        isLoadiinePackage: Boolean = false,
        formatType: Int = 0,
    ): Int {
        val decoded = runCatching { Uri.decode(pathOrUri) }.getOrDefault(pathOrUri)
        val low = decoded.replace('\\', '/').lowercase()
        val folderPart = low.substringBeforeLast('/', missingDelimiterValue = "")
        val hasLoadiineCode = isLoadiinePackage || "/code/" in low || folderPart.endsWith("/code")
        return when {
            // 1. .wuhb and .elf ALWAYS classify as Homebrew regardless of parent folder
            formatType == 4 || formatType == 6 || low.endsWith(".wuhb") || low.endsWith(".elf") -> NativeCore.PLATFORM_WII_U_HOMEBREW
            // 2. Explicit Homebrew folder
            "(homebrew)" in folderPart || "homebrew" in folderPart || "(homebrew)" in low -> NativeCore.PLATFORM_WII_U_HOMEBREW
            // 3. Standalone .rpx (not Loadiine code/) classifies as Homebrew
            !hasLoadiineCode && (formatType == 5 || low.endsWith(".rpx")) -> NativeCore.PLATFORM_WII_U_HOMEBREW
            // 4. eShop / Shop folders for retail / Loadiine packages
            "(shop)" in folderPart || "eshop" in folderPart || "wii u shop" in folderPart ||
                "(shop)" in low || "eshop" in low || "wii u shop" in low -> NativeCore.PLATFORM_WII_U_ESHOP
            // 5. Loadiine packages and retail Wii U formats (.wua, .wux, .wud, .iso, NUS title.tmd)
            hasLoadiineCode ||
                formatType in setOf(1, 2, 3, 7) ||
                low.endsWith(".wua") || low.endsWith(".wux") || low.endsWith(".wud") ||
                low.endsWith(".iso") || low.endsWith("title.tmd") ||
                "nintendo wii u" in folderPart || "/wii u/" in folderPart || "/wiiu/" in folderPart ||
                folderPart.endsWith("/wii u") || folderPart.endsWith("/wiiu") ||
                folderPart == "wii u" || folderPart == "wiiu" -> NativeCore.PLATFORM_WII_U
            else -> detectedPlatform
        }
    }
    private val VALID_PLATFORMS = setOf(
        NativeCore.PLATFORM_WII_U,
        NativeCore.PLATFORM_WII_U_ESHOP,
        NativeCore.PLATFORM_WII_U_HOMEBREW,
    )

    private val GENERIC_ROM_BASENAMES = setOf(
        "disc", "disk", "cd", "cd1", "cd2", "cd3", "cd4",
        "disc1", "disc2", "disc3", "disc4", "disc 1", "disc 2", "disc 3", "disc 4",
        "disk1", "disk2", "disk3", "disk4", "disk 1", "disk 2", "disk 3", "disk 4",
        "game", "rom", "image", "iso", "wud", "wux", "wua", "wuhb", "rpx", "elf",
        "track", "track01", "track 01", "track1", "track 1",
        "title", "boot", "eboot", "main", "start", "launch", "default", "data", "content",
    )

    private val GENERIC_PARENT_FOLDERS = setOf(
        "nintendo wii u", "nintendo wii u (shop)", "nintendo wii u (homebrew)",
        "wii u (shop)", "wii u (homebrew)", "nintendo wii u eshop", "nintendo wii u homebrew",
        "wii u", "wiiu", "eshop", "homebrew", "shop",
        "roms", "games", "consoles", "arcades", "handhelds", "personal computers",
        "downloads", "download", "primary", "sdcard", "storage", "emulated", "0", "storm wii u",
        "code", "content", "meta", "data", "sys", "files",
    )

    fun isGenericRomTitle(raw: String?): Boolean {
        val t = raw?.trim().orEmpty()
        if (t.isEmpty()) return true
        val clean = t.substringAfterLast('/').substringAfterLast('\\')
            .lowercase(Locale.ROOT)
            .replace(Regex("""\.(?:wud|wux|wua|wuhb|rpx|elf|iso|tmd|cue|chd|gdi|zip|7z)$"""), "")
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (clean.isEmpty() || clean in GENERIC_ROM_BASENAMES) return true
        return Regex("""^(?:disc|disk|cd|track)\s*0*\d*$""").matches(clean)
    }

    private fun isGenericParentFolder(folder: String?): Boolean {
        val rawLow = folder?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val clean = rawLow.replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
        return clean.isEmpty() || clean in GENERIC_PARENT_FOLDERS || rawLow in GENERIC_PARENT_FOLDERS
    }

    private fun extractParentFolderFromUri(uri: Uri, fileName: String): String? {
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            var dir: File? = File(uri.path!!).parentFile
            var steps = 0
            while (dir != null && steps < 4) {
                val n = dir.name.trim()
                if (n.isNotBlank() && !isGenericParentFolder(n)) return n
                dir = dir.parentFile
                steps++
            }
            return File(uri.path!!).parentFile?.name
        }
        val decoded = runCatching { Uri.decode(uri.lastPathSegment ?: uri.toString()) }.getOrNull().orEmpty()
        val normalized = decoded.substringAfterLast(':').replace('\\', '/')
        val parts = normalized.split('/').filter { it.isNotBlank() }
        if (parts.isEmpty()) return null
        val startIdx = if (parts.last().equals(fileName, ignoreCase = true)) parts.size - 2 else parts.size - 1
        var checked = 0
        for (idx in startIdx downTo 0) {
            if (checked >= 4) break
            val seg = parts[idx].trim()
            if (seg.isNotBlank() && !isGenericParentFolder(seg)) return seg
            checked++
        }
        return if (startIdx >= 0) parts[startIdx].takeIf { it.isNotBlank() } else null
    }

    fun resolveGenericRomTitle(
        uri: Uri,
        fileName: String,
        candidateTitle: String?,
        parentFolderHint: String? = null,
    ): String {
        val trimmedCandidate = candidateTitle?.trim().orEmpty()
        if (!isGenericRomTitle(trimmedCandidate) && !isGenericRomTitle(fileName)) {
            return trimmedCandidate
        }
        val fromHint = parentFolderHint?.trim()?.takeIf { !isGenericParentFolder(it) }
        if (fromHint != null) return fromHint
        val fromUri = extractParentFolderFromUri(uri, fileName)?.trim()?.takeIf { !isGenericParentFolder(it) }
        if (fromUri != null) return fromUri
        if (!isGenericRomTitle(trimmedCandidate)) return trimmedCandidate
        return fileName.substringBeforeLast('.').replace('_', ' ').replace(Regex("""\s+"""), " ").trim().ifBlank { fileName }
    }

    fun getDefaultFallbackRomsDir(context: Context): File =
        StormUserStorage.resolveSubdir(context, "roms")

    fun hasLocalFallbackRoms(context: Context): Boolean {
        val dir = StormUserStorage.resolveSubdir(context, "roms")
        val legacyDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "roms")
        if (legacyDir.isDirectory && legacyDir.listFiles()?.any { f -> f.isFile && f.extension.lowercase() in (ROM_EXTENSIONS + ARCHIVE_EXTENSIONS) } == true) return true
        if (!dir.isDirectory) return false
        return dir.listFiles()?.any { f ->
            f.isFile && f.extension.lowercase() in (ROM_EXTENSIONS + ARCHIVE_EXTENSIONS)
        } == true
    }

    fun getAutoDiscoveredDirs(): List<File> {
        val gamesRoots = buildList {
            add(File("/storage/emulated/0/GAMES"))
            add(File("/storage/emulated/0/Games"))
            runCatching { Environment.getExternalStorageDirectory() }.getOrNull()?.let { ext ->
                add(File(ext, "GAMES"))
                add(File(ext, "Games"))
            }
        }.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }

        val out = mutableListOf<File>()
        val seenPaths = HashSet<String>()
        for (root in gamesRoots) {
            if (!root.isDirectory || !root.canRead()) continue
            for (rel in AUTO_DISCOVERY_SUBDIRS) {
                val dir = File(root, rel)
                if (dir.isDirectory && dir.canRead()) {
                    val key = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
                    if (seenPaths.add(key)) {
                        out.add(dir)
                    }
                }
            }
        }
        return out
    }

    fun hasAnyScanSource(context: Context): Boolean =
        WiiUPrefs.getRomFolders().isNotEmpty() ||
            hasLocalFallbackRoms(context) ||
            getAutoDiscoveredDirs().isNotEmpty()

    suspend fun scanFolders(context: Context, forceRescan: Boolean = false): List<RomEntry> = withContext(Dispatchers.IO) {
        val existingByUri = WiiUPrefs.getCachedRoms()
            .filterNot { it.isCloudSgw || it.uriString.startsWith("sgw://") }
            .associateBy { it.uriString }
        val result = mutableListOf<RomEntry>()
        val folders = WiiUPrefs.getRomFolders()
        val scannedLocalDirKeys = HashSet<String>()

        for (folderStr in folders) {
            val treeUri = runCatching { Uri.parse(folderStr) }.getOrNull() ?: continue
            if (treeUri.scheme == "file") {
                val dir = treeUri.path?.let { File(it) } ?: continue
                if (dir.isDirectory && dir.canRead()) {
                    val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
                    if (scannedLocalDirKeys.add(canonical)) {
                        scanLocalDir(context, dir, existingByUri, result, depth = 0, forceRescan = forceRescan)
                    }
                }
                continue
            }
            val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: continue
            if (!rootDoc.exists() || !rootDoc.isDirectory) continue
            scanDocumentDir(
                context = context,
                dir = rootDoc,
                existingByUri = existingByUri,
                out = result,
                depth = 0,
                forceRescan = forceRescan,
            )
        }

        val userRomsDir = StormUserStorage.resolveSubdir(context, "roms")
        if (userRomsDir.isDirectory && userRomsDir.canRead()) {
            val canonical = runCatching { userRomsDir.canonicalPath }.getOrDefault(userRomsDir.absolutePath)
            if (scannedLocalDirKeys.add(canonical)) {
                scanLocalDir(context, userRomsDir, existingByUri, result, depth = 0, forceRescan = forceRescan)
            }
        }
        val fallbackDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "roms")
        if (fallbackDir.isDirectory && fallbackDir.canRead()) {
            val canonical = runCatching { fallbackDir.canonicalPath }.getOrDefault(fallbackDir.absolutePath)
            if (scannedLocalDirKeys.add(canonical)) {
                scanLocalDir(context, fallbackDir, existingByUri, result, depth = 0, forceRescan = forceRescan)
            }
        }

        for (autoDir in getAutoDiscoveredDirs()) {
            val canonical = runCatching { autoDir.canonicalPath }.getOrDefault(autoDir.absolutePath)
            if (scannedLocalDirKeys.add(canonical)) {
                scanLocalDir(context, autoDir, existingByUri, result, depth = 0, forceRescan = forceRescan)
            }
        }

        val seenUris = HashSet<String>(result.size)
        val seenPhysicalKeys = HashSet<String>(result.size)
        val seenLogicalKeys = HashSet<String>(result.size)
        val deduped = ArrayList<RomEntry>(result.size)
        for (entry in result) {
            if (!seenUris.add(entry.uriString)) continue
            val physicalKey = resolvePhysicalPathKey(context, entry.uriString)
            if (physicalKey != null && !seenPhysicalKeys.add(physicalKey)) continue
            val logicalKey = if (entry.md5.isNotBlank()) {
                "${entry.platform}|${entry.fileName.lowercase(Locale.ROOT)}|${entry.md5.lowercase(Locale.ROOT)}"
            } else if (entry.romSize > 0L) {
                "${entry.platform}|${entry.fileName.lowercase(Locale.ROOT)}|${entry.romSize}"
            } else {
                null
            }
            if (logicalKey != null && !seenLogicalKeys.add(logicalKey)) continue
            deduped.add(entry)
        }
        WiiUPrefs.saveCachedRoms(deduped)
        deduped
    }

    private fun resolvePhysicalPathKey(context: Context, uriString: String): String? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        if (uri.scheme == "file") {
            val p = uri.path ?: return null
            return runCatching { File(p).canonicalPath }.getOrDefault(p).lowercase(Locale.ROOT)
        }
        if (uri.scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
                ?: runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
                ?: return null
            val colonIdx = docId.indexOf(':')
            if (colonIdx > 0) {
                val vol = docId.substring(0, colonIdx)
                val rel = docId.substring(colonIdx + 1).trimStart('/')
                val rootPath = if (vol.equals("primary", ignoreCase = true)) {
                    runCatching { Environment.getExternalStorageDirectory()?.absolutePath }.getOrNull()
                        ?.takeIf { it.isNotBlank() } ?: "/storage/emulated/0"
                } else {
                    com.stormwiiu.emulator.utils.RemovableStorageHelper.getRemovableStoragePath(context, vol)
                        ?: "/storage/$vol"
                }
                val f = if (rel.isEmpty()) File(rootPath) else File(rootPath, rel)
                return runCatching { f.canonicalPath }.getOrDefault(f.absolutePath).lowercase(Locale.ROOT)
            }
        }
        return null
    }

    private fun parseM3uReferencedFiles(text: String): Set<String> {
        val out = HashSet<String>()
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val base = line.replace('\\', '/').substringAfterLast('/').lowercase(Locale.ROOT)
            if (base.isNotEmpty()) out.add(base)
        }
        return out
    }

    private fun scanLocalDir(
        context: Context,
        dir: File,
        existingByUri: Map<String, RomEntry>,
        out: MutableList<RomEntry>,
        depth: Int,
        forceRescan: Boolean,
    ) {
        if (depth > 8) return
        val loadiineEntry = tryInspectLocalLoadiineDir(dir, existingByUri)
        if (loadiineEntry != null) {
            out.add(loadiineEntry)
            return
        }
        val children = dir.listFiles() ?: return
        val files = children.filter { it.isFile }
        val dirs = children.filter { it.isDirectory }
        val m3uReferenced = HashSet<String>()
        for (f in files) {
            val fExt = f.extension.lowercase(Locale.ROOT)
            if (fExt == "m3u" || fExt == "m3u8") {
                val txt = runCatching { f.readText() }.getOrNull() ?: continue
                m3uReferenced.addAll(parseM3uReferencedFiles(txt))
            }
        }
        for (sub in dirs) {
            scanLocalDir(context, sub, existingByUri, out, depth + 1, forceRescan)
        }
        for (child in files) {
            val name = child.name
            val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue
            if (ext == "tmd" && !name.equals("title.tmd", ignoreCase = true)) continue
            if (ext != "m3u" && ext != "m3u8" && name.lowercase(Locale.ROOT) in m3uReferenced) continue
            val uri = Uri.fromFile(child)
            val uriStr = uri.toString()
            val isArchive = ext in ARCHIVE_EXTENSIONS
            val childSize = child.length()
            val prev = existingByUri[uriStr]
            if (!forceRescan && prev != null && prev.platform in VALID_PLATFORMS && prev.md5.isNotBlank() && !isGenericRomTitle(prev.internalTitle) && (isArchive || childSize <= 0L || prev.romSize == childSize)) {
                val fixedPlat = resolvePlatformFromPath(prev.uriString, prev.platform, formatType = prev.prgKb)
                out.add(if (fixedPlat != prev.platform) prev.copy(platform = fixedPlat) else prev)
                continue
            }
            val inspected = inspectUri(context, uri, name, parentFolderHint = dir.name)?.let { fresh ->
                if (prev != null) {
                    fresh.copy(
                        isFavorite = prev.isFavorite,
                        coreOverride = prev.coreOverride,
                        softPatchUri = prev.softPatchUri,
                        customName = prev.customName,
                        lastPlayedEpochMs = prev.lastPlayedEpochMs,
                        totalPlaySeconds = prev.totalPlaySeconds,
                    )
                } else {
                    fresh
                }
            }
            if (inspected != null) {
                out.add(inspected)
            }
        }
    }

    private fun scanDocumentDir(
        context: Context,
        dir: DocumentFile,
        existingByUri: Map<String, RomEntry>,
        out: MutableList<RomEntry>,
        depth: Int,
        forceRescan: Boolean,
    ) {
        if (depth > 8) return
        val children = dir.listFiles()
        val loadiineDoc = tryInspectDocumentLoadiineDir(context, dir, children, existingByUri, forceRescan)
        if (loadiineDoc != null) {
            out.add(loadiineDoc)
            return
        }
        val namedFiles = ArrayList<Pair<DocumentFile, String>>()
        val namedDirs = ArrayList<DocumentFile>()
        val m3uReferenced = HashSet<String>()
        for (child in children) {
            val childName = child.name ?: continue
            if (child.isDirectory) {
                namedDirs.add(child)
            } else {
                namedFiles.add(child to childName)
                val cExt = childName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                if (cExt == "m3u" || cExt == "m3u8") {
                    val txt = runCatching {
                        context.contentResolver.openInputStream(child.uri)?.use { readBoundedHeader(it, 65536).toString(Charsets.UTF_8) }
                    }.getOrNull()
                    if (!txt.isNullOrBlank()) m3uReferenced.addAll(parseM3uReferencedFiles(txt))
                }
            }
        }
        for (sub in namedDirs) {
            scanDocumentDir(context, sub, existingByUri, out, depth + 1, forceRescan)
        }
        for ((child, childName) in namedFiles) {
            val ext = childName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue
            if (ext == "tmd" && !childName.equals("title.tmd", ignoreCase = true)) continue
            if (ext != "m3u" && ext != "m3u8" && childName.lowercase(Locale.ROOT) in m3uReferenced) continue

            val uriStr = child.uri.toString()
            val isArchive = ext in ARCHIVE_EXTENSIONS
            val childSize = child.length()
            val prev = existingByUri[uriStr]
            if (!forceRescan && prev != null && prev.platform in VALID_PLATFORMS && prev.md5.isNotBlank() && !isGenericRomTitle(prev.internalTitle) && (isArchive || childSize <= 0L || prev.romSize == childSize)) {
                val fixedPlat = resolvePlatformFromPath(prev.uriString, prev.platform, formatType = prev.prgKb)
                out.add(if (fixedPlat != prev.platform) prev.copy(platform = fixedPlat) else prev)
                continue
            }

            val inspected = inspectUri(context, child.uri, childName, parentFolderHint = dir.name)?.let { fresh ->
                if (prev != null) {
                    fresh.copy(
                        isFavorite = prev.isFavorite,
                        coreOverride = prev.coreOverride,
                        softPatchUri = prev.softPatchUri,
                        customName = prev.customName,
                        lastPlayedEpochMs = prev.lastPlayedEpochMs,
                        totalPlaySeconds = prev.totalPlaySeconds,
                    )
                } else {
                    fresh
                }
            }
            if (inspected != null) {
                out.add(inspected)
            }
        }
    }

    fun inspectFile(file: File?, fileNameHint: String? = null): RomEntry? {
        if (file == null || !file.isFile || !file.canRead() || file.length() <= 0L) return null
        val name = fileNameHint?.takeIf { it.isNotBlank() } ?: file.name.ifBlank { "game.wua" }
        val ext = name.substringAfterLast('.', "").lowercase()
        val info = runCatching {
            if (ext !in ARCHIVE_EXTENSIONS) {
                NativeCore.inspectRomFile(file.absolutePath)
            } else {
                null
            }
        }.getOrNull() ?: return null
        if (info.platform == NativeCore.PLATFORM_NONE) return null

        val fileLen = file.length()
        val fileUri = Uri.fromFile(file)
        val resolvedTitle = resolveGenericRomTitle(
            uri = fileUri,
            fileName = name,
            candidateTitle = info.title,
            parentFolderHint = file.parentFile?.name,
        )
        return RomEntry(
            uriString = fileUri.toString(),
            fileName = name,
            internalTitle = resolvedTitle,
            platform = resolvePlatformFromPath(file.absolutePath, info.platform, formatType = info.formatType),
            gameCode = info.gameCode,
            region = resolveNormalizedRomRegion(info.region, name),
            crc32 = info.crc32,
            md5 = info.md5,
            romSize = if (fileLen > 0L) fileLen else info.romSize,
            hwFlags = info.hwFlags,
            mapper = info.titleVersion,
            prgKb = info.formatType,
            chrKb = 0,
        )
    }

    fun inspectUri(
        context: Context,
        uri: Uri,
        fileNameHint: String? = null,
        parentFolderHint: String? = null,
    ): RomEntry? {
        val name = (fileNameHint ?: resolveFileName(context, uri)).ifBlank { "game.wua" }
        val ext = name.substringAfterLast('.', "").lowercase()
        val info: ru.stormgames.wiiu.RomInfo = runCatching {
            if (uri.scheme == "file" && ext !in ARCHIVE_EXTENSIONS) {
                val rawPath = uri.path?.takeIf { it.isNotBlank() } ?: return@runCatching null
                val localFile = File(rawPath)
                if (!localFile.isFile || !localFile.canRead() || localFile.length() <= 0L) return@runCatching null
                NativeCore.inspectRomFile(localFile.absolutePath)
            } else if (ext !in ARCHIVE_EXTENSIONS) {
                val head = context.contentResolver.openInputStream(uri)?.use { stream ->
                    readBoundedHeader(stream, 65536)
                } ?: ByteArray(0)
                if (head.isEmpty()) return@runCatching null
                val decodedPath = runCatching { Uri.decode(uri.path ?: "") }.getOrDefault(uri.path ?: "")
                NativeCore.inspectRomBuffer(head, "$decodedPath/$name")
            } else {
                val archiveHead = inspectArchiveHeader(context, uri, name, ext) ?: return@runCatching null
                val decodedPath = runCatching { Uri.decode(uri.path ?: "") }.getOrDefault(uri.path ?: "")
                NativeCore.inspectRomBuffer(archiveHead.headerBytes, "$decodedPath/${archiveHead.innerName}")
                    ?.copy(romSize = archiveHead.uncompressedSize.takeIf { it > 0L } ?: archiveHead.headerBytes.size.toLong())
            }
        }.getOrNull() ?: return null
        if (info.platform == NativeCore.PLATFORM_NONE) return null

        val fileLen = if (uri.scheme == "file") uri.path?.let { File(it).length() } ?: info.romSize else info.romSize
        val resolvedTitle = resolveGenericRomTitle(
            uri = uri,
            fileName = name,
            candidateTitle = info.title,
            parentFolderHint = parentFolderHint,
        )
        return RomEntry(
            uriString = uri.toString(),
            fileName = name,
            internalTitle = resolvedTitle,
            platform = resolvePlatformFromPath(uri.toString(), info.platform, formatType = info.formatType),
            gameCode = info.gameCode,
            region = resolveNormalizedRomRegion(info.region, name),
            crc32 = info.crc32,
            md5 = info.md5,
            romSize = if (fileLen > 0L) fileLen else info.romSize,
            hwFlags = info.hwFlags,
            mapper = info.titleVersion,
            prgKb = info.formatType,
            chrKb = 0,
        )
    }

    fun resolveFileName(context: Context, uri: Uri): String {
        DocumentFile.fromSingleUri(context, uri)?.name?.let { return it }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "game.wua"
    }

    suspend fun materializeRomToCache(context: Context, rom: RomEntry): File? = withContext(Dispatchers.IO) {
        val uri = Uri.parse(rom.uriString)
        val ext = rom.fileName.substringAfterLast('.', "").lowercase()
        val cacheDir = File(context.cacheDir, "active_roms").apply { mkdirs() }
        if (ext !in ARCHIVE_EXTENSIONS) {
            if (uri.scheme == "file") {
                val f = uri.path?.let(::File)
                if (f != null && f.isFile) return@withContext f
            }
            if (uri.scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
                val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
                if (docId != null && docId.startsWith("primary:")) {
                    val direct = File("/storage/emulated/0", docId.removePrefix("primary:").trimStart('/'))
                    if (direct.isFile && direct.canRead()) return@withContext direct
                }
            }
            if (ext == "rpx" && uri.scheme == "content") {
                val stagedRpx = stageSafLoadiinePackage(context, uri, rom.fileName, cacheDir)
                if (stagedRpx != null) return@withContext stagedRpx
            }
            if (rom.fileName.equals("title.tmd", ignoreCase = true) && uri.scheme == "content") {
                val stagedTmd = stageSafNusPackage(context, uri, cacheDir)
                if (stagedTmd != null) return@withContext stagedTmd
            }
            val safeName = rom.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val outFile = File(cacheDir, safeName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output, bufferSize = 256 * 1024) }
            } ?: return@withContext null
            return@withContext outFile
        }
        val extracted = runCatching { extractArchiveRomToDir(context, uri, rom.fileName, ext, cacheDir) }.getOrNull()
        extracted
    }

    suspend fun materializeUriToCache(context: Context, uri: Uri, prefix: String): File? = withContext(Dispatchers.IO) {
        val name = resolveFileName(context, uri).replace(Regex("[^A-Za-z0-9._-]"), "_")
        val dir = File(context.cacheDir, prefix).apply { mkdirs() }
        val outFile = File(dir, name)
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output, bufferSize = 256 * 1024) }
            } ?: return@withContext null
            outFile
        }.getOrNull()
    }

    private data class ArchiveHeaderSample(
        val headerBytes: ByteArray,
        val innerName: String,
        val uncompressedSize: Long,
    )

    private fun readBoundedHeader(stream: java.io.InputStream, maxBytes: Int): ByteArray {
        val buf = ByteArray(maxBytes)
        var total = 0
        while (total < buf.size) {
            val read = stream.read(buf, total, buf.size - total)
            if (read <= 0) break
            total += read
        }
        return if (total > 0) buf.copyOf(total) else ByteArray(0)
    }

    private fun inspectArchiveHeader(context: Context, uri: Uri, name: String, ext: String): ArchiveHeaderSample? {
        if (ext == "zip") {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(stream.buffered()).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val eExt = entry.name.substringAfterLast('.', "").lowercase()
                        if (eExt in ROM_EXTENSIONS) {
                            val header = readBoundedHeader(zis, 65536)
                            if (header.isEmpty()) return null
                            return ArchiveHeaderSample(header, entry.name.substringAfterLast('/'), entry.size.coerceAtLeast(0L))
                        }
                    }
                }
            }
            return null
        }

        if (ext == "7z") {
            val tmpArchive = File.createTempFile("storm_wii_u_hdr_", ".7z", context.cacheDir)
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tmpArchive).use { output -> input.copyTo(output, bufferSize = 256 * 1024) }
                } ?: return null
                SevenZFile.builder().setFile(tmpArchive).get().use { sz ->
                    while (true) {
                        val entry = sz.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val eExt = entry.name.substringAfterLast('.', "").lowercase()
                        if (eExt in ROM_EXTENSIONS) {
                            val targetCap = entry.size.coerceIn(0L, 65536L).toInt().takeIf { it > 0 } ?: 65536
                            val buf = ByteArray(targetCap)
                            var offset = 0
                            while (offset < buf.size) {
                                val rd = sz.read(buf, offset, buf.size - offset)
                                if (rd <= 0) break
                                offset += rd
                            }
                            if (offset <= 0) return null
                            return ArchiveHeaderSample(buf.copyOf(offset), entry.name.substringAfterLast('/'), entry.size.coerceAtLeast(0L))
                        }
                    }
                }
            } finally {
                tmpArchive.delete()
            }
            return null
        }

        return null
    }

    private fun extractArchiveRomToDir(context: Context, uri: Uri, name: String, ext: String, destDir: File): File? {
        if (ext == "zip") {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(stream.buffered()).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val innerName = entry.name.substringAfterLast('/')
                        val eExt = innerName.substringAfterLast('.', "").lowercase()
                        if (eExt in ROM_EXTENSIONS) {
                            val outFile = File(destDir, innerName.replace(Regex("[^A-Za-z0-9._-]"), "_"))
                            FileOutputStream(outFile).use { output -> zis.copyTo(output, bufferSize = 256 * 1024) }
                            return outFile
                        }
                    }
                }
            }
            return null
        }

        if (ext == "7z") {
            val tmpArchive = File.createTempFile("storm_wii_u_", ".7z", context.cacheDir)
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tmpArchive).use { output -> input.copyTo(output, bufferSize = 256 * 1024) }
                } ?: return null
                SevenZFile.builder().setFile(tmpArchive).get().use { sz ->
                    while (true) {
                        val entry = sz.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val innerName = entry.name.substringAfterLast('/')
                        val eExt = innerName.substringAfterLast('.', "").lowercase()
                        if (eExt in ROM_EXTENSIONS) {
                            val outFile = File(destDir, innerName.replace(Regex("[^A-Za-z0-9._-]"), "_"))
                            FileOutputStream(outFile).use { output ->
                                val buf = ByteArray(256 * 1024)
                                while (true) {
                                    val rd = sz.read(buf)
                                    if (rd <= 0) break
                                    output.write(buf, 0, rd)
                                }
                            }
                            return outFile
                        }
                    }
                }
            } finally {
                tmpArchive.delete()
            }
            return null
        }

        return null
    }

    private fun parseLoadiineMetaXml(xmlText: String): Triple<String, String, String>? {
        fun extractTag(tag: String): String {
            val m = Regex("""<$tag[^>]*>([^<]+)</$tag>""", RegexOption.IGNORE_CASE).find(xmlText)
            return m?.groupValues?.getOrNull(1)?.trim().orEmpty()
        }
        val title = extractTag("longname_en")
            .ifBlank { extractTag("shortname_en") }
            .ifBlank { extractTag("longname_ru") }
            .replace("\n", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        val productCode = extractTag("product_code")
        val titleId = extractTag("title_id")
        if (title.isBlank() && productCode.isBlank() && titleId.isBlank()) return null
        return Triple(title, productCode, titleId)
    }

    private fun tryInspectLocalLoadiineDir(dir: File, existingByUri: Map<String, RomEntry>): RomEntry? {
        val codeDir = File(dir, "code").takeIf { it.isDirectory && it.canRead() } ?: return null
        val metaFile = File(File(dir, "meta"), "meta.xml").takeIf { it.isFile && it.canRead() } ?: return null
        val rpxFile = codeDir.listFiles()?.firstOrNull { it.isFile && it.extension.equals("rpx", ignoreCase = true) } ?: return null
        val uriStr = Uri.fromFile(rpxFile).toString()
        val prev = existingByUri[uriStr]
        val xml = runCatching { metaFile.readText() }.getOrDefault("")
        val parsed = parseLoadiineMetaXml(xml)
        val folderTitle = dir.name.ifBlank { rpxFile.nameWithoutExtension }
        val resolvedTitle = parsed?.first?.takeIf { it.isNotBlank() } ?: folderTitle
        val gameCode = parsed?.second?.ifBlank { parsed.third } ?: ""
        val detectedPlat = resolvePlatformFromPath(dir.absolutePath, NativeCore.PLATFORM_WII_U, isLoadiinePackage = true)
        val inspected = inspectFile(rpxFile, "$resolvedTitle.rpx") ?: return null
        return inspected.copy(
            internalTitle = resolvedTitle,
            platform = detectedPlat,
            gameCode = gameCode.ifBlank { inspected.gameCode },
            isFavorite = prev?.isFavorite ?: false,
            coreOverride = prev?.coreOverride ?: -1,
            softPatchUri = prev?.softPatchUri.orEmpty(),
            customName = prev?.customName.orEmpty(),
            lastPlayedEpochMs = prev?.lastPlayedEpochMs ?: 0L,
            totalPlaySeconds = prev?.totalPlaySeconds ?: 0L,
        )
    }

    private fun tryInspectDocumentLoadiineDir(
        context: Context,
        dir: DocumentFile,
        children: Array<DocumentFile>,
        existingByUri: Map<String, RomEntry>,
        forceRescan: Boolean,
    ): RomEntry? {
        val codeDoc = children.firstOrNull { it.isDirectory && it.name.equals("code", ignoreCase = true) } ?: return null
        val metaDirDoc = children.firstOrNull { it.isDirectory && it.name.equals("meta", ignoreCase = true) } ?: return null
        val metaXmlDoc = metaDirDoc.listFiles().firstOrNull { !it.isDirectory && it.name.equals("meta.xml", ignoreCase = true) } ?: return null
        val rpxDoc = codeDoc.listFiles().firstOrNull { !it.isDirectory && it.name?.endsWith(".rpx", ignoreCase = true) == true } ?: return null
        val uriStr = rpxDoc.uri.toString()
        val prev = existingByUri[uriStr]
        if (!forceRescan && prev != null && prev.platform in VALID_PLATFORMS && prev.md5.isNotBlank()) {
            val fixedPlat = resolvePlatformFromPath("${dir.name.orEmpty()}/${rpxDoc.uri}", prev.platform, isLoadiinePackage = true, formatType = prev.prgKb)
            return if (fixedPlat != prev.platform) prev.copy(platform = fixedPlat) else prev
        }
        val xml = runCatching {
            context.contentResolver.openInputStream(metaXmlDoc.uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull().orEmpty()
        val parsed = parseLoadiineMetaXml(xml)
        val folderTitle = dir.name?.takeIf { it.isNotBlank() } ?: (rpxDoc.name?.substringBeforeLast('.') ?: "Wii U Title")
        val resolvedTitle = parsed?.first?.takeIf { it.isNotBlank() } ?: folderTitle
        val gameCode = parsed?.second?.ifBlank { parsed.third } ?: ""
        val inspected = inspectUri(context, rpxDoc.uri, "$resolvedTitle.rpx") ?: return null
        val detectedPlat = resolvePlatformFromPath("${dir.name.orEmpty()}/${rpxDoc.uri}", NativeCore.PLATFORM_WII_U, isLoadiinePackage = true)
        return inspected.copy(
            internalTitle = resolvedTitle,
            platform = detectedPlat,
            gameCode = gameCode.ifBlank { inspected.gameCode },
            isFavorite = prev?.isFavorite ?: false,
            coreOverride = prev?.coreOverride ?: -1,
            softPatchUri = prev?.softPatchUri.orEmpty(),
            customName = prev?.customName.orEmpty(),
            lastPlayedEpochMs = prev?.lastPlayedEpochMs ?: 0L,
            totalPlaySeconds = prev?.totalPlaySeconds ?: 0L,
        )
    }

    private fun copyDocTreeRecursive(context: Context, srcDir: DocumentFile, dstDir: File) {
        dstDir.mkdirs()
        for (child in runCatching { srcDir.listFiles().toList() }.getOrDefault(emptyList())) {
            val cname = child.name ?: continue
            val safeChildName = cname.replace(Regex("[^A-Za-z0-9._()\\s-]"), "_")
            if (child.isDirectory) {
                copyDocTreeRecursive(context, child, File(dstDir, safeChildName))
            } else {
                val outFile = File(dstDir, safeChildName)
                if (outFile.isFile && outFile.length() > 0L) continue
                runCatching {
                    context.contentResolver.openInputStream(child.uri)?.use { input ->
                        FileOutputStream(outFile).use { output -> input.copyTo(output, bufferSize = 256 * 1024) }
                    }
                }
            }
        }
    }

    private fun stageSafLoadiinePackage(context: Context, rpxUri: Uri, fileName: String, cacheDir: File): File? {
        val codeDirDoc = runCatching {
            com.stormwiiu.emulator.sgw.RomFileReplacementManager.findSafParentDirectory(context, rpxUri)
        }.getOrNull() ?: return null
        if (!codeDirDoc.name.equals("code", ignoreCase = true)) return null
        val pkgDirDoc = runCatching {
            com.stormwiiu.emulator.sgw.RomFileReplacementManager.findSafParentDirectory(context, codeDirDoc.uri)
        }.getOrNull() ?: return null
        val pkgChildren = runCatching { pkgDirDoc.listFiles().toList() }.getOrDefault(emptyList())
        val metaDoc = pkgChildren.firstOrNull { it.isDirectory && it.name.equals("meta", ignoreCase = true) } ?: return null
        val contentDoc = pkgChildren.firstOrNull { it.isDirectory && it.name.equals("content", ignoreCase = true) }

        val pkgSlug = (pkgDirDoc.name ?: fileName.substringBeforeLast('.')).replace(Regex("[^A-Za-z0-9._-]"), "_")
        val pkgRoot = File(cacheDir, "loadiine_$pkgSlug").apply { mkdirs() }
        copyDocTreeRecursive(context, codeDirDoc, File(pkgRoot, "code"))
        copyDocTreeRecursive(context, metaDoc, File(pkgRoot, "meta"))
        if (contentDoc != null) {
            copyDocTreeRecursive(context, contentDoc, File(pkgRoot, "content"))
        }
        val codeOut = File(pkgRoot, "code")
        return codeOut.listFiles()?.firstOrNull { it.isFile && it.extension.equals("rpx", ignoreCase = true) }
    }

    private fun stageSafNusPackage(context: Context, tmdUri: Uri, cacheDir: File): File? {
        val nusDirDoc = runCatching {
            com.stormwiiu.emulator.sgw.RomFileReplacementManager.findSafParentDirectory(context, tmdUri)
        }.getOrNull() ?: return null
        val nusSlug = (nusDirDoc.name ?: "nus_title").replace(Regex("[^A-Za-z0-9._-]"), "_")
        val nusRoot = File(cacheDir, "nus_$nusSlug").apply { mkdirs() }
        copyDocTreeRecursive(context, nusDirDoc, nusRoot)
        return File(nusRoot, "title.tmd").takeIf { it.isFile }
    }

    fun getRomStorageKey(rom: RomEntry): String {
        val seed = if (rom.md5.isNotBlank()) rom.md5 else rom.uriString
        val md = MessageDigest.getInstance("SHA-1").digest(seed.toByteArray())
        return md.take(12).joinToString("") { "%02x".format(it) }
    }

    fun getSaveDir(context: Context): File =
        StormUserStorage.resolveSubdir(context, "saves")

    fun getStateDir(context: Context): File =
        StormUserStorage.resolveSubdir(context, "states")

    fun getSramFile(context: Context, rom: RomEntry): File =
        File(getSaveDir(context), "${getRomStorageKey(rom)}.sav")

    fun getStateFile(context: Context, rom: RomEntry, slot: Int): File =
        File(getStateDir(context), "${getRomStorageKey(rom)}_slot$slot.ss")

    fun getStateThumbFile(context: Context, rom: RomEntry, slot: Int): File =
        File(getStateDir(context), "${getRomStorageKey(rom)}_slot$slot.png")

    fun updateRomInCache(uriString: String, transform: (RomEntry) -> RomEntry): List<RomEntry> {
        val current = WiiUPrefs.getCachedRoms()
        val updated = current.map { entry ->
            if (entry.uriString == uriString) transform(entry) else entry
        }
        WiiUPrefs.saveCachedRoms(updated)
        return updated
    }

    @StringRes
    fun regionRes(rawRegion: String): Int? = when (rawRegion.trim().lowercase()) {
        "usa", "us", "u" -> R.string.region_usa
        "europe", "eur", "eu", "e" -> R.string.region_europe
        "japan", "jpn", "jp", "j" -> R.string.region_japan
        "russia", "rus", "ru" -> R.string.region_russia
        "world", "ww", "wld", "w" -> R.string.region_world
        else -> null
    }

    private fun canonicalRegionCode(rawRegion: String): String = when (rawRegion.trim().uppercase()) {
        "USA", "US", "U" -> "USA"
        "EUROPE", "EUR", "EU", "E" -> "EUR"
        "JAPAN", "JPN", "JP", "J" -> "JPN"
        "RUSSIA", "RUS", "RU", "R" -> "RUS"
        "KOREA", "KOR", "KR" -> "KOR"
        "CHINA", "CHN", "CN" -> "CHN"
        "GERMANY", "GER", "DE" -> "GER"
        "FRANCE", "FRA", "FR" -> "FRA"
        "ITALY", "ITA", "IT" -> "ITA"
        "SPAIN", "SPA", "ES" -> "SPA"
        "AUSTRALIA", "AUS", "AU" -> "AUS"
        "TAIWAN", "TWN", "TW" -> "TWN"
        "WORLD", "WW", "WLD", "W", "" -> "WW"
        else -> rawRegion.trim().uppercase()
    }

    fun localizeRegion(rawRegion: String): String {
        val resId = regionRes(rawRegion)
        return if (resId != null) StormWiiUApplication.appString(resId) else canonicalRegionCode(rawRegion)
    }

    @Composable
    fun localizedRegion(rawRegion: String): String {
        val resId = regionRes(rawRegion)
        return if (resId != null) stringResource(resId) else canonicalRegionCode(rawRegion)
    }

    internal fun resolveNormalizedRomRegion(headerRegion: String, fileName: String): String {
        val u = fileName.uppercase()
        if ("[RUS]" in u || "[M. RUS]" in u || "(RU)" in u || "[RU]" in u || "(RUSSIA)" in u) {
            return "RUS"
        }
        val clean = headerRegion.trim()
        if (clean.isBlank() || clean.equals("WW", ignoreCase = true) ||
            clean.equals("WLD", ignoreCase = true) || clean.equals("World", ignoreCase = true)
        ) {
            return detectRegionFallback(fileName)
        }
        return clean
    }

    private fun detectRegionFallback(fileName: String): String {
        val u = fileName.uppercase()
        return when {
            "[RUS]" in u || "[M. RUS]" in u || "(RU)" in u || "[RU]" in u || "(RUS" in u || "(RUSSIA" in u -> "RUS"
            "(USA" in u || "(U)" in u || "[U]" in u || "[US]" in u -> "USA"
            "(EUR" in u || "(E)" in u || "[E]" in u || "[EU]" in u || "(EUROPE" in u -> "EUR"
            "(JPN" in u || "(JAPAN" in u || "(J)" in u || "[J]" in u || "[JP]" in u -> "JPN"
            "(AUS" in u || "(AUSTRALIA" in u || "(A)" in u -> "AUS"
            "(GER" in u || "(GERMANY" in u -> "GER"
            "(FRA" in u || "(FRANCE" in u -> "FRA"
            "(ITA" in u || "(ITALY" in u -> "ITA"
            "(SPA" in u || "(SPAIN" in u -> "SPA"
            else -> "WW"
        }
    }
}
