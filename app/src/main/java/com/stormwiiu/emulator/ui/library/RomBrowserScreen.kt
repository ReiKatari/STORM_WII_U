package com.stormwiiu.emulator.ui.library

import androidx.compose.foundation.layout.FlowRow

import androidx.compose.foundation.layout.ExperimentalLayoutApi

import com.stormwiiu.emulator.ui.common.stormTvFocusRing
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import android.os.Process
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.OutlinedButton
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ViewList
import androidx.core.content.FileProvider
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.stormwiiu.emulator.ui.common.StormDialogImmersiveEffect
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.PreferenceManager
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormwiiu.emulator.BuildConfig
import com.stormwiiu.emulator.R
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusRequester
import com.stormwiiu.emulator.data.WiiUPrefs
import com.stormwiiu.emulator.ui.theme.StormTvCalibrationBackgroundLayer
import com.stormwiiu.emulator.ui.theme.TvCalibrationMode
import com.stormwiiu.emulator.ui.theme.rememberStormBlockFocusCycle
import com.stormwiiu.emulator.ui.theme.stormBlockFocusCycle
import com.stormwiiu.emulator.data.RomRepository
import com.stormwiiu.emulator.model.RomEntry
import com.stormwiiu.emulator.model.RomFilter
import com.stormwiiu.emulator.model.RomModFilter
import com.stormwiiu.emulator.model.RomModFilterOption
import com.stormwiiu.emulator.model.RomModTagExtractor
import com.stormwiiu.emulator.model.RomSortMode
import com.stormwiiu.emulator.model.RomViewMode
import com.stormwiiu.emulator.sgw.SgwInstalledMeta
import com.stormwiiu.emulator.sgw.SgwUpdateCandidate
import com.stormwiiu.emulator.ui.common.StormBoxArtAspectRatio
import com.stormwiiu.emulator.ui.common.StormCoverModPill
import com.stormwiiu.emulator.ui.common.StormCoverPlatformPill
import com.stormwiiu.emulator.ui.common.StormDropdownItem
import com.stormwiiu.emulator.ui.common.StormDsDialogScaffold
import com.stormwiiu.emulator.ui.common.StormIconDropdown
import com.stormwiiu.emulator.ui.common.StormModalDialog
import com.stormwiiu.emulator.ui.common.StormPopupImmersiveEffect
import com.stormwiiu.emulator.ui.common.WatermelonMark
import com.stormwiiu.emulator.ui.common.WatermelonRowSeparator
import com.stormwiiu.emulator.ui.common.platformCoverPillColor
import com.stormwiiu.emulator.ui.common.stormBottomSystemBarPadding
import com.stormwiiu.emulator.ui.common.stormHorizontalSafePadding
import com.stormwiiu.emulator.ui.common.stormTopSystemBarPadding
import com.stormwiiu.emulator.ui.emulator.LinkStatusInfo
import com.stormwiiu.emulator.ui.emulator.MultiplayerDialog
import com.stormwiiu.emulator.ui.romdetails.FullScreenCoverDialog
import com.stormwiiu.emulator.ui.theme.AppThemeManager
import com.stormwiiu.emulator.ui.theme.Manrope
import com.stormwiiu.emulator.ui.theme.SpaceGrotesk
import com.stormwiiu.emulator.ui.theme.WatermelonColors
import com.stormwiiu.emulator.ui.theme.WatermelonMono
import com.stormwiiu.emulator.ui.theme.watermelon
import kotlinx.coroutines.launch
import ru.stormgames.wiiu.NativeCore
import java.io.File
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RomBrowserScreen(
    roms: List<RomEntry>,
    continuePlayingRoms: List<RomEntry> = emptyList(),
    quickResumeHasSave: Boolean = false,
    quickResumeSaveTimestampMs: Long? = null,
    boxArtMap: Map<String, String>,
    installedMetaByUri: Map<String, SgwInstalledMeta> = emptyMap(),
    confirmedRaHashes: Set<String> = emptySet(),
    gameUpdatesMap: Map<String, SgwUpdateCandidate> = emptyMap(),
    filter: RomFilter,
    modFilter: RomModFilter = RomModFilter.NONE,
    availableModOptions: List<RomModFilterOption> = emptyList(),
    totalModRomsCount: Int = 0,
    sortMode: RomSortMode,
    sortAscending: Boolean = true,
    viewMode: RomViewMode,
    searchQuery: String,
    isScanning: Boolean,
    hasConfiguredFolders: Boolean = false,
    hasUpdateAvailable: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (RomFilter) -> Unit,
    onModFilterChange: (RomModFilter) -> Unit = {},
    onSortChange: (RomSortMode) -> Unit,
    onToggleViewMode: () -> Unit,
    onOpenCatalog: (openUpdates: Boolean) -> Unit = {},
    onUpdateRomFromSgw: (SgwUpdateCandidate) -> Unit = {},
    onAddFolder: () -> Unit,
    storageVolumes: List<com.stormwiiu.emulator.utils.StorageVolumeDescriptor> = emptyList(),
    onPickStorageVolume: (com.stormwiiu.emulator.utils.StorageVolumeDescriptor) -> Unit = {},
    onOpenSingleFile: () -> Unit,
    onRefresh: () -> Unit,
    onCheckUpdates: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onLaunchRom: (RomEntry) -> Unit,
    onOpenRomDetails: (RomEntry) -> Unit = {},
    onToggleFavorite: (RomEntry) -> Unit,
    onSendSaveFile: (RomEntry) -> Unit = {},
    onImportSaveFile: (RomEntry) -> Unit = {},
    onPickCustomCover: (RomEntry) -> Unit,
    onClearCustomCover: (RomEntry) -> Unit = {},
    onDeleteRom: (RomEntry) -> Unit = {},
    hasCustomCover: (RomEntry) -> Boolean = { false },
    onOpenMultiplayer: (() -> Unit)? = null,
    hasNearbyRooms: Boolean = false,
    onReportProblem: (() -> Unit)? = null,
    inFolder: Boolean = false,
    folderTitle: String? = null,
    onNavigateUp: () -> Unit = {},
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = WiiUPrefs.coreConfigState.value
    val useHeaderTitle = cfg.romDisplayNameMode == 1
    var searchOpen by remember { mutableStateOf(false) }
    var contextRom by remember { mutableStateOf<RomEntry?>(null) }
    var fullscreenCoverRom by remember { mutableStateOf<RomEntry?>(null) }
    var infoRom by remember { mutableStateOf<RomEntry?>(null) }
    var showMultiplayerDialog by remember { mutableStateOf(false) }
    var showPlayerStatsDialog by remember { mutableStateOf(false) }
    var showReportProblemDialog by remember { mutableStateOf(false) }

    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val alphabetIndex = remember(roms, sortMode, sortAscending, useHeaderTitle) {
        if (sortMode == RomSortMode.TITLE && roms.isNotEmpty()) {
            buildAlphabetIndex(
                titles = roms.map { it.formattedTitle(useHeaderTitle) },
                ascending = sortAscending,
            )
        } else {
            emptyMap()
        }
    }
    val showAlphabetBar = sortMode == RomSortMode.TITLE && roms.isNotEmpty() && alphabetIndex.isNotEmpty()

    LaunchedEffect(filter, modFilter, sortMode, sortAscending, searchQuery) {
        gridState.scrollToItem(0)
        listState.scrollToItem(0)
    }

    val showContinueShelf = !searchOpen && searchQuery.isBlank() && filter == RomFilter.ALL && modFilter == RomModFilter.NONE && continuePlayingRoms.isNotEmpty()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
    val homeFocusCycle = rememberStormBlockFocusCycle(2)
    val tvCalModeBg = TvCalibrationMode.fromId(cfg.tvCalibrationMode)
    val tvCalBgActive = cfg.tvCalibrationAsBackground && tvCalModeBg != TvCalibrationMode.OFF

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .stormBlockFocusCycle(homeFocusCycle),
    ) {
        StormTvCalibrationBackgroundLayer(
            mode = tvCalModeBg,
            enabled = tvCalBgActive,
            isDarkTheme = colors.isDark,
        )
        Surface(color = if (tvCalBgActive) Color.Transparent else colors.bg, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .stormTopSystemBarPadding()
                .stormHorizontalSafePadding()
                .stormBottomSystemBarPadding(),
        ) {
            WatermelonLibraryHeader(
                searchOpen = searchOpen,
                searchQuery = searchQuery,
                sgwUpdateCount = gameUpdatesMap.size,
                hasAppUpdate = hasUpdateAvailable,
                hasNearbyRooms = hasNearbyRooms,
                onSearchOpenChange = { open ->
                    searchOpen = open
                    if (!open) onSearchQueryChange("")
                },
                onSearchQueryChange = onSearchQueryChange,
                onOpenSingleRom = onOpenSingleFile,
                onRefresh = onRefresh,
                onCheckUpdates = onCheckUpdates,
                onOpenAppUpdateDialog = onOpenUpdateDialog,
                onOpenSettings = onOpenSettings,
                onOpenSgwStore = onOpenCatalog,
                onOpenMultiplayer = {
                    if (onOpenMultiplayer != null) onOpenMultiplayer() else showMultiplayerDialog = true
                },
                onLaunchRandomRom = {
                    val picked = roms.randomOrNull()
                    if (picked != null) {
                        onLaunchRom(picked)
                    } else {
                        Toast.makeText(context, context.getString(R.string.no_roms_found), Toast.LENGTH_SHORT).show()
                    }
                },
                onShowPlayerStats = { showPlayerStatsDialog = true },
                onReportProblem = {
                    if (onReportProblem != null) onReportProblem() else showReportProblemDialog = true
                },
            )

            if (searchQuery.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.rom_browser_search_results),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "(${roms.size})",
                        color = colors.text2,
                        fontFamily = WatermelonMono,
                        fontSize = 12.sp,
                    )
                }
            }

            if (isScanning) {
                LinearProgressIndicator(
                    color = colors.green,
                    backgroundColor = colors.surface2,
                    modifier = Modifier.fillMaxWidth().height(2.5.dp),
                )
            }

            // Removed per E272: cloud header icon already renders the red numeric badge.

            if (!searchOpen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasNearbyRooms) {
                        MultiplayerInvitePill(
                            onJoin = {
                                if (onOpenMultiplayer != null) onOpenMultiplayer() else showMultiplayerDialog = true
                            },
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface2)
                            .border(1.dp, Color(0xFF009AC7).copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .clickable {
                                context.startActivity(
                                    android.content.Intent(
                                        context,
                                        com.stormwiiu.emulator.ui.companion.DrcCompanionClientActivity::class.java,
                                    ),
                                )
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "🎮 ${stringResource(R.string.drc_companion_connect_btn)}",
                            color = colors.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "DRC",
                            color = Color(0xFF009AC7),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    // Left 38%: Continue Playing or Quick Library Sidebar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.38f)
                            .fillMaxHeight()
                            .focusRequester(homeFocusCycle.blocks[0])
                            .focusGroup()
                            .padding(start = 16.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                    ) {
                        if (showContinueShelf) {
                            ContinuePlayingLandscapeColumn(
                                roms = continuePlayingRoms,
                                boxArtMap = boxArtMap,
                                quickResumeHasSave = quickResumeHasSave,
                                quickResumeSaveTimestampMs = quickResumeSaveTimestampMs,
                                onRomClicked = onLaunchRom,
                                onRomLongPressed = { contextRom = it },
                            )
                        } else {
                            CompactLandscapeSidebar(
                                totalRoms = roms.size,
                                filter = filter,
                                onFilterSelected = onFilterChange,
                            )
                        }
                    }

                    // Sleek Vertical Gradient Divider
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .padding(vertical = 8.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        colors.line.copy(alpha = 0.6f),
                                        colors.red.copy(alpha = 0.5f),
                                        colors.line.copy(alpha = 0.6f),
                                        Color.Transparent,
                                    )
                                )
                            ),
                    )

                    // Right 62%: Filters, Section Header, and Game List + AlphabetIndexBar
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .focusRequester(homeFocusCycle.blocks[1])
                            .focusGroup()
                            .padding(start = 10.dp, end = 8.dp),
                    ) {
                        FilterChipsRow(
                            selected = filter,
                            onFilterSelected = onFilterChange,
                            hasActiveModFilter = modFilter != RomModFilter.NONE,
                            modSelected = modFilter,
                            totalModCount = totalModRomsCount,
                            modOptions = availableModOptions,
                            onModFilterSelected = onModFilterChange,
                            contentPadding = PaddingValues(start = 6.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                        )
                        if (!searchOpen) {
                            LibrarySectionHeader(
                                title = folderTitle?.takeIf { inFolder && it.isNotBlank() } ?: stringResource(R.string.library_all_games),
                                inFolder = inFolder,
                                onNavigateUp = onNavigateUp,
                                sortMode = sortMode,
                                sortAscending = sortAscending,
                                gamesCount = roms.size,
                                viewMode = viewMode,
                                onToggleViewMode = onToggleViewMode,
                                onSortSelected = onSortChange,
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                        }
                        LibraryItemsArea(
                            roms = roms,
                            boxArtMap = boxArtMap,
                            installedMetaByUri = installedMetaByUri,
                            confirmedRaHashes = confirmedRaHashes,
                            gameUpdatesMap = gameUpdatesMap,
                            filter = filter,
                            modFilter = modFilter,
                            viewMode = viewMode,
                            gridState = gridState,
                            listState = listState,
                            showAlphabetBar = showAlphabetBar,
                            alphabetIndex = alphabetIndex,
            isScanning = isScanning,
            hasConfiguredFolders = hasConfiguredFolders,
            hasActiveSearchOrFilter = searchQuery.isNotBlank() || filter != RomFilter.ALL || modFilter != RomModFilter.NONE,
                            onRefresh = onRefresh,
                            onLaunchRom = onLaunchRom,
                            onLongPressRom = { contextRom = it },
                            onOpenDetailsRom = onOpenRomDetails,
                            onUpdateRomFromSgw = onUpdateRomFromSgw,
                            onAddFolder = onAddFolder,
                            storageVolumes = storageVolumes,
                            onPickStorageVolume = onPickStorageVolume,
                            onOpenSingleFile = onOpenSingleFile,
                            onOpenCatalog = onOpenCatalog,
                            onJumpToIndex = { targetIdx ->
                                coroutineScope.launch {
                                    when (viewMode) {
                                        RomViewMode.GRID -> gridState.scrollToItem(targetIdx)
                                        RomViewMode.LIST -> listState.scrollToItem(targetIdx)
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        )
                    }
                }
            } else {
                // Portrait mode
                FilterChipsRow(
                    selected = filter,
                    onFilterSelected = onFilterChange,
                    hasActiveModFilter = modFilter != RomModFilter.NONE,
                    modSelected = modFilter,
                    totalModCount = totalModRomsCount,
                    modOptions = availableModOptions,
                    onModFilterSelected = onModFilterChange,
                )
                if (showContinueShelf) {
                    ContinuePlayingShelf(
                        roms = continuePlayingRoms,
                        boxArtMap = boxArtMap,
                        quickResumeHasSave = quickResumeHasSave,
                        quickResumeSaveTimestampMs = quickResumeSaveTimestampMs,
                        onRomClicked = onLaunchRom,
                        onRomLongPressed = { contextRom = it },
                        horizontalPadding = 16.dp,
                    )
                }
                if (!searchOpen) {
                    LibrarySectionHeader(
                        title = folderTitle?.takeIf { inFolder && it.isNotBlank() } ?: stringResource(R.string.library_all_games),
                        inFolder = inFolder,
                        onNavigateUp = onNavigateUp,
                        sortMode = sortMode,
                        sortAscending = sortAscending,
                        gamesCount = roms.size,
                        viewMode = viewMode,
                        onToggleViewMode = onToggleViewMode,
                        onSortSelected = onSortChange,
                    )
                }
                LibraryItemsArea(
                    roms = roms,
                    storageVolumes = storageVolumes,
                    onPickStorageVolume = onPickStorageVolume,
                    boxArtMap = boxArtMap,
                    installedMetaByUri = installedMetaByUri,
                    confirmedRaHashes = confirmedRaHashes,
                    gameUpdatesMap = gameUpdatesMap,
                    filter = filter,
                    modFilter = modFilter,
                    viewMode = viewMode,
                    gridState = gridState,
                    listState = listState,
                    showAlphabetBar = showAlphabetBar,
                    alphabetIndex = alphabetIndex,
            isScanning = isScanning,
            hasConfiguredFolders = hasConfiguredFolders,
            hasActiveSearchOrFilter = searchQuery.isNotBlank() || filter != RomFilter.ALL || modFilter != RomModFilter.NONE,
                    onRefresh = onRefresh,
                    onLaunchRom = onLaunchRom,
                    onLongPressRom = { contextRom = it },
                    onOpenDetailsRom = onOpenRomDetails,
                    onUpdateRomFromSgw = onUpdateRomFromSgw,
                    onAddFolder = onAddFolder,
                    onOpenSingleFile = onOpenSingleFile,
                    onOpenCatalog = onOpenCatalog,
                    onJumpToIndex = { targetIdx ->
                        coroutineScope.launch {
                            when (viewMode) {
                                RomViewMode.GRID -> gridState.scrollToItem(targetIdx)
                                RomViewMode.LIST -> listState.scrollToItem(targetIdx)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            }
        }
    }
    }

    contextRom?.let { rom ->
        val ctxUpdate = gameUpdatesMap[rom.uriString]
        val isCustom = hasCustomCover(rom)
        RomContextDialog(
            rom = rom,
            boxArtPath = boxArtMap[rom.uriString],
            hasCustomCover = isCustom,
            gameUpdate = ctxUpdate,
            onDismiss = { contextRom = null },
            onLaunch = { contextRom = null; onLaunchRom(rom) },
            onUpdateFromSgw = {
                contextRom = null
                if (ctxUpdate != null) onUpdateRomFromSgw(ctxUpdate)
            },
            onToggleFavorite = { onToggleFavorite(rom); contextRom = null },
            onOpenDetails = { contextRom = null; onOpenRomDetails(rom) },
            onSendSaveFile = { contextRom = null; onSendSaveFile(rom) },
            onImportSaveFile = { contextRom = null; onImportSaveFile(rom) },
            onPickCustomCover = { onPickCustomCover(rom); contextRom = null },
            onClearCustomCover = { onClearCustomCover(rom); contextRom = null },
            onDeleteRom = { onDeleteRom(rom); contextRom = null },
            onViewCover = { contextRom = null; fullscreenCoverRom = rom },
            onShowInfo = { contextRom = null; infoRom = rom },
        )
    }

    fullscreenCoverRom?.let { rom ->
        FullScreenCoverDialog(
            rom = rom,
            boxArtPath = boxArtMap[rom.uriString],
            hasCustomCover = hasCustomCover(rom),
            onPickCustomCover = {
                fullscreenCoverRom = null
                onPickCustomCover(rom)
            },
            onResetCustomCover = {
                onClearCustomCover(rom)
            },
            onDismiss = { fullscreenCoverRom = null },
        )
    }

    infoRom?.let { rom ->
        RomTechnicalInfoDialog(
            rom = rom,
            onDismiss = { infoRom = null },
        )
    }

    if (showMultiplayerDialog) {
        MultiplayerDialog(
            nativeHandle = 0L,
            onDismiss = { showMultiplayerDialog = false },
        )
    }

    if (showPlayerStatsDialog) {
        PlayerStatsDialog(
            roms = roms,
            boxArtMap = boxArtMap,
            onDismiss = { showPlayerStatsDialog = false },
        )
    }

    if (showReportProblemDialog) {
        ReportProblemDialog(
            romsCount = roms.size,
            onDismiss = { showReportProblemDialog = false },
        )
    }
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
private fun LibraryItemsArea(
    roms: List<RomEntry>,
    storageVolumes: List<com.stormwiiu.emulator.utils.StorageVolumeDescriptor> = emptyList(),
    onPickStorageVolume: (com.stormwiiu.emulator.utils.StorageVolumeDescriptor) -> Unit = {},
    boxArtMap: Map<String, String>,
    installedMetaByUri: Map<String, SgwInstalledMeta>,
    confirmedRaHashes: Set<String>,
    gameUpdatesMap: Map<String, SgwUpdateCandidate>,
    filter: RomFilter,
    modFilter: RomModFilter,
    viewMode: RomViewMode,
    gridState: LazyGridState,
    listState: LazyListState,
    showAlphabetBar: Boolean,
    alphabetIndex: Map<Char, Int>,
    isScanning: Boolean,
    hasConfiguredFolders: Boolean = false,
    hasActiveSearchOrFilter: Boolean,
    onRefresh: () -> Unit,
    onLaunchRom: (RomEntry) -> Unit,
    onLongPressRom: (RomEntry) -> Unit,
    onOpenDetailsRom: (RomEntry) -> Unit,
    onUpdateRomFromSgw: (SgwUpdateCandidate) -> Unit,
    onAddFolder: () -> Unit,
    onOpenSingleFile: () -> Unit,
    onOpenCatalog: (Boolean) -> Unit,
    onJumpToIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    var activeHoverChar by remember { mutableStateOf<Char?>(null) }
    val refreshState = rememberPullRefreshState(
        refreshing = isScanning,
        onRefresh = onRefresh,
    )

    Box(modifier = modifier.pullRefresh(refreshState)) {
        if (roms.isEmpty()) {
            if (hasActiveSearchOrFilter) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(color = colors.red)
                    } else {
                        val emptyMsg = when {
                            modFilter != RomModFilter.NONE -> stringResource(R.string.rom_filter_mod_empty)
                            filter == RomFilter.FAVORITES -> stringResource(R.string.rom_no_favorites)
                            filter == RomFilter.RETRO_ACHIEVEMENTS -> stringResource(R.string.rom_filter_retro_achievements_empty)
                            else -> stringResource(R.string.no_roms_found)
                        }
                        Text(
                            text = emptyMsg,
                            color = colors.text2,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else if (isScanning) {
                ScanningLibraryCard()
            } else if (hasConfiguredFolders) {
                EmptyConfiguredFoldersCard(
                    onRescan = onRefresh,
                    onAddFolder = onAddFolder,
                )
            } else {
                EmptyLibraryOnboarding(
                    isScanning = isScanning,
                    onAddFolder = onAddFolder,
                    onOpenSingleFile = onOpenSingleFile,
                    onOpenCatalog = { onOpenCatalog(false) },
                    storageVolumes = storageVolumes,
                    onPickStorageVolume = onPickStorageVolume,
                )
            }
        } else {
            val listBottomPadding = if (filter == RomFilter.FAVORITES) 96.dp else 32.dp
            AnimatedContent(
                targetState = viewMode,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(180)) + scaleIn(
                        initialScale = 0.96f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )) togetherWith fadeOut(animationSpec = tween(130))
                },
                label = "view_mode",
            ) { mode ->
                when (mode) {
                    RomViewMode.GRID -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 104.dp),
                            state = gridState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = if (showAlphabetBar) 28.dp else 16.dp,
                                top = 0.dp,
                                bottom = listBottomPadding,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(11.dp),
                            verticalArrangement = Arrangement.spacedBy(11.dp),
                        ) {
                            items(roms, key = { it.uriString }) { rom ->
                                val upd = gameUpdatesMap[rom.uriString]
                                RomGridCard(
                                    rom = rom,
                                    boxArtPath = boxArtMap[rom.uriString],
                                    installedMeta = installedMetaByUri[rom.uriString],
                                    hasRaAchievements = rom.md5.lowercase() in confirmedRaHashes,
                                    gameUpdate = upd,
                                    onSgwBadgeClick = upd?.let { cand -> { onUpdateRomFromSgw(cand) } },
                                    onClick = { onLaunchRom(rom) },
                                    onLongPress = { onLongPressRom(rom) },
                                )
                            }
                        }
                    }
                    RomViewMode.LIST -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 0.dp,
                                end = if (showAlphabetBar) 28.dp else 0.dp,
                                top = 0.dp,
                                bottom = listBottomPadding,
                            ),
                        ) {
                            items(roms, key = { it.uriString }) { rom ->
                                val upd = gameUpdatesMap[rom.uriString]
                                RomListRow(
                                    rom = rom,
                                    boxArtPath = boxArtMap[rom.uriString],
                                    installedMeta = installedMetaByUri[rom.uriString],
                                    hasRaAchievements = rom.md5.lowercase() in confirmedRaHashes,
                                    gameUpdate = upd,
                                    onSgwBadgeClick = upd?.let { cand -> { onUpdateRomFromSgw(cand) } },
                                    onClick = { onLaunchRom(rom) },
                                    onLongPress = { onLongPressRom(rom) },
                                    onOpenDetails = { onLongPressRom(rom) },
                                )
                            }
                        }
                    }
                }
            }
        }

        PullRefreshIndicator(
            refreshing = isScanning,
            state = refreshState,
            modifier = Modifier.align(Alignment.TopCenter),
            backgroundColor = colors.surface,
            contentColor = colors.red,
        )

        if (showAlphabetBar) {
            val activeFirstVis by remember(viewMode) {
                derivedStateOf {
                    when (viewMode) {
                        RomViewMode.GRID -> gridState.firstVisibleItemIndex
                        RomViewMode.LIST -> listState.firstVisibleItemIndex
                    }
                }
            }
            val activeLetter by remember(alphabetIndex, viewMode) {
                derivedStateOf { letterForIndex(alphabetIndex, activeFirstVis) }
            }
            AlphabetIndexBar(
                alphabetIndex = alphabetIndex,
                activeLetter = activeLetter,
                onLetterTouched = { idx, _ -> onJumpToIndex(idx) },
                onHoverCharChanged = { activeHoverChar = it },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(top = 8.dp, bottom = 12.dp, end = 2.dp),
            )
        }

        activeHoverChar?.let { ch ->
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(96.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(colors.red),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = ch.toString(),
                    color = Color.White,
                    fontFamily = SpaceGrotesk,
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun MultiplayerInvitePill(onJoin: () -> Unit) {
    val colors = watermelon
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(shape)
            .background(colors.green.copy(alpha = 0.14f))
            .border(1.5.dp, colors.green.copy(alpha = 0.55f), shape)
            .clickable(onClick = onJoin)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Pulse()
        Text(
            text = stringResource(R.string.set_multiplayer_title),
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .height(24.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.red)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.mp_join).uppercase(),
                color = Color.White,
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun Pulse() {
    val transition = rememberInfiniteTransition(label = "pulse")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Restart),
        label = "phase",
    )
    Box(Modifier.size(8.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(8.dp)
                .scale(1f + phase * 1.6f)
                .alpha(0.75f * (1f - phase))
                .clip(CircleShape)
                .background(watermelon.green),
        )
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(watermelon.green),
        )
    }
}

@Composable
private fun WatermelonLibraryHeader(
    searchOpen: Boolean,
    searchQuery: String,
    sgwUpdateCount: Int,
    @Suppress("UNUSED_PARAMETER") hasAppUpdate: Boolean,
    hasNearbyRooms: Boolean = false,
    onSearchOpenChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenSingleRom: () -> Unit,
    onRefresh: () -> Unit,
    onCheckUpdates: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenAppUpdateDialog: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSgwStore: (Boolean) -> Unit,
    onOpenMultiplayer: () -> Unit,
    onLaunchRandomRom: () -> Unit,
    onShowPlayerStats: () -> Unit,
    onReportProblem: () -> Unit,
) {
    val colors = watermelon
    var overflowOpen by remember { mutableStateOf(false) }
    var showFullExitConfirm by remember { mutableStateOf(false) }
    val hostActivity = LocalContext.current as? Activity
    val searchFocusRequester = remember { FocusRequester() }
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val compactBar = screenWidthDp < 400
    val ultraCompactBar = screenWidthDp < 350
    val barBtnSize = when {
        ultraCompactBar -> 34.dp
        compactBar -> 36.dp
        else -> 40.dp
    }
    val barOverflowBtnSize = if (compactBar) 34.dp else 36.dp
    val barIconSize = if (compactBar) 18.dp else 19.dp
    val barLogoHeight = when {
        ultraCompactBar -> 18.dp
        compactBar -> 20.dp
        else -> 22.dp
    }
    val barTitleSize = when {
        ultraCompactBar -> 14.sp
        compactBar -> 15.sp
        else -> 15.5.sp
    }

    BackHandler(enabled = searchOpen) {
        onSearchOpenChange(false)
    }

    Column(modifier = Modifier.fillMaxWidth().background(colors.bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (searchOpen) {
                IconButton(
                    onClick = { onSearchOpenChange(false) },
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = colors.text2, modifier = Modifier.size(20.dp))
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = colors.text, fontSize = 15.sp),
                    cursorBrush = SolidColor(colors.red),
                    decorationBox = { innerTextField ->
                        Box {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.hint_search_roms),
                                    color = colors.text3,
                                    fontSize = 15.sp,
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .focusRequester(searchFocusRequester),
                )
                LaunchedEffect(Unit) {
                    runCatching { searchFocusRequester.requestFocus() }
                }
                IconButton(
                    onClick = {
                        if (searchQuery.isNotEmpty()) {
                            onSearchQueryChange("")
                        } else {
                            onSearchOpenChange(false)
                        }
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = colors.text2, modifier = Modifier.size(18.dp))
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = if (compactBar) 2.dp else 4.dp),
                ) {
                    WatermelonMark(height = barLogoHeight)
                    Spacer(Modifier.width(if (compactBar) 5.dp else 7.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = colors.text, fontWeight = FontWeight.Bold)) {
                                append("STORM ")
                            }
                            withStyle(
                                SpanStyle(
                                    color = Color(0xFF00E5FF),
                                    fontWeight = FontWeight.Bold,
                                ),
                            ) {
                                append("WII U")
                            }
                        },
                        fontFamily = SpaceGrotesk,
                        fontSize = barTitleSize,
                        letterSpacing = (-0.3).sp,
                        softWrap = false,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // 1. Multiplayer (DS Order #1 - always visible with nearby-room tint + Pulse)
                Box(modifier = Modifier.size(barBtnSize), contentAlignment = Alignment.Center) {
                    IconButton(onClick = onOpenMultiplayer, modifier = Modifier.size(barBtnSize)) {
                        Icon(
                            imageVector = Icons.Filled.Groups,
                            contentDescription = stringResource(R.string.set_multiplayer_title),
                            tint = if (hasNearbyRooms) colors.green else colors.text2,
                            modifier = Modifier.size(if (compactBar) 19.dp else 20.dp),
                        )
                    }
                    if (hasNearbyRooms) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 5.dp),
                        ) {
                            Pulse()
                        }
                    }
                }

                // 2. STORM GAMES WORLD (DS Order #2)
                Box(modifier = Modifier.size(barBtnSize), contentAlignment = Alignment.Center) {
                    IconButton(onClick = { onOpenSgwStore(sgwUpdateCount > 0) }, modifier = Modifier.size(barBtnSize)) {
                        Icon(
                            imageVector = Icons.Filled.CloudDownload,
                            contentDescription = stringResource(R.string.sgw_store_title),
                            tint = if (sgwUpdateCount > 0) colors.green else colors.text2,
                            modifier = Modifier.size(barIconSize),
                        )
                    }
                    if (sgwUpdateCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 4.dp, end = 3.dp)
                                .clip(CircleShape)
                                .background(colors.red)
                                .padding(horizontal = 4.dp, vertical = 0.5.dp),
                        ) {
                            Text(
                                text = sgwUpdateCount.coerceAtMost(99).toString(),
                                color = Color.White,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // 3. Search (DS Order #3)
                IconButton(onClick = { onSearchOpenChange(true) }, modifier = Modifier.size(barBtnSize)) {
                    Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.hint_search_roms), tint = colors.text2, modifier = Modifier.size(barIconSize))
                }

                // 4. Overflow (DS Order #4)
                Box {
                    IconButton(onClick = { overflowOpen = true }, modifier = Modifier.size(barOverflowBtnSize)) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options), tint = colors.text2, modifier = Modifier.size(barIconSize))
                    }
                    DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
                        StormPopupImmersiveEffect()
                        DropdownMenuItem(onClick = { overflowOpen = false; onOpenSingleRom() }) {
                            Text(stringResource(R.string.open_rom_file))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onLaunchRandomRom() }) {
                            Text(stringResource(R.string.menu_random_rom))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onRefresh() }) {
                            Text(stringResource(R.string.refresh_library))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onCheckUpdates() }) {
                            Text(stringResource(R.string.check_updates))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onOpenSgwStore(false) }) {
                            Text(stringResource(R.string.sgw_store_title))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onShowPlayerStats() }) {
                            Text(stringResource(R.string.menu_player_stats))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onReportProblem() }) {
                            Text(stringResource(R.string.menu_report_problem))
                        }
                    }
                }

                // 5. Settings (DS Order #5)
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(barBtnSize)) {
                    Icon(Icons.Filled.Tune, contentDescription = stringResource(R.string.settings), tint = colors.text2, modifier = Modifier.size(barIconSize))
                }
                val tvContext = LocalContext.current
                val isTvDevice = remember(tvContext) { com.stormwiiu.emulator.ui.common.StormTvMode.isTv(tvContext) }
                if (isTvDevice) {
                    val exitBtnSrc = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = { showFullExitConfirm = true },
                        interactionSource = exitBtnSrc,
                        modifier = Modifier.size(barBtnSize).stormTvFocusRing(exitBtnSrc, CircleShape),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = stringResource(R.string.pause_exit),
                            tint = colors.red,
                            modifier = Modifier.size(barIconSize),
                        )
                    }
                }
                if (showFullExitConfirm) {
                    StormModalDialog(onDismissRequest = { showFullExitConfirm = false }, maxWidth = 380.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.line, RoundedCornerShape(18.dp))
                                .padding(20.dp),
                        ) {
                            Text(stringResource(R.string.pause_exit), color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text(stringResource(R.string.pause_exit) + "?", color = colors.text2, fontSize = 14.sp)
                            Spacer(Modifier.height(16.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                val noSrc = remember { MutableInteractionSource() }
                                TextButton(onClick = { showFullExitConfirm = false }, interactionSource = noSrc, modifier = Modifier.stormTvFocusRing(noSrc, RoundedCornerShape(10.dp))) {
                                    Text(stringResource(R.string.cancel), color = colors.text)
                                }
                                val yesSrc = remember { MutableInteractionSource() }
                                TextButton(onClick = { showFullExitConfirm = false; hostActivity?.finishAffinity(); Process.killProcess(Process.myPid()) }, interactionSource = yesSrc, modifier = Modifier.stormTvFocusRing(yesSrc, RoundedCornerShape(10.dp))) {
                                    Text(stringResource(R.string.pause_exit), color = colors.red, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    }
}

@Composable
private fun WatermelonChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedBg: Color = watermelon.red,
    unselectedBorderColor: Color? = null,
    fontSize: TextUnit = 10.5.sp,
    cornerRadius: Dp = 20.dp,
    horizontalPadding: Dp = 13.dp,
    verticalPadding: Dp = 7.dp,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "chip_press",
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) selectedBg else if (colors.isDark) colors.surface2 else colors.surface3,
        label = "chip_bg",
    )
    val selectedContentColor = if (selectedBg.luminance() > 0.5f) Color(0xFF05060A) else Color.White
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(bgColor)
            .let { if (!selected && unselectedBorderColor != null && !isFocused) it.border(0.8.dp, unselectedBorderColor, shape) else it }
            .let { if (isFocused) it.border(1.dp, colors.red, shape) else it }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Text(
            text = label,
            color = if (selected) selectedContentColor else colors.text2,
            fontFamily = SpaceGrotesk,
            fontSize = fontSize,
            lineHeight = fontSize,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding),
        )
    }
}

@Composable
private fun FilterChipsRow(
    selected: RomFilter,
    onFilterSelected: (RomFilter) -> Unit,
    modifier: Modifier = Modifier,
    hasActiveModFilter: Boolean = false,
    modSelected: RomModFilter = RomModFilter.NONE,
    totalModCount: Int = 0,
    modOptions: List<RomModFilterOption> = emptyList(),
    onModFilterSelected: (RomModFilter) -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
) {
    val allLabel = stringResource(R.string.rom_filter_all)
    val allShortLabel = stringResource(R.string.filter_all)
    val favLabel = stringResource(R.string.rom_filter_favorites)
    val recentLabel = stringResource(R.string.library_filter_recent)
    val unplayedLabel = stringResource(R.string.library_filter_unplayed)
    val savesLabel = stringResource(R.string.library_filter_has_saves)
    val wiiuLabel = stringResource(R.string.sgw_tab_wiiu)
    val shopLabel = stringResource(R.string.sgw_tab_wiiu_eshop)
    val hbLabel = stringResource(R.string.sgw_tab_wiiu_homebrew)
    val rusLabel = stringResource(R.string.library_filter_rus)
    val raLabel = stringResource(R.string.library_filter_ra)
    val allPlatformsLabel = "${stringResource(R.string.info_platform)}: $allShortLabel"

    val categoryItems = remember(allLabel, favLabel, recentLabel, unplayedLabel, savesLabel, rusLabel, raLabel) {
        listOf(
            StormDropdownItem(RomFilter.ALL, allLabel, R.drawable.ic_cat_all_games),
            StormDropdownItem(RomFilter.FAVORITES, favLabel, R.drawable.ic_cat_favorites),
            StormDropdownItem(RomFilter.RECENTLY_PLAYED, recentLabel, R.drawable.ic_cat_recent),
            StormDropdownItem(RomFilter.UNPLAYED, unplayedLabel, R.drawable.ic_cat_unplayed),
            StormDropdownItem(RomFilter.HAS_SAVES, savesLabel, R.drawable.ic_cat_saves),
            StormDropdownItem(RomFilter.RUS_TRANSLATIONS, rusLabel, R.drawable.ic_cat_translations),
            StormDropdownItem(RomFilter.RETRO_ACHIEVEMENTS, raLabel, R.drawable.ic_cat_achievements),
        )
    }
    @Suppress("UNUSED_VARIABLE")
    val accentColor = watermelon.green

    val platformItems = remember(allPlatformsLabel, wiiuLabel, shopLabel, hbLabel) {
        listOf(
            StormDropdownItem(RomFilter.ALL, allPlatformsLabel, R.drawable.ic_plat_all),
            StormDropdownItem(RomFilter.WII_U, wiiuLabel, R.drawable.ic_plat_wiiu),
            StormDropdownItem(RomFilter.WII_U_ESHOP, shopLabel, R.drawable.ic_plat_wiiu_shop),
            StormDropdownItem(RomFilter.WII_U_HOMEBREW, hbLabel, R.drawable.ic_plat_wiiu_homebrew),
        )
    }

    val isPlatformFilter = selected == RomFilter.WII_U ||
        selected == RomFilter.WII_U_ESHOP ||
        selected == RomFilter.WII_U_HOMEBREW
    val selectedCategory = if (isPlatformFilter || (hasActiveModFilter && selected == RomFilter.ALL)) RomFilter.ALL else selected
    val selectedPlatform = if (isPlatformFilter) selected else RomFilter.ALL

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StormIconDropdown(
            items = categoryItems,
            selectedValue = selectedCategory,
            onSelect = onFilterSelected,
            compact = true,
            iconOnlyTrigger = true,
            modifier = Modifier.weight(1f),
        )
        StormIconDropdown(
            items = platformItems,
            selectedValue = selectedPlatform,
            onSelect = onFilterSelected,
            compact = true,
            iconOnlyTrigger = true,
            modifier = Modifier.weight(1f),
        )
        val allModsLabel = stringResource(R.string.rom_filter_mods_all)
        val modDropdownItems = buildList {
            add(StormDropdownItem<RomModFilter>(RomModFilter.NONE, "$allModsLabel ($totalModCount)", iconRes = R.drawable.ic_mod_all))
            modOptions.forEach { opt ->
                add(StormDropdownItem<RomModFilter>(RomModFilter.SPECIFIC(opt.tag), opt.tag, iconRes = modTagIconRes(opt.tag), badge = opt.count.toString()))
            }
        }
        val activeModKey: RomModFilter = when (modSelected) {
            is RomModFilter.SPECIFIC -> modOptions.firstOrNull { it.tag.equals(modSelected.tag, ignoreCase = true) }?.let { RomModFilter.SPECIFIC(it.tag) } ?: RomModFilter.NONE
            else -> RomModFilter.NONE
        }
        StormIconDropdown(
            items = modDropdownItems,
            selectedValue = activeModKey,
            onSelect = { chosen -> if (chosen != modSelected) onModFilterSelected(chosen) },
            compact = true,
            iconOnlyTrigger = true,
            modifier = Modifier.weight(1f),
        )
    }
}

@androidx.annotation.DrawableRes
internal fun modTagIconRes(tag: String?): Int {
    val norm = tag?.trim()?.uppercase(java.util.Locale.ROOT)?.replace(Regex("""[\s_\-]+"""), " ").orEmpty()
    if (norm.isEmpty()) return R.drawable.ic_mod_all
    val isMachine = Regex("""\bM\.?(?:\s|$)""").containsMatchIn(norm) || "MACHINE" in norm || "AUTO" in norm
    val isVoice = "VOICE" in norm || ("DUB" in norm && "UNDUB" !in norm)
    return when {
        "UNDUB" in norm -> R.drawable.ic_mod_undub
        "60FPS" in norm || "60 FPS" in norm || "WIDESCREEN" in norm || "16:9" in norm || "FPS" in norm -> R.drawable.ic_mod_60fps
        ("RUS" in norm || "RU " in norm || norm.endsWith(" RU")) && isVoice -> R.drawable.ic_mod_rus_voice
        ("ENG" in norm || "EN " in norm || norm.endsWith(" EN")) && isVoice -> R.drawable.ic_mod_eng_voice
        ("RUS" in norm || "RU " in norm || norm.endsWith(" RU")) && isMachine -> R.drawable.ic_mod_m_rus
        ("RUS" in norm || "RU " in norm || norm.endsWith(" RU")) -> R.drawable.ic_mod_rus
        ("ENG" in norm || "EN " in norm || norm.endsWith(" EN")) && isMachine -> R.drawable.ic_mod_m_eng
        ("ENG" in norm || "EN " in norm || norm.endsWith(" EN")) -> R.drawable.ic_mod_eng
        else -> R.drawable.ic_mod_other
    }
}

@Composable
private fun ModFilterChipsRow(
    selected: RomModFilter,
    totalModCount: Int,
    options: List<RomModFilterOption>,
    onModFilterSelected: (RomModFilter) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 6.dp),
) {
    if (options.isEmpty()) return
    val allModsLabel = stringResource(R.string.rom_filter_mods_all)
    val dropdownItems = buildList {
        add(StormDropdownItem<RomModFilter>(RomModFilter.NONE, allModsLabel, iconRes = R.drawable.ic_mod_all, badge = totalModCount.toString()))
        options.forEach { opt ->
            add(StormDropdownItem<RomModFilter>(RomModFilter.SPECIFIC(opt.tag), opt.tag, iconRes = modTagIconRes(opt.tag), badge = opt.count.toString()))
        }
    }
    val activeKey: RomModFilter = when (selected) {
        is RomModFilter.SPECIFIC -> options.firstOrNull { it.tag.equals(selected.tag, ignoreCase = true) }?.let { RomModFilter.SPECIFIC(it.tag) } ?: RomModFilter.NONE
        else -> RomModFilter.NONE
    }
    Row(
        modifier = modifier.fillMaxWidth().padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StormIconDropdown(
            items = dropdownItems,
            selectedValue = activeKey,
            onSelect = { chosen -> if (chosen != selected) onModFilterSelected(chosen) },
            compact = true,
            modifier = Modifier.fillMaxWidth(0.58f),
        )
    }
}

@Composable
private fun LibrarySectionHeader(
    title: String,
    inFolder: Boolean = false,
    onNavigateUp: () -> Unit = {},
    sortMode: RomSortMode,
    sortAscending: Boolean,
    gamesCount: Int,
    viewMode: RomViewMode,
    onToggleViewMode: () -> Unit,
    onSortSelected: (RomSortMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (inFolder) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .widthIn(max = 148.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onNavigateUp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.rom_browser_navigate_up),
                    tint = colors.text2,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(3.dp))
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Text(
                text = stringResource(R.string.library_sort_label),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 104.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        val sortArrow = if (sortAscending) " \u2191" else " \u2193"
        val sortItems = listOf(
            StormDropdownItem(
                value = RomSortMode.TITLE,
                label = "A-Z" + if (sortMode == RomSortMode.TITLE) sortArrow else "",
                iconRes = R.drawable.ic_sort_az,
            ),
            StormDropdownItem(
                value = RomSortMode.RECENT,
                label = stringResource(R.string.library_sort_recent_chip) + if (sortMode == RomSortMode.RECENT) sortArrow else "",
                iconRes = R.drawable.ic_sort_recent,
            ),
            StormDropdownItem(
                value = RomSortMode.PLAY_TIME,
                label = stringResource(R.string.library_sort_most_played_chip) + if (sortMode == RomSortMode.PLAY_TIME) sortArrow else "",
                iconRes = R.drawable.ic_sort_most_played,
            ),
            StormDropdownItem(
                value = RomSortMode.PLATFORM,
                label = stringResource(R.string.library_sort_platform_chip) + if (sortMode == RomSortMode.PLATFORM) sortArrow else "",
                iconRes = R.drawable.ic_sort_platform,
            ),
        )
        StormIconDropdown(
            items = sortItems,
            selectedValue = sortMode,
            onSelect = onSortSelected,
            compact = true,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.rom_games_count, gamesCount),
            color = colors.text3,
            fontFamily = WatermelonMono,
            fontSize = 10.sp,
            maxLines = 1,
        )
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                .clickable(onClick = onToggleViewMode),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (viewMode == RomViewMode.GRID) Icons.Filled.ViewList else Icons.Filled.GridView,
                contentDescription = stringResource(R.string.rom_view_toggle),
                tint = colors.green,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContinuePlayingShelf(
    roms: List<RomEntry>,
    boxArtMap: Map<String, String>,
    quickResumeHasSave: Boolean = false,
    quickResumeSaveTimestampMs: Long? = null,
    onRomClicked: (RomEntry) -> Unit,
    onRomLongPressed: (RomEntry) -> Unit,
    horizontalPadding: Dp = 16.dp,
) {
    if (roms.isEmpty()) return
    val colors = watermelon
    val context = LocalContext.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    var isCollapsed by remember { mutableStateOf(prefs.getBoolean("continue_playing_shelf_collapsed", false)) }

    Column(modifier = Modifier.padding(top = 14.dp, bottom = 4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    val next = !isCollapsed
                    isCollapsed = next
                    prefs.edit().putBoolean("continue_playing_shelf_collapsed", next).apply()
                }
                .padding(start = horizontalPadding, end = horizontalPadding, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.library_continue_playing),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface2)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = roms.size.toString(),
                        color = colors.text3,
                        fontSize = 11.sp,
                        fontFamily = WatermelonMono,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .padding(end = 12.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isCollapsed) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                    contentDescription = stringResource(if (isCollapsed) R.string.v870_action_expand else R.string.v870_action_collapse),
                    tint = colors.text2,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        AnimatedVisibility(
            visible = !isCollapsed,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val topRom = roms.firstOrNull()
                if (topRom != null) {
                    QuickResumeBannerCard(
                        rom = topRom,
                        boxArtPath = boxArtMap[topRom.uriString],
                        hasQuickSave = quickResumeHasSave,
                        quickSaveTimestampMs = quickResumeSaveTimestampMs,
                        onQuickResume = { onRomClicked(topRom) },
                        onLongPress = { onRomLongPressed(topRom) },
                        modifier = Modifier.padding(horizontal = horizontalPadding),
                    )
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    roms.forEach { rom ->
                        ContinuePlayingCard(
                            rom = rom,
                            boxArtPath = boxArtMap[rom.uriString],
                            onClick = { onRomClicked(rom) },
                            onLongPress = { onRomLongPressed(rom) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickResumeBannerCard(
    rom: RomEntry,
    boxArtPath: String?,
    hasQuickSave: Boolean = false,
    quickSaveTimestampMs: Long? = null,
    onQuickResume: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = WiiUPrefs.coreConfigState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)
    val accentColor = Color(AppThemeManager.getAccentColor())
    val onAccentColor = if (accentColor.red * 0.299f + accentColor.green * 0.587f + accentColor.blue * 0.114f > 0.55f) {
        Color.Black
    } else {
        Color.White
    }
    val shape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        label = "quick_resume_press",
    )
    val saveDateFormat = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }

    val subtitleText = if (hasQuickSave) {
        if (quickSaveTimestampMs != null && quickSaveTimestampMs > 0L) {
            stringResource(R.string.feature_quick_resume_from_save, saveDateFormat.format(Date(quickSaveTimestampMs)))
        } else {
            stringResource(R.string.feature_quick_resume_from_save_ready)
        }
    } else {
        val lastPlayedLabel = if (rom.lastPlayedEpochMs > 0L) {
            DateUtils.getRelativeTimeSpanString(
                rom.lastPlayedEpochMs,
                System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS,
            ).toString()
        } else {
            null
        }
        if (lastPlayedLabel != null) {
            stringResource(R.string.feature_quick_resume_last_played, lastPlayedLabel)
        } else {
            stringResource(R.string.feature_quick_resume_no_save_hint)
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(colors.surface2, colors.surface)))
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) accentColor else accentColor.copy(alpha = 0.45f),
                shape = shape,
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onQuickResume,
                onLongClick = onLongPress,
            )
            .padding(10.dp),
    ) {
        Box(
            modifier = Modifier
                .width(56.dp)
                .aspectRatio(StormBoxArtAspectRatio)
                .clip(RoundedCornerShape(8.dp))
                .background(remember(title) { fallbackGradient(title) }),
            contentAlignment = Alignment.Center,
        ) {
            if (!boxArtPath.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(File(boxArtPath)).size(200, 200).allowRgb565(true).build(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(rom.platformLabel, color = Color.White, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlatformBadge(platform = rom.platform, label = rom.platformLabel, fontSize = 8.sp)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.feature_quick_resume_continue),
                    color = accentColor,
                    fontFamily = WatermelonMono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = title,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitleText,
                color = if (hasQuickSave) colors.green else colors.text3,
                fontFamily = WatermelonMono,
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(accentColor)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = onAccentColor,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.feature_quick_resume_continue),
                color = onAccentColor,
                fontFamily = SpaceGrotesk,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContinuePlayingCard(
    rom: RomEntry,
    boxArtPath: String?,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = WiiUPrefs.coreConfigState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)
    val shape = RoundedCornerShape(8.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "press",
    )

    Column(
        modifier = Modifier
            .width(116.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongPress,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(StormBoxArtAspectRatio)
                .shadow(6.dp, shape)
                .clip(shape)
                .background(remember(title) { fallbackGradient(title) })
                .then(if (isFocused) Modifier.border(3.dp, colors.red, shape) else Modifier),
        ) {
            if (!boxArtPath.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(File(boxArtPath))
                        .size(220, 220)
                        .allowRgb565(true)
                        .build(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            val continueModLabel = remember(rom.fileName, rom.displayTitle, rom.internalTitle) {
                RomModTagExtractor.primaryModTag(rom)
            }
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 6.dp, top = 6.dp, end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (continueModLabel != null) {
                    StormCoverModPill(
                        text = continueModLabel,
                        compact = false,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                    .padding(start = 8.dp, end = 28.dp, top = 9.dp, bottom = 7.dp),
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    lineHeight = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 7.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.4f))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
            }
        }
        if (rom.lastPlayedEpochMs > 0L) {
            val rel = DateUtils.getRelativeTimeSpanString(
                rom.lastPlayedEpochMs,
                System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS,
            ).toString()
            Text(
                text = stringResource(R.string.rom_last_played_format, rel),
                color = colors.text3,
                fontFamily = WatermelonMono,
                fontSize = 9.sp,
                lineHeight = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 1.dp, top = 5.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContinuePlayingLandscapeColumn(
    roms: List<RomEntry>,
    boxArtMap: Map<String, String>,
    quickResumeHasSave: Boolean = false,
    quickResumeSaveTimestampMs: Long? = null,
    onRomClicked: (RomEntry) -> Unit,
    onRomLongPressed: (RomEntry) -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = WiiUPrefs.coreConfigState.value

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = colors.red,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.library_continue_playing),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.surface2)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    text = roms.size.toString(),
                    color = WatermelonColors.gold,
                    fontFamily = WatermelonMono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        roms.firstOrNull()?.let { topRom ->
            QuickResumeBannerCard(
                rom = topRom,
                boxArtPath = boxArtMap[topRom.uriString],
                hasQuickSave = quickResumeHasSave,
                quickSaveTimestampMs = quickResumeSaveTimestampMs,
                onQuickResume = { onRomClicked(topRom) },
                onLongPress = { onRomLongPressed(topRom) },
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            items(roms, key = { it.uriString }) { rom ->
                val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)
                val boxArtPath = boxArtMap[rom.uriString]
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                        .combinedClickable(
                            onClick = { onRomClicked(rom) },
                            onLongClick = { onRomLongPressed(rom) },
                        )
                        .padding(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(52.dp)
                            .aspectRatio(StormBoxArtAspectRatio)
                            .clip(RoundedCornerShape(6.dp))
                            .background(remember(title) { fallbackGradient(title) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!boxArtPath.isNullOrBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(context).data(File(boxArtPath)).size(160, 160).build(),
                                contentDescription = title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Text(rom.platformLabel, color = Color.White, fontFamily = WatermelonMono, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = title,
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val rel = if (rom.lastPlayedEpochMs > 0L) {
                                DateUtils.getRelativeTimeSpanString(
                                    rom.lastPlayedEpochMs,
                                    System.currentTimeMillis(),
                                    DateUtils.MINUTE_IN_MILLIS,
                                ).toString()
                            } else {
                                rom.platformLabel
                            }
                            if (rom.lastPlayedEpochMs > 0L) {
                                Text(
                                    text = rel,
                                    color = colors.text3,
                                    fontFamily = WatermelonMono,
                                    fontSize = 8.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactLandscapeSidebar(
    totalRoms: Int,
    filter: RomFilter,
    onFilterSelected: (RomFilter) -> Unit,
) {
    val colors = watermelon
    val favSelected = filter == RomFilter.FAVORITES
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(colors.surface2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.SportsEsports,
                contentDescription = null,
                tint = colors.red,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "STORM WII U",
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = stringResource(R.string.library_games_count, totalRoms),
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
        )
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (favSelected) colors.red else colors.surface2)
                .clickable {
                    onFilterSelected(if (favSelected) RomFilter.ALL else RomFilter.FAVORITES)
                }
                .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
            Text(
                text = stringResource(R.string.v870_favorites_star_label),
                color = if (favSelected) Color.White else colors.text2,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ScanningLibraryCard() {
    val colors = watermelon
    Box(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface.copy(alpha = if (colors.isDark) 0.90f else 0.94f))
                .border(1.dp, colors.line, RoundedCornerShape(20.dp))
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CircularProgressIndicator(color = colors.green, modifier = Modifier.size(36.dp), strokeWidth = 3.dp)
            Text(
                text = stringResource(R.string.scanning_library),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun EmptyConfiguredFoldersCard(
    onRescan: () -> Unit,
    onAddFolder: () -> Unit,
) {
    val colors = watermelon
    Box(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface.copy(alpha = if (colors.isDark) 0.90f else 0.94f))
                .border(1.dp, colors.line, RoundedCornerShape(20.dp))
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.empty_configured_folders_title),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.empty_configured_folders_desc),
                color = colors.text2,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.green)
                        .clickable(onClick = onRescan)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.rescan_library_action),
                        color = Color(0xFF05060A),
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .clickable(onClick = onAddFolder)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.add_rom_folder),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryOnboarding(
    isScanning: Boolean,
    onAddFolder: () -> Unit,
    onOpenSingleFile: () -> Unit,
    onOpenCatalog: () -> Unit,
    storageVolumes: List<com.stormwiiu.emulator.utils.StorageVolumeDescriptor> = emptyList(),
    onPickStorageVolume: (com.stormwiiu.emulator.utils.StorageVolumeDescriptor) -> Unit = {},
) {
    val colors = watermelon
    if (isScanning) {
        ScanningLibraryCard()
        return
    }
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(colors.surface.copy(alpha = if (colors.isDark) 0.90f else 0.94f))
                .border(1.dp, colors.line, RoundedCornerShape(22.dp))
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            WatermelonMark(height = 72.dp)
            Text(
                text = stringResource(R.string.empty_library_title),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.empty_library_desc),
                color = colors.text2,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.green)
                        .clickable(onClick = onAddFolder)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(R.string.add_rom_folder),
                        color = Color(0xFF05060A),
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenSingleFile)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(R.string.open_rom_file),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.green.copy(alpha = 0.14f))
                    .border(1.dp, colors.green.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenCatalog)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = colors.green, modifier = Modifier.size(17.dp))
                    Text(
                        stringResource(R.string.sgw_open_catalog_cta),
                        color = colors.green,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (storageVolumes.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    storageVolumes.forEach { vol ->
                        val volLabel = when (vol.kind) {
                            com.stormwiiu.emulator.utils.StorageVolumeKind.INTERNAL -> stringResource(R.string.storage_volume_internal)
                            com.stormwiiu.emulator.utils.StorageVolumeKind.MICRO_SD -> stringResource(R.string.storage_volume_microsd)
                            com.stormwiiu.emulator.utils.StorageVolumeKind.USB_OTG -> stringResource(R.string.storage_volume_usb)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surface2)
                                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                                .clickable { onPickStorageVolume(vol) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                volLabel,
                                color = colors.text2,
                                fontFamily = SpaceGrotesk,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlphabetIndexBar(
    alphabetIndex: Map<Char, Int>,
    activeLetter: Char?,
    onLetterTouched: (entriesIdx: Int, letter: Char) -> Unit,
    onHoverCharChanged: (Char?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (alphabetIndex.isEmpty()) return
    val colors = watermelon
    val letters = remember(alphabetIndex) { alphabetIndex.keys.toList() }
    val totalItems = letters.size

    var hoverChar by remember { mutableStateOf<Char?>(null) }
    var isTouching by remember { mutableStateOf(false) }
    var barHeightPx by remember { mutableIntStateOf(0) }

    fun updateHover(ch: Char?) {
        if (hoverChar != ch) {
            hoverChar = ch
            onHoverCharChanged(ch)
        }
    }

    fun handleDrag(yPx: Float) {
        if (barHeightPx <= 0 || totalItems == 0) return
        val itemHeight = barHeightPx.toFloat() / totalItems
        val rawIndex = (yPx / itemHeight).toInt()
        val clamped = rawIndex.coerceIn(0, totalItems - 1)
        val ch = letters.getOrNull(clamped) ?: return
        if (ch != hoverChar) {
            updateHover(ch)
            alphabetIndex[ch]?.let { idx -> onLetterTouched(idx, ch) }
        }
    }

    Box(
        modifier = modifier
            .width(28.dp)
            .fillMaxHeight()
            .focusProperties { canFocus = false }
            .onSizeChanged { barHeightPx = it.height }
            .pointerInput(letters) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isTouching = true
                    handleDrag(down.position.y)
                    val pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        handleDrag(change.position.y)
                        change.consume()
                    }
                    isTouching = false
                    updateHover(null)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            letters.forEach { ch ->
                val isHovered = hoverChar == ch
                val highlighted = isHovered || (hoverChar == null && !isTouching && activeLetter == ch)
                val scale by animateFloatAsState(
                    targetValue = if (isHovered) 1.7f else if (highlighted) 1.15f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "letter_scale",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .focusProperties { canFocus = false },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = ch.toString(),
                        modifier = Modifier.graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        },
                        fontFamily = WatermelonMono,
                        fontSize = 8.5.sp,
                        lineHeight = 11.sp,
                        color = if (highlighted) colors.green else colors.text3,
                        fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

private fun normalizeIndexBucketChar(title: String): Char {
    val trimmed = title.trimStart()
    if (trimmed.isEmpty()) return '#'
    val firstChar = trimmed[0]
    if (firstChar in '0'..'9') return firstChar
    if (firstChar == 'Ё' || firstChar == 'ё') return 'Е'
    if (firstChar in 'А'..'Я' || firstChar in 'а'..'я') return firstChar.uppercaseChar()

    val decomposed = Normalizer.normalize(firstChar.toString(), Normalizer.Form.NFKD)
        .replace(Regex("""\p{M}+"""), "")
    val base = decomposed.firstOrNull()?.uppercaseChar() ?: return '#'
    return when {
        base in '0'..'9' -> base
        base in 'A'..'Z' -> base
        base == 'Ё' -> 'Е'
        base in 'А'..'Я' -> base
        base.isLetter() -> base
        else -> '#'
    }
}

private fun bucketOrderKey(ch: Char): Int = when {
    ch == '#' -> 0
    ch in '0'..'9' -> 100 + (ch - '0')
    ch in 'A'..'Z' -> 200 + (ch - 'A')
    ch in 'А'..'Я' -> 300 + (ch - 'А')
    else -> 400 + ch.code
}

private fun buildAlphabetIndex(titles: List<String>, ascending: Boolean = true): LinkedHashMap<Char, Int> {
    val firstIndexByChar = HashMap<Char, Int>()
    titles.forEachIndexed { idx, title ->
        val ch = normalizeIndexBucketChar(title)
        if (!firstIndexByChar.containsKey(ch)) {
            firstIndexByChar[ch] = idx
        }
    }
    val sortedKeys = firstIndexByChar.keys.sortedBy(::bucketOrderKey).let {
        if (ascending) it else it.reversed()
    }
    val ordered = LinkedHashMap<Char, Int>(sortedKeys.size)
    sortedKeys.forEach { ch -> ordered[ch] = firstIndexByChar.getValue(ch) }
    return ordered
}

private fun letterForIndex(alphabetIndex: Map<Char, Int>, currentIndex: Int): Char? {
    if (alphabetIndex.isEmpty()) return null
    val firstLetter = alphabetIndex.keys.firstOrNull() ?: '#'
    val firstIndex = alphabetIndex.values.firstOrNull() ?: 0
    if (currentIndex <= firstIndex) return firstLetter

    var match: Char? = null
    var matchIndex = -1
    alphabetIndex.forEach { (letter, startIndex) ->
        if (startIndex <= currentIndex && startIndex > matchIndex) {
            match = letter
            matchIndex = startIndex
        }
    }
    return match ?: firstLetter
}

@Composable
private fun RomTechnicalInfoDialog(
    rom: RomEntry,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val hoursUnit = stringResource(R.string.unit_hours_short)
    val minutesUnit = stringResource(R.string.unit_minutes_short)

    val dateFormat = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }
    val lastPlayedStr = remember(rom.lastPlayedEpochMs) {
        if (rom.lastPlayedEpochMs > 0L) dateFormat.format(Date(rom.lastPlayedEpochMs))
        else context.getString(R.string.rom_info_never_played)
    }
    val playTimeStr = remember(rom.totalPlaySeconds, hoursUnit, minutesUnit) {
        formatPlayTime(rom.totalPlaySeconds, hoursUnit, minutesUnit).ifBlank { "0$minutesUnit" }
    }
    val formattedSize = if (rom.romSize <= 0L) {
        "-"
    } else {
        val mb = rom.romSize / (1024.0 * 1024.0)
        if (mb >= 1.0) stringResource(R.string.unit_mb_bytes_fmt, mb, rom.romSize)
        else stringResource(R.string.unit_kb_bytes_fmt, rom.romSize / 1024.0, rom.romSize)
    }
    val crcHex = remember(rom.crc32) {
        if (rom.crc32 != 0L) rom.crc32.toString(16).uppercase(Locale.ROOT).padStart(8, '0') else "-"
    }
    val batteryLabel = stringResource(R.string.hw_battery)
    val hwSummary = remember(rom.hwFlags, batteryLabel) {
        buildList {
            if (rom.hasBattery) add(batteryLabel)
            if (rom.hasGamepadDrc) add("GamePad DRC")
            if (rom.hasTouchscreen) add("Touchscreen")
            if (rom.hasGyro) add("Gyro")
        }.joinToString(", ").ifBlank { "-" }
    }
    val localizedReg = RomRepository.localizedRegion(rom.region)

    val copyToClipboard = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val sb = StringBuilder()
        sb.appendLine("STORM WII U - ${context.getString(R.string.rom_technical_info_title)}")
        sb.appendLine("========================================")
        sb.appendLine("${context.getString(R.string.info_name)}: ${rom.cleanTitleBeforeYear}")
        if (rom.internalTitle.isNotBlank() && rom.internalTitle != rom.cleanTitleBeforeYear) {
            sb.appendLine("${context.getString(R.string.info_rom_header)}: ${rom.internalTitle}")
        }
        sb.appendLine("${context.getString(R.string.info_filename)}: ${rom.fileName}")
        sb.appendLine("${context.getString(R.string.info_platform)}: ${rom.platformLabel}")
        sb.appendLine("${context.getString(R.string.info_code)}: ${rom.gameCode.ifBlank { "-" }}")
        sb.appendLine("${context.getString(R.string.info_region)}: $localizedReg")
        sb.appendLine("${context.getString(R.string.info_size)}: $formattedSize")
        sb.appendLine("CRC32: $crcHex")
        sb.appendLine("MD5: ${rom.md5.ifBlank { "-" }}")
        sb.appendLine("${context.getString(R.string.rom_info_play_time_label)}: $playTimeStr")
        sb.appendLine("${context.getString(R.string.rom_info_last_played_label)}: $lastPlayedStr")
        sb.appendLine("URI: ${rom.uriString}")
        sb.appendLine("========================================")
        clipboard?.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.rom_tech_info_title), sb.toString()))
        Toast.makeText(context, context.getString(R.string.rom_technical_info_copied), Toast.LENGTH_SHORT).show()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        StormDialogImmersiveEffect()
        Surface(
            shape = RoundedCornerShape(17.dp),
            color = colors.surface,
            elevation = 22.dp,
            modifier = Modifier
                .stormTopSystemBarPadding()
                .stormHorizontalSafePadding()
                .stormBottomSystemBarPadding()
                .padding(16.dp)
                .widthIn(max = 400.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(16.dp)
                            .clip(RoundedCornerShape(1.5.dp))
                            .background(colors.green),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.rom_technical_info_title),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(Modifier.height(14.dp))

                // 2-Column Hardware Badges Grid (100% STORM DS RomTechnicalInfoDialog parity)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HardwareBadgeCard(
                            label = stringResource(R.string.info_code),
                            value = rom.gameCode.ifBlank { "-" },
                            isAccent = true,
                        )
                        HardwareBadgeCard(
                            label = stringResource(R.string.info_size),
                            value = formattedSize.split(" (").first(),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HardwareBadgeCard(
                            label = stringResource(R.string.info_platform),
                            value = rom.platformLabel,
                        )
                        HardwareBadgeCard(
                            label = "CRC32",
                            value = crcHex,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                WatermelonRowSeparator()
                Spacer(Modifier.height(10.dp))

                TechInfoRow(stringResource(R.string.info_name), rom.cleanTitleBeforeYear)
                if (rom.internalTitle.isNotBlank() && rom.internalTitle != rom.cleanTitleBeforeYear) {
                    TechInfoRow(stringResource(R.string.info_rom_header), rom.internalTitle)
                }
                TechInfoRow(stringResource(R.string.info_filename), rom.fileName)
                TechInfoRow(stringResource(R.string.info_region), localizedReg)
                if (hwSummary != "-") {
                    TechInfoRow(stringResource(R.string.rom_info_hardware_label), hwSummary)
                }
                TechInfoRow(stringResource(R.string.rom_info_play_time_label), playTimeStr)
                TechInfoRow(stringResource(R.string.rom_info_last_played_label), lastPlayedStr)
                if (rom.md5.isNotBlank()) {
                    TechInfoRow("MD5", rom.md5.uppercase(Locale.ROOT), isMono = true)
                }
                TechInfoRow("URI", rom.uriString, isMono = true)

                Spacer(Modifier.height(14.dp))
                WatermelonRowSeparator()
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = copyToClipboard,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            backgroundColor = colors.surface2,
                            contentColor = colors.text,
                        ),
                        border = BorderStroke(1.dp, colors.green.copy(alpha = 0.5f)),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.padding(end = 6.dp).size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.rom_technical_info_copy),
                            fontSize = 12.5.sp,
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.text,
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = stringResource(R.string.ok),
                            color = colors.green,
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HardwareBadgeCard(
    label: String,
    value: String,
    @Suppress("UNUSED_PARAMETER") isAccent: Boolean = false,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label.uppercase(Locale.ROOT),
            color = colors.text3,
            fontFamily = WatermelonMono,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            color = colors.text,
            fontFamily = WatermelonMono,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TechInfoRow(
    label: String,
    value: String,
    isMono: Boolean = false,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            text = label,
            color = colors.text3,
            fontFamily = SpaceGrotesk,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = value,
            color = colors.text,
            fontFamily = if (isMono) WatermelonMono else Manrope,
            fontSize = if (isMono) 11.sp else 12.5.sp,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun RomContextDialog(
    rom: RomEntry,
    boxArtPath: String?,
    hasCustomCover: Boolean,
    gameUpdate: SgwUpdateCandidate? = null,
    onDismiss: () -> Unit,
    onLaunch: () -> Unit,
    onUpdateFromSgw: () -> Unit = {},
    onToggleFavorite: () -> Unit,
    onOpenDetails: () -> Unit,
    onSendSaveFile: () -> Unit,
    onImportSaveFile: () -> Unit,
    onPickCustomCover: () -> Unit,
    onClearCustomCover: () -> Unit,
    onDeleteRom: () -> Unit = {},
    onViewCover: () -> Unit,
    onShowInfo: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = WiiUPrefs.coreConfigState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)
    val hoursUnit = stringResource(R.string.unit_hours_short)
    val minutesUnit = stringResource(R.string.unit_minutes_short)
    val pt = formatPlayTime(rom.totalPlaySeconds, hoursUnit, minutesUnit)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        StormDialogImmersiveEffect()
        Surface(
            shape = RoundedCornerShape(17.dp),
            color = colors.surface,
            elevation = 22.dp,
            modifier = Modifier
                .stormTopSystemBarPadding()
                .stormHorizontalSafePadding()
                .stormBottomSystemBarPadding()
                .padding(16.dp)
                .widthIn(max = 345.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
            ) {
                // Header (100% STORM DS RomContextMenu parity)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.surface2)
                            .clickable(onClick = onViewCover),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!boxArtPath.isNullOrBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(context).data(File(boxArtPath)).build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.SportsEsports,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 15.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val metaLine = listOfNotNull(
                            rom.platformLabel,
                            rom.region.takeIf { it.isNotBlank() }?.let { RomRepository.localizedRegion(it) },
                            pt.takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                        Text(
                            text = metaLine,
                            color = colors.text3,
                            fontFamily = WatermelonMono,
                            fontSize = 9.5.sp,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }

                WatermelonRowSeparator()
                Spacer(Modifier.height(6.dp))

                // Group 1: Launch and Game Profile (1:1 STORM DS)
                ContextMenuGroup(title = stringResource(R.string.v870_ctx_group_launch)) {
                    ContextMenuItem(
                        icon = Icons.Filled.PlayArrow,
                        iconTint = colors.red,
                        label = stringResource(R.string.play),
                        subtitle = stringResource(R.string.v870_ctx_sub_launch),
                        onClick = onLaunch,
                    )
                    if (gameUpdate != null) {
                        ContextMenuItem(
                            icon = Icons.Filled.SystemUpdateAlt,
                            iconTint = colors.green,
                            label = stringResource(R.string.ctx_update_sgw),
                            subtitle = stringResource(R.string.sgw_reason_new_version),
                            onClick = onUpdateFromSgw,
                        )
                    }
                    ContextMenuItem(
                        icon = if (rom.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        iconTint = if (rom.isFavorite) WatermelonColors.favoriteStar else colors.text2,
                        label = stringResource(if (rom.isFavorite) R.string.rom_action_unfavorite else R.string.rom_action_favorite),
                        subtitle = stringResource(R.string.v870_ctx_sub_pin),
                        onClick = onToggleFavorite,
                    )
                    ContextMenuItem(
                        icon = Icons.Filled.Info,
                        iconTint = colors.green,
                        label = stringResource(R.string.rom_action_details),
                        subtitle = stringResource(R.string.v870_ctx_sub_config),
                        onClick = onOpenDetails,
                    )
                }

                Spacer(Modifier.height(4.dp))

                // Group 2: Cover and Save Data (1:1 STORM DS)
                ContextMenuGroup(title = stringResource(R.string.v870_ctx_group_data)) {
                    ContextMenuItem(
                        icon = Icons.Filled.Share,
                        iconTint = colors.text2,
                        label = stringResource(R.string.rom_action_send_save_file),
                        subtitle = stringResource(R.string.v870_ctx_sub_backup_sav),
                        onClick = onSendSaveFile,
                    )
                    ContextMenuItem(
                        icon = Icons.Filled.Download,
                        iconTint = colors.text2,
                        label = stringResource(R.string.rom_action_import_save_file),
                        subtitle = stringResource(R.string.v870_ctx_sub_restore_sav),
                        onClick = onImportSaveFile,
                    )
                    ContextMenuItem(
                        icon = Icons.Filled.Image,
                        iconTint = colors.text2,
                        label = stringResource(R.string.custom_cover_pick),
                        subtitle = stringResource(R.string.v870_ctx_sub_set_cover),
                        onClick = onPickCustomCover,
                    )
                    if (hasCustomCover) {
                        ContextMenuItem(
                            icon = Icons.Filled.Delete,
                            iconTint = colors.red,
                            label = stringResource(R.string.custom_cover_reset),
                            subtitle = stringResource(R.string.v870_ctx_sub_reset_cover),
                            onClick = onClearCustomCover,
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Group 3: Technical Specs (1:1 STORM DS)
                ContextMenuGroup(title = stringResource(R.string.v870_ctx_group_tech)) {
                    ContextMenuItem(
                        icon = Icons.Filled.Info,
                        iconTint = colors.green,
                        label = stringResource(R.string.rom_technical_info_title),
                        subtitle = stringResource(R.string.v870_ctx_sub_tech),
                        onClick = onShowInfo,
                    )
                    if (!rom.isCloudSgw && !rom.uriString.startsWith("sgw://")) {
                        ContextMenuItem(
                            icon = Icons.Filled.Delete,
                            iconTint = colors.red,
                            label = stringResource(R.string.rom_action_delete_game),
                            subtitle = stringResource(R.string.rom_action_delete_game_sub),
                            onClick = onDeleteRom,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextMenuGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface2.copy(alpha = 0.5f))
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .padding(vertical = 4.dp),
    ) {
        Text(
            text = title.uppercase(Locale.ROOT),
            color = colors.text3,
            fontFamily = SpaceGrotesk,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 2.dp),
        )
        content()
    }
}

@Composable
private fun ContextMenuItem(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    subtitle: String?,
    onClick: () -> Unit,
) {
    val colors = watermelon
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surface2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = colors.text3,
                    fontFamily = Manrope,
                    fontSize = 10.5.sp,
                    lineHeight = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private enum class PlayerStatsTab {
    OVERVIEW,
    ANALYTICS,
    BY_GAME,
}

@Composable
private fun PlayerStatsDialog(
    roms: List<RomEntry>,
    boxArtMap: Map<String, String>,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = WiiUPrefs.coreConfigState.value
    val useHeaderTitle = cfg.romDisplayNameMode == 1
    var activeTab by remember { mutableStateOf(PlayerStatsTab.OVERVIEW) }

    val totalGames = roms.size
    val favoriteCount = roms.count { it.isFavorite }
    val playedGames = roms.count { it.totalPlaySeconds > 0L || it.lastPlayedEpochMs > 0L }
    val totalSeconds = roms.sumOf { it.totalPlaySeconds.coerceAtLeast(0L) }
    val hoursUnit = stringResource(R.string.unit_hours_short)
    val minutesUnit = stringResource(R.string.unit_minutes_short)
    val formattedPlayTime = formatPlayTime(totalSeconds, hoursUnit, minutesUnit).ifBlank { "0$minutesUnit" }
    val avgPlayedSeconds = if (playedGames > 0) totalSeconds / playedGames else 0L
    val formattedAvgTime = formatPlayTime(avgPlayedSeconds, hoursUnit, minutesUnit).ifBlank { "0$minutesUnit" }

    val systemRows = listOf(
        Triple(stringResource(R.string.sgw_tab_wiiu), NativeCore.PLATFORM_WII_U, roms.filter { it.platform == NativeCore.PLATFORM_WII_U }),
        Triple(stringResource(R.string.sgw_tab_wiiu_eshop), NativeCore.PLATFORM_WII_U_ESHOP, roms.filter { it.platform == NativeCore.PLATFORM_WII_U_ESHOP }),
        Triple(stringResource(R.string.sgw_tab_wiiu_homebrew), NativeCore.PLATFORM_WII_U_HOMEBREW, roms.filter { it.platform == NativeCore.PLATFORM_WII_U_HOMEBREW }),
    )
    val sortedByPlayTime = remember(roms, useHeaderTitle) {
        roms.sortedWith(
            compareByDescending<RomEntry> { it.totalPlaySeconds }
                .thenByDescending { it.lastPlayedEpochMs }
                .thenBy { it.formattedTitle(useHeaderTitle).lowercase() },
        )
    }
    val topPlayedRoms = remember(sortedByPlayTime) {
        sortedByPlayTime.filter { it.totalPlaySeconds > 0L }.take(7)
    }
    val dateFormat = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.menu_player_stats),
        subtitle = stringResource(R.string.library_games_count, totalGames),
        icon = Icons.Filled.BarChart,
        maxWidth = 840.dp,
    ) {
        // 3 Navigation Tabs matching STORM DS PlayerStatsActivity
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatsTabChip(
                label = stringResource(R.string.rom_details_overview_tab),
                selected = activeTab == PlayerStatsTab.OVERVIEW,
                onClick = { activeTab = PlayerStatsTab.OVERVIEW },
                modifier = Modifier.weight(1f),
            )
            StatsTabChip(
                label = stringResource(R.string.stats_tab_analytics),
                selected = activeTab == PlayerStatsTab.ANALYTICS,
                onClick = { activeTab = PlayerStatsTab.ANALYTICS },
                modifier = Modifier.weight(1f),
            )
            StatsTabChip(
                label = stringResource(R.string.stats_tab_by_game),
                selected = activeTab == PlayerStatsTab.BY_GAME,
                onClick = { activeTab = PlayerStatsTab.BY_GAME },
                modifier = Modifier.weight(1f),
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (activeTab) {
                PlayerStatsTab.OVERVIEW -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatsKpiTile(
                            icon = Icons.Filled.SportsEsports,
                            label = stringResource(R.string.stats_total_games),
                            value = totalGames.toString(),
                            accent = colors.green,
                            modifier = Modifier.weight(1f),
                        )
                        StatsKpiTile(
                            icon = Icons.Filled.Schedule,
                            label = stringResource(R.string.stats_total_playtime),
                            value = formattedPlayTime,
                            accent = colors.red,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatsKpiTile(
                            icon = Icons.Filled.Star,
                            label = stringResource(R.string.stats_favorites),
                            value = favoriteCount.toString(),
                            accent = WatermelonColors.favoriteStar,
                            modifier = Modifier.weight(1f),
                        )
                        StatsKpiTile(
                            icon = Icons.Filled.PlayArrow,
                            label = stringResource(R.string.stats_played_games),
                            value = "$playedGames / $totalGames",
                            accent = colors.green,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.stats_systems),
                            color = colors.green,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        val maxCount = systemRows.maxOfOrNull { it.third.size }?.coerceAtLeast(1) ?: 1
                        systemRows.forEach { (label, platform, list) ->
                            val pillColor = platformCoverPillColor(platform)
                            val sysSec = list.sumOf { it.totalPlaySeconds.coerceAtLeast(0L) }
                            val sysPt = formatPlayTime(sysSec, hoursUnit, minutesUnit)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = label,
                                        color = colors.text,
                                        fontFamily = SpaceGrotesk,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = if (sysPt.isNotBlank()) "${list.size} · $sysPt" else "${list.size}",
                                        color = colors.text2,
                                        fontFamily = WatermelonMono,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(colors.surface3),
                                ) {
                                    val frac = if (list.isEmpty()) 0f else (list.size.toFloat() / maxCount.toFloat()).coerceIn(0.05f, 1f)
                                    if (frac > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(frac)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(pillColor),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                PlayerStatsTab.ANALYTICS -> {
                    val chartItems = if (topPlayedRoms.isNotEmpty()) {
                        topPlayedRoms.map { rom ->
                            rom.formattedTitle(useHeaderTitle) to rom.totalPlaySeconds.coerceAtLeast(0L)
                        }
                    } else {
                        systemRows.map { (label, _, list) ->
                            label to list.size.toLong()
                        }
                    }
                    val chartIsPlaytime = topPlayedRoms.isNotEmpty()
                    val maxBarVal = (chartItems.maxOfOrNull { it.second } ?: 1L).coerceAtLeast(1L)
                    var selectedBarIdx by remember(activeTab, chartItems) { mutableIntStateOf(-1) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.BarChart,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(if (chartIsPlaytime) R.string.stats_most_played else R.string.stats_systems),
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        if (selectedBarIdx in chartItems.indices) {
                            Spacer(Modifier.height(8.dp))
                            val (selName, selVal) = chartItems[selectedBarIdx]
                            val selFormatted = if (chartIsPlaytime) {
                                formatPlayTime(selVal, hoursUnit, minutesUnit).ifBlank { "0$minutesUnit" }
                            } else {
                                stringResource(R.string.library_games_count, selVal.toInt())
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.greenDim)
                                    .border(1.dp, colors.green.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = selName,
                                    color = colors.text,
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = selFormatted,
                                    color = colors.green,
                                    fontFamily = WatermelonMono,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        val barColor = colors.green
                        val gridLineColor = colors.line.copy(alpha = 0.45f)
                        val emptyBarColor = colors.surface3
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .pointerInput(chartItems) {
                                    detectTapGestures { offset ->
                                        if (chartItems.isNotEmpty()) {
                                            val stepX = size.width.toFloat() / chartItems.size.toFloat()
                                            val idx = (offset.x / stepX).toInt().coerceIn(0, chartItems.size - 1)
                                            selectedBarIdx = if (selectedBarIdx == idx) -1 else idx
                                        }
                                    }
                                },
                        ) {
                            val topPad = 8.dp.toPx()
                            val bottomPad = 8.dp.toPx()
                            val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                            for (step in 0..3) {
                                val y = topPad + (chartH * step / 3f)
                                drawLine(
                                    color = gridLineColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx(),
                                )
                            }
                            if (chartItems.isEmpty()) return@Canvas
                            val stepX = size.width / chartItems.size.toFloat()
                            val barW = (stepX * 0.58f).coerceIn(8.dp.toPx(), 30.dp.toPx())
                            chartItems.forEachIndexed { i, (_, rawVal) ->
                                val cx = (i + 0.5f) * stepX
                                val ratio = (rawVal.toFloat() / maxBarVal.toFloat()).coerceIn(0.05f, 1f)
                                val barH = ratio * chartH
                                val top = size.height - bottomPad - barH
                                val isSel = i == selectedBarIdx
                                val brush = if (rawVal > 0L) {
                                    Brush.verticalGradient(
                                        listOf(barColor, barColor.copy(alpha = if (isSel) 0.95f else 0.45f)),
                                        startY = top,
                                        endY = size.height - bottomPad,
                                    )
                                } else {
                                    Brush.verticalGradient(listOf(emptyBarColor, emptyBarColor))
                                }
                                drawRoundRect(
                                    brush = brush,
                                    topLeft = Offset(cx - barW / 2f, top),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                )
                                if (isSel) {
                                    drawRoundRect(
                                        color = barColor,
                                        topLeft = Offset(cx - barW / 2f - 1.dp.toPx(), top - 1.dp.toPx()),
                                        size = Size(barW + 2.dp.toPx(), barH + 2.dp.toPx()),
                                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                                        style = Stroke(width = 1.5.dp.toPx()),
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            chartItems.forEach { (label, _) ->
                                Text(
                                    text = label.take(6),
                                    color = colors.text3,
                                    fontFamily = WatermelonMono,
                                    fontSize = 8.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    val topRom = topPlayedRoms.firstOrNull()
                    val recentRom = roms.filter { it.lastPlayedEpochMs > 0L }.maxByOrNull { it.lastPlayedEpochMs }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TechInfoRow(
                            label = stringResource(R.string.stats_most_played),
                            value = if (topRom != null) {
                                "${topRom.formattedTitle(useHeaderTitle)} (${formatPlayTime(topRom.totalPlaySeconds, hoursUnit, minutesUnit)})"
                            } else {
                                stringResource(R.string.stats_no_playtime_yet)
                            },
                        )
                        TechInfoRow(
                            label = stringResource(R.string.stats_recently_played),
                            value = if (recentRom != null) {
                                "${recentRom.formattedTitle(useHeaderTitle)} (${dateFormat.format(Date(recentRom.lastPlayedEpochMs))})"
                            } else {
                                stringResource(R.string.rom_info_never_played)
                            },
                        )
                        TechInfoRow(
                            label = stringResource(R.string.stats_avg_playtime),
                            value = formattedAvgTime,
                            isMono = true,
                        )
                    }
                }

                PlayerStatsTab.BY_GAME -> {
                    if (sortedByPlayTime.isEmpty()) {
                        Text(
                            text = stringResource(R.string.no_roms_found),
                            color = colors.text2,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp),
                        )
                    } else {
                        val maxSec = sortedByPlayTime.maxOfOrNull { it.totalPlaySeconds.coerceAtLeast(0L) }?.coerceAtLeast(1L) ?: 1L
                        sortedByPlayTime.forEachIndexed { index, rom ->
                            val title = rom.formattedTitle(useHeaderTitle)
                            val sec = rom.totalPlaySeconds.coerceAtLeast(0L)
                            val pt = formatPlayTime(sec, hoursUnit, minutesUnit).ifBlank { "0$minutesUnit" }
                            val shareFrac = if (sec > 0L) (sec.toFloat() / maxSec.toFloat()).coerceIn(0.04f, 1f) else 0f
                            val rank = index + 1
                            val rankColor = when (rank) {
                                1 -> WatermelonColors.gold
                                2 -> colors.green
                                3 -> colors.red
                                else -> colors.text3
                            }
                            val boxArtPath = boxArtMap[rom.uriString]
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(colors.surface2)
                                    .border(1.dp, colors.line, RoundedCornerShape(13.dp))
                                    .padding(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(rankColor.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "#$rank",
                                        color = rankColor,
                                        fontFamily = WatermelonMono,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier
                                        .width(42.dp)
                                        .aspectRatio(StormBoxArtAspectRatio)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(remember(title) { fallbackGradient(title) }),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (!boxArtPath.isNullOrBlank()) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context).data(File(boxArtPath)).size(160, 160).allowRgb565(true).build(),
                                            contentDescription = title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Text(
                                            text = rom.platformLabel,
                                            color = Color.White,
                                            fontFamily = WatermelonMono,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = title,
                                            color = colors.text,
                                            fontFamily = SpaceGrotesk,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        PlatformBadge(platform = rom.platform, label = rom.platformLabel, fontSize = 8.sp)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.5.dp)
                                            .clip(RoundedCornerShape(2.5.dp))
                                            .background(colors.surface3),
                                    ) {
                                        if (shareFrac > 0f) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(shareFrac)
                                                    .fillMaxHeight()
                                                    .clip(RoundedCornerShape(2.5.dp))
                                                    .background(colors.green),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = pt,
                                            color = colors.green,
                                            fontFamily = WatermelonMono,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = if (rom.lastPlayedEpochMs > 0L) dateFormat.format(Date(rom.lastPlayedEpochMs)) else stringResource(R.string.rom_info_never_played),
                                            color = colors.text3,
                                            fontFamily = WatermelonMono,
                                            fontSize = 9.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val onAccent = if (colors.green.luminance() > 0.5f) Color(0xFF0A0A0F) else Color.White
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.green else colors.surface2)
            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) onAccent else colors.text2,
            fontFamily = SpaceGrotesk,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StatsKpiTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Column(
        modifier = modifier
            .height(86.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                color = colors.text3,
                fontFamily = WatermelonMono,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = value,
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ReportProblemDialog(
    romsCount: Int,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cleanVer = remember { BuildConfig.VERSION_NAME.trim().removePrefix("v").removePrefix("V") }
    val diagnosticsText = remember(romsCount) {
        buildString {
            appendLine("App: STORM WII U $cleanVer (${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("OS: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("ABI: ${WiiUPrefs.detectedPrimaryAbi} | RAM: ${WiiUPrefs.detectedTotalRamMb} MB")
            appendLine("ROMs in library: $romsCount")
        }.trim()
    }
    val onAccent = if (colors.green.luminance() > 0.5f) Color(0xFF0A0A0F) else Color.White

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.menu_report_problem),
        subtitle = "github.com/ReiKatari/STORM_WII_U/issues",
        icon = Icons.Filled.BugReport,
        maxWidth = 760.dp,
        maxHeightFraction = 0.85f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = diagnosticsText,
                color = colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                    .padding(12.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .clickable {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("STORM WII U Diagnostics", diagnosticsText))
                            Toast.makeText(context, context.getString(R.string.about_diagnostics_copied), Toast.LENGTH_SHORT).show()
                        }
                        .padding(vertical = 11.dp, horizontal = 8.dp),
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.about_copy_diagnostics),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .clickable {
                            val zipUri = runCatching {
                                val outFile = File(context.cacheDir, "storm_wii_u_diagnostics.zip")
                                val logcatText = runCatching {
                                    ProcessBuilder("logcat", "-d", "-t", "300")
                                        .redirectErrorStream(true)
                                        .start()
                                        .inputStream
                                        .bufferedReader()
                                        .use { it.readText() }
                                }.getOrDefault("")
                                val prefsText = runCatching {
                                    val sp = PreferenceManager.getDefaultSharedPreferences(context)
                                    sp.all.entries
                                        .filterNot { (k, _) ->
                                            k.contains("token", ignoreCase = true) ||
                                                k.contains("password", ignoreCase = true) ||
                                                k.contains("secret", ignoreCase = true)
                                        }
                                        .sortedBy { it.key }
                                        .joinToString("\n") { (k, v) -> "$k=${v?.toString()?.take(200)}" }
                                }.getOrDefault("")
                                ZipOutputStream(outFile.outputStream().buffered()).use { zos ->
                                    zos.putNextEntry(ZipEntry("device_and_app_info.txt"))
                                    zos.write(diagnosticsText.toByteArray(Charsets.UTF_8))
                                    zos.closeEntry()
                                    zos.putNextEntry(ZipEntry("emulator_settings.txt"))
                                    zos.write(prefsText.toByteArray(Charsets.UTF_8))
                                    zos.closeEntry()
                                    zos.putNextEntry(ZipEntry("logcat_tail.txt"))
                                    zos.write(logcatText.toByteArray(Charsets.UTF_8))
                                    zos.closeEntry()
                                }
                                FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.provider", outFile)
                            }.getOrNull()
                            if (zipUri != null) {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/zip"
                                    putExtra(Intent.EXTRA_STREAM, zipUri)
                                    putExtra(Intent.EXTRA_SUBJECT, "STORM WII U $cleanVer Diagnostics")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(share, context.getString(R.string.report_share_zip)))
                                }
                            } else {
                                Toast.makeText(context, context.getString(R.string.about_diagnostics_copied), Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(vertical = 11.dp, horizontal = 8.dp),
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.report_share_zip),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.green)
                        .clickable {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("STORM WII U Diagnostics", diagnosticsText))
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ReiKatari/STORM_WII_U/issues")),
                                )
                            }
                            onDismiss()
                        }
                        .padding(vertical = 11.dp, horizontal = 8.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = onAccent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.about_github_title),
                        color = onAccent,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
