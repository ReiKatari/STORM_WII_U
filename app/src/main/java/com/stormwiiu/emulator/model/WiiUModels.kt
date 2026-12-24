package com.stormwiiu.emulator.model

import kotlinx.serialization.Serializable
import ru.stormgames.wiiu.NativeCore

enum class ConsoleSystem(
    val label: String,
    val fullName: String,
    val linkedGroup: String,
) {
    WII_U("Nintendo Wii U", "Nintendo Wii U", "wiiu_family"),
    WII_U_ESHOP("Nintendo Wii U (Shop)", "Nintendo Wii U (Shop)", "wiiu_family"),
    WII_U_HOMEBREW("Nintendo Wii U (Homebrew)", "Nintendo Wii U (Homebrew)", "wiiu_family");

    fun matchesLinkedGroup(other: ConsoleSystem): Boolean =
        this == other || linkedGroup == other.linkedGroup

    companion object {
        fun fromPlatform(platform: Int): ConsoleSystem = when (platform) {
            NativeCore.PLATFORM_WII_U_ESHOP -> WII_U_ESHOP
            NativeCore.PLATFORM_WII_U_HOMEBREW -> WII_U_HOMEBREW
            else -> WII_U
        }
    }
}

enum class RomFilter {
    ALL,
    FAVORITES,
    RECENTLY_PLAYED,
    UNPLAYED,
    HAS_SAVES,
    WII_U,
    WII_U_ESHOP,
    WII_U_HOMEBREW,
    RUS_TRANSLATIONS,
    RETRO_ACHIEVEMENTS;

    val targetSystem: ConsoleSystem?
        get() = when (this) {
            WII_U -> ConsoleSystem.WII_U
            WII_U_ESHOP -> ConsoleSystem.WII_U_ESHOP
            WII_U_HOMEBREW -> ConsoleSystem.WII_U_HOMEBREW
            else -> null
        }

    val linkedGroup: String?
        get() = targetSystem?.linkedGroup

    fun matchesPlatform(platform: Int): Boolean {
        val target = targetSystem ?: return true
        return ConsoleSystem.fromPlatform(platform) == target
    }
}

enum class RomSortMode {
    TITLE,
    RECENT,
    PLATFORM,
    PLAY_TIME,
}

enum class RomViewMode {
    GRID,
    LIST,
}

enum class OverlayLayoutPreset(val key: String) {
    CLASSIC_HANDHELD("classic_handheld"),
    WIDE_GRIP("wide_grip"),
    COMPACT_MINIMAL("compact_minimal"),
    FLOATING_GLASS("floating_glass"),
    CUSTOM("custom");

    companion object {
        fun fromKey(key: String?): OverlayLayoutPreset =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CLASSIC_HANDHELD
    }
}

enum class RightStickMapping(val key: String) {
    DPAD("dpad"),
    AB_LR("ab_lr"),
    TURBO_AB("turbo_ab"),
    HOTKEYS("hotkeys");

    companion object {
        fun fromKey(key: String?): RightStickMapping =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: AB_LR
    }
}

enum class LeftControlMode(val key: String) {
    DPAD("dpad"),
    STICK("stick"),
    FLOATING_STICK("floating_stick");

    companion object {
        fun fromKey(key: String?, fallbackStick: Boolean): LeftControlMode =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
                ?: if (fallbackStick) STICK else DPAD
    }
}

@Serializable
data class CustomControlPos(
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float = 1.0f,
)

@Serializable
data class OrientationControlsLayout(
    val dpadPos: CustomControlPos,
    val abPos: CustomControlPos,
    val btnAPos: CustomControlPos,
    val btnBPos: CustomControlPos,
    val selectPos: CustomControlPos,
    val startPos: CustomControlPos,
    val lPos: CustomControlPos,
    val rPos: CustomControlPos,
    val menuBtnPos: CustomControlPos,
    val rewindBtnPos: CustomControlPos,
    val fastForwardBtnPos: CustomControlPos,
    val quickSaveBtnPos: CustomControlPos,
    val quickLoadBtnPos: CustomControlPos,
    val screenshotBtnPos: CustomControlPos = CustomControlPos(0.91f, 0.048f, 1.0f),
    val turboAPos: CustomControlPos = CustomControlPos(0.935f, 0.538f, 0.90f),
    val turboBPos: CustomControlPos = CustomControlPos(0.835f, 0.538f, 0.90f),
    val rightStickPos: CustomControlPos = CustomControlPos(0.505f, 0.695f, 0.88f),
    val leftStickPos: CustomControlPos = CustomControlPos(0.175f, 0.595f, 0.90f),
    val btnXPos: CustomControlPos = CustomControlPos(0.835f, 0.625f, 0.94f),
    val btnYPos: CustomControlPos = CustomControlPos(0.735f, 0.710f, 0.94f),
    val zlPos: CustomControlPos = CustomControlPos(0.100f, 0.460f, 0.92f),
    val zrPos: CustomControlPos = CustomControlPos(0.900f, 0.460f, 0.92f),
    val l3Pos: CustomControlPos = CustomControlPos(0.120f, 0.925f, 0.85f),
    val r3Pos: CustomControlPos = CustomControlPos(0.880f, 0.925f, 0.85f),
    val homeBtnPos: CustomControlPos = CustomControlPos(0.585f, 0.460f, 0.88f),
    val tvBtnPos: CustomControlPos = CustomControlPos(0.415f, 0.460f, 0.88f),
) {
    companion object {
        fun defaultPortrait(system: ConsoleSystem = ConsoleSystem.WII_U): OrientationControlsLayout {
            val qy = 0.048f
            return OrientationControlsLayout(
                dpadPos = CustomControlPos(0.175f, 0.835f, 0.90f),
                abPos = CustomControlPos(0.835f, 0.742f, 0.90f),
                btnAPos = CustomControlPos(0.928f, 0.742f, 0.90f),
                btnBPos = CustomControlPos(0.835f, 0.832f, 0.90f),
                selectPos = CustomControlPos(0.355f, 0.942f, 0.96f),
                startPos = CustomControlPos(0.645f, 0.942f, 0.96f),
                lPos = CustomControlPos(0.260f, 0.558f, 0.90f),
                rPos = CustomControlPos(0.740f, 0.558f, 0.90f),
                rewindBtnPos = CustomControlPos(0.090f, qy, 1.0f),
                fastForwardBtnPos = CustomControlPos(0.254f, qy, 1.0f),
                menuBtnPos = CustomControlPos(0.418f, qy, 1.0f),
                quickSaveBtnPos = CustomControlPos(0.582f, qy, 1.0f),
                quickLoadBtnPos = CustomControlPos(0.746f, qy, 1.0f),
                screenshotBtnPos = CustomControlPos(0.910f, qy, 1.0f),
                turboAPos = CustomControlPos(0.928f, 0.625f, 0.90f),
                turboBPos = CustomControlPos(0.835f, 0.625f, 0.90f),
                rightStickPos = CustomControlPos(0.545f, 0.835f, 0.88f),
                leftStickPos = CustomControlPos(0.175f, 0.675f, 0.92f),
                btnXPos = CustomControlPos(0.835f, 0.652f, 0.90f),
                btnYPos = CustomControlPos(0.742f, 0.742f, 0.90f),
                zlPos = CustomControlPos(0.105f, 0.558f, 0.92f),
                zrPos = CustomControlPos(0.895f, 0.558f, 0.92f),
                l3Pos = CustomControlPos(0.110f, 0.942f, 0.86f),
                r3Pos = CustomControlPos(0.890f, 0.942f, 0.86f),
                homeBtnPos = CustomControlPos(0.575f, 0.558f, 0.88f),
                tvBtnPos = CustomControlPos(0.425f, 0.558f, 0.88f),
            )
        }

        fun defaultLandscape(system: ConsoleSystem = ConsoleSystem.WII_U): OrientationControlsLayout {
            return OrientationControlsLayout(
                dpadPos = CustomControlPos(0.066f, 0.765f, 0.82f),
                abPos = CustomControlPos(0.930f, 0.535f, 0.84f),
                btnAPos = CustomControlPos(0.960f, 0.535f, 0.84f),
                btnBPos = CustomControlPos(0.930f, 0.615f, 0.84f),
                selectPos = CustomControlPos(0.105f, 0.940f, 0.84f),
                startPos = CustomControlPos(0.895f, 0.940f, 0.84f),
                lPos = CustomControlPos(0.105f, 0.145f, 0.84f),
                rPos = CustomControlPos(0.895f, 0.145f, 0.84f),
                menuBtnPos = CustomControlPos(0.028f, 0.060f, 0.94f),
                rewindBtnPos = CustomControlPos(0.075f, 0.060f, 0.94f),
                fastForwardBtnPos = CustomControlPos(0.122f, 0.060f, 0.94f),
                quickSaveBtnPos = CustomControlPos(0.878f, 0.060f, 0.94f),
                quickLoadBtnPos = CustomControlPos(0.925f, 0.060f, 0.94f),
                screenshotBtnPos = CustomControlPos(0.972f, 0.060f, 0.94f),
                turboAPos = CustomControlPos(0.960f, 0.278f, 0.90f),
                turboBPos = CustomControlPos(0.930f, 0.278f, 0.90f),
                rightStickPos = CustomControlPos(0.934f, 0.815f, 0.78f),
                leftStickPos = CustomControlPos(0.066f, 0.515f, 0.80f),
                btnXPos = CustomControlPos(0.930f, 0.455f, 0.84f),
                btnYPos = CustomControlPos(0.892f, 0.535f, 0.84f),
                zlPos = CustomControlPos(0.042f, 0.145f, 0.84f),
                zrPos = CustomControlPos(0.958f, 0.145f, 0.84f),
                l3Pos = CustomControlPos(0.042f, 0.940f, 0.80f),
                r3Pos = CustomControlPos(0.958f, 0.940f, 0.80f),
                homeBtnPos = CustomControlPos(0.575f, 0.048f, 0.85f),
                tvBtnPos = CustomControlPos(0.425f, 0.048f, 0.85f),
            )
        }
    }
}

@Serializable
data class ScreenRectConfig(
    val useCustom: Boolean = false,
    val screenPreset: Int = 0, // 0=Inside 3D Skin/Bezel, 1=Max Aspect Fit, 2=Fullscreen Edge-to-Edge, 3=Integer Pixel-Perfect, 4=Free Custom
    val hideSkinInFullscreen: Boolean = true,
    val centerX: Float = 0.50f,
    val centerY: Float = 0.30f,
    val widthFraction: Float = 0.92f,
    val heightFraction: Float = 0.46f,
    val aspectMode: Int = 0, // 0=Fit Original, 1=Integer, 2=Stretch, 3=Free Custom
    val rotationDeg: Int = 0, // 0, 90, 180, 270
)

@Serializable
data class SystemOverlayProfile(
    val layoutVersion: Int = 15,
    val layoutPreset: String = OverlayLayoutPreset.CLASSIC_HANDHELD.key,
    val buttonStyle: String = "storm_neon",
    val customAccentColorHex: String = "",
    val stickStyle: String = "classic",
    val hotkeyStyle: String = "circle",
    val buttonIconOverrides: Map<String, String> = emptyMap(),
    val uiThemeKey: String = "",
    val shaderOverlay: Int = NativeCore.FILTER_NEAREST,
    val retroArchShaderPath: String = "",
    val bezelStyle: String = "none",
    val customBezelPath: String = "",
    val bezelDimmingPercent: Int = 100,
    val opacityPercent: Int = 78,
    val scalePercent: Int = 100,
    val hapticsEnabled: Boolean = true,
    val showDpad: Boolean = true,
    val showABButtons: Boolean = true,
    val showStartSelect: Boolean = true,
    val showPlatformActions: Boolean = true, // DRC Swap / Home / Wii U GamePad extras
    val showShoulders: Boolean = true, // L / R / ZL / ZR enabled by default
    val showQuickStrip: Boolean = true,
    val showMenuBtn: Boolean = true,
    val showRewindBtn: Boolean = true,
    val showFastForwardBtn: Boolean = true,
    val showQuickSaveBtn: Boolean = true,
    val showQuickLoadBtn: Boolean = true,
    val showScreenshotBtn: Boolean = true,
    val separateABButtons: Boolean = false,
    val abSpacingPercent: Int = 132,
    val useAnalogStick: Boolean = true,
    val leftControlMode: String = "",
    val leftHandedMirror: Boolean = false,
    val swapDpadAndStick: Boolean = false,
    val showLeftStick: Boolean = true,
    val showRightStick: Boolean = true,
    val showXYButtons: Boolean = true,
    val showZTriggers: Boolean = true,
    val showStickClicks: Boolean = true,
    val showHomeTvButtons: Boolean = true,
    val rightStickMapping: String = RightStickMapping.AB_LR.key,
    val showTurboButtons: Boolean = false,
    val portraitScreen: ScreenRectConfig = ScreenRectConfig(
        useCustom = false, screenPreset = 0, hideSkinInFullscreen = true, centerX = 0.50f, centerY = 0.30f, widthFraction = 0.94f, heightFraction = 0.43f, aspectMode = 0, rotationDeg = 0,
    ),
    val landscapeScreen: ScreenRectConfig = ScreenRectConfig(
        useCustom = false, screenPreset = 0, hideSkinInFullscreen = true, centerX = 0.50f, centerY = 0.50f, widthFraction = 1.0f, heightFraction = 1.0f, aspectMode = 0, rotationDeg = 0,
    ),
    val portraitControls: OrientationControlsLayout = OrientationControlsLayout.defaultPortrait(),
    val landscapeControls: OrientationControlsLayout = OrientationControlsLayout.defaultLandscape(),
    val dpadPos: CustomControlPos = CustomControlPos(0.102f, 0.665f, 1.0f),
    val abPos: CustomControlPos = CustomControlPos(0.895f, 0.725f, 1.0f),
    val btnAPos: CustomControlPos = CustomControlPos(0.938f, 0.682f, 1.0f),
    val btnBPos: CustomControlPos = CustomControlPos(0.852f, 0.768f, 1.0f),
    val startSelectPos: CustomControlPos = CustomControlPos(0.500f, 0.922f, 1.0f),
    val lPos: CustomControlPos = CustomControlPos(0.095f, 0.275f, 1.0f),
    val rPos: CustomControlPos = CustomControlPos(0.905f, 0.275f, 1.0f),
    val quickStripPos: CustomControlPos = CustomControlPos(0.500f, 0.068f, 1.0f),
) {
    val effectiveLeftControlMode: LeftControlMode
        get() = LeftControlMode.fromKey(leftControlMode, fallbackStick = useAnalogStick)
}

@Serializable
data class CheatItem(
    val id: String,
    val name: String,
    val code: String,
    val enabled: Boolean = true,
)

private val YEAR_TAG_REGEX = Regex("""\s*[\(\[]\s*(?:19|20)\d{2}\b.*""")
private val BRACKET_TAG_REGEX = Regex("""\s*[\(\[].*""")

@Serializable
data class RomEntry(
    val uriString: String,
    val fileName: String,
    val internalTitle: String,
    val platform: Int,
    val gameCode: String,
    val region: String,
    val crc32: Long,
    val md5: String,
    val romSize: Long,
    val hwFlags: Int,
    val mapper: Int = 0,
    val prgKb: Int = 0,
    val chrKb: Int = 0,
    val isFavorite: Boolean = false,
    val coreOverride: Int = -1,
    val softPatchUri: String = "",
    val customName: String = "",
    val lastPlayedEpochMs: Long = 0L,
    val totalPlaySeconds: Long = 0L,
    val isCloudSgw: Boolean = false,
    val sgwGameId: Int = 0,
    val sgwReleaseId: Int = 0,
    val sgwCoverUrl: String = "",
    val sgwDownloadUrl: String = "",
    val sgwFallbackUrls: List<String> = emptyList(),
    val sgwIsStormTeam: Boolean = false,
    val sgwTranslator: String = "",
    val sgwVersion: String = "",
) {
    val consoleSystem: ConsoleSystem get() = ConsoleSystem.fromPlatform(platform)

    val platformLabel: String get() = ConsoleSystem.fromPlatform(platform).fullName

    val fileExtension: String get() {
        val ext = fileName.substringAfterLast('.', "").trim()
        return if (ext.isNotBlank() && ext.length <= 8) ".${ext.uppercase()}" else "-"
    }

    val displayTitle: String get() {
        val base = fileName.substringBeforeLast('.').replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
        if (base.isNotBlank() && !com.stormwiiu.emulator.data.RomRepository.isGenericRomTitle(base)) return base
        val cleanInternal = internalTitle.trim()
        if (cleanInternal.isNotBlank() && !com.stormwiiu.emulator.data.RomRepository.isGenericRomTitle(cleanInternal)) {
            return cleanInternal
        }
        return base.ifBlank { cleanInternal.ifBlank { fileName.replace('_', ' ') } }
    }

    val cleanTitleBeforeYear: String get() {
        val raw = displayTitle
        val yearMatch = YEAR_TAG_REGEX.find(raw)
        val cut = if (yearMatch != null) {
            raw.substring(0, yearMatch.range.first)
        } else {
            raw.replace(BRACKET_TAG_REGEX, "")
        }
        val trimmed = cut.trim().trimEnd('-', '_').trim()
        return trimmed.ifBlank { raw }
    }

    fun formattedTitle(useInternalTitle: Boolean): String =
        customName.trim().ifBlank {
            if (useInternalTitle && internalTitle.isNotBlank()) internalTitle else displayTitle
        }

    val hasBattery: Boolean get() = (hwFlags and NativeCore.HW_BATTERY) != 0
    val hasGamepadDrc: Boolean get() = (hwFlags and NativeCore.HW_GAMEPAD_DRC) != 0
    val hasTouchscreen: Boolean get() = (hwFlags and NativeCore.HW_TOUCHSCREEN) != 0
    val hasGyro: Boolean get() = (hwFlags and NativeCore.HW_GYRO_ACCEL) != 0
    val hasProController: Boolean get() = (hwFlags and NativeCore.HW_WUP_PRO) != 0
    val hasWiiRemote: Boolean get() = (hwFlags and NativeCore.HW_WIIMOTE) != 0
    val hasPalTiming: Boolean get() = (hwFlags and NativeCore.HW_PAL_TIMING) != 0
}

@Serializable
data class WiiUCoreConfig(
    val stormCompilerMode: Int = NativeCore.COMPILER_AUTO,
    val enableStormCompiler: Boolean = true,
    val regionMode: Int = NativeCore.REGION_AUTO,
    val tvResolutionMode: Int = NativeCore.TV_RES_720P,
    val displayMode: Int = NativeCore.DISPLAY_MODE_TV_ONLY,
    val fsr31QualityTier: Int = NativeCore.FSR31_SUPER_QUALITY,
    val asyncShaderCompile: Boolean = true,
    val wiiUKeysPath: String = "",
    val enableDrcCompanionRelay: Boolean = true,
    val removeSpriteLimit: Boolean = false,
    val overclockMode: Int = 0, // 0=Off, 1=1.25x, 2=1.5x
    val overscanCrop: Boolean = false,
    val colorCorrectionMode: Int = NativeCore.CC_DISABLED,
    val videoFilter: Int = NativeCore.FILTER_NEAREST,
    val aspectMode: Int = 0, // 0=Fit Aspect (16:9), 1=Integer, 2=Stretch
    val audioHighpassMode: Int = NativeCore.HIGHPASS_ACCURATE,
    val audioInterpMode: Int = NativeCore.INTERP_HERMITE,
    val channelVolumes: List<Float> = listOf(1f, 1f, 1f, 1f, 1f, 1f),
    val masterVolume: Float = 1.0f,
    val audioMuted: Boolean = false,
    val runAheadFrames: Int = 0,
    val rewindEnabled: Boolean = true,
    val rewindBufferMb: Int = 32,
    val rewindInterval: Int = 2,
    val rewindSpeed: Float = 1.0f,
    val dynamicRateControl: Boolean = true,
    val drcMaxSkew: Float = 0.005f,
    val fastForwardMultiplier: Float = 3.0f,
    val showBootSplash: Boolean = false,
    val showTranslateButton: Boolean = false, // Hidden by default

    // Cover & Badge toggles
    val showLibretroCovers: Boolean = true,
    val showRaCovers: Boolean = false,
    val showPlatformBadge: Boolean = false,
    val showRegionBadge: Boolean = true,
    val showHardwareBadges: Boolean = true,
    val showRaBadge: Boolean = true,
    val romDisplayNameMode: Int = 0,
    val sgwDirectPlayEnabled: Boolean = false,

    // Graphics, Vulkan, Upscaling, AMD FSR 3.1 & Device Optimization
    val graphicsBackend: Int = 1, // 0=OpenGL, 1=Vulkan
    val customVulkanDriverPath: String = "",
    val resolutionScale: Int = 1,
    val upscaleMode: Int = NativeCore.UPSCALE_NONE,
    val fsrSharpness: Int = 65,
    val fsrQualityMode: Int = 1, // Super Quality (80%) default
    val frameGenerationEnabled: Boolean = false,
    val depth3dMode: Int = 0,
    val depth3dStrength: Int = 50,
    val cpuOverclockPct: Int = 100,
    val frameSkip: Int = 0,
    val optimizationProfile: Int = -1,

    // App language, Orientation, Pause Menu, Auto-Update
    val appLanguage: String = "system",
    val appOrientation: String = "auto",
    val extendedPauseMenu: Boolean = false,
    val autoCheckUpdates: Boolean = true,
    val updateChannel: String = "stable",
    val updateSourcePref: String = "auto",
    val autoCheckGameUpdates: Boolean = true,

    // HUD, Audio & Auto-save defaults
    val showFpsCounter: Boolean = false,
    val fpsCounterPosition: Int = 0,
    val muteAudioOnFastForward: Boolean = false,
    val audioLatencyMs: Int = 48,
    val autoSaveOnExit: Boolean = true,
    val autoLoadOnStart: Boolean = false,
    val periodicAutoSaveMin: Int = 0,
    val consoleSkinEnabled: Boolean = false,
    val turboRateHz: Int = 15,
    val showTouchControls: Boolean = true,
    val hideTouchOnGamepad: Boolean = true,
    val keepHotkeysOnGamepad: Boolean = false,
    val fastForwardMode: String = FastForwardMode.TOGGLE.prefValue,
    val screenViewLocked: Boolean = false,
    val audioStereoPanorama: Int = 0,
    val tvCalibrationMode: String = "off",
    val tvCalibrationAsBackground: Boolean = false,
)

enum class FastForwardMode(val prefValue: String) {
    TOGGLE("toggle"),
    HOLD("hold");

    companion object {
        fun fromPrefValue(value: String?): FastForwardMode =
            entries.firstOrNull { it.prefValue.equals(value?.trim(), ignoreCase = true) } ?: TOGGLE
    }
}

object GamepadAxisBinding {
    const val AXIS_FLAG: Int = 0x40000000
    const val NEGATIVE_FLAG: Int = 0x20000000
    private const val AXIS_MASK: Int = 0x0000FFFF

    fun encode(axis: Int, positive: Boolean): Int {
        val sign = if (positive) 0 else NEGATIVE_FLAG
        return AXIS_FLAG or sign or (axis and AXIS_MASK)
    }

    fun isAxis(code: Int): Boolean = code != 0 && (code and AXIS_FLAG) != 0

    fun axisCode(code: Int): Int = code and AXIS_MASK

    fun isPositive(code: Int): Boolean = (code and NEGATIVE_FLAG) == 0

    fun isTriggerAxis(axis: Int): Boolean = axis == android.view.MotionEvent.AXIS_LTRIGGER ||
        axis == android.view.MotionEvent.AXIS_RTRIGGER ||
        axis == android.view.MotionEvent.AXIS_BRAKE ||
        axis == android.view.MotionEvent.AXIS_GAS

    fun computeCaptureBaseline(axis: Int, rawValue: Float, rangeMin: Float = 0f): Float {
        if (isTriggerAxis(axis)) {
            return if (rangeMin < -0.5f || rawValue < -0.5f) -1.0f else 0.0f
        }
        return if (kotlin.math.abs(rawValue) >= 0.45f) rawValue else 0.0f
    }

    fun resolveCapturedAxis(axis: Int, rawValue: Float, baseline: Float): Int? {
        val delta = rawValue - baseline
        if (kotlin.math.abs(delta) < 0.50f) return null
        val positive = if (isTriggerAxis(axis)) true else (delta >= 0f)
        return encode(axis, positive)
    }

    fun formatAxisChip(code: Int): String {
        if (!isAxis(code)) return ""
        val axis = axisCode(code)
        val pos = isPositive(code)
        return when (axis) {
            android.view.MotionEvent.AXIS_Z -> if (pos) "RS ->" else "RS <-"
            android.view.MotionEvent.AXIS_RZ -> if (pos) "RS down" else "RS up"
            android.view.MotionEvent.AXIS_RX -> if (pos) "RX ->" else "RX <-"
            android.view.MotionEvent.AXIS_RY -> if (pos) "RY down" else "RY up"
            android.view.MotionEvent.AXIS_X -> if (pos) "LS ->" else "LS <-"
            android.view.MotionEvent.AXIS_Y -> if (pos) "LS down" else "LS up"
            android.view.MotionEvent.AXIS_HAT_X -> if (pos) "HAT ->" else "HAT <-"
            android.view.MotionEvent.AXIS_HAT_Y -> if (pos) "HAT down" else "HAT up"
            android.view.MotionEvent.AXIS_LTRIGGER,
            android.view.MotionEvent.AXIS_BRAKE -> "LT"
            android.view.MotionEvent.AXIS_RTRIGGER,
            android.view.MotionEvent.AXIS_GAS -> "RT"
            else -> {
                val name = android.view.MotionEvent.axisToString(axis).removePrefix("AXIS_")
                if (pos) "$name +" else "$name -"
            }
        }
    }
}

enum class PhysicalAction(val defaultKeyCode: Int, val coreKeyMask: Int = 0, val isTurbo: Boolean = false) {
    UP(android.view.KeyEvent.KEYCODE_DPAD_UP, NativeCore.KEY_UP),
    DOWN(android.view.KeyEvent.KEYCODE_DPAD_DOWN, NativeCore.KEY_DOWN),
    LEFT(android.view.KeyEvent.KEYCODE_DPAD_LEFT, NativeCore.KEY_LEFT),
    RIGHT(android.view.KeyEvent.KEYCODE_DPAD_RIGHT, NativeCore.KEY_RIGHT),
    A(android.view.KeyEvent.KEYCODE_BUTTON_A, NativeCore.KEY_A),
    B(android.view.KeyEvent.KEYCODE_BUTTON_B, NativeCore.KEY_B),
    X(android.view.KeyEvent.KEYCODE_BUTTON_X, NativeCore.KEY_X),
    Y(android.view.KeyEvent.KEYCODE_BUTTON_Y, NativeCore.KEY_Y),
    L(android.view.KeyEvent.KEYCODE_BUTTON_L1, NativeCore.KEY_L),
    R(android.view.KeyEvent.KEYCODE_BUTTON_R1, NativeCore.KEY_R),
    ZL(android.view.KeyEvent.KEYCODE_BUTTON_L2, NativeCore.KEY_ZL),
    ZR(android.view.KeyEvent.KEYCODE_BUTTON_R2, NativeCore.KEY_ZR),
    START(android.view.KeyEvent.KEYCODE_BUTTON_START, NativeCore.KEY_PLUS),
    SELECT(android.view.KeyEvent.KEYCODE_BUTTON_SELECT, NativeCore.KEY_MINUS),
    DRC_SWAP(android.view.KeyEvent.KEYCODE_BUTTON_THUMBR),
    MIC(android.view.KeyEvent.KEYCODE_BUTTON_THUMBL, NativeCore.KEY_MIC),
    POWER(0, NativeCore.KEY_POWER),
    TURBO_A(0, NativeCore.KEY_A, isTurbo = true),
    TURBO_B(0, NativeCore.KEY_B, isTurbo = true),
    FAST_FORWARD(0),
    HOLD_FAST_FORWARD(0),
    REWIND(0),
    SLOW_MOTION(0),
    FRAME_ADVANCE(0),
    QUICK_SAVE(0),
    QUICK_LOAD(0),
    SAVE_SLOT_PREV(0),
    SAVE_SLOT_NEXT(0),
    TAKE_SCREENSHOT(0),
    OPEN_MENU(0),
    PAUSE_TOGGLE(0),
    TOGGLE_SOFT_INPUT(0),
    SCREEN_VIEW_LOCK(0),
    LOCK_ROTATION(0),
    CYCLE_LAYOUT(0),
    RESET_ROM(0),
}
