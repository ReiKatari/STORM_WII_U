package com.stormwiiu.emulator.sgw

import android.content.Context
import com.stormwiiu.emulator.model.RomEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

object SgwDirectPlayManager {
    const val MAX_STREAM_CACHE_BYTES: Long = 4L * 1024L * 1024L * 1024L // 4 GB cap for STORM WII U
    private val INVALID_FILE_CHARS = Regex("""[\\/:*?"<>|]""")

    fun streamCacheRoot(context: Context): File =
        File(context.cacheDir, "sgw_stream_cache").apply { mkdirs() }

    fun mergeCatalogWithLocalRoms(
        localRoms: List<RomEntry>,
        catalogEntries: List<SgwGameEntry>,
        installedMetaByUri: Map<String, SgwInstalledMeta>,
        directPlayEnabled: Boolean,
        cloudFavoriteUris: Set<String> = emptySet(),
    ): List<RomEntry> {
        if (!directPlayEnabled || catalogEntries.isEmpty()) return localRoms

        val merged = ArrayList<RomEntry>(localRoms.size + catalogEntries.size)
        merged.addAll(localRoms)

        val seenCloudKeys = HashSet<String>()
        for (entry in catalogEntries) {
            if (entry.id <= 0 || entry.downloadUrl.isBlank()) continue
            val dedupKey = "${entry.platform.name}|${entry.id}|${entry.translationReleaseId ?: 0}"
            if (!seenCloudKeys.add(dedupKey)) continue

            val status = SgwVersionMatcher.evaluateEntryStatus(
                entry = entry,
                localRoms = localRoms,
                installedMetaByUri = installedMetaByUri,
                updates = emptyList(),
            )
            if (status != SgwEntryStatus.NOT_INSTALLED) continue
            if (SgwVersionMatcher.findExistingRomForReplacement(entry, localRoms, installedMetaByUri) != null) continue

            merged.add(projectCatalogEntryToRom(entry, cloudFavoriteUris))
        }
        return merged
    }

    fun projectCatalogEntryToRom(
        entry: SgwGameEntry,
        cloudFavoriteUris: Set<String> = emptySet(),
    ): RomEntry {
        val releaseId = entry.translationReleaseId ?: 0
        val uriString = "sgw://game/${entry.platform.name.lowercase(Locale.ROOT)}/${entry.id}/$releaseId"
        val defaultExt = defaultExtFor(entry.platform)
        val safeBase = entry.title.replace(INVALID_FILE_CHARS, "_").trim().ifBlank { "game_${entry.id}" }
        val rawName = entry.fileName?.trim()?.takeIf { it.isNotBlank() } ?: "$safeBase.$defaultExt"
        val parsedCrc = entry.crc?.trim()?.removePrefix("0x")?.removePrefix("0X")?.toLongOrNull(16) ?: 0L
        val regionStr = entry.regions.firstOrNull()?.takeIf { it.isNotBlank() } ?: "WW"
        val fallbackUrls = (listOfNotNull(entry.fallbackDownloadUrl) + entry.fallbackDownloadUrls)
            .filter { it.isNotBlank() && it != entry.downloadUrl }
            .distinct()
        val versionStr = entry.translationVersion?.takeIf { it.isNotBlank() } ?: entry.version

        return RomEntry(
            uriString = uriString,
            fileName = rawName,
            internalTitle = entry.title,
            platform = entry.platform.toConsoleSystem().ordinal,
            gameCode = entry.serialId?.takeIf { it.isNotBlank() } ?: entry.codeName.orEmpty(),
            region = if (entry.hasTranslation || entry.isStormTeam) "RUS" else regionStr,
            crc32 = parsedCrc,
            md5 = entry.md5.orEmpty(),
            romSize = entry.fileSizeBytes,
            hwFlags = 0,
            isFavorite = uriString in cloudFavoriteUris,
            isCloudSgw = true,
            sgwGameId = entry.id,
            sgwReleaseId = releaseId,
            sgwDownloadUrl = entry.downloadUrl,
            sgwFallbackUrls = fallbackUrls,
            sgwCoverUrl = entry.coverUrl.orEmpty(),
            sgwIsStormTeam = entry.isStormTeam,
            sgwTranslator = entry.translatorTeam.orEmpty(),
            sgwVersion = versionStr,
        )
    }

    fun trimStreamCache(
        cacheRoot: File,
        maxBytes: Long = MAX_STREAM_CACHE_BYTES,
        keepDir: File? = null,
    ): Int {
        val children = cacheRoot.listFiles() ?: return 0
        fun entrySize(f: File): Long =
            if (f.isFile) f.length() else f.walkTopDown().filter { it.isFile }.sumOf { it.length() }

        var total = children.sumOf { entrySize(it) }
        if (total <= maxBytes) return 0

        val keepCanon = keepDir?.let { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
        val victims = children
            .filter { f ->
                val canon = runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
                canon != keepCanon
            }
            .sortedBy { it.lastModified() }

        var deleted = 0
        for (victim in victims) {
            if (total <= maxBytes) break
            val sz = entrySize(victim)
            val ok = if (victim.isDirectory) victim.deleteRecursively() else victim.delete()
            if (ok) {
                total -= sz
                deleted++
            }
        }
        return deleted
    }

    suspend fun streamAndMaterializeCloudRom(
        context: Context,
        rom: RomEntry,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): Result<File> = withContext(Dispatchers.IO) {
        val root = streamCacheRoot(context)
        val subDirName = "${rom.platform}_${rom.sgwGameId}_${rom.sgwReleaseId}"
        val gameDir = File(root, subDirName).apply { mkdirs() }

        val existing = gameDir.listFiles()?.firstOrNull { f ->
            f.isFile && !f.name.endsWith(".part") && f.length() >= 512L
        }
        if (existing != null) {
            runCatching { existing.setLastModified(System.currentTimeMillis()) }
            runCatching { gameDir.setLastModified(System.currentTimeMillis()) }
            return@withContext Result.success(existing)
        }

        val entry = toSgwGameEntry(rom)
        val partFile = File(gameDir, "stream_${rom.sgwGameId}_${rom.sgwReleaseId}.part")
        var extractedTempFile: File? = null
        try {
            val outcome = SgwApiClient.downloadWithResume(entry, partFile, onProgress, isCancelled)
            if (!outcome.success) {
                return@withContext Result.failure(
                    IllegalStateException(outcome.errorMessage ?: "Download failed"),
                )
            }
            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext Result.failure(IllegalStateException("Cancelled"))
            }

            val (romPayload, cleanTargetName) = RomFileReplacementManager.prepareRomPayload(
                partFile,
                outcome.suggestedFileName,
                entry,
            )
            extractedTempFile = if (romPayload.absolutePath != partFile.absolutePath) romPayload else null
            RomFileReplacementManager.verifyRomPayload(romPayload)

            val finalFile = File(gameDir, cleanTargetName.replace(Regex("[^A-Za-z0-9._ ()-]"), "_"))
            if (finalFile.exists()) finalFile.delete()
            if (!romPayload.renameTo(finalFile)) {
                romPayload.copyTo(finalFile, overwrite = true)
                romPayload.delete()
            }
            if (partFile.exists()) partFile.delete()
            runCatching { finalFile.setLastModified(System.currentTimeMillis()) }
            runCatching { gameDir.setLastModified(System.currentTimeMillis()) }

            trimStreamCache(root, MAX_STREAM_CACHE_BYTES, keepDir = gameDir)
            Result.success(finalFile)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            extractedTempFile?.takeIf { it.exists() && it.name.startsWith("extracted_") }?.delete()
        }
    }

    private fun toSgwGameEntry(rom: RomEntry): SgwGameEntry {
        val plat = SgwPlatform.fromNativePlatform(rom.platform)
        return SgwGameEntry(
            id = rom.sgwGameId,
            title = rom.displayTitle,
            normalizedTitle = SgwVersionMatcher.normalizeTitle(rom.displayTitle),
            platform = plat,
            version = rom.sgwVersion.ifBlank { "1.0" },
            releaseYear = null,
            fileSizeBytes = rom.romSize,
            coverUrl = rom.sgwCoverUrl.takeIf { it.isNotBlank() },
            downloadUrl = rom.sgwDownloadUrl,
            fallbackDownloadUrl = rom.sgwFallbackUrls.firstOrNull(),
            sourceKind = if (rom.sgwReleaseId > 0 || rom.sgwTranslator.isNotBlank()) {
                SgwSourceKind.TRANSLATION
            } else {
                SgwSourceKind.MAIN_CATALOG
            },
            hasTranslation = rom.sgwTranslator.isNotBlank() || rom.sgwIsStormTeam,
            translatorTeam = rom.sgwTranslator.takeIf { it.isNotBlank() },
            translationReleaseId = rom.sgwReleaseId.takeIf { it > 0 },
            isStormTeam = rom.sgwIsStormTeam,
            regions = listOf(rom.region),
            fallbackDownloadUrls = rom.sgwFallbackUrls,
            md5 = rom.md5.takeIf { it.isNotBlank() },
            crc = rom.crc32.takeIf { it != 0L }?.toString(16),
            fileName = rom.fileName,
        )
    }

    private fun defaultExtFor(platform: SgwPlatform): String = when (platform) {
        SgwPlatform.WII_U_HOMEBREW -> "wuhb"
        else -> "wua"
    }
}
