package com.stormwiiu.emulator.data

import android.app.ActivityManager
import android.content.Context
import java.io.File
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.documentfile.provider.DocumentFile
import android.provider.DocumentsContract
import android.net.Uri
import android.content.SharedPreferences
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.os.LocaleListCompat
import androidx.preference.PreferenceManager
import com.stormwiiu.emulator.model.AppOrientation
import com.stormwiiu.emulator.model.CheatItem
import com.stormwiiu.emulator.model.ConsoleSystem
import com.stormwiiu.emulator.model.CustomControlPos
import com.stormwiiu.emulator.model.WiiUCoreConfig
import com.stormwiiu.emulator.model.OrientationControlsLayout
import com.stormwiiu.emulator.model.OverlayLayoutPreset
import com.stormwiiu.emulator.model.PhysicalAction
import com.stormwiiu.emulator.model.RomEntry
import com.stormwiiu.emulator.model.RomFilter
import com.stormwiiu.emulator.model.RomSortMode
import com.stormwiiu.emulator.model.RomViewMode
import com.stormwiiu.emulator.model.SystemOverlayProfile
import com.stormwiiu.emulator.sgw.SgwInstalledMeta
import com.stormwiiu.emulator.vulkandriver.InstalledVulkanDriver
import kotlinx.serialization.json.Json
import ru.stormgames.wiiu.NativeCore

object WiiUPrefs {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private lateinit var prefs: SharedPreferences
    private val romCacheLock = Any()
    private val _cachedRomsFlow = MutableStateFlow<List<RomEntry>>(emptyList())
    val cachedRomsFlow: StateFlow<List<RomEntry>> = _cachedRomsFlow.asStateFlow()
    private val _sgwInstalledMetaFlow = MutableStateFlow<Map<String, SgwInstalledMeta>>(emptyMap())
    val sgwInstalledMetaFlow: StateFlow<Map<String, SgwInstalledMeta>> = _sgwInstalledMetaFlow.asStateFlow()

    val autoSkinBezelOrientationState = mutableStateOf(false)
    val coreConfigState = mutableStateOf(WiiUCoreConfig())

    private val skinStates = ConsoleSystem.entries.associateWith {
        mutableStateOf(defaultSkinFor(it))
    }
    private val skinDimmingStates = ConsoleSystem.entries.associateWith {
        mutableIntStateOf(100)
    }
    private val overlayStates = ConsoleSystem.entries.associateWith {
        mutableStateOf(defaultOverlayFor(it))
    }

    val romFoldersState = mutableStateOf<List<String>>(emptyList())
    val raHardcoreState = mutableStateOf(false)
    val installedVulkanDriversState = mutableStateOf<List<InstalledVulkanDriver>>(emptyList())
    val coverCacheGenState = mutableStateOf(0)
    val activeVirtualPortState = mutableIntStateOf(1)
    val gamepadPortMapState = mutableStateOf<Map<String, Int>>(emptyMap())
    private var romFoldersDirty: Boolean = false

    fun consumeRomFoldersDirty(): Boolean {
        val d = romFoldersDirty
        romFoldersDirty = false
        return d
    }

    var detectedTotalRamMb: Long = 4096L
        private set
    var detectedPrimaryAbi: String = "arm64-v8a"
        private set
    var isLowEndDevice: Boolean = false
        private set

    fun defaultSkinFor(system: ConsoleSystem): String = when (system) {
        ConsoleSystem.WII_U_ESHOP -> "wiiu_eshop_blue"
        ConsoleSystem.WII_U_HOMEBREW -> "wiiu_aroma_cyan"
        ConsoleSystem.WII_U -> "wiiu_deluxe_black"
    }

    fun defaultOverlayFor(system: ConsoleSystem): SystemOverlayProfile = when (system) {
        ConsoleSystem.WII_U_ESHOP -> SystemOverlayProfile(
            layoutVersion = 15,
            buttonStyle = "wiiu_white",
            shaderOverlay = NativeCore.FILTER_NEAREST,
            showPlatformActions = true,
            showShoulders = true,
            showTurboButtons = false,
            portraitControls = OrientationControlsLayout.defaultPortrait(system),
            landscapeControls = OrientationControlsLayout.defaultLandscape(system),
        )
        ConsoleSystem.WII_U_HOMEBREW -> SystemOverlayProfile(
            layoutVersion = 15,
            buttonStyle = "storm_neon",
            shaderOverlay = NativeCore.FILTER_NEAREST,
            showPlatformActions = true,
            showShoulders = true,
            showTurboButtons = false,
            portraitControls = OrientationControlsLayout.defaultPortrait(system),
            landscapeControls = OrientationControlsLayout.defaultLandscape(system),
        )
        ConsoleSystem.WII_U -> SystemOverlayProfile(
            layoutVersion = 15,
            buttonStyle = "wiiu_gamepad",
            shaderOverlay = NativeCore.FILTER_NEAREST,
            showPlatformActions = true,
            showShoulders = true,
            showTurboButtons = false,
            portraitControls = OrientationControlsLayout.defaultPortrait(system),
            landscapeControls = OrientationControlsLayout.defaultLandscape(system),
        )
    }

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        val appCtx = context.applicationContext
        prefs = PreferenceManager.getDefaultSharedPreferences(appCtx)

        detectDeviceCapabilities(appCtx)
        ensureBundledBiosExtracted(appCtx)

        autoSkinBezelOrientationState.value = prefs.getBoolean("auto_skin_bezel_orientation", false)
        var loaded = loadCoreConfig()
        if (loaded.optimizationProfile < 0) {
            val autoProfile = if (isLowEndDevice) NativeCore.OPT_LITE else NativeCore.OPT_BALANCED
            loaded = if (autoProfile == NativeCore.OPT_LITE) {
                loaded.copy(
                    optimizationProfile = NativeCore.OPT_LITE,
                    rewindBufferMb = 4,
                    rewindInterval = 2,
                    audioInterpMode = NativeCore.INTERP_NEAREST,
                    runAheadFrames = 0,
                    resolutionScale = 1,
                )
            } else {
                loaded.copy(optimizationProfile = NativeCore.OPT_BALANCED)
            }
            prefs.edit().putString("core_config_json", json.encodeToString(loaded)).apply()
        }
        val bundledKeys = java.io.File(bundledBiosDir(appCtx), "keys.txt")
        if (!prefs.getBoolean("bios_wiiu_seeded_v2", false) || loaded.wiiUKeysPath.isBlank() || !java.io.File(loaded.wiiUKeysPath).isFile ||
            (loaded.wiiUKeysPath.isBlank() || !java.io.File(loaded.wiiUKeysPath).isFile)) {
            val nextKeysPath = if (loaded.wiiUKeysPath.isNotBlank() && java.io.File(loaded.wiiUKeysPath).isFile) {
                loaded.wiiUKeysPath
            } else if (bundledKeys.isFile) {
                bundledKeys.absolutePath
            } else {
                loaded.wiiUKeysPath
            }
            if (nextKeysPath != loaded.wiiUKeysPath || !prefs.getBoolean("bios_wiiu_seeded_v2", false)) {
                loaded = loaded.copy(wiiUKeysPath = nextKeysPath)
                prefs.edit()
                    .putString("core_config_json", json.encodeToString(loaded))
                    .putBoolean("bios_wiiu_seeded_v2", true)
                    .apply()
            }
        }
        if (prefs.getInt("ui_badge_defaults_version", 0) < 2) {
            loaded = loaded.copy(
                showPlatformBadge = false,
                showRegionBadge = true,
                showHardwareBadges = true,
                showRaBadge = true,
            )
            prefs.edit()
                .putString("core_config_json", json.encodeToString(loaded))
                .putInt("ui_badge_defaults_version", 2)
                .apply()
        }
        if (prefs.getInt("ui_cover_defaults_version", 0) < 1) {
            loaded = loaded.copy(showLibretroCovers = true)
            prefs.edit()
                .putString("core_config_json", json.encodeToString(loaded))
                .putInt("ui_cover_defaults_version", 1)
                .apply()
        }
        coreConfigState.value = loaded
        applyAppLanguage(loaded.appLanguage)

        ConsoleSystem.entries.forEach { sys ->
            skinStates.getValue(sys).value =
                prefs.getString("skin_${sys.name.lowercase()}", defaultSkinFor(sys)) ?: defaultSkinFor(sys)
            skinDimmingStates.getValue(sys).intValue =
                prefs.getInt("skin_dimming_${sys.name.lowercase()}", 100).coerceIn(30, 100)
            overlayStates.getValue(sys).value = loadOverlayProfile(sys)
        }

        romFoldersState.value = loadRomFolders()
        raHardcoreState.value = prefs.getBoolean("ra_hardcore", false)
        activeVirtualPortState.intValue = prefs.getInt("active_virtual_port", 1).coerceIn(1, 2)
        gamepadPortMapState.value = loadGamepadPortMap()
        installedVulkanDriversState.value = loadInstalledVulkanDrivers()
        _cachedRomsFlow.value = getCachedRoms()
        _sgwInstalledMetaFlow.value = getSgwInstalledMeta()
    }

    private fun bundledBiosDir(context: Context): java.io.File =
        java.io.File(context.filesDir, "bios").apply { mkdirs() }

    fun ensureBundledBiosExtracted(context: Context) {
        val dir = bundledBiosDir(context)
        fun walk(assetRel: String) {
            val children = runCatching { context.assets.list(assetRel) }.getOrNull() ?: return
            if (children.isEmpty()) {
                val rel = assetRel.removePrefix("bios/").trimStart('/')
                if (rel.isEmpty()) return
                val dst = java.io.File(dir, rel)
                if (dst.isFile && dst.length() > 0L) return
                dst.parentFile?.mkdirs()
                runCatching {
                    context.assets.open(assetRel).use { input ->
                        dst.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                return
            }
            for (child in children) {
                walk("$assetRel/$child")
            }
        }
        walk("bios")
    }

    private fun detectDeviceCapabilities(context: Context) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        if (am != null) {
            am.getMemoryInfo(mi)
            detectedTotalRamMb = (mi.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
        }
        detectedPrimaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        val profile = runCatching {
            com.stormwiiu.emulator.impl.DevicePerformanceProfiler.inspectDevice(context)
        }.getOrNull()
        val is32BitOnly = Build.SUPPORTED_64_BIT_ABIS.isEmpty()
        isLowEndDevice = profile?.recommendsLiteMode ?: (is32BitOnly || detectedTotalRamMb < 3200L || (am?.isLowRamDevice == true))
    }

    fun applyAppLanguage(tag: String) {
        val locales = if (tag.isBlank() || tag == "system") {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(tag)
        }
        if (AppCompatDelegate.getApplicationLocales() != locales) {
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }

    fun getAppOrientation(): AppOrientation {
        if (!::prefs.isInitialized) return AppOrientation.AUTO
        return AppOrientation.fromPrefValue(coreConfigState.value.appOrientation)
    }

    fun setAppOrientation(orientation: AppOrientation) {
        if (!::prefs.isInitialized) return
        updateCoreConfig { it.copy(appOrientation = orientation.prefValue) }
    }

    fun getEffectiveOptimizationProfile(): Int {
        val p = coreConfigState.value.optimizationProfile
        return if (p in 0..3) p else if (isLowEndDevice) NativeCore.OPT_LITE else NativeCore.OPT_BALANCED
    }

    private fun sanitizeCoreConfig(cfg: WiiUCoreConfig): WiiUCoreConfig {
        val allowedStrength = when {
            cfg.depth3dStrength <= 37 -> 25
            cfg.depth3dStrength <= 62 -> 50
            cfg.depth3dStrength <= 87 -> 75
            else -> 100
        }
        return cfg.copy(
            fsrQualityMode = cfg.fsrQualityMode.coerceIn(0, 5),
            fsr31QualityTier = cfg.fsr31QualityTier.coerceIn(0, 5),
            tvResolutionMode = cfg.tvResolutionMode.coerceIn(0, 2),
            displayMode = cfg.displayMode.coerceIn(0, 3),
            depth3dMode = cfg.depth3dMode.coerceIn(0, 3),
            depth3dStrength = allowedStrength,
            turboRateHz = cfg.turboRateHz.coerceIn(5, 30),
            rewindSpeed = cfg.rewindSpeed.coerceIn(0.5f, 4.0f),
            audioLatencyMs = cfg.audioLatencyMs.coerceIn(6, 96),
            audioStereoPanorama = cfg.audioStereoPanorama.coerceIn(0, 12),
            updateChannel = "stable",
            showFpsCounter = cfg.showFpsCounter,
            stormCompilerMode = if (cfg.enableStormCompiler) {
                cfg.stormCompilerMode.coerceIn(NativeCore.COMPILER_LOW_LATENCY, NativeCore.COMPILER_AUTO)
            } else {
                NativeCore.COMPILER_LOW_LATENCY
            },
        )
    }

    fun setAutoSkinBezelOrientation(enabled: Boolean) {
        autoSkinBezelOrientationState.value = enabled
        if (::prefs.isInitialized) {
            prefs.edit().putBoolean("auto_skin_bezel_orientation", enabled).apply()
        }
        if (enabled) {
            ConsoleSystem.entries.forEach { sys ->
                val cur = getOverlayProfile(sys)
                if (cur.bezelStyle.isBlank() || cur.bezelStyle.equals("none", ignoreCase = true)) {
                    saveOverlayProfile(sys, cur.copy(bezelStyle = "hardware_art"))
                }
            }
            updateCoreConfig {
                it.copy(
                    consoleSkinEnabled = true,
                    aspectMode = if (it.aspectMode == 2) 0 else it.aspectMode,
                    depth3dMode = 0,
                )
            }
        } else {
            val skinEnabled = false
            val bezelEnabled = false
            if (!bezelEnabled) {
                ConsoleSystem.entries.forEach { sys ->
                    val cur = getOverlayProfile(sys)
                    if (!cur.bezelStyle.equals("none", ignoreCase = true)) {
                        saveOverlayProfile(sys, cur.copy(bezelStyle = "none"))
                    }
                }
            }
            updateCoreConfig { it.copy(consoleSkinEnabled = skinEnabled) }
        }
    }

    fun setConsoleSkinEnabled(enabled: Boolean) {
        if (enabled) {
            if (!autoSkinBezelOrientationState.value) {
                ConsoleSystem.entries.forEach { sys ->
                    val cur = getOverlayProfile(sys)
                    if (!cur.bezelStyle.equals("none", ignoreCase = true)) {
                        saveOverlayProfile(sys, cur.copy(bezelStyle = "none"))
                    }
                }
            }
            updateCoreConfig {
                it.copy(
                    consoleSkinEnabled = true,
                    aspectMode = if (it.aspectMode == 2) 0 else it.aspectMode,
                    depth3dMode = 0,
                )
            }
        } else {
            updateCoreConfig { it.copy(consoleSkinEnabled = false) }
        }
    }

    private fun loadCoreConfig(): WiiUCoreConfig {
        val raw = prefs.getString("core_config_json", null)
        if (!raw.isNullOrBlank()) {
            runCatching { return sanitizeCoreConfig(json.decodeFromString<WiiUCoreConfig>(raw)) }
        }
        return WiiUCoreConfig()
    }

    fun updateCoreConfig(transform: (WiiUCoreConfig) -> WiiUCoreConfig) {
        val next = sanitizeCoreConfig(transform(coreConfigState.value))
        coreConfigState.value = next
        prefs.edit().putString("core_config_json", json.encodeToString(next)).commit()
    }

    fun skinStateFor(system: ConsoleSystem) = skinStates.getValue(system)
    fun skinDimmingStateFor(system: ConsoleSystem) = skinDimmingStates.getValue(system)
    fun overlayStateFor(system: ConsoleSystem) = overlayStates.getValue(system)

    fun getSkinKey(system: ConsoleSystem): String = skinStates.getValue(system).value

    fun setSkinKey(system: ConsoleSystem, key: String) {
        skinStates.getValue(system).value = key
        prefs.edit().putString("skin_${system.name.lowercase()}", key).apply()
    }

    fun getSkinDimming(system: ConsoleSystem): Int = skinDimmingStates.getValue(system).intValue

    fun setSkinDimming(system: ConsoleSystem, percent: Int) {
        val clamped = percent.coerceIn(30, 100)
        skinDimmingStates.getValue(system).intValue = clamped
        prefs.edit().putInt("skin_dimming_${system.name.lowercase()}", clamped).apply()
    }

    private fun overlayPrefKey(system: ConsoleSystem): String =
        "wiiu_overlay_profile_v1_${system.name.lowercase()}"

    fun loadOverlayProfile(system: ConsoleSystem): SystemOverlayProfile {
        val raw = prefs.getString(overlayPrefKey(system), null)
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching { json.decodeFromString<SystemOverlayProfile>(raw) }.getOrNull()
            if (decoded != null) {
                if (decoded.layoutVersion < 15) {
                    val isPre13 = decoded.layoutVersion < 13
                    val migrated = decoded.copy(
                        layoutVersion = 15,
                        showTurboButtons = false,
                        portraitControls = if (isPre13) OrientationControlsLayout.defaultPortrait(system) else decoded.portraitControls,
                        landscapeControls = OrientationControlsLayout.defaultLandscape(system),
                    )
                    prefs.edit().putString(overlayPrefKey(system), json.encodeToString(migrated)).apply()
                    return migrated
                }
                return decoded
            }
        }
        return defaultOverlayFor(system)
    }

    fun getOverlayProfile(system: ConsoleSystem): SystemOverlayProfile = overlayStates.getValue(system).value

    fun saveOverlayProfile(system: ConsoleSystem, profile: SystemOverlayProfile) {
        overlayStates.getValue(system).value = profile
        prefs.edit().putString(overlayPrefKey(system), json.encodeToString(profile)).apply()
    }

    fun updateOverlayProfile(system: ConsoleSystem, transform: (SystemOverlayProfile) -> SystemOverlayProfile) {
        val next = transform(getOverlayProfile(system))
        if (!autoSkinBezelOrientationState.value && !next.bezelStyle.equals("none", ignoreCase = true) && coreConfigState.value.consoleSkinEnabled) {
            updateCoreConfig { it.copy(consoleSkinEnabled = false) }
        }
        saveOverlayProfile(system, next)
    }

    fun resetAllSettings() {
        val defaultCfg = sanitizeCoreConfig(
            WiiUCoreConfig(
                optimizationProfile = if (isLowEndDevice) NativeCore.OPT_LITE else NativeCore.OPT_BALANCED,
            ),
        )
        coreConfigState.value = defaultCfg
        prefs.edit().putString("core_config_json", json.encodeToString(defaultCfg)).apply()

        ConsoleSystem.entries.forEach { sys ->
            setSkinKey(sys, defaultSkinFor(sys))
            setSkinDimming(sys, 100)
            saveOverlayProfile(sys, defaultOverlayFor(sys))
        }
        resetKeyMappings()
        setHiddenPauseTiles(emptySet())
        setActiveQuickSlot(1)
        setAutoSkinBezelOrientation(false)
        applyAppLanguage(defaultCfg.appLanguage)
    }

    private fun loadRomFolders(): List<String> {
        val raw = prefs.getString("rom_folder_uris_json", null)
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull()
            if (parsed != null) {
                return parsed.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            }
        }
        val legacy = prefs.getStringSet("rom_folder_uris", null)
        if (!legacy.isNullOrEmpty()) {
            val migrated = legacy.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            saveRomFolders(migrated)
            return migrated
        }
        return emptyList()
    }

    private fun saveRomFolders(list: List<String>) {
        val clean = list.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        prefs.edit()
            .putString("rom_folder_uris_json", json.encodeToString(clean))
            .putStringSet("rom_folder_uris", HashSet(clean))
            .apply()
    }

    fun getRomFolders(): Set<String> = romFoldersState.value.toSet()
    fun getRomFoldersList(): List<String> = romFoldersState.value

    fun addRomFolder(uriString: String) {
        val trimmed = uriString.trim()
        if (trimmed.isBlank()) return
        val current = romFoldersState.value
        if (trimmed in current) return
        val next = current + trimmed
        saveRomFolders(next)
        romFoldersState.value = next
        romFoldersDirty = true
    }

    fun removeRomFolder(uriString: String) {
        val current = romFoldersState.value
        if (uriString !in current) return
        val next = current.filterNot { it == uriString }
        saveRomFolders(next)
        romFoldersState.value = next
        romFoldersDirty = true
    }

    fun getCachedRoms(): List<RomEntry> {
        if (!::prefs.isInitialized) return emptyList()
        synchronized(romCacheLock) {
            val raw = prefs.getString("cached_roms_json", null) ?: return emptyList()
            return runCatching { json.decodeFromString<List<RomEntry>>(raw) }.getOrDefault(emptyList())
        }
    }

    fun saveCachedRoms(roms: List<RomEntry>) {
        if (!::prefs.isInitialized) return
        synchronized(romCacheLock) {
            prefs.edit().putString("cached_roms_json", json.encodeToString(roms)).apply()
            _cachedRomsFlow.value = roms
        }
    }

    fun pruneMissingCachedRoms(context: Context): List<RomEntry> {
        if (!::prefs.isInitialized) return emptyList()
        val cached = getCachedRoms()
        val meta = getSgwInstalledMeta()
        val existingRoms = cached.filter { doesRomExistOnDisk(context, it.uriString) }
        if (existingRoms.size != cached.size) {
            saveCachedRoms(existingRoms)
        }
        val existingUris = existingRoms.mapTo(HashSet(existingRoms.size)) { it.uriString }
        val staleMetaKeys = meta.keys.filter { key ->
            key !in existingUris && !doesRomExistOnDisk(context, key)
        }
        if (staleMetaKeys.isNotEmpty()) {
            val cleaned = meta.toMutableMap()
            staleMetaKeys.forEach { cleaned.remove(it) }
            saveSgwInstalledMetaMap(cleaned)
        }
        return existingRoms
    }

    private fun doesRomExistOnDisk(context: Context, uriStr: String): Boolean {
        if (uriStr.isBlank()) return false
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return false
        val scheme = uri.scheme
        if (scheme == null || scheme == "file") {
            val path = uri.path ?: uriStr
            val f = File(path)
            return f.exists() && f.isFile && f.length() > 0L
        }
        val docExists = runCatching {
            DocumentFile.fromSingleUri(context, uri)?.let { it.exists() && it.isFile }
        }.getOrNull()
        if (docExists == true) return true
        val fdExists = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize > 0L } ?: false
        }.getOrDefault(false)
        if (fdExists) return true
        if (scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
            if (docId != null && docId.startsWith("primary:")) {
                val rel = docId.removePrefix("primary:").trimStart('/')
                val f = File("/storage/emulated/0", rel)
                return f.exists() && f.isFile && f.length() > 0L
            }
        }
        return false
    }

    fun getCachedRaGameIds(): MutableMap<String, Int> {
        val raw = prefs.getString("ra_hash_gameid_cache_v1", null) ?: return mutableMapOf()
        return runCatching { json.decodeFromString<Map<String, Int>>(raw).toMutableMap() }.getOrDefault(mutableMapOf())
    }

    fun saveCachedRaGameIds(map: Map<String, Int>) {
        prefs.edit().putString("ra_hash_gameid_cache_v1", json.encodeToString(map)).apply()
    }

    fun getCheatsForRom(romKey: String): List<CheatItem> {
        val raw = prefs.getString("cheats_$romKey", null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<CheatItem>>(raw) }.getOrDefault(emptyList())
    }

    fun saveCheatsForRom(romKey: String, cheats: List<CheatItem>) {
        prefs.edit().putString("cheats_$romKey", json.encodeToString(cheats)).apply()
    }

    fun getRomFilter(): RomFilter {
        val name = prefs.getString("rom_filter", RomFilter.ALL.name) ?: RomFilter.ALL.name
        return runCatching { RomFilter.valueOf(name) }.getOrDefault(RomFilter.ALL)
    }

    fun setRomFilter(filter: RomFilter) {
        prefs.edit().putString("rom_filter", filter.name).apply()
    }

    fun getRomSortMode(): RomSortMode {
        val name = prefs.getString("rom_sort_mode", RomSortMode.TITLE.name) ?: RomSortMode.TITLE.name
        return runCatching { RomSortMode.valueOf(name) }.getOrDefault(RomSortMode.TITLE)
    }

    fun setRomSortMode(mode: RomSortMode) {
        prefs.edit().putString("rom_sort_mode", mode.name).apply()
    }

    fun getRomViewMode(): RomViewMode {
        val name = prefs.getString("rom_view_mode", RomViewMode.LIST.name) ?: RomViewMode.LIST.name
        return runCatching { RomViewMode.valueOf(name) }.getOrDefault(RomViewMode.LIST)
    }

    fun setRomViewMode(mode: RomViewMode) {
        prefs.edit().putString("rom_view_mode", mode.name).apply()
    }

    private fun keyMapPrefKey(action: PhysicalAction, player: Int): String =
        if (player <= 1) "key_map_${action.name}" else "key_map_p2_${action.name}"

    fun getKeyCodeForAction(action: PhysicalAction, player: Int = 1): Int =
        if (player <= 1) {
            prefs.getInt(keyMapPrefKey(action, 1), action.defaultKeyCode)
        } else {
            prefs.getInt(keyMapPrefKey(action, 2), action.defaultKeyCode)
        }

    fun setKeyCodeForAction(action: PhysicalAction, keyCode: Int, player: Int = 1) {
        prefs.edit().putInt(keyMapPrefKey(action, player), keyCode).apply()
    }

    fun clearKeyCodeForAction(action: PhysicalAction, player: Int = 1) {
        prefs.edit().putInt(keyMapPrefKey(action, player), 0).apply()
    }

    fun clearAllKeyMappings(player: Int = 1) {
        val edit = prefs.edit()
        PhysicalAction.entries.forEach { edit.putInt(keyMapPrefKey(it, player), 0) }
        edit.apply()
    }

    fun resetKeyMappings(player: Int = 1) {
        val edit = prefs.edit()
        PhysicalAction.entries.forEach { edit.remove(keyMapPrefKey(it, player)) }
        edit.apply()
    }

    fun swapPlayerKeyMappings() {
        val edit = prefs.edit()
        PhysicalAction.entries.forEach { act ->
            val p1 = getKeyCodeForAction(act, 1)
            val p2 = getKeyCodeForAction(act, 2)
            edit.putInt(keyMapPrefKey(act, 1), p2)
            edit.putInt(keyMapPrefKey(act, 2), p1)
        }
        edit.apply()
    }

    fun setActiveVirtualPort(port: Int) {
        val clamped = port.coerceIn(1, 2)
        activeVirtualPortState.intValue = clamped
        prefs.edit().putInt("active_virtual_port", clamped).apply()
    }

    private fun loadGamepadPortMap(): Map<String, Int> {
        val raw = prefs.getString("gamepad_port_map_json", null) ?: return emptyMap()
        return runCatching { json.decodeFromString<Map<String, Int>>(raw) }.getOrDefault(emptyMap())
    }

    fun setGamepadPortAssignment(deviceKey: String, port: Int) {
        if (deviceKey.isBlank()) return
        val next = gamepadPortMapState.value.toMutableMap()
        next[deviceKey] = port.coerceIn(1, 2)
        gamepadPortMapState.value = next
        prefs.edit().putString("gamepad_port_map_json", json.encodeToString(next)).apply()
    }

    fun resolveGamepadPort(deviceKey: String, controllerNumber: Int, indexFallback: Int): Int {
        gamepadPortMapState.value[deviceKey]?.let { return it.coerceIn(1, 2) }
        if (controllerNumber >= 2) return 2
        return if (indexFallback >= 1) 2 else 1
    }

    fun swapPlayerGamepadAssignments(deviceKeys: List<String>) {
        val next = gamepadPortMapState.value.toMutableMap()
        deviceKeys.forEachIndexed { idx, key ->
            val cur = resolveGamepadPort(key, idx + 1, idx)
            next[key] = if (cur == 1) 2 else 1
        }
        gamepadPortMapState.value = next
        prefs.edit().putString("gamepad_port_map_json", json.encodeToString(next)).apply()
        swapPlayerKeyMappings()
    }

    fun setRewindSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 4.0f)
        updateCoreConfig { it.copy(rewindSpeed = clamped) }
    }

    fun normalizeFastForwardMultiplier(mult: Float): Float = when {
        mult.isNaN() -> 3.0f
        mult <= 0.01f || mult >= 10.0f -> 16.0f
        mult < 0.75f -> 0.5f
        else -> mult.coerceIn(1.0f, 6.0f)
    }

    fun setFastForwardMultiplier(mult: Float) {
        val normalized = normalizeFastForwardMultiplier(mult)
        updateCoreConfig { it.copy(fastForwardMultiplier = normalized) }
    }

    fun setSgwDirectPlayEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("sgw_direct_play_enabled", enabled).apply()
        updateCoreConfig { it.copy(sgwDirectPlayEnabled = enabled) }
    }

    fun getHiddenPauseTiles(): Set<String> = prefs.getStringSet("pause_menu_hidden_tiles", emptySet()) ?: emptySet()
    fun setHiddenPauseTiles(keys: Set<String>) {
        prefs.edit().putStringSet("pause_menu_hidden_tiles", keys).apply()
    }
    fun getActiveQuickSlot(): Int = prefs.getInt("active_quick_slot", 1).coerceIn(1, 10)
    fun setActiveQuickSlot(slot: Int) {
        prefs.edit().putInt("active_quick_slot", slot.coerceIn(1, 10)).apply()
    }

    fun getRaUsername(): String = prefs.getString("ra_username", "") ?: ""
    fun getRaToken(): String = prefs.getString("ra_token", "") ?: ""
    fun isRaEnabled(): Boolean = prefs.getBoolean("ra_enabled", true)
    fun isRaHardcore(): Boolean = prefs.getBoolean("ra_hardcore", false)
    fun isRaRichPresence(): Boolean = prefs.getBoolean("ra_rich_presence", true)
    fun isRaEncore(): Boolean = prefs.getBoolean("ra_encore", false)
    fun isRaUnofficial(): Boolean = prefs.getBoolean("ra_unofficial", false)
    fun isRaNotifications(): Boolean = prefs.getBoolean("ra_notifications", true)
    fun isRaOfflineSoftcore(): Boolean = prefs.getBoolean("ra_offline_softcore", true)
    fun isRaChallengeIndicators(): Boolean = prefs.getBoolean("ra_challenge_indicators", true)
    fun isRaProgressIndicators(): Boolean = prefs.getBoolean("ra_progress_indicators", true)
    fun isRaLeaderboardIndicators(): Boolean = prefs.getBoolean("ra_leaderboard_indicators", true)
    fun isLeaderboardPopupsEnabled(): Boolean = isRaLeaderboardIndicators()
    fun getRaNotifPosition(): String = prefs.getString("ra_notif_position", "top") ?: "top"
    fun getRaNotifStyle(): String = prefs.getString("ra_notif_style", "detailed") ?: "detailed"
    fun getRaNotifSound(): String = prefs.getString("ra_notif_sound", "chime") ?: "chime"
    fun getRaPendingQueueCount(): Int {
        val raw = getRaPendingQueueJson()
        return runCatching { org.json.JSONArray(raw).length() }.getOrDefault(0)
    }
    fun getRaPoints(): Int = prefs.getInt("ra_points", 0)
    fun getRaSoftcorePoints(): Int = prefs.getInt("ra_softcore_points", 0)
    fun getRaRank(): Int = prefs.getInt("ra_rank", 0)
    fun getRaMotto(): String = prefs.getString("ra_motto", "") ?: ""

    fun setRaCredentials(username: String, token: String) {
        prefs.edit().putString("ra_username", username).putString("ra_token", token).apply()
    }
    fun setRaProfileStats(points: Int, softcorePoints: Int, rank: Int, motto: String) {
        prefs.edit()
            .putInt("ra_points", points)
            .putInt("ra_softcore_points", softcorePoints)
            .putInt("ra_rank", rank)
            .putString("ra_motto", motto)
            .apply()
    }
    fun setRaEnabled(v: Boolean) { prefs.edit().putBoolean("ra_enabled", v).apply() }
    fun setRaHardcore(v: Boolean) {
        raHardcoreState.value = v
        prefs.edit().putBoolean("ra_hardcore", v).apply()
    }
    fun setRaRichPresence(v: Boolean) { prefs.edit().putBoolean("ra_rich_presence", v).apply() }
    fun setRaEncore(v: Boolean) { prefs.edit().putBoolean("ra_encore", v).apply() }
    fun setRaUnofficial(v: Boolean) { prefs.edit().putBoolean("ra_unofficial", v).apply() }
    fun setRaNotifications(v: Boolean) { prefs.edit().putBoolean("ra_notifications", v).apply() }
    fun setRaOfflineSoftcore(v: Boolean) { prefs.edit().putBoolean("ra_offline_softcore", v).apply() }
    fun setRaChallengeIndicators(v: Boolean) { prefs.edit().putBoolean("ra_challenge_indicators", v).apply() }
    fun setRaProgressIndicators(v: Boolean) { prefs.edit().putBoolean("ra_progress_indicators", v).apply() }
    fun setRaLeaderboardIndicators(v: Boolean) { prefs.edit().putBoolean("ra_leaderboard_indicators", v).apply() }
    fun setLeaderboardPopupsEnabled(v: Boolean) { setRaLeaderboardIndicators(v) }
    fun setRaNotifPosition(v: String) { prefs.edit().putString("ra_notif_position", v).apply() }
    fun setRaNotifStyle(v: String) { prefs.edit().putString("ra_notif_style", v).apply() }
    fun setRaNotifSound(v: String) { prefs.edit().putString("ra_notif_sound", v).apply() }

    fun getRaPendingQueueJson(): String {
        return try {
            prefs.getString("ra_pending_queue", "[]")?.takeIf { it.isNotBlank() } ?: "[]"
        } catch (_: ClassCastException) {
            val legacy = runCatching { prefs.getStringSet("ra_pending_queue", emptySet()) }.getOrNull().orEmpty()
            val arr = org.json.JSONArray()
            for (item in legacy) {
                val id = item.toIntOrNull() ?: continue
                arr.put(org.json.JSONObject().apply {
                    put("kind", "achievement")
                    put("id", id)
                    put("hardcore", false)
                    put("score", 0)
                    put("hash", "")
                    put("timestamp", System.currentTimeMillis())
                })
            }
            val migrated = arr.toString()
            prefs.edit().remove("ra_pending_queue").putString("ra_pending_queue", migrated).apply()
            migrated
        }
    }

    fun saveRaPendingQueueJson(jsonArrayStr: String) {
        prefs.edit().putString("ra_pending_queue", jsonArrayStr).apply()
    }

    fun clearRaPendingQueue() { prefs.edit().remove("ra_pending_queue").apply() }

    fun clearRaAccount() {
        prefs.edit()
            .remove("ra_username")
            .remove("ra_token")
            .remove("ra_points")
            .remove("ra_softcore_points")
            .remove("ra_rank")
            .remove("ra_motto")
            .apply()
    }

    fun getSkippedUpdateVersion(): String = prefs.getString("skipped_update_version", "") ?: ""
    fun setSkippedUpdateVersion(ver: String) {
        prefs.edit().putString("skipped_update_version", ver).apply()
    }

    fun getSgwInstalledMeta(): Map<String, SgwInstalledMeta> {
        if (!::prefs.isInitialized) return emptyMap()
        synchronized(romCacheLock) {
            val raw = prefs.getString("sgw_installed_meta_v1", null) ?: return emptyMap()
            return runCatching { json.decodeFromString<Map<String, SgwInstalledMeta>>(raw) }.getOrDefault(emptyMap())
        }
    }

    fun putSgwInstalledMeta(meta: SgwInstalledMeta) {
        saveSgwInstalledMeta(meta)
    }

    fun saveSgwInstalledMeta(meta: SgwInstalledMeta) {
        if (!::prefs.isInitialized) return
        synchronized(romCacheLock) {
            val map = getSgwInstalledMeta().toMutableMap()
            map[meta.uriString] = meta
            prefs.edit().putString("sgw_installed_meta_v1", json.encodeToString(map)).apply()
            _sgwInstalledMetaFlow.value = map.toMap()
        }
    }

    fun saveSgwInstalledMetaMap(map: Map<String, SgwInstalledMeta>) {
        if (!::prefs.isInitialized) return
        synchronized(romCacheLock) {
            val copy = map.toMap()
            prefs.edit().putString("sgw_installed_meta_v1", json.encodeToString(copy)).apply()
            _sgwInstalledMetaFlow.value = copy
        }
    }

    fun removeSgwInstalledMeta(uriString: String) {
        if (!::prefs.isInitialized) return
        synchronized(romCacheLock) {
            val map = getSgwInstalledMeta().toMutableMap()
            if (map.remove(uriString) != null) {
                prefs.edit().putString("sgw_installed_meta_v1", json.encodeToString(map)).apply()
                _sgwInstalledMetaFlow.value = map.toMap()
            }
        }
    }

    private fun loadInstalledVulkanDrivers(): List<InstalledVulkanDriver> {
        val raw = prefs.getString("installed_vulkan_drivers", null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<InstalledVulkanDriver>>(raw) }
            .getOrDefault(emptyList())
            .filter { java.io.File(it.soPath).isFile }
    }

    fun getInstalledVulkanDrivers(): List<InstalledVulkanDriver> {
        if (!::prefs.isInitialized) return emptyList()
        return installedVulkanDriversState.value
    }

    fun saveInstalledVulkanDrivers(drivers: List<InstalledVulkanDriver>) {
        installedVulkanDriversState.value = drivers
        prefs.edit().putString("installed_vulkan_drivers", json.encodeToString(drivers)).commit()
    }

    fun getFsrSharpness(): Int = coreConfigState.value.fsrSharpness.coerceIn(0, 100)
    fun getFsrQualityMode(): Int = coreConfigState.value.fsrQualityMode.coerceIn(0, 5)
    fun isFrameGenerationEnabled(): Boolean = coreConfigState.value.frameGenerationEnabled

    fun exportAllPrefsJson(): String = buildString {
        appendLine("{")
        ConsoleSystem.entries.forEach { sys ->
            appendLine("  \"skin_${sys.name.lowercase()}\": \"${getSkinKey(sys)}\",")
        }
        appendLine("  \"coreConfig\": ${json.encodeToString(coreConfigState.value)}")
        append("}")
    }
}
