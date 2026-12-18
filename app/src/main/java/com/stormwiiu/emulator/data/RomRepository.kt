package com.stormwiiu.emulator.data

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
import java.util.zip.ZipInputStream

object RomRepository {
    private val ROM_EXTENSIONS = setOf("wud", "wux", "wua", "wuhb", "rpx", "elf", "iso", "tmd")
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

    fun getDefaultFallbackRomsDir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "roms").apply { mkdirs() }

    fun hasLocalFallbackRoms(context: Context): Boolean {
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "roms")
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
        val deduped = ArrayList<RomEntry>(result.size)
        for (entry in result) {
            if (!seenUris.add(entry.uriString)) continue
            val physicalKey = resolvePhysicalPathKey(entry.uriString)
            if (physicalKey != null && !seenPhysicalKeys.add(physicalKey)) continue
            deduped.add(entry)
        }
        WiiUPrefs.saveCachedRoms(deduped)
        deduped
    }

    private fun resolvePhysicalPathKey(uriString: String): String? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        if (uri.scheme == "file") {
            val p = uri.path ?: return null
            return runCatching { File(p).canonicalPath }.getOrDefault(p)
        }
        if (uri.scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: return null
            if (docId.startsWith("primary:")) {
                val rel = docId.removePrefix("primary:").trimStart('/')
                val f = File("/storage/emulated/0", rel)
                return runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
            }
        }
        return null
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
        for (child in children) {
            if (child.isDirectory) {
                scanLocalDir(context, child, existingByUri, out, depth + 1, forceRescan)
                continue
            }
            val name = child.name
            val ext = name.substringAfterLast('.', "").lowercase()
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue
            if (ext == "tmd" && !name.equals("title.tmd", ignoreCase = true)) continue
            val uri = Uri.fromFile(child)
            val uriStr = uri.toString()
            val isArchive = ext in ARCHIVE_EXTENSIONS
            val childSize = child.length()
            val prev = existingByUri[uriStr]
            if (!forceRescan && prev != null && prev.platform in VALID_PLATFORMS && prev.md5.isNotBlank() && (isArchive || childSize <= 0L || prev.romSize == childSize)) {
                val fixedPlat = resolvePlatformFromPath(prev.uriString, prev.platform, formatType = prev.prgKb)
                out.add(if (fixedPlat != prev.platform) prev.copy(platform = fixedPlat) else prev)
                continue
            }
            val inspected = inspectUri(context, uri, name)?.let { fresh ->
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
        for (child in children) {
            val childName = child.name ?: continue
            if (child.isDirectory) {
                scanDocumentDir(context, child, existingByUri, out, depth + 1, forceRescan)
                continue
            }
            val ext = childName.substringAfterLast('.', "").lowercase()
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue
            if (ext == "tmd" && !childName.equals("title.tmd", ignoreCase = true)) continue

            val uriStr = child.uri.toString()
            val isArchive = ext in ARCHIVE_EXTENSIONS
            val childSize = child.length()
            val prev = existingByUri[uriStr]
            if (!forceRescan && prev != null && prev.platform in VALID_PLATFORMS && prev.md5.isNotBlank() && (isArchive || childSize <= 0L || prev.romSize == childSize)) {
                val fixedPlat = resolvePlatformFromPath(prev.uriString, prev.platform, formatType = prev.prgKb)
                out.add(if (fixedPlat != prev.platform) prev.copy(platform = fixedPlat) else prev)
                continue
            }

            val inspected = inspectUri(context, child.uri, childName)?.let { fresh ->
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
        return RomEntry(
            uriString = Uri.fromFile(file).toString(),
            fileName = name,
            internalTitle = info.title.ifBlank { name.substringBeforeLast('.') },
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
        return RomEntry(
            uriString = uri.toString(),
            fileName = name,
            internalTitle = info.title.ifBlank { name.substringBeforeLast('.') },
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
        File(context.getExternalFilesDir(null) ?: context.filesDir, "saves").apply { mkdirs() }

    fun getStateDir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "states").apply { mkdirs() }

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
