package com.stormwiiu.emulator.sgw

import android.content.Context
import com.stormwiiu.emulator.data.WiiUPrefs
import com.stormwiiu.emulator.model.RomEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale

object SgwCatalogRepository {
    private val _snapshot = MutableStateFlow(SgwCatalogSnapshot())
    val snapshot: StateFlow<SgwCatalogSnapshot> = _snapshot.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val refreshMutex = Mutex()

    suspend fun refreshCatalog(localRoms: List<RomEntry>, forceRefresh: Boolean = false): SgwCatalogSnapshot {
        return refreshMutex.withLock {
            val current = _snapshot.value
            val now = System.currentTimeMillis()
            val hasCachedCatalog = current.allMainGames.isNotEmpty() || current.translations.isNotEmpty()
            if (!forceRefresh && current.fetchedAtEpochMs > 0L && hasCachedCatalog && now - current.fetchedAtEpochMs < 15 * 60_000L) {
                val installedMeta = WiiUPrefs.getSgwInstalledMeta()
                val updates = withContext(Dispatchers.Default) {
                    SgwVersionMatcher.findUpdates(
                        localRoms = localRoms,
                        mainEntries = current.allMainGames,
                        translationEntries = current.translations,
                        installedMetaByUri = installedMeta,
                    )
                }
                val updated = current.copy(updates = updates)
                _snapshot.value = updated
                return@withLock updated
            }

            _isLoading.value = true
            try {
                val fetched = withContext(Dispatchers.IO) {
                    coroutineScope {
                        val mainDeferreds = SgwPlatform.entries.associateWith { platform ->
                            async { SgwApiClient.fetchGames(platform) }
                        }
                        val transDeferreds = SgwPlatform.entries.associateWith { platform ->
                            async { SgwApiClient.fetchTranslatedGames(platform) }
                        }
                        val overviewDeferred = async { SgwApiClient.fetchTranslationsOverview() }

                        val mainResults = mainDeferreds.mapValues { (_, def) -> def.await() }
                        val transResults = transDeferreds.mapValues { (_, def) -> def.await() }
                        val overviewRes = overviewDeferred.await()

                        val rawByPlatform = mainResults.mapValues { (_, res) ->
                            res.getOrDefault(emptyList()).distinctBy { it.platform to it.id }
                        }
                        val perPlatformTranslations = transResults.values.flatMap { it.getOrDefault(emptyList()) }
                        val overviewTranslations = overviewRes.getOrDefault(emptyList())
                        val rawTranslations = mergeTranslationCatalogEntries(perPlatformTranslations + overviewTranslations)

                        val transByPlatformId = rawTranslations.associateBy { it.platform to it.id }
                        val transById = rawTranslations.associateBy { it.id }
                        val allMain = rawByPlatform.values.flatten()
                        val mainByPlatformId = allMain.associateBy { it.platform to it.id }
                        val mainById = allMain.associateBy { it.id }

                        fun buildPlatformEntries(platform: SgwPlatform): List<SgwGameEntry> {
                            return deduplicateCatalogEntries(
                                rawByPlatform[platform].orEmpty().map { main ->
                                    val trans = transByPlatformId[main.platform to main.id] ?: transById[main.id]
                                    enrichMainWithTranslation(main, trans)
                                },
                            )
                        }

                        val wiiU = buildPlatformEntries(SgwPlatform.WII_U)
                        val wiiUeShop = buildPlatformEntries(SgwPlatform.WII_U_ESHOP)
                        val wiiUHomebrew = buildPlatformEntries(SgwPlatform.WII_U_HOMEBREW)
                        val translations = deduplicateCatalogEntries(
                            rawTranslations.map { trans ->
                                val main = mainByPlatformId[trans.platform to trans.id] ?: mainById[trans.id]
                                enrichTranslationWithMain(trans, main)
                            },
                        )

                        val errors = mainResults.values.mapNotNull { it.exceptionOrNull()?.message } +
                            transResults.values.mapNotNull { it.exceptionOrNull()?.message }
                        val allMainEntries = wiiU + wiiUeShop + wiiUHomebrew
                        val allEmpty = allMainEntries.isEmpty() && translations.isEmpty()
                        val err = errors.takeIf { allEmpty }?.firstOrNull()

                        val installedMeta = WiiUPrefs.getSgwInstalledMeta()
                        val updates = withContext(Dispatchers.Default) {
                            SgwVersionMatcher.findUpdates(
                                localRoms = localRoms,
                                mainEntries = allMainEntries,
                                translationEntries = translations,
                                installedMetaByUri = installedMeta,
                            )
                        }
                        SgwCatalogSnapshot(
                            wiiUGames = wiiU,
                            wiiUeShopGames = wiiUeShop,
                            wiiUHomebrewGames = wiiUHomebrew,
                            translations = translations,
                            updates = updates,
                            fetchedAtEpochMs = if (errors.isEmpty()) System.currentTimeMillis() else 0L,
                            errorMessage = err,
                        )
                    }
                }
                _snapshot.value = fetched
                fetched
            } finally {
                _isLoading.value = false
            }
        }
    }

    suspend fun recomputeUpdates(localRoms: List<RomEntry>) {
        val current = _snapshot.value
        if (current.allMainGames.isEmpty() && current.translations.isEmpty()) {
            return
        }
        val installedMeta = WiiUPrefs.getSgwInstalledMeta()
        val updates = withContext(Dispatchers.Default) {
            SgwVersionMatcher.findUpdates(
                localRoms = localRoms,
                mainEntries = current.allMainGames,
                translationEntries = current.translations,
                installedMetaByUri = installedMeta,
            )
        }
        _snapshot.value = current.copy(updates = updates)
    }

    suspend fun downloadEntry(
        context: Context,
        entry: SgwGameEntry,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): SgwReplaceResult {
        return RomFileReplacementManager.downloadNewRom(context, entry, onProgress, isCancelled)
    }

    suspend fun updateLocalRom(
        context: Context,
        candidate: SgwUpdateCandidate,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): SgwReplaceResult {
        return RomFileReplacementManager.downloadAndReplaceRom(
            context = context,
            oldRom = candidate.localRom,
            entry = candidate.remoteEntry,
            onProgress = onProgress,
            isCancelled = isCancelled,
        )
    }

    private fun enrichMainWithTranslation(main: SgwGameEntry, trans: SgwGameEntry?): SgwGameEntry {
        if (trans == null) return main
        if (!(main.id == trans.id && SgwVersionMatcher.isTranslatedCatalogEntry(main)) && !main.hasTranslation) {
            return main
        }
        val combinedUrls = (
            listOf(trans.downloadUrl) +
                trans.fallbackDownloadUrls +
                listOfNotNull(trans.fallbackDownloadUrl) +
                listOf(main.downloadUrl) +
                main.fallbackDownloadUrls +
                listOfNotNull(main.fallbackDownloadUrl) +
                listOfNotNull(
                    trans.translationReleaseId?.takeIf { it > 0 }?.let { "${SgwApiClient.BASE_URL}/dl/$it" },
                    "${SgwApiClient.BASE_URL}/dl/game/${main.id}",
                    "${SgwApiClient.BASE_URL}/api/games/${main.id}/download",
                )
            )
            .filter { it.isNotBlank() }
            .distinct()
        val primaryUrl = combinedUrls.firstOrNull() ?: main.downloadUrl
        val fallbacks = combinedUrls.drop(1)
        val preservedGameVersion = main.gameVersion?.takeIf { it.isNotBlank() }
            ?: main.version.takeIf { it.isNotBlank() }
            ?: trans.gameVersion?.takeIf { it.isNotBlank() }
        return main.copy(
            version = preservedGameVersion ?: main.version,
            gameVersion = preservedGameVersion,
            coverUrl = main.coverUrl ?: trans.coverUrl,
            downloadUrl = primaryUrl,
            fallbackDownloadUrl = fallbacks.firstOrNull(),
            fallbackDownloadUrls = fallbacks,
            hasTranslation = true,
            translationReleaseId = trans.translationReleaseId ?: main.translationReleaseId,
            translatorTeam = trans.translatorTeam?.takeIf { it.isNotBlank() } ?: main.translatorTeam,
            translationVersion = trans.translationVersion?.takeIf { it.isNotBlank() } ?: main.translationVersion,
            translationType = trans.translationType?.takeIf { it.isNotBlank() } ?: main.translationType,
            translationProgress = trans.translationProgress ?: main.translationProgress,
            translationNotes = trans.translationNotes?.takeIf { it.isNotBlank() } ?: main.translationNotes,
            isStormTeam = trans.isStormTeam || main.isStormTeam,
            fileSizeBytes = if (main.fileSizeBytes > 0L) main.fileSizeBytes else trans.fileSizeBytes,
            regions = main.regions.ifEmpty { trans.regions },
            codeName = main.codeName ?: trans.codeName,
            serialId = main.serialId ?: trans.serialId,
            md5 = trans.md5 ?: main.md5,
            crc = trans.crc ?: main.crc,
            chdSha1 = trans.chdSha1?.takeIf { it.isNotBlank() } ?: main.chdSha1,
            fileName = trans.fileName?.takeIf { it.isNotBlank() } ?: main.fileName,
        )
    }

    private fun enrichTranslationWithMain(trans: SgwGameEntry, main: SgwGameEntry?): SgwGameEntry {
        if (main == null) return trans
        val combinedUrls = (
            listOf(trans.downloadUrl) +
                trans.fallbackDownloadUrls +
                listOfNotNull(trans.fallbackDownloadUrl) +
                listOf(main.downloadUrl) +
                main.fallbackDownloadUrls +
                listOfNotNull(main.fallbackDownloadUrl)
            )
            .filter { it.isNotBlank() }
            .distinct()
        val primaryUrl = combinedUrls.firstOrNull() ?: trans.downloadUrl
        val fallbacks = combinedUrls.drop(1)
        val resolvedGameVersion = trans.gameVersion?.takeIf { it.isNotBlank() }
            ?: main.gameVersion?.takeIf { it.isNotBlank() }
            ?: main.version.takeIf { it.isNotBlank() }
            ?: trans.version
        return trans.copy(
            codeName = trans.codeName ?: main.codeName,
            serialId = trans.serialId ?: main.serialId,
            regions = trans.regions.ifEmpty { main.regions },
            coverUrl = trans.coverUrl ?: main.coverUrl,
            version = resolvedGameVersion,
            gameVersion = resolvedGameVersion.takeIf { it.isNotBlank() },
            translationVersion = trans.translationVersion?.takeIf { it.isNotBlank() } ?: main.translationVersion,
            fileSizeBytes = if (trans.fileSizeBytes > 0L) trans.fileSizeBytes else main.fileSizeBytes,
            downloadUrl = primaryUrl,
            fallbackDownloadUrl = fallbacks.firstOrNull(),
            fallbackDownloadUrls = fallbacks,
            md5 = trans.md5 ?: main.md5,
            crc = trans.crc ?: main.crc,
            chdSha1 = trans.chdSha1?.takeIf { it.isNotBlank() } ?: main.chdSha1,
            fileName = trans.fileName?.takeIf { it.isNotBlank() } ?: main.fileName,
        )
    }

    private data class BaseGroupKey(
        val platform: SgwPlatform,
        val normalizedTitle: String,
        val regionKey: String,
        val baseVersion: String,
    )

    private data class TranslationVariantKey(
        val translatorKey: String,
        val translationVersion: String,
    )

    internal fun deduplicateCatalogEntries(entries: List<SgwGameEntry>): List<SgwGameEntry> {
        if (entries.size <= 1) {
            return entries.map(::normalizeTranslatedVersion)
        }

        val byBaseGroup = LinkedHashMap<BaseGroupKey, MutableList<SgwGameEntry>>()
        for (entry in entries) {
            val regionKey = SgwVersionMatcher.normalizeRegions(entry.regions)
                .distinct()
                .sorted()
                .joinToString(",")
            val baseVer = SgwVersionMatcher.baseGameVersion(entry).ifBlank { "1.0" }
            val key = BaseGroupKey(
                platform = entry.platform,
                normalizedTitle = entry.normalizedTitle,
                regionKey = regionKey,
                baseVersion = baseVer,
            )
            byBaseGroup.getOrPut(key) { ArrayList() }.add(entry)
        }

        val out = ArrayList<SgwGameEntry>(entries.size)
        for (group in byBaseGroup.values) {
            val untranslated = ArrayList<SgwGameEntry>()
            val translated = ArrayList<SgwGameEntry>()
            for (item in group) {
                if (SgwVersionMatcher.isTranslatedCatalogEntry(item)) {
                    translated.add(item)
                } else {
                    untranslated.add(item)
                }
            }

            if (untranslated.isNotEmpty()) {
                out.add(mergeDuplicates(untranslated))
            }

            if (translated.isNotEmpty()) {
                val rich = translated.filterNot(::isBareLegacyStub)
                val activeTranslated = if (rich.isNotEmpty()) rich else translated
                val byVariant = LinkedHashMap<TranslationVariantKey, MutableList<SgwGameEntry>>()
                for (item in activeTranslated) {
                    val tKey = item.translatorTeam?.trim()?.lowercase(Locale.ROOT).orEmpty()
                    val vKey = item.translationVersion
                        ?.let(SgwApiClient::stripVersionPrefix)
                        ?.takeIf { it.isNotBlank() }
                        ?: "1.0"
                    byVariant.getOrPut(TranslationVariantKey(tKey, vKey)) { ArrayList() }.add(item)
                }
                for (variantGroup in byVariant.values) {
                    out.add(normalizeTranslatedVersion(mergeDuplicates(variantGroup)))
                }
            }
        }
        return out
    }

    private fun isBareLegacyStub(entry: SgwGameEntry): Boolean {
        return entry.hasTranslation &&
            entry.translatorTeam.isNullOrBlank() &&
            entry.translationVersion.isNullOrBlank() &&
            entry.translationReleaseId == null
    }

    private fun normalizeTranslatedVersion(entry: SgwGameEntry): SgwGameEntry {
        if (!SgwVersionMatcher.isTranslatedCatalogEntry(entry)) return entry
        val clean = entry.translationVersion
            ?.let(SgwApiClient::stripVersionPrefix)
            ?.takeIf { it.isNotBlank() }
            ?: "1.0"
        return if (clean == entry.translationVersion) entry else entry.copy(translationVersion = clean)
    }

    private fun mergeDuplicates(group: List<SgwGameEntry>): SgwGameEntry {
        if (group.size == 1) return group[0]
        val best = group.maxWithOrNull(compareBy<SgwGameEntry> { entryRichnessScore(it) }.thenBy { -it.id })
            ?: group[0]

        val mergedUrls = group
            .flatMap { listOf(it.downloadUrl) + it.fallbackDownloadUrls + listOfNotNull(it.fallbackDownloadUrl) }
            .filter { it.isNotBlank() }
            .distinct()
        val primaryUrl = best.downloadUrl.takeIf { it.isNotBlank() } ?: mergedUrls.firstOrNull().orEmpty()
        val fallbackUrls = mergedUrls.filter { it != primaryUrl }

        return best.copy(
            downloadUrl = primaryUrl,
            fallbackDownloadUrl = fallbackUrls.firstOrNull(),
            fallbackDownloadUrls = fallbackUrls,
            codeName = best.codeName ?: group.firstNotNullOfOrNull { it.codeName?.takeIf(String::isNotBlank) },
            serialId = best.serialId ?: group.firstNotNullOfOrNull { it.serialId?.takeIf(String::isNotBlank) },
            coverUrl = best.coverUrl ?: group.firstNotNullOfOrNull { it.coverUrl?.takeIf(String::isNotBlank) },
            fileSizeBytes = if (best.fileSizeBytes > 0L) best.fileSizeBytes else group.maxOf { it.fileSizeBytes },
            md5 = best.md5 ?: group.firstNotNullOfOrNull { it.md5?.takeIf(String::isNotBlank) },
            crc = best.crc ?: group.firstNotNullOfOrNull { it.crc?.takeIf(String::isNotBlank) },
            chdSha1 = best.chdSha1 ?: group.firstNotNullOfOrNull { it.chdSha1?.takeIf(String::isNotBlank) },
            fileName = best.fileName ?: group.firstNotNullOfOrNull { it.fileName?.takeIf(String::isNotBlank) },
            gameVersion = best.gameVersion ?: group.firstNotNullOfOrNull { it.gameVersion?.takeIf(String::isNotBlank) },
            regions = best.regions.ifEmpty { group.firstOrNull { it.regions.isNotEmpty() }?.regions.orEmpty() },
            releaseYear = best.releaseYear ?: group.firstNotNullOfOrNull { it.releaseYear },
            translationReleaseId = best.translationReleaseId ?: group.firstNotNullOfOrNull { it.translationReleaseId },
            translationType = best.translationType ?: group.firstNotNullOfOrNull { it.translationType?.takeIf(String::isNotBlank) },
            translationProgress = best.translationProgress ?: group.firstNotNullOfOrNull { it.translationProgress },
            translationNotes = best.translationNotes ?: group.firstNotNullOfOrNull { it.translationNotes?.takeIf(String::isNotBlank) },
        )
    }

    private fun mergeTranslationCatalogEntries(entries: List<SgwGameEntry>): List<SgwGameEntry> {
        val grouped = LinkedHashMap<Pair<SgwPlatform, Int>, MutableList<SgwGameEntry>>()
        for (entry in entries) {
            grouped.getOrPut(entry.platform to entry.id) { ArrayList(2) }.add(entry)
        }
        return grouped.values.map { list ->
            if (list.size == 1) return@map list[0]
            val best = list.maxWithOrNull(compareBy<SgwGameEntry> { entryRichnessScore(it) }) ?: list[0]
            val mergedUrls = list
                .flatMap { listOf(it.downloadUrl) + it.fallbackDownloadUrls + listOfNotNull(it.fallbackDownloadUrl) }
                .filter { it.isNotBlank() }
                .distinct()
            val primaryDl = mergedUrls.firstOrNull { it.contains("/dl/") && !it.contains("/dl/game/") }
                ?: best.downloadUrl.takeIf { it.isNotBlank() }
                ?: mergedUrls.firstOrNull().orEmpty()
            val fallbacks = mergedUrls.filter { it != primaryDl }
            best.copy(
                downloadUrl = primaryDl,
                fallbackDownloadUrl = fallbacks.firstOrNull(),
                fallbackDownloadUrls = fallbacks,
                md5 = best.md5?.takeIf { it.isNotBlank() } ?: list.firstNotNullOfOrNull { it.md5?.takeIf(String::isNotBlank) },
                crc = best.crc?.takeIf { it.isNotBlank() } ?: list.firstNotNullOfOrNull { it.crc?.takeIf(String::isNotBlank) },
                chdSha1 = best.chdSha1?.takeIf { it.isNotBlank() } ?: list.firstNotNullOfOrNull { it.chdSha1?.takeIf(String::isNotBlank) },
                fileSizeBytes = if (best.fileSizeBytes > 0L) best.fileSizeBytes else list.maxOf { it.fileSizeBytes },
                fileName = best.fileName?.takeIf { it.isNotBlank() } ?: list.firstNotNullOfOrNull { it.fileName?.takeIf(String::isNotBlank) },
                coverUrl = best.coverUrl?.takeIf { it.isNotBlank() } ?: list.firstNotNullOfOrNull { it.coverUrl?.takeIf(String::isNotBlank) },
                codeName = best.codeName?.takeIf { it.isNotBlank() } ?: list.firstNotNullOfOrNull { it.codeName?.takeIf(String::isNotBlank) },
                serialId = best.serialId?.takeIf { it.isNotBlank() } ?: list.firstNotNullOfOrNull { it.serialId?.takeIf(String::isNotBlank) },
                translationReleaseId = best.translationReleaseId ?: list.firstNotNullOfOrNull { it.translationReleaseId },
                translationVersion = best.translationVersion?.takeIf { it.isNotBlank() } ?: list.firstNotNullOfOrNull { it.translationVersion?.takeIf(String::isNotBlank) },
                translatorTeam = best.translatorTeam?.takeIf { it.isNotBlank() } ?: list.firstNotNullOfOrNull { it.translatorTeam?.takeIf(String::isNotBlank) },
                translationType = best.translationType?.takeIf { it.isNotBlank() } ?: list.firstNotNullOfOrNull { it.translationType?.takeIf(String::isNotBlank) },
                translationProgress = best.translationProgress ?: list.firstNotNullOfOrNull { it.translationProgress },
                translationNotes = best.translationNotes?.takeIf { it.isNotBlank() } ?: list.firstNotNullOfOrNull { it.translationNotes?.takeIf(String::isNotBlank) },
                gameVersion = best.gameVersion?.takeIf { it.isNotBlank() } ?: list.firstNotNullOfOrNull { it.gameVersion?.takeIf(String::isNotBlank) },
                regions = best.regions.ifEmpty { list.firstOrNull { it.regions.isNotEmpty() }?.regions.orEmpty() },
            )
        }
    }

    private fun entryRichnessScore(entry: SgwGameEntry): Int {
        var score = 0
        if (entry.isStormTeam) score += 16
        if (!entry.translatorTeam.isNullOrBlank()) score += 8
        if (!entry.translationVersion.isNullOrBlank()) score += 4
        if (entry.translationReleaseId != null) score += 8
        if (!entry.codeName.isNullOrBlank()) score += 4
        if (!entry.serialId.isNullOrBlank()) score += 2
        if (!entry.coverUrl.isNullOrBlank()) score += 2
        if (entry.fileSizeBytes > 0L) score += 2
        if (!entry.md5.isNullOrBlank() || !entry.crc.isNullOrBlank() || !entry.chdSha1.isNullOrBlank()) score += 3
        if (!entry.fileName.isNullOrBlank()) score += 1
        return score
    }
}
