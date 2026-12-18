package com.stormwiiu.emulator.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import com.stormwiiu.emulator.model.RomEntry
import com.stormwiiu.emulator.sgw.RomFileReplacementManager
import java.io.File
import java.util.Locale

enum class RomDeleteStatus {
    DELETED,
    BLOCKED_CLOUD,
    NO_WRITE_PERMISSION,
    FAILED,
}

data class RomDeleteResult(
    val status: RomDeleteStatus,
    val deletedFilesCount: Int = 0,
    val errorMessage: String? = null,
)

object RomDeletionHelper {

    private fun parseScheme(uriStr: String): String? {
        val idx = uriStr.indexOf("://")
        return if (idx > 0) uriStr.substring(0, idx).lowercase(Locale.ROOT) else null
    }

    private fun parseAuthority(uriStr: String): String? {
        val after = uriStr.substringAfter("://", "")
        return after.substringBefore('/').takeIf { it.isNotBlank() }
    }

    private fun parseFilePath(uriStr: String): String? {
        val androidPath = runCatching { Uri.parse(uriStr).path }.getOrNull()
        if (!androidPath.isNullOrBlank()) return androidPath
        return runCatching { java.net.URI(uriStr).path }.getOrNull()
            ?: uriStr.removePrefix("file://").takeIf { it.isNotBlank() }
    }

    private fun extractDecodedDocId(uriStr: String, preferTree: Boolean): String? {
        val parsed = runCatching { Uri.parse(uriStr) }.getOrNull()
        if (parsed != null) {
            val fromContract = if (preferTree) {
                runCatching { DocumentsContract.getTreeDocumentId(parsed) }.getOrNull()
                    ?: runCatching { DocumentsContract.getDocumentId(parsed) }.getOrNull()
            } else {
                runCatching { DocumentsContract.getDocumentId(parsed) }.getOrNull()
                    ?: runCatching { DocumentsContract.getTreeDocumentId(parsed) }.getOrNull()
            }
            if (!fromContract.isNullOrBlank()) return fromContract
        }
        val marker = if (preferTree) "/tree/" else "/document/"
        val rawSeg = uriStr.substringAfter(marker, "").substringBefore('/').substringBefore('?')
        val fallbackSeg = if (rawSeg.isNotBlank()) {
            rawSeg
        } else {
            val alt = if (preferTree) "/document/" else "/tree/"
            uriStr.substringAfter(alt, "").substringBefore('/').substringBefore('?')
        }
        if (fallbackSeg.isBlank()) return null
        return runCatching { java.net.URLDecoder.decode(fallbackSeg, "UTF-8") }.getOrDefault(fallbackSeg)
    }

    fun belongsToUnreachableFolder(romUriString: String, unreachableFolderUris: List<String>): Boolean {
        if (romUriString.isBlank() || unreachableFolderUris.isEmpty()) return false
        val romScheme = parseScheme(romUriString)
        val romAuth = parseAuthority(romUriString)
        val romDocId = if (romScheme == "content") extractDecodedDocId(romUriString, preferTree = false) else null
        val romVolumeRoot = romDocId?.substringBefore(':', "")?.takeIf { ':' in romDocId }

        for (folderStr in unreachableFolderUris) {
            val folderScheme = parseScheme(folderStr)
            if ((romScheme == "file" || romScheme == null) && (folderScheme == "file" || folderScheme == null)) {
                val romPath = parseFilePath(romUriString)?.replace('\\', '/')?.trimEnd('/') ?: continue
                val folderPath = parseFilePath(folderStr)?.replace('\\', '/')?.trimEnd('/') ?: continue
                if (romPath == folderPath || romPath.startsWith("$folderPath/")) {
                    return true
                }
            } else if (romScheme == "content" && folderScheme == "content") {
                if (romAuth != parseAuthority(folderStr)) continue
                if (romUriString.startsWith(folderStr)) return true
                val treeDocId = extractDecodedDocId(folderStr, preferTree = true)
                if (treeDocId != null && romDocId != null) {
                    if (romDocId == treeDocId || romDocId.startsWith("$treeDocId/") || romDocId.startsWith(treeDocId)) {
                        return true
                    }
                    val treeVolRoot = treeDocId.substringBefore(':', "").takeIf { ':' in treeDocId }
                    if (treeVolRoot != null && romVolumeRoot != null && treeVolRoot.equals(romVolumeRoot, ignoreCase = true)) {
                        return true
                    }
                }
            }
        }
        return false
    }

    fun hasPersistedWritePermission(context: Context, uri: Uri): Boolean {
        if (uri.scheme == "file" || uri.scheme == null) {
            val file = uri.path?.let(::File) ?: return false
            val parent = file.parentFile
            return file.canWrite() || (parent != null && parent.canWrite())
        }
        val persisted = runCatching { context.contentResolver.persistedUriPermissions }.getOrNull().orEmpty()
        if (persisted.any { perm ->
                perm.isWritePermission && (perm.uri == uri || uri.toString().startsWith(perm.uri.toString()))
            }
        ) {
            return true
        }
        val uriDocId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
        val authority = uri.authority
        if (authority != null && uriDocId != null) {
            val uriRoot = uriDocId.substringBefore(':', "").takeIf { ':' in uriDocId }
            for (perm in persisted) {
                if (!perm.isWritePermission || perm.uri.authority != authority) continue
                val treeId = runCatching { DocumentsContract.getTreeDocumentId(perm.uri) }.getOrNull()
                    ?: runCatching { DocumentsContract.getDocumentId(perm.uri) }.getOrNull()
                    ?: continue
                if (uriDocId == treeId || uriDocId.startsWith("$treeId/") ||
                    (uriRoot != null && treeId.startsWith("$uriRoot:", ignoreCase = true))
                ) {
                    return true
                }
            }
        }
        return runCatching { DocumentFile.fromSingleUri(context, uri)?.canWrite() == true }.getOrDefault(false)
    }

    internal fun deleteLocalFileEntry(rom: RomEntry): RomDeleteResult {
        if (rom.isCloudSgw || rom.uriString.startsWith("sgw://")) {
            return RomDeleteResult(RomDeleteStatus.BLOCKED_CLOUD)
        }
        val scheme = parseScheme(rom.uriString)
        if (scheme != null && scheme != "file") {
            return RomDeleteResult(RomDeleteStatus.FAILED, errorMessage = "Not a local file URI")
        }
        val path = parseFilePath(rom.uriString) ?: rom.uriString
        val file = File(path)
        var deletedCount = 0
        if (file.exists()) {
            if (!file.delete() && file.exists()) {
                return RomDeleteResult(RomDeleteStatus.FAILED, errorMessage = "Unable to delete file")
            }
            deletedCount++
        }
        return RomDeleteResult(RomDeleteStatus.DELETED, deletedFilesCount = deletedCount)
    }

    fun deleteLocalRom(context: Context, rom: RomEntry): RomDeleteResult {
        if (rom.isCloudSgw || rom.uriString.startsWith("sgw://")) {
            return RomDeleteResult(RomDeleteStatus.BLOCKED_CLOUD)
        }
        val scheme = parseScheme(rom.uriString)
        var deletedCount = 0
        if (scheme == null || scheme == "file") {
            val res = deleteLocalFileEntry(rom)
            if (res.status != RomDeleteStatus.DELETED) return res
            deletedCount = res.deletedFilesCount
        } else {
            val uri = runCatching { Uri.parse(rom.uriString) }.getOrNull()
                ?: return RomDeleteResult(RomDeleteStatus.FAILED, errorMessage = "Invalid ROM URI")
            val hasWrite = hasPersistedWritePermission(context, uri)
            val deleted = RomFileReplacementManager.deleteDocumentSafely(context, uri)
            if (!deleted) {
                return RomDeleteResult(
                    status = if (hasWrite) RomDeleteStatus.FAILED else RomDeleteStatus.NO_WRITE_PERMISSION,
                    errorMessage = if (hasWrite) "Delete failed" else "Missing SAF write permission",
                )
            }
            deletedCount++
        }

        cleanupStagedCacheAndPrefs(context, rom)
        return RomDeleteResult(RomDeleteStatus.DELETED, deletedFilesCount = deletedCount)
    }

    private fun cleanupStagedCacheAndPrefs(context: Context, rom: RomEntry) {
        val key = RomRepository.getRomStorageKey(rom)
        runCatching {
            val activeDir = File(File(context.cacheDir, "active_roms"), key)
            if (activeDir.exists()) activeDir.deleteRecursively()
        }
        runCatching {
            val remaining = WiiUPrefs.getCachedRoms().filterNot { it.uriString == rom.uriString }
            WiiUPrefs.saveCachedRoms(remaining)
            WiiUPrefs.removeSgwInstalledMeta(rom.uriString)
        }
    }
}
