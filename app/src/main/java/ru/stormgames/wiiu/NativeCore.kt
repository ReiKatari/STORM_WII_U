package ru.stormgames.wiiu

data class RomInfo(
    val platform: Int,
    val title: String,
    val gameCode: String,
    val maker: String,
    val region: String,
    val crc32: Long,
    val md5: String,
    val romSize: Long,
    val hwFlags: Int,
    val activeCore: String,
    val titleVersion: Int = 0,
    val titleId: Long = 0L,
    val formatType: Int = 0,
) {
    val hasBattery: Boolean get() = (hwFlags and NativeCore.HW_BATTERY) != 0
    val hasGamepadDrc: Boolean get() = (hwFlags and NativeCore.HW_GAMEPAD_DRC) != 0
    val hasGyroAccel: Boolean get() = (hwFlags and NativeCore.HW_GYRO_ACCEL) != 0
    val hasTouchscreen: Boolean get() = (hwFlags and NativeCore.HW_TOUCHSCREEN) != 0
    val hasWupPro: Boolean get() = (hwFlags and NativeCore.HW_WUP_PRO) != 0
    val hasWiimote: Boolean get() = (hwFlags and NativeCore.HW_WIIMOTE) != 0
    val hasPalTiming: Boolean get() = (hwFlags and NativeCore.HW_PAL_TIMING) != 0
}

object NativeCore {
    init {
        System.loadLibrary("storm_wii_u_core")
    }

    // Wii U VPAD / GamePad Key bitmask (matches storm_wii_u_core.h)
    const val KEY_A = 1 shl 0
    const val KEY_B = 1 shl 1
    const val KEY_X = 1 shl 2
    const val KEY_Y = 1 shl 3
    const val KEY_L = 1 shl 4
    const val KEY_R = 1 shl 5
    const val KEY_ZL = 1 shl 6
    const val KEY_ZR = 1 shl 7
    const val KEY_PLUS = 1 shl 8
    const val KEY_MINUS = 1 shl 9
    const val KEY_HOME = 1 shl 10
    const val KEY_UP = 1 shl 11
    const val KEY_DOWN = 1 shl 12
    const val KEY_LEFT = 1 shl 13
    const val KEY_RIGHT = 1 shl 14
    const val KEY_L3 = 1 shl 15
    const val KEY_R3 = 1 shl 16
    const val KEY_TV = 1 shl 17
    const val KEY_MIC = 1 shl 18
    const val KEY_POWER = 1 shl 19

    // Aliases for shared HUD / layout code
    const val KEY_START = KEY_PLUS
    const val KEY_SELECT = KEY_MINUS

    // Wii U Platform IDs
    const val PLATFORM_NONE = 0
    const val PLATFORM_WII_U = 1
    const val PLATFORM_WII_U_ESHOP = 2
    const val PLATFORM_WII_U_HOMEBREW = 3

    // Wii U Screen dimensions
    const val DRC_WIDTH = 854
    const val DRC_HEIGHT = 480

    // TV Internal Resolutions
    const val TV_RES_720P = 0
    const val TV_RES_1080P = 1
    const val TV_RES_1440P = 2

    // Wii U Display Modes (1-Window modes on Android)
    const val DISPLAY_TV_ONLY = 0
    const val DISPLAY_DRC_ONLY = 1
    const val DISPLAY_PIP = 2
    const val DISPLAY_SPLIT = 3
    const val DISPLAY_DUAL_WINDOW = 4
    const val DISPLAY_MODE_TV_ONLY = DISPLAY_TV_ONLY
    const val DISPLAY_MODE_DRC_ONLY = DISPLAY_DRC_ONLY
    const val DISPLAY_MODE_PIP = DISPLAY_PIP
    const val DISPLAY_MODE_SPLIT = DISPLAY_SPLIT

    // Internal engine routing (reported publicly as STORM CORE)
    const val CORE_AUTO = 0
    const val CORE_CEMU = 1

    // Region timing override
    const val REGION_AUTO = 0
    const val REGION_USA = 1
    const val REGION_EUR = 2
    const val REGION_JPN = 3

    // Pixel formats
    const val PIXEL_FORMAT_RGBA8888 = 0
    const val PIXEL_FORMAT_BGRA8888 = 1

    // Color correction modes
    const val CC_DISABLED = 0
    const val CC_CORRECT_CURVES = 1
    const val CC_MODERN_BALANCED = 2
    const val CC_MODERN_BOOST = 3
    const val CC_REDUCE_CONTRAST = 4
    const val CC_LOW_CONTRAST = 5
    const val CC_MODERN_ACCURATE = 6

    // Video filter / GLES3 display modes
    const val FILTER_NEAREST = 0
    const val FILTER_BILINEAR = 1
    const val FILTER_LCD_GRID = 2
    const val FILTER_RGB_SUBPIXEL = 3
    const val FILTER_XBRZ_LITE = 4
    const val FILTER_CRT_SCANLINES = 5
    const val FILTER_SHARP_BILINEAR = 6
    const val FILTER_FSR1 = 7
    const val FILTER_FSR3 = 8

    // AMD FSR 3.1 6-tier quality presets (Super Quality 80% default)
    const val FSR31_OFF = 0
    const val FSR31_ULTRA_PERF = 1
    const val FSR31_PERFORMANCE = 2
    const val FSR31_BALANCED = 3
    const val FSR31_QUALITY = 4
    const val FSR31_SUPER_QUALITY = 5
    const val FSR31_NATIVE_AA = 6

    // Legacy FSR quality IDs for shader gallery compat
    const val FSR_QUALITY_NATIVE = 0
    const val FSR_QUALITY_SUPER_QUALITY = 1
    const val FSR_QUALITY_ULTRA = 1
    const val FSR_QUALITY_QUALITY = 2
    const val FSR_QUALITY_BALANCED = 3
    const val FSR_QUALITY_PERFORMANCE = 4
    const val FSR_QUALITY_ULTRA_PERFORMANCE = 5

    // Audio highpass & interp
    const val HIGHPASS_OFF = 0
    const val HIGHPASS_ACCURATE = 1
    const val HIGHPASS_REMOVE_DC = 2

    const val INTERP_NEAREST = 0
    const val INTERP_LINEAR = 1
    const val INTERP_HERMITE = 2

    // Hardware capability flags
    const val HW_BATTERY = 1 shl 0
    const val HW_GAMEPAD_DRC = 1 shl 1
    const val HW_GYRO_ACCEL = 1 shl 2
    const val HW_TOUCHSCREEN = 1 shl 3
    const val HW_WUP_PRO = 1 shl 4
    const val HW_WIIMOTE = 1 shl 5
    const val HW_PAL_TIMING = 1 shl 6

    // Memory regions
    const val MEM_SYSTEM_RAM = 0
    const val MEM_SAVE_RAM = 1
    const val MEM_CART_ROM = 2
    const val MEM_SYSTEM_BUS = 3

    // Upscaling & RAM search
    const val UPSCALE_NONE = 0
    const val UPSCALE_XBRZ = 1
    const val UPSCALE_SCALE_EPX = 2
    const val UPSCALE_MMPX = 3
    const val UPSCALE_LCD_HD = 4
    const val UPSCALE_CRT_HD = 5

    const val SEARCH_EQ = 0
    const val SEARCH_NEQ = 1
    const val SEARCH_GT = 2
    const val SEARCH_LT = 3
    const val SEARCH_CHANGED = 4
    const val SEARCH_UNCHANGED = 5
    const val SEARCH_INCREASED = 6
    const val SEARCH_DECREASED = 7

    const val DEPTH_3D_OFF = 0
    const val DEPTH_3D_GYRO_PARALLAX = 1
    const val DEPTH_3D_ANAGLYPH = 2
    const val DEPTH_3D_SBS_XR = 3

    // Device Optimization & 5-profile STORM COMPILER
    const val CORE_BRAND_NAME = "STORM CORE"
    const val COMPILER_BRAND_NAME = "STORM COMPILER"

    const val OPT_LITE = 0
    const val OPT_BALANCED = 1
    const val OPT_PERFORMANCE = 2
    const val OPT_HIGH_ACCURACY = 3

    const val COMPILER_LOW_LATENCY = 0
    const val COMPILER_BALANCED = 1
    const val COMPILER_PERFORMANCE = 2
    const val COMPILER_MAXIMUM = 3
    const val COMPILER_ACCURACY = 4
    const val COMPILER_AUTO = 5

    // RetroAchievements Hardcore Compliance & Live Runtime
    const val RA_EVT_ACH_TRIGGERED = 1
    const val RA_EVT_ACH_PRIMED = 2
    const val RA_EVT_ACH_UNPRIMED = 3
    const val RA_EVT_ACH_MEASURED = 4
    const val RA_EVT_LBOARD_STARTED = 5
    const val RA_EVT_LBOARD_UPDATED = 6
    const val RA_EVT_LBOARD_CANCELED = 7
    const val RA_EVT_LBOARD_TRIGGERED = 8
    const val RA_EVT_ACH_RESET = 9
    const val STORM_ERR_HARDCORE_BLOCKED = -10

    // Netplay (4 modes)
    const val NETPLAY_MODE_NONE = 0
    const val NETPLAY_MODE_LOCAL = 1
    const val NETPLAY_MODE_LAN_HOST = 2
    const val NETPLAY_MODE_LAN_CLIENT = 3
    const val NETPLAY_MODE_INTERNET_HOST = 4
    const val NETPLAY_MODE_INTERNET_CLIENT = 5
    const val NETPLAY_MODE_LOCAL_NET_HOST = 6
    const val NETPLAY_MODE_LOCAL_NET_CLIENT = 7

    fun parseRomInfo(raw: String?): RomInfo? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split('\t')
        if (parts.size < 10) return null
        return RomInfo(
            platform = parts[0].toIntOrNull() ?: PLATFORM_NONE,
            title = parts[1],
            gameCode = parts[2],
            maker = parts[3],
            region = parts[4],
            crc32 = parts[5].toLongOrNull() ?: 0L,
            md5 = parts[6],
            romSize = parts[7].toLongOrNull() ?: 0L,
            hwFlags = parts[8].toIntOrNull() ?: 0,
            activeCore = parts[9],
            titleVersion = parts.getOrNull(10)?.toIntOrNull() ?: 0,
            titleId = parts.getOrNull(11)?.toLongOrNull() ?: 0L,
            formatType = parts.getOrNull(12)?.toIntOrNull() ?: 0,
        )
    }

    fun inspectRomFile(path: String): RomInfo? = parseRomInfo(nativeInspectRomFile(path))
    fun inspectRomBuffer(data: ByteArray, virtualName: String): RomInfo? = parseRomInfo(nativeInspectRomBuffer(data, virtualName))
    fun getRomInfo(handle: Long): RomInfo? = parseRomInfo(nativeGetRomInfo(handle))
    fun nativeApplyPatchFile(@Suppress("UNUSED_PARAMETER") handle: Long, @Suppress("UNUSED_PARAMETER") path: String): Int = 0

    @JvmStatic external fun nativeVersion(): String
    @JvmStatic external fun nativeCreate(): Long
    @JvmStatic external fun nativeDestroy(handle: Long)
    @JvmStatic external fun nativeReset(handle: Long)
    @JvmStatic external fun nativeLoadRomFile(handle: Long, path: String): Int
    @JvmStatic external fun nativeLoadRomBuffer(handle: Long, data: ByteArray, virtualName: String): Int
    @JvmStatic external fun nativeUnloadRom(handle: Long)
    @JvmStatic external fun nativeInspectRomFile(path: String): String?
    @JvmStatic external fun nativeInspectRomBuffer(data: ByteArray, virtualName: String): String?
    @JvmStatic external fun nativeGetRomInfo(handle: Long): String?
    @JvmStatic external fun nativeSetSystemPaths(handle: Long, mlcPath: String, keysPath: String, fontsDir: String): Int
    @JvmStatic external fun nativePreinitSystemPaths(mlcPath: String, keysPath: String, fontsDir: String): Int

    @JvmStatic external fun nativeSetConfig(
        handle: Long,
        compilerMode: Int,
        regionMode: Int,
        tvResolutionMode: Int,
        displayMode: Int,
        fsr31QualityTier: Int,
        asyncShaderCompile: Boolean,
        colorCorrectionMode: Int,
        videoFilter: Int,
        audioHighpassMode: Int,
        audioInterpMode: Int,
        masterVolume: Float,
        rewindEnabled: Boolean,
        rewindBufferMb: Int,
        rewindInterval: Int,
        dynamicRateControl: Boolean,
        drcMaxSkew: Float,
        optimizationProfile: Int,
    ): Int

    @JvmStatic external fun nativeSetKeys(handle: Long, mask: Int)
    @JvmStatic external fun nativeSetPlayerKeys(handle: Long, player: Int, mask: Int)
    @JvmStatic external fun nativeSetPlayerInput(handle: Long, player: Int, mask: Int, lx: Float, ly: Float, rx: Float, ry: Float)
    @JvmStatic external fun nativeSetVpadInput(
        handle: Long,
        buttonsMask: Int,
        lx: Float,
        ly: Float,
        rx: Float,
        ry: Float,
        touchXNorm: Float,
        touchYNorm: Float,
        touchDown: Boolean,
        gyroX: Float,
        gyroY: Float,
        gyroZ: Float,
        accelX: Float,
        accelY: Float,
        accelZ: Float,
    )
    @JvmStatic external fun nativeSetDrcSwap(handle: Long, showDrcOnTv: Boolean)

    @JvmStatic external fun nativeRunFrame(handle: Long): Int
    @JvmStatic external fun nativeSetFastForward(handle: Long, mult: Float)
    @JvmStatic external fun nativeGetVideoInfo(handle: Long, outWH: IntArray): Float
    @JvmStatic external fun nativeCopyFrame(handle: Long, dstPixels: IntArray, dstStridePx: Int, pixelFormat: Int): Int
    @JvmStatic external fun nativeCopyDrcFrame(handle: Long, dstPixels: IntArray, dstStridePx: Int, pixelFormat: Int): Int
    @JvmStatic external fun nativeRewindStep(handle: Long): Int
    @JvmStatic external fun nativeRewindStepSpeed(handle: Long, speedMult: Float): Int
    @JvmStatic external fun nativeRewindAvailableFrames(handle: Long): Int

    @JvmStatic external fun nativeSaveStateFile(handle: Long, path: String): Int
    @JvmStatic external fun nativeLoadStateFile(handle: Long, path: String): Int
    @JvmStatic external fun nativeSaveSramFile(handle: Long, path: String): Int
    @JvmStatic external fun nativeLoadSramFile(handle: Long, path: String): Int
    @JvmStatic external fun nativeIsSramDirty(handle: Long): Boolean

    @JvmStatic external fun nativeCheatsClear(handle: Long)
    @JvmStatic external fun nativeCheatAdd(handle: Long, name: String, code: String, enabled: Boolean): Int
    @JvmStatic external fun nativeReadMemory(handle: Long, region: Int, addr: Int, dst: ByteArray): Int
    @JvmStatic external fun nativeWriteMemory(handle: Long, region: Int, addr: Int, value: Int, sizeBytes: Int): Int
    @JvmStatic external fun nativeMemSearchReset(handle: Long, region: Int, valueSize: Int): Int
    @JvmStatic external fun nativeMemSearchFilter(handle: Long, cmpOp: Int, targetValue: Int): Int
    @JvmStatic external fun nativeMemSearchGetResults(handle: Long, outAddrs: IntArray, outVals: IntArray): Int
    @JvmStatic external fun nativeComputeRaHash(path: String, platform: Int): String?
    @JvmStatic external fun nativeComputeRaHashBuffer(data: ByteArray, platform: Int): String?

    @JvmStatic external fun nativeAudioStart(handle: Long): Boolean
    @JvmStatic external fun nativeAudioStop()
    @JvmStatic external fun nativeAudioPause(paused: Boolean)
    @JvmStatic external fun nativeSetRewindActive(handle: Long, active: Boolean)
    @JvmStatic external fun nativeFlushRewindAudio(handle: Long)
    @JvmStatic external fun nativeSetAudioLatencyMs(handle: Long, latencyMs: Int)
    @JvmStatic external fun nativeSetAudioStereoPanorama(handle: Long, level: Int)
    @JvmStatic external fun nativeSetRunAheadFrames(handle: Long, frames: Int)

    @JvmStatic external fun nativeSetUpscale(handle: Long, scale: Int, mode: Int)
    @JvmStatic external fun nativeSetPerformance(handle: Long, cpuOverclockPct: Int, frameSkip: Int)
    @JvmStatic external fun nativeIsLibrashaderAvailable(): Boolean
    @JvmStatic external fun nativeGetLibrashaderStatus(): String
    @JvmStatic external fun nativeSetRetroArchShader(presetPath: String)
    @JvmStatic external fun nativeRenderSlangPresetPreview(
        srcArgb: IntArray,
        srcW: Int,
        srcH: Int,
        presetPath: String,
        dstArgb: IntArray,
        dstW: Int,
        dstH: Int,
        colorCorrectionMode: Int,
    ): Boolean
    @JvmStatic external fun nativeReleaseSlangPreviewer()
    @JvmStatic external fun nativeSetCacheDir(cacheDir: String)
    @JvmStatic external fun nativeSetEmulationThreadTuning(pinBigCores: Boolean, adpfEnabled: Boolean)

    @JvmStatic external fun nativeGlesInit(shaderSource: String): Boolean
    @JvmStatic external fun nativeGlesResize(width: Int, height: Int)
    @JvmStatic external fun nativeGlesSetRotation(rotDeg: Int)
    @JvmStatic external fun nativeGlesRender(
        handle: Long, vpX: Int, vpY: Int, vpW: Int, vpH: Int,
        displayMode: Int, ghosting: Float, ccStrength: Float, isGrayscale: Boolean, integerScaling: Boolean,
    )
    @JvmStatic external fun nativeGlesDestroy()

    @JvmStatic external fun nativeIsVulkanSupported(): Boolean
    @JvmStatic external fun nativeGetVulkanDeviceName(): String
    @JvmStatic external fun nativeGetVulkanInfo(): String
    @JvmStatic external fun nativeGetVulkanInfoWithDriver(customDriverPath: String, nativeLibDir: String, tmpDir: String): String
    @JvmStatic external fun nativeVkInit(surface: android.view.Surface, customDriverPath: String, nativeLibDir: String = "", tmpDir: String = ""): Boolean
    @JvmStatic external fun nativeVkResize(width: Int, height: Int)
    @JvmStatic external fun nativeVkRender(
        handle: Long, vpX: Int, vpY: Int, vpW: Int, vpH: Int,
        displayMode: Int, rotDeg: Int, ghosting: Float, ccStrength: Float, isGrayscale: Boolean, integerScaling: Boolean,
    ): Boolean
    @JvmStatic external fun nativeVkDestroy()
    @JvmStatic external fun nativeGetGlesVersion(): String

    @JvmStatic external fun nativeSetPostProcess(fsrMode: Int, rcasSharpness: Float, fsrQuality: Int, frameGenEnabled: Boolean)
    @JvmStatic external fun nativeSetFrameGenAlpha(alpha: Float)
    @JvmStatic external fun nativeSetDepth3d(mode: Int, strength: Float)
    @JvmStatic external fun nativeSetDepth3dTilt(tiltX: Float, tiltY: Float)

    // RetroAchievements
    @JvmStatic external fun setHardcoreMode(ctx: Long, enabled: Boolean): Int
    @JvmStatic external fun isHardcoreMode(ctx: Long): Boolean
    @JvmStatic external fun raReset(ctx: Long)
    @JvmStatic external fun raClearAll(ctx: Long)
    @JvmStatic external fun raActivateAchievement(ctx: Long, id: Int, memAddr: String): Int
    @JvmStatic external fun raDeactivateAchievement(ctx: Long, id: Int)
    @JvmStatic external fun raActivateLeaderboard(ctx: Long, id: Int, memAddr: String, format: String): Int
    @JvmStatic external fun raDeactivateLeaderboard(ctx: Long, id: Int)
    @JvmStatic external fun raActivateRichPresence(ctx: Long, script: String): Int
    @JvmStatic external fun raPollEvent(ctx: Long): String?
    @JvmStatic external fun raGetRichPresence(ctx: Long): String?
    @JvmStatic external fun raGetAchievementMeasured(ctx: Long, id: Int): Long
    @JvmStatic external fun raGetAchievementState(ctx: Long, id: Int): Int
    @JvmStatic external fun raSerializeProgress(ctx: Long): ByteArray?
    @JvmStatic external fun raDeserializeProgress(ctx: Long, data: ByteArray): Int
    @JvmStatic external fun raBuildLoginRequest(username: String, password: String, apiToken: String): Array<String>?
    @JvmStatic external fun raBuildStartSessionRequest(username: String, apiToken: String, gameId: Int, gameHash: String, hardcore: Boolean): Array<String>?
    @JvmStatic external fun raBuildAwardRequest(username: String, apiToken: String, achievementId: Int, hardcore: Boolean, gameHash: String): Array<String>?
    @JvmStatic external fun raBuildLboardRequest(username: String, apiToken: String, lboardId: Int, score: Int, gameHash: String): Array<String>?
    @JvmStatic external fun raBuildPingRequest(username: String, apiToken: String, gameId: Int, richPresence: String, gameHash: String, hardcore: Boolean): Array<String>?
    @JvmStatic external fun raGetLoadedRomHash(ctx: Long): String?

    // Unified 4-Mode Netplay
    @JvmStatic external fun nativeNetplayStartLocal(handle: Long, gameTitle: String): Int
    @JvmStatic external fun nativeNetplayStartLanHost(handle: Long, gameTitle: String, roomName: String, tcpPort: Int): Int
    @JvmStatic external fun nativeNetplayStartLanClient(handle: Long, hostIp: String, tcpPort: Int): Int
    @JvmStatic external fun nativeNetplayStartInternet(handle: Long, mode: Int, roomCode: String, playerSlot: Int, gameTitle: String): Int
    @JvmStatic external fun nativeNetplayDiscoverLan(timeoutMs: Int): Array<String>?
    @JvmStatic external fun nativeNetplayPushRelayPacket(handle: Long, frame: Int, channel: Int, playerSlot: Int, flags: Int, payload: ByteArray?): Int
    @JvmStatic external fun nativeNetplayGetStatus(handle: Long): String?
    @JvmStatic external fun nativeNetplayStop(handle: Long)

    // STORM DRC Bridge Companion Client (Mobile 2nd Screen -> PC Host)
    @JvmStatic external fun nativeDrcClientCreate(): Long
    @JvmStatic external fun nativeDrcClientDestroy(client: Long)
    @JvmStatic external fun nativeDrcClientDiscover(timeoutMs: Int, discoveryPort: Int): Array<String>?
    @JvmStatic external fun nativeDrcClientConnectTcp(client: Long, hostIp: String, port: Int): Int
    @JvmStatic external fun nativeDrcClientDisconnect(client: Long)
    @JvmStatic external fun nativeDrcClientIsConnected(client: Long): Boolean
    @JvmStatic external fun nativeDrcClientPushRelayBytes(client: Long, bytes: ByteArray): Int
    @JvmStatic external fun nativeDrcClientPoll(client: Long, timeoutMs: Int)
    @JvmStatic external fun nativeDrcClientSendInput(
        client: Long, tx: Float, ty: Float, tdown: Boolean, buttons: Int,
        lx: Float, ly: Float, rx: Float, ry: Float,
    ): Int
    @JvmStatic external fun nativeDrcClientSendGyroAccel(
        client: Long, gx: Float, gy: Float, gz: Float, ax: Float, ay: Float, az: Float,
    ): Int
    @JvmStatic external fun nativeDrcClientCopyFrame(client: Long, dstRgba854x480: IntArray): Long
    @JvmStatic external fun nativeDrcClientPopAudio(client: Long, dstPcm: ShortArray, maxFrames: Int): Int

    data class NetplayStatusInfo(
        val mode: Int = NETPLAY_MODE_NONE,
        val active: Boolean = false,
        val connected: Boolean = false,
        val playerSlot: Int = 0,
        val playerCount: Int = 1,
        val pingMs: Int = 0,
        val txPackets: Long = 0L,
        val rxPackets: Long = 0L,
        val roomCode: String = "",
        val statusText: String = "",
    )

    data class NetplayLanRoomInfo(
        val hostIp: String,
        val port: Int,
        val roomName: String,
        val emulator: String,
        val gameTitle: String,
        val playerCount: Int,
    )

    data class DrcHostInfo(
        val ip: String,
        val streamPort: Int,
        val hostName: String,
    )

    fun parseNetplayStatus(raw: String?): NetplayStatusInfo {
        if (raw.isNullOrBlank()) return NetplayStatusInfo()
        val p = raw.split('|')
        if (p.size < 10) return NetplayStatusInfo(statusText = raw)
        return NetplayStatusInfo(
            mode = p[0].toIntOrNull() ?: NETPLAY_MODE_NONE,
            active = (p[1].toIntOrNull() ?: 0) != 0,
            connected = (p[2].toIntOrNull() ?: 0) != 0,
            playerSlot = p[3].toIntOrNull() ?: 0,
            playerCount = p[4].toIntOrNull() ?: 1,
            pingMs = p[5].toIntOrNull() ?: 0,
            txPackets = p[6].toLongOrNull() ?: 0L,
            rxPackets = p[7].toLongOrNull() ?: 0L,
            roomCode = p[8],
            statusText = p[9],
        )
    }

    fun parseNetplayLanRooms(arr: Array<String>?): List<NetplayLanRoomInfo> {
        if (arr == null || arr.isEmpty()) return emptyList()
        return arr.mapNotNull { line ->
            val p = line.split('|')
            if (p.size < 6) return@mapNotNull null
            NetplayLanRoomInfo(
                hostIp = p[0],
                port = p[1].toIntOrNull() ?: 55435,
                roomName = p[2],
                emulator = p[3],
                gameTitle = p[4],
                playerCount = p[5].toIntOrNull() ?: 1,
            )
        }
    }

    fun parseDrcHosts(arr: Array<String>?): List<DrcHostInfo> {
        if (arr == null || arr.isEmpty()) return emptyList()
        return arr.mapNotNull { line ->
            val p = line.split('|')
            if (p.size < 3) return@mapNotNull null
            DrcHostInfo(
                ip = p[0],
                streamPort = p[1].toIntOrNull() ?: 34811,
                hostName = p[2],
            )
        }
    }
}
