package com.stormwiiu.emulator.ui.library

import com.stormwiiu.emulator.utils.StormUserStorage
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.stormwiiu.emulator.R
import com.stormwiiu.emulator.data.BoxArtRepository
import com.stormwiiu.emulator.data.WiiUPrefs
import com.stormwiiu.emulator.data.RaGameSession
import com.stormwiiu.emulator.data.RetroAchievementsClient
import com.stormwiiu.emulator.data.RomDeleteStatus
import com.stormwiiu.emulator.data.RomDeletionHelper
import com.stormwiiu.emulator.data.RomRepository
import com.stormwiiu.emulator.data.RomSaveFileManager
import com.stormwiiu.emulator.data.ShaderRepository
import com.stormwiiu.emulator.model.RomEntry
import com.stormwiiu.emulator.model.RomFilter
import com.stormwiiu.emulator.model.RomModFilter
import com.stormwiiu.emulator.model.RomModTagExtractor
import com.stormwiiu.emulator.model.RomSortMode
import com.stormwiiu.emulator.model.RomViewMode
import com.stormwiiu.emulator.sgw.SgwCatalogRepository
import com.stormwiiu.emulator.sgw.SgwDirectPlayManager
import com.stormwiiu.emulator.sgw.SgwInstalledMeta
import com.stormwiiu.emulator.sgw.SgwVersionMatcher
import com.stormwiiu.emulator.ui.common.StormDsCompactConfirmDialog
import com.stormwiiu.emulator.ui.common.StoragePermissionPromptDialog
import com.stormwiiu.emulator.ui.common.StormDsDialogScaffold
import com.stormwiiu.emulator.ui.emulator.EmulatorActivity
import com.stormwiiu.emulator.ui.emulator.MultiplayerHubOverlay
import com.stormwiiu.emulator.ui.ra.GameAchievementsDialog
import com.stormwiiu.emulator.ui.ra.RetroAchievementsAccountDialog
import com.stormwiiu.emulator.ui.romdetails.RomDetailsActivity
import com.stormwiiu.emulator.ui.settings.SettingsActivity
import com.stormwiiu.emulator.ui.sgw.SgwStoreTab
import com.stormwiiu.emulator.ui.sgw.StormGamesWorldActivity
import com.stormwiiu.emulator.ui.theme.AppThemeManager
import com.stormwiiu.emulator.ui.theme.Manrope
import com.stormwiiu.emulator.ui.theme.SpaceGrotesk
import com.stormwiiu.emulator.ui.theme.StormWatermelonTheme
import com.stormwiiu.emulator.ui.theme.watermelon
import com.stormwiiu.emulator.update.DualMirrorUpdateBundle
import com.stormwiiu.emulator.update.StormUpdateDialog
import com.stormwiiu.emulator.update.StormUpdateInfoDialog
import com.stormwiiu.emulator.update.StormUpdateInfoMode
import com.stormwiiu.emulator.update.StormUpdateMirrorClient
import com.stormwiiu.emulator.update.StormUpdateProgressDialog
import com.stormwiiu.emulator.update.StormUpdateSession
import com.stormwiiu.emulator.update.UpdateCheckResult
import com.stormwiiu.emulator.update.UpdateDownloadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ru.stormgames.wiiu.NativeCore
import java.util.concurrent.ConcurrentHashMap

class MainActivity : AppCompatActivity() {
    private val json = Json { encodeDefaults = true }

    private val romsState = mutableStateOf<List<RomEntry>>(emptyList())
    private val installedMetaByUriState = mutableStateOf<Map<String, SgwInstalledMeta>>(emptyMap())
    private val romsWithSavesState = mutableStateOf<Set<String>>(emptySet())
    private val boxArtMap = mutableStateMapOf<String, String>()
    private val confirmedRaHashesState = mutableStateOf<Set<String>>(emptySet())
    private val filterState = mutableStateOf(RomFilter.ALL)
    private val modFilterState = mutableStateOf<RomModFilter>(RomModFilter.NONE)
    private val sortModeState = mutableStateOf(RomSortMode.TITLE)
    private val sortAscendingState = mutableStateOf(true)
    private val viewModeState = mutableStateOf(RomViewMode.LIST)
    private val searchQueryState = mutableStateOf("")
    private val isScanningState = mutableStateOf(false)
    private val latestUpdateState = mutableStateOf<DualMirrorUpdateBundle?>(null)
    private val showUpdateDialogState = mutableStateOf(false)
    private val activeProgressVersionState = mutableStateOf<String?>(null)
    private val updateInfoDialogState = mutableStateOf<Pair<StormUpdateInfoMode, String?>?>(null)
    private val showRaAccountDialogState = mutableStateOf(false)
    private val raGameDialogRomState = mutableStateOf<RomEntry?>(null)
    private val raGameSessionState = mutableStateOf<RaGameSession?>(null)
    private val raGameLoadingState = mutableStateOf(false)

    private var coverLoadJob: Job? = null
    private var sgwUpdateCheckJob: Job? = null
    private var pendingPatchRom: RomEntry? = null
    private var pendingCoverRom: RomEntry? = null
    private var pendingImportSaveTargetRom: RomEntry? = null
    private val pendingImportSaveConfirmState = mutableStateOf<Pair<RomEntry, Uri>?>(null)
    private val pendingDeleteRomState = mutableStateOf<RomEntry?>(null)
    private val quickResumeHasSaveState = mutableStateOf(false)
    private val quickResumeTimestampState = mutableStateOf<Long?>(null)
    private val showStoragePermissionPromptState = mutableStateOf(false)

    private val folderPicker = registerForActivityResult(
        com.stormwiiu.emulator.utils.DirectoryPickerContract()
    ) { uri ->
        if (uri != null) {
            com.stormwiiu.emulator.utils.DirectoryPickerContract.takePersistableUriPermissionSafe(
                contentResolver,
                uri,
            )
            WiiUPrefs.addRomFolder(uri.toString())
            rescanLibrary()
        }
    }

    private val singleFilePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            openRomFromUri(uri)
        }
    }

    private val patchPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val rom = pendingPatchRom ?: return@registerForActivityResult
        pendingPatchRom = null
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }.onFailure {
                runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            }
            val updated = romsState.value.map {
                if (it.uriString == rom.uriString) it.copy(softPatchUri = uri.toString()) else it
            }
            romsState.value = updated
            WiiUPrefs.saveCachedRoms(updated)
            Toast.makeText(this, getString(R.string.toast_patch_linked), Toast.LENGTH_SHORT).show()
        }
    }

    private val coverPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val rom = pendingCoverRom ?: return@registerForActivityResult
        pendingCoverRom = null
        if (uri != null) {
            lifecycleScope.launch {
                val saved = BoxArtRepository.saveCustomCover(this@MainActivity, rom, uri)
                if (saved != null) {
                    boxArtMap[rom.uriString] = saved
                    Toast.makeText(this@MainActivity, getString(R.string.custom_cover_updated), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@MainActivity, getString(R.string.custom_cover_error), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val saveImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val rom = pendingImportSaveTargetRom ?: return@registerForActivityResult
        pendingImportSaveTargetRom = null
        if (uri != null) {
            pendingImportSaveConfirmState.value = rom to uri
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppThemeManager.init(this)
        setTheme(AppThemeManager.themeState.value.getThemeResId())
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        AppThemeManager.applyEdgeToEdgeTheme(this)

        hadStoragePermissionBefore = StormUserStorage.hasStoragePermission(this)
        checkAndRequestStoragePermission()
        lifecycleScope.launch(Dispatchers.IO) {
            ShaderRepository.ensureExtracted(this@MainActivity)
        }

        filterState.value = RomFilter.ALL
        val initialSort = WiiUPrefs.getRomSortMode()
        sortModeState.value = initialSort
        sortAscendingState.value = initialSort == RomSortMode.TITLE || initialSort == RomSortMode.PLATFORM
        viewModeState.value = WiiUPrefs.getRomViewMode()
        romsState.value = WiiUPrefs.getCachedRoms()
        installedMetaByUriState.value = WiiUPrefs.getSgwInstalledMeta()

        setContent {
            StormWatermelonTheme {
                val coreCfg = WiiUPrefs.coreConfigState.value
                var showMultiplayerHub by remember { mutableStateOf(false) }
                val hasNearbyRooms = false
                val sgwSnapshot by SgwCatalogRepository.snapshot.collectAsState()
                val sgwUpdatesMap = remember(sgwSnapshot.updates, coreCfg.autoCheckGameUpdates) {
                    if (coreCfg.autoCheckGameUpdates) {
                        sgwSnapshot.updates.associateBy { it.localRom.uriString }
                    } else {
                        emptyMap()
                    }
                }
                val mergedRoms = remember(
                    romsState.value,
                    sgwSnapshot.allMainGames,
                    installedMetaByUriState.value,
                    coreCfg.sgwDirectPlayEnabled,
                ) {
                    SgwDirectPlayManager.mergeCatalogWithLocalRoms(
                        localRoms = romsState.value,
                        catalogEntries = sgwSnapshot.allMainGames,
                        installedMetaByUri = installedMetaByUriState.value,
                        directPlayEnabled = coreCfg.sgwDirectPlayEnabled,
                    )
                }
                LaunchedEffect(coreCfg.sgwDirectPlayEnabled, sgwSnapshot.fetchedAtEpochMs) {
                    if (coreCfg.sgwDirectPlayEnabled && sgwSnapshot.allMainGames.isEmpty() && sgwSnapshot.fetchedAtEpochMs == 0L) {
                        SgwCatalogRepository.refreshCatalog(romsState.value, forceRefresh = false)
                    }
                }
                val continuePlayingRoms = remember(mergedRoms) {
                    mergedRoms
                        .filter { it.lastPlayedEpochMs > 0L }
                        .sortedByDescending { it.lastPlayedEpochMs }
                        .take(10)
                }
                val (availableModOptions, totalModRomsCount) = remember(mergedRoms) {
                    RomModTagExtractor.collectAvailableModOptions(mergedRoms)
                }
                val filteredRoms = remember(
                    mergedRoms,
                    filterState.value,
                    modFilterState.value,
                    sortModeState.value,
                    sortAscendingState.value,
                    searchQueryState.value,
                    confirmedRaHashesState.value,
                    romsWithSavesState.value,
                    installedMetaByUriState.value,
                    coreCfg.romDisplayNameMode,
                ) {
                    val q = searchQueryState.value.trim().lowercase()
                    val useHeader = coreCfg.romDisplayNameMode == 1
                    mergedRoms
                        .filter { rom ->
                            val matchesFilter = when (val activeFilter = filterState.value) {
                                RomFilter.ALL -> true
                                RomFilter.FAVORITES -> rom.isFavorite
                                RomFilter.RECENTLY_PLAYED -> rom.lastPlayedEpochMs > 0L
                                RomFilter.UNPLAYED -> rom.lastPlayedEpochMs == 0L && rom.totalPlaySeconds == 0L
                                RomFilter.HAS_SAVES -> rom.uriString in romsWithSavesState.value
                                RomFilter.RUS_TRANSLATIONS -> SgwVersionMatcher.hasTranslationMarker(rom.fileName) ||
                                    installedMetaByUriState.value[rom.uriString]?.isRussian == true
                                RomFilter.RETRO_ACHIEVEMENTS -> rom.md5.lowercase() in confirmedRaHashesState.value
                                else -> activeFilter.matchesPlatform(rom.platform)
                            }
                            val matchesMod = RomModTagExtractor.matchesModFilter(rom, modFilterState.value)
                            val matchesQuery = q.isEmpty() ||
                                rom.displayTitle.lowercase().contains(q) ||
                                rom.internalTitle.lowercase().contains(q) ||
                                rom.gameCode.lowercase().contains(q)
                            matchesFilter && matchesMod && matchesQuery
                        }
                        .let { list ->
                            val sorted = when (sortModeState.value) {
                                RomSortMode.TITLE -> list.sortedBy { it.formattedTitle(useHeader).lowercase() }
                                RomSortMode.RECENT -> list.sortedBy { it.lastPlayedEpochMs }
                                RomSortMode.PLATFORM -> list.sortedWith(compareBy({ it.platform }, { it.formattedTitle(useHeader).lowercase() }))
                                RomSortMode.PLAY_TIME -> list.sortedBy { it.totalPlaySeconds }
                            }
                            if (sortAscendingState.value) sorted else sorted.asReversed()
                        }
                }

                // Re-evaluate covers whenever ROM list, cover toggles, or cache clear generation changes!
                val coverCacheGen = WiiUPrefs.coverCacheGenState.value
                LaunchedEffect(romsState.value, coreCfg.showLibretroCovers, coreCfg.showRaCovers, coverCacheGen) {
                    if (coverCacheGen > 0) boxArtMap.clear()
                    preloadCovers(romsState.value, coreCfg.showLibretroCovers, coreCfg.showRaCovers)
                }

                // Refresh local saves/states index for HAS_SAVES filter + Quick Resume card metadata
                LaunchedEffect(romsState.value, continuePlayingRoms) {
                    val (savedUris, qrHasSave, qrTimestamp) = withContext(Dispatchers.IO) {
                        val set = romsState.value.filter { rom ->
                            RomRepository.getSramFile(this@MainActivity, rom).exists() ||
                                (0..10).any { slot -> RomRepository.getStateFile(this@MainActivity, rom, slot).exists() }
                        }.mapTo(HashSet()) { it.uriString }

                        val topRom = continuePlayingRoms.firstOrNull()
                        var hasQuickSave = false
                        var quickTs: Long? = null
                        if (topRom != null) {
                            val activeSlot = WiiUPrefs.getActiveQuickSlot()
                            val candidateFiles = listOf(
                                RomRepository.getStateFile(this@MainActivity, topRom, 0),
                                RomRepository.getStateFile(this@MainActivity, topRom, activeSlot),
                            ).filter { it.isFile && it.length() > 0L }
                            val newest = candidateFiles.maxByOrNull { it.lastModified() }
                            if (newest != null) {
                                hasQuickSave = true
                                quickTs = newest.lastModified()
                            } else {
                                val sram = RomRepository.getSramFile(this@MainActivity, topRom)
                                if (sram.isFile && sram.length() > 0L) {
                                    hasQuickSave = true
                                    quickTs = sram.lastModified()
                                }
                            }
                        }
                        Triple(set, hasQuickSave, quickTs)
                    }
                    romsWithSavesState.value = savedUris
                    quickResumeHasSaveState.value = qrHasSave
                    quickResumeTimestampState.value = qrTimestamp
                }

                // Verify real RetroAchievements game support per ROM when RA badge or RA filter is used
                LaunchedEffect(romsState.value, coreCfg.showRaBadge, filterState.value) {
                    if ((coreCfg.showRaBadge || filterState.value == RomFilter.RETRO_ACHIEVEMENTS) && romsState.value.isNotEmpty()) {
                        verifyRaBadges(romsState.value)
                    }
                }

                RomBrowserScreen(
                    roms = filteredRoms,
                    continuePlayingRoms = continuePlayingRoms,
                    quickResumeHasSave = quickResumeHasSaveState.value,
                    quickResumeSaveTimestampMs = quickResumeTimestampState.value,
                    boxArtMap = boxArtMap,
                    installedMetaByUri = installedMetaByUriState.value,
                    confirmedRaHashes = confirmedRaHashesState.value,
                    gameUpdatesMap = sgwUpdatesMap,
                    filter = filterState.value,
                    modFilter = modFilterState.value,
                    availableModOptions = availableModOptions,
                    totalModRomsCount = totalModRomsCount,
                    sortMode = sortModeState.value,
                    sortAscending = sortAscendingState.value,
                    viewMode = viewModeState.value,
                    searchQuery = searchQueryState.value,
                    isScanning = isScanningState.value,
                        hasConfiguredFolders = WiiUPrefs.getRomFolders().isNotEmpty(),
                    hasUpdateAvailable = latestUpdateState.value != null,
                    onSearchQueryChange = { searchQueryState.value = it },
                    onFilterChange = { f ->
                        filterState.value = f
                        WiiUPrefs.setRomFilter(f)
                        if (f == RomFilter.ALL) {
                            modFilterState.value = RomModFilter.NONE
                        }
                    },
                    onModFilterChange = { sel ->
                        modFilterState.value = if (modFilterState.value == sel) RomModFilter.NONE else sel
                    },
                    onSortChange = { m ->
                        if (m == sortModeState.value) {
                            sortAscendingState.value = !sortAscendingState.value
                        } else {
                            sortModeState.value = m
                            sortAscendingState.value = (m == RomSortMode.TITLE || m == RomSortMode.PLATFORM)
                            WiiUPrefs.setRomSortMode(m)
                        }
                    },
                    onToggleViewMode = {
                        val next = if (viewModeState.value == RomViewMode.GRID) RomViewMode.LIST else RomViewMode.GRID
                        viewModeState.value = next
                        WiiUPrefs.setRomViewMode(next)
                    },
                    onOpenCatalog = { openUpdates ->
                        openStormGamesWorld(openUpdates = openUpdates)
                    },
                    onUpdateRomFromSgw = { cand ->
                        openStormGamesWorld(
                            openUpdates = true,
                            highlightRomUri = cand.localRom.uriString,
                        )
                    },
                    onAddFolder = { folderPicker.launch(null) },
                    storageVolumes = remember { com.stormwiiu.emulator.utils.RemovableStorageHelper.listStorageVolumes(this@MainActivity) },
                    onPickStorageVolume = { vol -> folderPicker.launch(vol.rootTreeUri) },
                    onOpenSingleFile = { singleFilePicker.launch(arrayOf("*/*")) },
                    onRefresh = { rescanLibrary(forceRescan = true) },
                    onCheckUpdates = { runManualUpdateCheck() },
                    onOpenSettings = { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) },
                    onOpenUpdateDialog = {
                        val st = StormUpdateSession.state.value
                        if (st is UpdateDownloadState.Downloading || st is UpdateDownloadState.Ready) {
                            StormUpdateSession.showForeground()
                        } else {
                            showUpdateDialogState.value = true
                        }
                    },
                    onLaunchRom = { launchRom(it) },
                    onOpenRomDetails = { rom ->
                        startActivity(RomDetailsActivity.createIntent(this@MainActivity, rom))
                    },
                    onToggleFavorite = { rom ->
                        val updated = romsState.value.map {
                            if (it.uriString == rom.uriString) it.copy(isFavorite = !it.isFavorite) else it
                        }
                        romsState.value = updated
                        WiiUPrefs.saveCachedRoms(updated)
                    },
                    onSendSaveFile = { rom ->
                        RomSaveFileManager.shareSaveFile(this@MainActivity, rom)
                    },
                    onImportSaveFile = { rom ->
                        pendingImportSaveTargetRom = rom
                        saveImportPicker.launch(arrayOf("*/*"))
                    },
                    onPickCustomCover = { rom ->
                        pendingCoverRom = rom
                        coverPicker.launch(arrayOf("image/*"))
                    },
                    onClearCustomCover = { rom ->
                        lifecycleScope.launch {
                            val removed = withContext(Dispatchers.IO) {
                                BoxArtRepository.clearCustomCover(this@MainActivity, rom)
                            }
                            val cfg = WiiUPrefs.coreConfigState.value
                            val fallback = withContext(Dispatchers.IO) {
                                BoxArtRepository.getCachedBoxArtPath(
                                    this@MainActivity,
                                    rom,
                                    allowLibretro = cfg.showLibretroCovers,
                                    allowRa = cfg.showRaCovers,
                                )
                            }
                            if (fallback != null) {
                                boxArtMap[rom.uriString] = fallback
                            } else {
                                boxArtMap.remove(rom.uriString)
                            }
                            if (removed) {
                                Toast.makeText(this@MainActivity, getString(R.string.custom_cover_removed), Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onDeleteRom = { rom ->
                        if (!rom.isCloudSgw && !rom.uriString.startsWith("sgw://")) {
                            pendingDeleteRomState.value = rom
                        }
                    },
                    hasCustomCover = { rom -> BoxArtRepository.hasCustomCover(this@MainActivity, rom) },
                    onOpenMultiplayer = { showMultiplayerHub = true },
                    hasNearbyRooms = hasNearbyRooms,
                )

                if (showMultiplayerHub) {
                    MultiplayerHubOverlay(onDismiss = { showMultiplayerHub = false })
                }

                pendingImportSaveConfirmState.value?.let { (targetRom, importUri) ->
                    val colors = watermelon
                    val title = targetRom.formattedTitle(coreCfg.romDisplayNameMode == 1)
                    StormDsCompactConfirmDialog(
                        onDismiss = { pendingImportSaveConfirmState.value = null },
                        onConfirm = {
                            pendingImportSaveConfirmState.value = null
                            lifecycleScope.launch {
                                val res = RomSaveFileManager.validateAndImportSaveFile(this@MainActivity, targetRom, importUri)
                                val msgRes = when (res) {
                                    RomSaveFileManager.ImportResult.SUCCESS -> {
                                        romsWithSavesState.value = romsWithSavesState.value + targetRom.uriString
                                        R.string.rom_save_file_import_success
                                    }
                                    RomSaveFileManager.ImportResult.INVALID_FILE -> R.string.rom_save_file_import_invalid
                                    RomSaveFileManager.ImportResult.FAILED -> R.string.rom_save_file_import_failed
                                }
                                Toast.makeText(this@MainActivity, getString(msgRes), Toast.LENGTH_SHORT).show()
                            }
                        },
                        title = stringResource(R.string.rom_save_file_import_title),
                        subtitle = title,
                        message = stringResource(R.string.rom_save_file_import_message, title),
                        icon = Icons.Filled.Save,
                        iconTint = colors.red,
                        cancelLabel = stringResource(R.string.cancel),
                        confirmLabel = stringResource(R.string.ok),
                        confirmColor = colors.red,
                    )
                }

                pendingDeleteRomState.value?.let { targetRom ->
                    val colors = watermelon
                    val title = targetRom.formattedTitle(coreCfg.romDisplayNameMode == 1)
                    StormDsCompactConfirmDialog(
                        onDismiss = { pendingDeleteRomState.value = null },
                        onConfirm = {
                            pendingDeleteRomState.value = null
                            lifecycleScope.launch {
                                val delRes = withContext(Dispatchers.IO) {
                                    RomDeletionHelper.deleteLocalRom(this@MainActivity, targetRom)
                                }
                                when (delRes.status) {
                                    RomDeleteStatus.DELETED -> {
                                        val remaining = romsState.value.filterNot { it.uriString == targetRom.uriString }
                                        romsState.value = remaining
                                        installedMetaByUriState.value = WiiUPrefs.getSgwInstalledMeta()
                                        Toast.makeText(
                                            this@MainActivity,
                                            getString(R.string.rom_delete_success_fmt, title),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                        SgwCatalogRepository.recomputeUpdates(remaining)
                                    }
                                    RomDeleteStatus.NO_WRITE_PERMISSION -> {
                                        Toast.makeText(
                                            this@MainActivity,
                                            getString(R.string.rom_delete_no_permission),
                                            Toast.LENGTH_LONG,
                                        ).show()
                                    }
                                    else -> {
                                        Toast.makeText(
                                            this@MainActivity,
                                            getString(R.string.rom_delete_failed),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                            }
                        },
                        title = stringResource(R.string.rom_delete_confirm_title),
                        subtitle = title,
                        message = stringResource(R.string.rom_delete_confirm_message, title),
                        icon = Icons.Filled.Delete,
                        iconTint = colors.red,
                        cancelLabel = stringResource(R.string.cancel),
                        confirmLabel = stringResource(R.string.rom_action_delete_game),
                        confirmColor = colors.red,
                    )
                }

                if (showRaAccountDialogState.value) {
                    RetroAchievementsAccountDialog(
                        onDismiss = { showRaAccountDialogState.value = false },
                    )
                }

                raGameDialogRomState.value?.let { rom ->
                    GameAchievementsDialog(
                        gameTitleFallback = rom.displayTitle,
                        session = raGameSessionState.value,
                        isLoading = raGameLoadingState.value,
                        onOpenLogin = {
                            raGameDialogRomState.value = null
                            showRaAccountDialogState.value = true
                        },
                        onDismiss = { raGameDialogRomState.value = null },
                    )
                }

                val sessionDownloadState by StormUpdateSession.state.collectAsState()
                val sessionBackgrounded by StormUpdateSession.isBackgrounded.collectAsState()
                val updateRes = latestUpdateState.value
                val showProgModal = activeProgressVersionState.value != null &&
                    !sessionBackgrounded &&
                    sessionDownloadState !is UpdateDownloadState.Idle

                if (showProgModal) {
                    StormUpdateProgressDialog(
                        version = activeProgressVersionState.value ?: updateRes?.primary?.version.orEmpty(),
                        downloadState = sessionDownloadState,
                        onMoveToBackground = { StormUpdateSession.moveToBackground() },
                        onCancelDownload = {
                            StormUpdateSession.cancelDownload()
                            activeProgressVersionState.value = null
                        },
                        onInstallApk = { apk ->
                            StormUpdateMirrorClient.installApkWithPermissionCheck(this@MainActivity, apk)
                        },
                    )
                } else if (showUpdateDialogState.value && updateRes != null) {
                    StormUpdateDialog(
                        release = updateRes.primary,
                        stormRelease = updateRes.stormRelease,
                        githubRelease = updateRes.githubRelease,
                        preferredSource = WiiUPrefs.coreConfigState.value.updateSourcePref,
                        downloadState = sessionDownloadState,
                        onStartDownload = { selectedRel ->
                            activeProgressVersionState.value = selectedRel.version
                            showUpdateDialogState.value = false
                            StormUpdateSession.startDownload(this@MainActivity, updateRes, selectedRel)
                        },
                        onInstallApk = { apk ->
                            StormUpdateMirrorClient.installApkWithPermissionCheck(this@MainActivity, apk)
                        },
                        onSkipVersion = {
                            WiiUPrefs.setSkippedUpdateVersion(updateRes.primary.version)
                            showUpdateDialogState.value = false
                        },
                        onDismiss = { showUpdateDialogState.value = false },
                    )
                }

                if (showStoragePermissionPromptState.value) {
                    val markPrompted = {
                        getSharedPreferences("storm_storage_prefs", MODE_PRIVATE)
                            .edit()
                            .putBoolean("storage_all_files_prompted", true)
                            .commit()
                    }
                    StoragePermissionPromptDialog(
                        onLater = {
                            markPrompted()
                            showStoragePermissionPromptState.value = false
                        },
                        onCancel = {
                            markPrompted()
                            showStoragePermissionPromptState.value = false
                        },
                        onAllow = {
                            markPrompted()
                            showStoragePermissionPromptState.value = false
                            launchStoragePermissionSettings()
                        },
                    )
                }

                updateInfoDialogState.value?.let { (infoMode, infoMsg) ->
                    StormUpdateInfoDialog(
                        mode = infoMode,
                        message = infoMsg,
                        onRetry = if (infoMode == StormUpdateInfoMode.ERROR) {
                            { runManualUpdateCheck() }
                        } else null,
                        onDismiss = { updateInfoDialogState.value = null },
                    )
                }
            }
        }

        if (intent?.action == Intent.ACTION_VIEW && intent.data != null) {
            openRomFromUri(intent.data!!)
        } else {
            rescanLibrary()
            checkUpdatesOnLaunch()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == Intent.ACTION_VIEW && intent.data != null) {
            openRomFromUri(intent.data!!)
        }
    }

    override fun onResume() {
        super.onResume()
        supportActionBar?.hide()
        AppThemeManager.applyImmersiveFullscreen(this)
        StormUpdateSession.retryPendingInstallIfPermitted(this)
        val hasStorageNow = StormUserStorage.hasStoragePermission(this)
        StormUserStorage.ensureAndMigrateAsync(this, force = true)
        if (!hadStoragePermissionBefore && hasStorageNow) {
            hadStoragePermissionBefore = true
            rescanLibrary()
        }
        installedMetaByUriState.value = WiiUPrefs.getSgwInstalledMeta()
        if (WiiUPrefs.consumeRomFoldersDirty()) {
            if (!RomRepository.hasAnyScanSource(this)) {
                WiiUPrefs.saveCachedRoms(emptyList())
                WiiUPrefs.saveSgwInstalledMetaMap(emptyMap())
                installedMetaByUriState.value = emptyMap()
                romsState.value = emptyList()
                sgwUpdateCheckJob?.cancel()
                sgwUpdateCheckJob = lifecycleScope.launch { SgwCatalogRepository.recomputeUpdates(emptyList()) }
            } else {
                rescanLibrary()
            }
        } else {
            val cachedInitial = WiiUPrefs.getCachedRoms()
            romsState.value = cachedInitial
            sgwUpdateCheckJob?.cancel()
            sgwUpdateCheckJob = lifecycleScope.launch {
                val cached = withContext(Dispatchers.IO) {
                    if (!isScanningState.value) WiiUPrefs.pruneMissingCachedRoms(this@MainActivity) else WiiUPrefs.getCachedRoms()
                }
                romsState.value = cached
                installedMetaByUriState.value = WiiUPrefs.getSgwInstalledMeta()
                val cfg = WiiUPrefs.coreConfigState.value
                preloadCovers(cached, cfg.showLibretroCovers, cfg.showRaCovers)
                if (cfg.autoCheckGameUpdates && cached.isNotEmpty()) {
                    if (SgwCatalogRepository.snapshot.value.fetchedAtEpochMs == 0L) {
                        SgwCatalogRepository.refreshCatalog(cached, forceRefresh = false)
                    } else {
                        SgwCatalogRepository.recomputeUpdates(cached)
                    }
                } else if (cfg.autoCheckGameUpdates) {
                    SgwCatalogRepository.recomputeUpdates(emptyList())
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            window?.decorView?.post { AppThemeManager.applyImmersiveFullscreen(this) }
        }
    }


    private var hadStoragePermissionBefore: Boolean = false

    private fun launchStoragePermissionSettings() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            val intent = Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:$packageName")
                addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
            }
            try {
                startActivity(intent)
            } catch (_: android.content.ActivityNotFoundException) {
                runCatching {
                    startActivity(
                        Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
                        }
                    )
                }
            } catch (_: Exception) {
                runCatching {
                    startActivity(
                        Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
                        }
                    )
                }
            }
        } else if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
            androidx.core.app.ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    android.Manifest.permission.READ_EXTERNAL_STORAGE,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
                ),
                9001,
            )
        }
    }

    private fun checkAndRequestStoragePermission() {
        if (StormUserStorage.hasStoragePermission(this)) return
        val prefs = getSharedPreferences("storm_storage_prefs", MODE_PRIVATE)
        if (prefs.getBoolean("storage_all_files_prompted", false)) return
        window?.decorView?.post {
            if (isFinishing || isDestroyed) return@post
            if (StormUserStorage.hasStoragePermission(this)) return@post
            if (prefs.getBoolean("storage_all_files_prompted", false)) return@post
            showStoragePermissionPromptState.value = true
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 9001 && StormUserStorage.hasStoragePermission(this)) {
            hadStoragePermissionBefore = true
            StormUserStorage.ensureAndMigrateAsync(this, force = true)
            rescanLibrary()
        }
    }

    private fun openRomAchievements(rom: RomEntry) {
        raGameDialogRomState.value = rom
        raGameSessionState.value = null
        if (WiiUPrefs.getRaUsername().isBlank() || WiiUPrefs.getRaToken().isBlank()) {
            raGameLoadingState.value = false
            return
        }
        raGameLoadingState.value = true
        lifecycleScope.launch {
            val hash = withContext(Dispatchers.IO) {
                val uri = runCatching { Uri.parse(rom.uriString) }.getOrNull() ?: return@withContext rom.md5
                val f = RomRepository.materializeUriToCache(this@MainActivity, uri, "ra_lookup")
                val computed = f?.let { NativeCore.nativeComputeRaHash(it.absolutePath, rom.platform) }
                f?.delete()
                computed ?: rom.md5
            }
            raGameSessionState.value = RetroAchievementsClient.lookupGameSession(hash)
            raGameLoadingState.value = false
        }
    }

    private fun rescanLibrary(forceRescan: Boolean = false) {
        if (!RomRepository.hasAnyScanSource(this)) {
            WiiUPrefs.saveCachedRoms(emptyList())
            WiiUPrefs.saveSgwInstalledMetaMap(emptyMap())
            installedMetaByUriState.value = emptyMap()
            romsState.value = emptyList()
            sgwUpdateCheckJob?.cancel()
            sgwUpdateCheckJob = lifecycleScope.launch { SgwCatalogRepository.recomputeUpdates(emptyList()) }
            isScanningState.value = false
            return
        }
        lifecycleScope.launch {
            isScanningState.value = true
            val scanned = RomRepository.scanFolders(this@MainActivity, forceRescan = forceRescan)
            withContext(Dispatchers.IO) {
                if (!isScanningState.value) WiiUPrefs.pruneMissingCachedRoms(this@MainActivity) else WiiUPrefs.getCachedRoms()
            }
            installedMetaByUriState.value = WiiUPrefs.getSgwInstalledMeta()
            romsState.value = scanned
            isScanningState.value = false
            checkSgwGameUpdates(scanned)
        }
    }

    private fun checkSgwGameUpdates(roms: List<RomEntry>) {
        if (!WiiUPrefs.coreConfigState.value.autoCheckGameUpdates) {
            return
        }
        sgwUpdateCheckJob?.cancel()
        sgwUpdateCheckJob = lifecycleScope.launch {
            if (roms.isEmpty()) {
                SgwCatalogRepository.recomputeUpdates(emptyList())
            } else {
                SgwCatalogRepository.refreshCatalog(roms, forceRefresh = false)
            }
        }
    }

    private fun openStormGamesWorld(openUpdates: Boolean = false, highlightRomUri: String? = null) {
        val intent = Intent(this, StormGamesWorldActivity::class.java).apply {
            if (openUpdates) {
                putExtra(StormGamesWorldActivity.EXTRA_INITIAL_TAB, SgwStoreTab.UPDATES.name)
            }
            if (!highlightRomUri.isNullOrBlank()) {
                putExtra(StormGamesWorldActivity.EXTRA_HIGHLIGHT_ROM_URI, highlightRomUri)
            }
        }
        startActivity(intent)
    }

    private var raBadgeJob: Job? = null

    private fun verifyRaBadges(roms: List<RomEntry>) {
        raBadgeJob?.cancel()
        raBadgeJob = lifecycleScope.launch {
            val (initialConfirmed, toCheck) = withContext(Dispatchers.IO) {
                val cached = WiiUPrefs.getCachedRaGameIds()
                val confirmed = HashSet<String>()
                for ((hash, id) in cached) {
                    if (id > 0) confirmed.add(hash)
                }
                val missing = roms.map { it.md5.trim().lowercase() }
                    .filter { it.length == 32 && !cached.containsKey(it) }
                    .distinct()
                confirmed.toSet() to missing
            }
            confirmedRaHashesState.value = initialConfirmed
            if (toCheck.isEmpty()) return@launch

            val sem = Semaphore(4)
            val newlyConfirmed = ConcurrentHashMap.newKeySet<String>()
            coroutineScope {
                toCheck.forEach { hash ->
                    launch(Dispatchers.IO) {
                        sem.withPermit {
                            if (RetroAchievementsClient.verifyRomHasAchievements(hash)) {
                                newlyConfirmed.add(hash)
                            }
                        }
                    }
                }
            }
            if (newlyConfirmed.isNotEmpty()) {
                confirmedRaHashesState.value = initialConfirmed + newlyConfirmed
            }
        }
    }

    private fun preloadCovers(roms: List<RomEntry>, useLibretro: Boolean, useRa: Boolean) {
        coverLoadJob?.cancel()
        if (roms.isEmpty()) {
            boxArtMap.clear()
            return
        }

        coverLoadJob = lifecycleScope.launch {
            val (cachedMap, pending) = withContext(Dispatchers.IO) {
                val found = HashMap<String, String>(roms.size)
                val toFetch = ArrayList<RomEntry>()
                for (rom in roms) {
                    val cached = BoxArtRepository.getCachedBoxArtPath(
                        this@MainActivity,
                        rom,
                        allowLibretro = useLibretro,
                        allowRa = useRa,
                    )
                    if (cached != null) {
                        found[rom.uriString] = cached
                    } else if (useLibretro || useRa) {
                        toFetch.add(rom)
                    }
                }
                found to toFetch
            }
            val activeUris = roms.mapTo(HashSet(roms.size)) { it.uriString }
            boxArtMap.keys.toList().forEach { key ->
                if (key !in activeUris) boxArtMap.remove(key)
            }
            if (cachedMap.isNotEmpty()) {
                boxArtMap.putAll(cachedMap)
            }
            if (pending.isEmpty()) return@launch

            val semaphore = Semaphore(6)
            coroutineScope {
                pending.forEach { rom ->
                    launch(Dispatchers.IO) {
                        semaphore.withPermit {
                            val fetched = BoxArtRepository.fetchOrGetBoxArt(
                                this@MainActivity,
                                rom,
                                useLibretro = useLibretro,
                                useRa = useRa,
                            )
                            if (fetched != null) {
                                withContext(Dispatchers.Main) {
                                    boxArtMap[rom.uriString] = fetched
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun openRomFromUri(uri: Uri) {
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }.onFailure {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        lifecycleScope.launch {
            val entry = withContext(Dispatchers.IO) { RomRepository.inspectUri(this@MainActivity, uri) }
            if (entry != null) {
                launchRom(entry)
            } else {
                Toast.makeText(this@MainActivity, getString(R.string.toast_unsupported_rom), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun launchRom(rom: RomEntry) {
        val intent = Intent(this, EmulatorActivity::class.java).apply {
            putExtra(EmulatorActivity.EXTRA_ROM_JSON, json.encodeToString(rom))
        }
        startActivity(intent)
    }

    private fun runManualUpdateCheck() {
        lifecycleScope.launch {
            val cfg = WiiUPrefs.coreConfigState.value
            when (
                val res = StormUpdateMirrorClient.checkLatestUpdateDetailed(
                    preferredSource = cfg.updateSourcePref,
                    updateChannel = cfg.updateChannel,
                )
            ) {
                is UpdateCheckResult.Available -> {
                    latestUpdateState.value = res.bundle
                    showUpdateDialogState.value = true
                }
                is UpdateCheckResult.UpToDate -> {
                    updateInfoDialogState.value = StormUpdateInfoMode.UP_TO_DATE to null
                }
                is UpdateCheckResult.Error -> {
                    updateInfoDialogState.value = StormUpdateInfoMode.ERROR to res.message
                }
            }
        }
    }

    private fun checkUpdatesOnLaunch() {
        val cfg = WiiUPrefs.coreConfigState.value
        if (!cfg.autoCheckUpdates) return
        lifecycleScope.launch {
            val res = StormUpdateMirrorClient.checkLatestUpdate(
                preferredSource = cfg.updateSourcePref,
                updateChannel = cfg.updateChannel,
            )
            if (res != null && res.primary.version != WiiUPrefs.getSkippedUpdateVersion()) {
                latestUpdateState.value = res
                // Automatically pop up the update dialog on launch when a newer release exists!
                showUpdateDialogState.value = true
            }
        }
    }
}
