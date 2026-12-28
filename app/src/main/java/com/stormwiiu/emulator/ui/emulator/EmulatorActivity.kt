package com.stormwiiu.emulator.ui.emulator

import com.stormwiiu.emulator.utils.StormUserStorage
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material.CircularProgressIndicator
import com.stormwiiu.emulator.model.OverlayLayoutPreset
import com.stormwiiu.emulator.sgw.SgwDirectPlayManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Translate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.stormwiiu.emulator.R
import com.stormwiiu.emulator.data.BoxArtRepository
import com.stormwiiu.emulator.data.WiiUPrefs
import com.stormwiiu.emulator.data.RaAchievementBadge
import com.stormwiiu.emulator.data.RaGameSession
import com.stormwiiu.emulator.data.RetroAchievementsClient
import com.stormwiiu.emulator.data.RomRepository
import com.stormwiiu.emulator.data.ShaderRepository
import com.stormwiiu.emulator.model.CheatItem
import com.stormwiiu.emulator.model.ConsoleSystem
import com.stormwiiu.emulator.model.GamepadAxisBinding
import com.stormwiiu.emulator.model.PhysicalAction
import com.stormwiiu.emulator.model.RomEntry
import com.stormwiiu.emulator.ui.common.stormBottomSystemBarPadding
import com.stormwiiu.emulator.ui.common.stormHorizontalSafePadding
import com.stormwiiu.emulator.ui.common.stormTopSystemBarPadding
import com.stormwiiu.emulator.ui.emulator.overlay.LayoutEditorActivity
import com.stormwiiu.emulator.ui.emulator.overlay.OverlayPickerDialog
import com.stormwiiu.emulator.ui.emulator.overlay.VirtualGamepadOverlay
import com.stormwiiu.emulator.ui.emulator.skin.ConsoleSkinOverlayView
import com.stormwiiu.emulator.ui.emulator.skin.ConsoleSkinPickerDialog
import com.stormwiiu.emulator.ui.emulator.skin.WiiUSkinId
import com.stormwiiu.emulator.ui.emulator.skin.computeDualGameViewportRects
import com.stormwiiu.emulator.ui.emulator.skin.computeGameViewportRect
import com.stormwiiu.emulator.ui.ra.RaActiveLeaderboardData
import com.stormwiiu.emulator.ui.ra.RaChallengeOverlayStrip
import com.stormwiiu.emulator.ui.ra.RaLeaderboardTrackerPill
import com.stormwiiu.emulator.ui.ra.RaMeasuredPill
import com.stormwiiu.emulator.ui.ra.RaMeasuredProgress
import com.stormwiiu.emulator.ui.ra.RaStartupSessionBanner
import com.stormwiiu.emulator.ui.ra.RaSwitchToHardcoreConfirmDialog
import com.stormwiiu.emulator.ui.ra.RaUnlockToastCard
import com.stormwiiu.emulator.ui.ra.RaUnlockToastData
import com.stormwiiu.emulator.ui.ra.RetroAchievementsAccountDialog
import com.stormwiiu.emulator.ui.settings.SettingsActivity
import com.stormwiiu.emulator.ui.theme.AppOrientationManager
import com.stormwiiu.emulator.ui.theme.AppThemeManager
import com.stormwiiu.emulator.ui.theme.StormWatermelonTheme
import com.stormwiiu.emulator.ui.theme.Theme
import com.stormwiiu.emulator.ui.theme.WatermelonMono
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ru.stormgames.wiiu.NativeCore
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.LockSupport
import java.util.concurrent.locks.ReentrantLock
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.concurrent.withLock
import kotlin.math.roundToInt
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableIntStateOf

class EmulatorActivity : AppCompatActivity(), SensorEventListener {
    companion object {
        const val EXTRA_ROM_JSON = "extra_rom_json"
        private const val FRAME_DURATION_NS = 16_666_667L // 60 Hz Wii U refresh
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val activityExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, throwable ->
        android.util.Log.e("StormEmu", "Uncaught coroutine error", throwable)
    }
    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main + activityExceptionHandler)
    private val coreLock = ReentrantLock()
    private val vkLock = ReentrantLock()

    private var nativeHandle: Long = 0L
    private var romEntry: RomEntry? = null
    private var activeRomKey: String = ""
    @Volatile private var romOverrides = RuntimeRomOverrides()
    private val romOverridesState = androidx.compose.runtime.mutableStateOf(RuntimeRomOverrides())
    private var activeSystem: ConsoleSystem = ConsoleSystem.WII_U

    private fun refreshRomOverrides(rom: RomEntry? = romEntry) {
        val loaded = RuntimeRomOverrides.load(this, rom)
        romOverrides = loaded
        romOverridesState.value = loaded
    }
    private val drcSwappedState = androidx.compose.runtime.mutableStateOf(false)
    private val drcOverlayBitmapState = androidx.compose.runtime.mutableStateOf<ImageBitmap?>(null)
    private var drcPixelBuffer: IntArray? = null
    private val drcBitmapLock = Any()
    private var drcBitmaps: Array<Bitmap>? = null
    private var drcBitmapSlot = 0
    @Volatile private var lastDrcCopyNs = 0L
    private var glView: GLSurfaceView? = null
    private var vkView: SurfaceView? = null
    private var shaderSource: String = ""

    private val useVulkanState = androidx.compose.runtime.mutableStateOf(false)
    private val vulkanReady = AtomicBoolean(false)
    private val pendingVkRender = AtomicBoolean(false)
    private val vkRenderFailures = java.util.concurrent.atomic.AtomicInteger(0)
    @Volatile private var displayRefreshHz: Float = 60f
    @Volatile private var targetFrameDurationNs: Long = FRAME_DURATION_NS
    @Volatile private var activeGraphicsBackend: Int = 0
    @Volatile private var activeCustomDriverPath: String = ""

    private val isPaused = AtomicBoolean(false)
    private val isGamepadConnectedState = androidx.compose.runtime.mutableStateOf(false)
    private var inputManagerRef: android.hardware.input.InputManager? = null
    private var inputDeviceListener: android.hardware.input.InputManager.InputDeviceListener? = null

    private fun resolveDevicePort(device: InputDevice?): Int {
        if (device == null) return 1
        val im = inputManagerRef ?: getSystemService(android.hardware.input.InputManager::class.java)
        val keys = mutableListOf<String>()
        if (im != null) {
            for (id in im.inputDeviceIds) {
                val dev = im.getInputDevice(id) ?: continue
                if (dev.isVirtual) continue
                val src = dev.sources
                val isPad = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                    (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
                if (isPad) {
                    keys.add("${dev.vendorId}:${dev.productId}:${dev.descriptor}")
                }
            }
        }
        val devKey = "${device.vendorId}:${device.productId}:${device.descriptor}"
        val idxFallback = keys.indexOf(devKey).coerceAtLeast(0)
        return WiiUPrefs.resolveGamepadPort(devKey, device.controllerNumber, idxFallback)
    }

    private fun refreshConnectedGamepadState() {
        val im = inputManagerRef ?: getSystemService(android.hardware.input.InputManager::class.java) ?: return
        var connected = false
        for (id in im.inputDeviceIds) {
            val dev = im.getInputDevice(id) ?: continue
            if (dev.isVirtual) continue
            val src = dev.sources
            val isPad = (src and android.view.InputDevice.SOURCE_GAMEPAD) == android.view.InputDevice.SOURCE_GAMEPAD ||
                (src and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK
            val hasButton = dev.hasKeys(
                android.view.KeyEvent.KEYCODE_BUTTON_A,
                android.view.KeyEvent.KEYCODE_BUTTON_B,
                android.view.KeyEvent.KEYCODE_BUTTON_X,
                android.view.KeyEvent.KEYCODE_BUTTON_Y,
                android.view.KeyEvent.KEYCODE_BUTTON_START,
                android.view.KeyEvent.KEYCODE_DPAD_CENTER,
            ).any { it } || (src and android.view.InputDevice.SOURCE_GAMEPAD) == android.view.InputDevice.SOURCE_GAMEPAD
            if (isPad && hasButton) {
                connected = true
                break
            }
        }
        isGamepadConnectedState.value = connected
    }
    private val isRunning = AtomicBoolean(false)
    private val fastForward = AtomicBoolean(false)
    private val fastForwardState = androidx.compose.runtime.mutableStateOf(false)
    private val rewindActive = AtomicBoolean(false)
    private val rewindActiveState = androidx.compose.runtime.mutableStateOf(false)
    private val slowMotion = AtomicBoolean(false)
    private val cloudLaunchPreparingState = androidx.compose.runtime.mutableStateOf(false)
    private val touchKeyMask = AtomicInteger(0)
    private val touchTurboMask = AtomicInteger(0)
    private val physicalKeyMask = AtomicInteger(0)
    private val physicalTurboMask = AtomicInteger(0)
    private val physicalKeyMaskP2 = AtomicInteger(0)
    private val physicalTurboMaskP2 = AtomicInteger(0)
    private val axisKeyMask = AtomicInteger(0)
    private val axisTurboMask = AtomicInteger(0)
    private val axisKeyMaskP2 = AtomicInteger(0)
    private val axisTurboMaskP2 = AtomicInteger(0)
    private val sensorKeyMask = AtomicInteger(0)
    @Volatile private var touchLx = 0f
    @Volatile private var touchLy = 0f
    @Volatile private var touchRx = 0f
    @Volatile private var touchRy = 0f
    @Volatile private var physLx = 0f
    @Volatile private var physLy = 0f
    @Volatile private var physRx = 0f
    @Volatile private var physRy = 0f
    @Volatile private var physLxP2 = 0f
    @Volatile private var physLyP2 = 0f
    @Volatile private var physRxP2 = 0f
    @Volatile private var physRyP2 = 0f
    @Volatile private var drcTouchX = 0.5f
    @Volatile private var drcTouchY = 0.5f
    @Volatile private var drcTouchDown = false
    @Volatile private var lastGyroX = 0f
    @Volatile private var lastGyroY = 0f
    @Volatile private var lastGyroZ = 0f
    @Volatile private var lastAccelX = 0f
    @Volatile private var lastAccelY = 0f
    @Volatile private var lastAccelZ = -1f
    private val rewindHeld = AtomicBoolean(false)
    private val activeAxisActions = HashSet<Pair<Int, PhysicalAction>>()
    private val axisRestBaselines = HashMap<Pair<Int, Int>, Float>()

    private var emuThread: Thread? = null
    private var sensorManager: SensorManager? = null
    private var powerManager: PowerManager? = null
    private var thermalListenerObj: Any? = null
    private var vibrator: Vibrator? = null
    private var lastRumbleTimeMs = 0L
    @Volatile private var lastShakeTriggerMs = 0L
    private var shakeReleaseJob: Job? = null
    private var sessionStartMs = 0L
    private val isThermalThrottled = AtomicBoolean(false)
    @Volatile private var romSupportsTilt = false
    @Volatile private var romSupportsGyro = false
    @Volatile private var isActivityResumed = false
    @Volatile private var activeDepth3dMode = 0
    @Volatile private var depthUsesRotationVector = false
    @Volatile private var hasDepthBaseline = false
    @Volatile private var baseDepthPitch = 0f
    @Volatile private var baseDepthRoll = 0f
    @Volatile private var smoothDepthTiltX = 0f
    @Volatile private var smoothDepthTiltY = 0f
    private val depthRotMatrix = FloatArray(9)
    private val depthRemappedMatrix = FloatArray(9)
    private val depthOrientAngles = FloatArray(3)

    private val showPauseMenuState = androidx.compose.runtime.mutableStateOf(false)
    private val showSkinPickerState = androidx.compose.runtime.mutableStateOf(false)
    private val showOverlayPickerState = androidx.compose.runtime.mutableStateOf(false)
    private val livePauseFrameState = androidx.compose.runtime.mutableStateOf<Bitmap?>(null)
    private val showRamFinderState = androidx.compose.runtime.mutableStateOf(false)
    private val showMultiplayerState = androidx.compose.runtime.mutableStateOf(false)
    private val showRaAccountState = androidx.compose.runtime.mutableStateOf(false)
    private val linkStatusState = androidx.compose.runtime.mutableStateOf(LinkStatusInfo())
    private val activeCoreLabelState = androidx.compose.runtime.mutableStateOf(NativeCore.CORE_BRAND_NAME)
    private val activeBackendLabelState = androidx.compose.runtime.mutableStateOf("GLES")
    private val rewindFramesState = androidx.compose.runtime.mutableIntStateOf(0)
    private val statusToastState = androidx.compose.runtime.mutableStateOf<String?>(null)
    private val raSessionState = androidx.compose.runtime.mutableStateOf<RaGameSession?>(null)
    private val raHardcoreActive = AtomicBoolean(false)
    private val isBootCompleted = AtomicBoolean(false)
    private val raHardcoreActiveState = androidx.compose.runtime.mutableStateOf(false)
    private val showSwitchToHardcoreDialogState = androidx.compose.runtime.mutableStateOf(false)
    private val raStartupBannerState = androidx.compose.runtime.mutableStateOf<Pair<RaGameSession, Boolean>?>(null)
    private val raUnlockToastState = androidx.compose.runtime.mutableStateOf<RaUnlockToastData?>(null)
    private val raMeasuredPillState = androidx.compose.runtime.mutableStateOf<String?>(null)
    private val raActiveLeaderboardState = androidx.compose.runtime.mutableStateOf<RaActiveLeaderboardData?>(null)
    private val raPrimedMapState = androidx.compose.runtime.mutableStateOf<Map<Int, RaAchievementBadge>>(emptyMap())
    private val raMeasuredMapState = androidx.compose.runtime.mutableStateOf<Map<Int, RaMeasuredProgress>>(emptyMap())
    private val raRichPresenceState = androidx.compose.runtime.mutableStateOf("")
    @Volatile private var activeRaHash: String = ""
    @Volatile private var lastRaLoggedInState = false
    private var raPollJob: Job? = null
    private var raPingJob: Job? = null
    private var raBannerJob: Job? = null
    private var raUnlockToastJob: Job? = null
    private var raMeasuredPillJob: Job? = null
    private val videoWidthState = androidx.compose.runtime.mutableIntStateOf(1280)
    private val videoHeightState = androidx.compose.runtime.mutableIntStateOf(720)
    private val fpsValueState = androidx.compose.runtime.mutableIntStateOf(60)

    private val patchPickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) applySoftPatchFromUri(uri)
    }

    @Volatile private var glVpX = 0
    @Volatile private var glVpY = 0
    @Volatile private var vkVpY = 0
    @Volatile private var glVpW = 1
    @Volatile private var glVpH = 1
    @Volatile private var glSurfaceW = 1
    @Volatile private var glSurfaceH = 1
    @Volatile private var activeRotationDeg = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        if (AppOrientationManager.isLocked()) {
            AppOrientationManager.applyToActivity(this)
        }
        AppThemeManager.applyEdgeToEdgeTheme(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        inputManagerRef = getSystemService(android.hardware.input.InputManager::class.java)
        refreshConnectedGamepadState()
        val devListener = object : android.hardware.input.InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) = refreshConnectedGamepadState()
            override fun onInputDeviceRemoved(deviceId: Int) = refreshConnectedGamepadState()
            override fun onInputDeviceChanged(deviceId: Int) = refreshConnectedGamepadState()
        }
        inputDeviceListener = devListener
        inputManagerRef?.registerInputDeviceListener(devListener, android.os.Handler(android.os.Looper.getMainLooper()))
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    when {
                        showSwitchToHardcoreDialogState.value -> showSwitchToHardcoreDialogState.value = false
                        showRaAccountState.value -> showRaAccountState.value = false
                        showMultiplayerState.value -> showMultiplayerState.value = false
                        showRamFinderState.value -> showRamFinderState.value = false
                        showOverlayPickerState.value -> showOverlayPickerState.value = false
                        showSkinPickerState.value -> showSkinPickerState.value = false
                        else -> togglePauseMenu()
                    }
                }
            },
        )
        AppThemeManager.applyImmersiveFullscreen(this)

        val rawJson = intent.getStringExtra(EXTRA_ROM_JSON)
        romEntry = rawJson?.let { runCatching { json.decodeFromString<RomEntry>(it) }.getOrNull() }
        val rom = romEntry ?: run {
            Toast.makeText(this, getString(R.string.toast_open_rom_fail), Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        activeRomKey = RomRepository.getRomStorageKey(rom)
        refreshRomOverrides()
        activeSystem = rom.consoleSystem
        videoWidthState.intValue = 1280
        videoHeightState.intValue = 720
        drcSwappedState.value = WiiUPrefs.coreConfigState.value.displayMode == NativeCore.DISPLAY_MODE_DRC_ONLY

        ShaderRepository.ensureExtracted(this)
        shaderSource = runCatching {
            assets.open("storm_wiiu_lcd.glsl").bufferedReader().use { it.readText() }
        }.getOrDefault("")

        // Apply active per-game / per-system RetroArch .slangp shader immediately before renderer creation
        val initOverlay = WiiUPrefs.getOverlayProfile(activeSystem)
        NativeCore.nativeSetRetroArchShader(
            ShaderRepository.resolvePlayableSlangpPath(
                this,
                romOverrides.effectiveShaderPath(initOverlay.retroArchShaderPath),
            ),
        )

        refreshConnectedGamepadState()
        refreshDisplayHz()
        val initCfg = WiiUPrefs.coreConfigState.value
        val vkSupported = packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_VERSION) ||
            packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL) ||
            java.io.File("/system/lib64/libvulkan.so").exists() ||
            java.io.File("/system/lib/libvulkan.so").exists() ||
            java.io.File("/vendor/lib64/libvulkan.so").exists()
        activeGraphicsBackend = initCfg.graphicsBackend
        activeCustomDriverPath = initCfg.customVulkanDriverPath
        val wantVulkan = initCfg.graphicsBackend == 1 && vkSupported
        useVulkanState.value = wantVulkan
        activeBackendLabelState.value = if (wantVulkan) "Vulkan" else "OpenGL"
        refreshTelemetryAsync(wantVulkan)

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        romSupportsTilt = false
        romSupportsGyro = false
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

        // Single active video surface allocation: create GL or Vulkan view lazily on demand
        // (avoids allocating both EGL and Vulkan surfaces concurrently on Android 13 / Mali TV boxes).

        setContent {
            val initOverlayForTheme = WiiUPrefs.overlayStateFor(activeSystem).value
            val systemThemeOverride = remember(initOverlayForTheme.uiThemeKey) {
                initOverlayForTheme.uiThemeKey.takeIf { it.isNotBlank() }?.let { Theme.fromPreference(it) }
            }
            StormWatermelonTheme(themeOverride = systemThemeOverride) {
                val romOv = romOverridesState.value
                val skinKey = romOv.effectiveSkinKey(WiiUPrefs.skinStateFor(activeSystem).value)
                val skinDim = WiiUPrefs.skinDimmingStateFor(activeSystem).intValue
                val rawOverlayProfile = WiiUPrefs.overlayStateFor(activeSystem).value
                val overlayProfile = remember(rawOverlayProfile, romOv) { romOv.applyToOverlayProfile(rawOverlayProfile) }
                val coreCfg = WiiUPrefs.coreConfigState.value
                val autoSkinBezel = WiiUPrefs.autoSkinBezelOrientationState.value
                val aspectMode = romOv.effectiveAspect(coreCfg.aspectMode)
                val effectiveOverlayFilter = overlayProfile.shaderOverlay
                val isVulkanActive = useVulkanState.value

                LaunchedEffect(overlayProfile.retroArchShaderPath) {
                    val playable = com.stormwiiu.emulator.data.ShaderRepository.resolvePlayableSlangpPath(
                        this@EmulatorActivity,
                        overlayProfile.retroArchShaderPath,
                    )
                    NativeCore.nativeSetRetroArchShader(playable)
                    requestVideoRender()
                }

                LaunchedEffect(
                    effectiveOverlayFilter,
                    coreCfg.fsrSharpness,
                    coreCfg.fsrQualityMode,
                    coreCfg.frameGenerationEnabled,
                ) {
                    syncPostProcessConfig()
                    requestVideoRender()
                }

                BackHandler {
                    togglePauseMenu()
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                ) {
                    val density = LocalDensity.current
                    val wPx = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(1)
                    val hPx = with(density) { maxHeight.toPx() }.roundToInt().coerceAtLeast(1)
                    val isLandscape = wPx > hPx
                    val activeScreenCfg = if (isLandscape) overlayProfile.landscapeScreen else overlayProfile.portraitScreen
                    val orientationSkinId = remember(skinKey, activeSystem, coreCfg.consoleSkinEnabled, autoSkinBezel, isLandscape, romOv) {
                        val skinOn = romOv.effectiveSkinEnabled(coreCfg.consoleSkinEnabled, autoSkinBezel, isLandscape)
                        if (skinOn) WiiUSkinId.fromKey(skinKey, activeSystem) else WiiUSkinId.NONE
                    }

                    LaunchedEffect(activeScreenCfg.rotationDeg) {
                        activeRotationDeg = activeScreenCfg.rotationDeg
                        NativeCore.nativeGlesSetRotation(activeScreenCfg.rotationDeg)
                        requestVideoRender()
                    }

                    val vpDensity = androidx.compose.ui.platform.LocalDensity.current
                    val vpLayoutDir = androidx.compose.ui.platform.LocalLayoutDirection.current
                    val vpSafeInsets = WindowInsets.safeDrawing
                    val vpSafeL = vpSafeInsets.getLeft(vpDensity, vpLayoutDir).toFloat()
                    val vpSafeT = vpSafeInsets.getTop(vpDensity).toFloat()
                    val vpSafeR = vpSafeInsets.getRight(vpDensity, vpLayoutDir).toFloat()
                    val vpSafeB = vpSafeInsets.getBottom(vpDensity).toFloat()
                    val dualViewports = remember(
                        wPx, hPx, activeSystem, orientationSkinId, aspectMode,
                        coreCfg.displayMode, drcSwappedState.value,
                        videoWidthState.intValue, videoHeightState.intValue, activeScreenCfg,
                        vpSafeL, vpSafeT, vpSafeR, vpSafeB,
                    ) {
                        computeDualGameViewportRects(
                            containerW = wPx,
                            containerH = hPx,
                            skinId = orientationSkinId,
                            aspectMode = aspectMode,
                            displayMode = coreCfg.displayMode,
                            drcSwapped = drcSwappedState.value,
                            nativeW = videoWidthState.intValue,
                            nativeH = videoHeightState.intValue,
                            customScreen = activeScreenCfg,
                            safeLeftPx = vpSafeL,
                            safeTopPx = vpSafeT,
                            safeRightPx = vpSafeR,
                            safeBottomPx = vpSafeB,
                        )
                    }
                    val screenRect = dualViewports.tvRect
                    val secondaryScreenRect = dualViewports.drcRect
                    val primarySkinRect = if (
                        coreCfg.displayMode == NativeCore.DISPLAY_MODE_PIP &&
                        drcSwappedState.value &&
                        secondaryScreenRect != null
                    ) secondaryScreenRect else screenRect
                    val secondarySkinRect = if (coreCfg.displayMode == NativeCore.DISPLAY_MODE_SPLIT) {
                        secondaryScreenRect
                    } else null

                    SideEffect {
                        glVpX = screenRect.left.roundToInt()
                        glVpY = (hPx - screenRect.bottom).roundToInt().coerceAtLeast(0)
                        vkVpY = screenRect.top.roundToInt().coerceAtLeast(0)
                        glVpW = screenRect.width.roundToInt().coerceAtLeast(1)
                        glVpH = screenRect.height.roundToInt().coerceAtLeast(1)
                    }

                    val isDualDisplayMode = coreCfg.displayMode == NativeCore.DISPLAY_MODE_PIP ||
                        coreCfg.displayMode == NativeCore.DISPLAY_MODE_SPLIT
                    val drcTouchActive = drcSwappedState.value || isDualDisplayMode ||
                        coreCfg.displayMode == NativeCore.DISPLAY_MODE_DRC_ONLY
                    val drcTouchTarget = secondaryScreenRect ?: screenRect
                    @OptIn(ExperimentalComposeUiApi::class)
                    val videoMod = Modifier
                        .fillMaxSize()
                        .pointerInteropFilter { ev ->
                            if (nativeHandle != 0L && drcTouchActive && drcTouchTarget.width > 1f && drcTouchTarget.height > 1f) {
                                val action = ev.actionMasked
                                val insideTarget = !isDualDisplayMode || drcTouchTarget.contains(Offset(ev.x, ev.y))
                                if (!insideTarget && action == MotionEvent.ACTION_DOWN) return@pointerInteropFilter false
                                val pressed = (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) && insideTarget
                                val nx = ((ev.x - drcTouchTarget.left) / drcTouchTarget.width).coerceIn(0f, 1f)
                                val ny = ((ev.y - drcTouchTarget.top) / drcTouchTarget.height).coerceIn(0f, 1f)
                                drcTouchX = nx
                                drcTouchY = ny
                                drcTouchDown = pressed
                                val curMask = touchKeyMask.get() or physicalKeyMask.get() or sensorKeyMask.get() or axisKeyMask.get()
                                pushVpadState(curMask)
                                action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL
                            } else false
                        }
                    if (isVulkanActive) {
                        AndroidView(
                            factory = { ensureVkView() },
                            modifier = videoMod,
                        )
                    } else {
                        AndroidView(
                            factory = { ensureGlView() },
                            modifier = videoMod,
                        )
                    }

                    if (isDualDisplayMode && secondaryScreenRect != null && secondaryScreenRect.width > 4f && secondaryScreenRect.height > 4f) {
                        val drcBmp = drcOverlayBitmapState.value
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val drawDrc = {
                                if (drcBmp != null) {
                                    drawImage(
                                        image = drcBmp,
                                        srcOffset = IntOffset.Zero,
                                        srcSize = IntSize(drcBmp.width, drcBmp.height),
                                        dstOffset = IntOffset(secondaryScreenRect.left.roundToInt(), secondaryScreenRect.top.roundToInt()),
                                        dstSize = IntSize(
                                            secondaryScreenRect.width.roundToInt().coerceAtLeast(1),
                                            secondaryScreenRect.height.roundToInt().coerceAtLeast(1),
                                        ),
                                    )
                                } else {
                                    drawRect(
                                        color = Color(0xFF0E1626),
                                        topLeft = Offset(secondaryScreenRect.left, secondaryScreenRect.top),
                                        size = Size(secondaryScreenRect.width, secondaryScreenRect.height),
                                    )
                                }
                            }
                            if (coreCfg.displayMode == NativeCore.DISPLAY_MODE_PIP && drcSwappedState.value) {
                                val tvHole = Path().apply { addRect(screenRect) }
                                clipPath(tvHole, clipOp = ClipOp.Difference) {
                                    drawDrc()
                                }
                            } else {
                                drawDrc()
                            }
                            drawRect(
                                color = Color(0xFF009AC7).copy(alpha = 0.72f),
                                topLeft = Offset(secondaryScreenRect.left, secondaryScreenRect.top),
                                size = Size(secondaryScreenRect.width, secondaryScreenRect.height),
                                style = Stroke(width = 2.5f),
                            )
                        }
                    }

                    val effectiveSkinId = remember(orientationSkinId, activeScreenCfg, screenRect, wPx, hPx) {
                        val isFullscreenMode = activeScreenCfg.screenPreset == 1 ||
                            activeScreenCfg.screenPreset == 2 ||
                            (activeScreenCfg.useCustom && activeScreenCfg.widthFraction >= 0.96f && activeScreenCfg.heightFraction >= 0.88f)
                        if (isFullscreenMode && activeScreenCfg.hideSkinInFullscreen) WiiUSkinId.NONE else orientationSkinId
                    }

                    ConsoleSkinOverlayView(
                        skinId = effectiveSkinId,
                        screenRect = primarySkinRect,
                        secondaryScreenRect = secondarySkinRect,
                        dimmingPercent = skinDim,
                        modifier = Modifier.fillMaxSize(),
                        skinKeyOverride = if (effectiveSkinId != WiiUSkinId.NONE) skinKey else null,
                    )
                    val effectiveBezelStyle = romOv.effectiveBezelStyle(overlayProfile.bezelStyle, autoSkinBezel, isLandscape)
                    val showBezel = if (romOv.overrides.bezelOverride.isNotEmpty()) {
                        !effectiveBezelStyle.equals("none", ignoreCase = true)
                    } else if (autoSkinBezel) {
                        isLandscape
                    } else {
                        effectiveSkinId == WiiUSkinId.NONE
                    }
                    if (showBezel &&
                        com.stormwiiu.emulator.ui.emulator.skin.SystemBezelStyle.fromKey(effectiveBezelStyle) !=
                        com.stormwiiu.emulator.ui.emulator.skin.SystemBezelStyle.NONE
                    ) {
                        val isFullscreenMode = activeScreenCfg.screenPreset == 1 ||
                            activeScreenCfg.screenPreset == 2 ||
                            (activeScreenCfg.useCustom && activeScreenCfg.widthFraction >= 0.96f && activeScreenCfg.heightFraction >= 0.88f)
                        if (!isFullscreenMode || !activeScreenCfg.hideSkinInFullscreen) {
                            com.stormwiiu.emulator.ui.emulator.skin.ConsoleBezelOverlayView(
                                system = activeSystem,
                                profile = overlayProfile.copy(bezelStyle = effectiveBezelStyle),
                                screenRect = primarySkinRect,
                                secondaryScreenRect = secondarySkinRect,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    val isGamepadConn = isGamepadConnectedState.value
                    val hideGameplayForGamepad = coreCfg.hideTouchOnGamepad && isGamepadConn
                    androidx.compose.animation.AnimatedVisibility(
                        visible = coreCfg.showTouchControls && (!hideGameplayForGamepad || coreCfg.keepHotkeysOnGamepad),
                        enter = androidx.compose.animation.fadeIn(tween(200)),
                        exit = androidx.compose.animation.fadeOut(tween(200)),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                    VirtualGamepadOverlay(
                        system = activeSystem,
                        profile = overlayProfile,
                        fastForwardActive = fastForwardState.value,
                        rewindActive = rewindActiveState.value,
                        gameRect = screenRect,
                        onKeyMaskChanged = { mask ->
                            touchKeyMask.set(mask)
                            pushCombinedKeys()
                        },
                        onQuickSave = { saveStateSlot(0) },
                        onQuickLoad = { loadStateSlot(0) },
                        onToggleFastForward = {
                            val next = !fastForward.get()
                            val mult = applyFastForwardState(next)
                            val multLabel = when {
                                mult <= 0.01f || mult >= 10.0f -> getString(R.string.ff_speed_unlimited)
                                mult < 0.75f -> "0.5x"
                                else -> "${mult.roundToInt()}x"
                            }
                            showToast(if (next) "${getString(R.string.ff_speed_menu_title)} $multLabel" else getString(R.string.toast_ff_off))
                        },
                        onRewindTap = { performRewindStep() },
                        onSetFastForwardActive = { active ->
                            if (active != fastForward.get()) {
                                applyFastForwardState(active)
                            }
                        },
                        onSetRewindActive = { active ->
                            applyRewindActiveState(active)
                        },
                        onSelectFastForwardSpeed = { mult ->
                            WiiUPrefs.setFastForwardMultiplier(mult)
                            val normalized = WiiUPrefs.normalizeFastForwardMultiplier(mult)
                            if (fastForward.get() && nativeHandle != 0L) {
                                coreLock.withLock {
                                    if (nativeHandle != 0L) NativeCore.nativeSetFastForward(nativeHandle, normalized)
                                }
                            }
                            val label = when {
                                normalized <= 0.01f || normalized >= 10.0f -> getString(R.string.ff_speed_unlimited)
                                normalized < 0.75f -> "0.5x"
                                else -> "${normalized.roundToInt()}x"
                            }
                            showToast(getString(R.string.toast_ff_speed_set_fmt, label))
                        },
                        onSelectRewindSpeed = { spd ->
                            WiiUPrefs.setRewindSpeed(spd)
                            val label = com.stormwiiu.emulator.ui.emulator.overlay.formatRewindSpeedWheelLabel(spd)
                            showToast(getString(R.string.toast_rewind_speed_set_fmt, label))
                        },
                        onOpenMenu = { togglePauseMenu() },
                        onTakeScreenshot = { captureScreenshot() },
                        onTurboMaskChanged = { mask ->
                            touchTurboMask.set(mask)
                        },
                        hideGameplayControls = hideGameplayForGamepad,
                        onAnalogChanged = { lx, ly, rx, ry ->
                            touchLx = lx
                            touchLy = ly
                            touchRx = rx
                            touchRy = ry
                            pushCombinedKeys()
                        },
                        onDrcSwap = {
                            val next = !drcSwappedState.value
                            drcSwappedState.value = next
                            if (nativeHandle != 0L) {
                                NativeCore.nativeSetDrcSwap(nativeHandle, next)
                            }
                            showToast(getString(if (next) R.string.wiiu_drc_on_tv else R.string.wiiu_tv_primary))
                        },
                        drcSwapped = drcSwappedState.value,
                    )
                    }

                    if (coreCfg.showTranslateButton) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .stormTopSystemBarPadding()
                                .stormHorizontalSafePadding()
                                .padding(top = 50.dp, end = 12.dp)
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xCC0A0D16))
                                .border(1.dp, Color(0x8800E5FF), CircleShape)
                                .clickable { showToast(getString(R.string.ctrl_show_translate_title)) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Translate,
                                contentDescription = stringResource(R.string.ctrl_show_translate_title),
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    if (coreCfg.showFpsCounter) {
                        val fpsAlign = when (coreCfg.fpsCounterPosition) {
                            1 -> Alignment.TopEnd
                            2 -> Alignment.BottomStart
                            3 -> Alignment.BottomEnd
                            else -> Alignment.TopStart
                        }
                        val isTop = coreCfg.fpsCounterPosition == 0 || coreCfg.fpsCounterPosition == 1
                        EmulatorFpsBadge(
                            fpsState = fpsValueState,
                            modifier = Modifier
                                .align(fpsAlign)
                                .then(if (isTop) Modifier.stormTopSystemBarPadding() else Modifier.stormBottomSystemBarPadding())
                                .stormHorizontalSafePadding()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }

                    // RetroAchievements Section E Startup Mode Banner
                    AnimatedVisibility(
                        visible = raStartupBannerState.value != null,
                        enter = fadeIn() + slideInVertically { -it },
                        exit = fadeOut() + slideOutVertically { -it },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .stormTopSystemBarPadding()
                            .stormHorizontalSafePadding()
                            .padding(top = 12.dp, start = 16.dp, end = 16.dp),
                    ) {
                        raStartupBannerState.value?.let { (sess, hc) ->
                            RaStartupSessionBanner(session = sess, hardcore = hc)
                        }
                    }

                    // RetroAchievements Achievement Unlocked Toast
                    val notifAlign = if (WiiUPrefs.getRaNotifPosition() == "bottom") Alignment.BottomCenter else Alignment.TopCenter
                    AnimatedVisibility(
                        visible = raUnlockToastState.value != null,
                        enter = fadeIn() + slideInVertically { if (notifAlign == Alignment.TopCenter) -it else it },
                        exit = fadeOut() + slideOutVertically { if (notifAlign == Alignment.TopCenter) -it else it },
                        modifier = Modifier
                            .align(notifAlign)
                            .then(
                                if (notifAlign == Alignment.TopCenter) Modifier.stormTopSystemBarPadding()
                                else Modifier.stormBottomSystemBarPadding()
                            )
                            .stormHorizontalSafePadding()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                    ) {
                        raUnlockToastState.value?.let { toast ->
                            RaUnlockToastCard(toast = toast)
                        }
                    }

                    // RetroAchievements Primed Challenge Indicators
                    if (WiiUPrefs.isRaChallengeIndicators() && raPrimedMapState.value.isNotEmpty()) {
                        RaChallengeOverlayStrip(
                            primed = raPrimedMapState.value.values.toList(),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .stormTopSystemBarPadding()
                                .stormHorizontalSafePadding()
                                .padding(top = 12.dp, end = 12.dp),
                        )
                    }

                    // RetroAchievements Measured Progress Pill
                    if (WiiUPrefs.isRaProgressIndicators()) {
                        raMeasuredPillState.value?.let { pillText ->
                            RaMeasuredPill(
                                text = pillText,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .stormTopSystemBarPadding()
                                    .stormHorizontalSafePadding()
                                    .padding(top = 12.dp, start = 12.dp),
                            )
                        }
                    }

                    // RetroAchievements Active Leaderboard Tracker Pill
                    if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
                        raActiveLeaderboardState.value?.let { lbData ->
                            RaLeaderboardTrackerPill(
                                lb = lbData,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .stormBottomSystemBarPadding()
                                    .stormHorizontalSafePadding()
                                    .padding(end = 12.dp, bottom = 14.dp),
                            )
                        }
                    }

                    statusToastState.value?.let { msg ->
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .stormBottomSystemBarPadding()
                                .stormHorizontalSafePadding()
                                .padding(bottom = 22.dp, start = 16.dp, end = 16.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xEB1D5FD6), Color(0xEB2563EB))))
                                .border(1.5.dp, Color(0xCC60A5FA), RoundedCornerShape(14.dp))
                                .padding(horizontal = 18.dp, vertical = 9.dp),
                        ) {
                            Text(msg, color = Color.White, fontSize = 13.5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        }
                    }

                    if (cloudLaunchPreparingState.value) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xD905070E)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = Color(0xFF00E5FF))
                        }
                    }


                    // Wave 2: Floating In-Game SGW Walkthrough Overlay (never pauses gameplay)
                    StormWalkthroughHudHost(
                        gameTitle = rom.displayTitle,
                        platformName = "Wii U",
                        sgwPlatformId = 203,
                        isRaHardcore = raHardcoreActiveState.value,
                        onApplyCheat = { chTitle, chCode ->
                            if (raHardcoreActive.get()) false
                            else {
                                val rKey = RomRepository.getRomStorageKey(rom)
                                val list = WiiUPrefs.getCheatsForRom(rKey).toMutableList()
                                val existingIdx = list.indexOfFirst { it.code.trim().equals(chCode.trim(), ignoreCase = true) }
                                if (existingIdx >= 0) {
                                    list[existingIdx] = list[existingIdx].copy(enabled = true)
                                } else {
                                    list.add(CheatItem(id = "wt_${System.currentTimeMillis()}", name = chTitle, code = chCode.trim(), enabled = true))
                                }
                                WiiUPrefs.saveCheatsForRom(rKey, list)
                                applyCheats(list)
                                true
                            }
                        },
                    )

                    if (showPauseMenuState.value) {
                        val coverPath = remember(rom) {
                            BoxArtRepository.getCachedBoxArtPath(this@EmulatorActivity, rom, allowLibretro = true, allowRa = true)
                        }
                        PauseMenuOverlay(
                            rom = rom,
                            system = activeSystem,
                            boxArtPath = coverPath,
                            sessionStartMs = sessionStartMs,
                            activeCoreName = activeCoreLabelState.value,
                            activeBackendLabel = activeBackendLabelState.value,
                            fastForwardActive = fastForward.get(),
                            rewindAvailableFrames = rewindFramesState.intValue,
                            raSession = raSessionState.value,
                            raHardcoreActive = raHardcoreActiveState.value,
                            raRichPresence = raRichPresenceState.value,
                            raPrimedIds = raPrimedMapState.value.keys,
                            raMeasuredMap = raMeasuredMapState.value,
                            linkStatus = linkStatusState.value,
                            onResume = { setPaused(false) },
                            onQuickSave = { slot -> saveStateSlot(slot) },
                            onQuickLoad = { slot -> loadStateSlot(slot) },
                            onSaveSlot = { slot -> saveStateSlot(slot) },
                            onLoadSlot = { slot -> loadStateSlot(slot) },
                            onRewindStep = { performRewindStep() },
                            onToggleFastForward = {
                                val next = !fastForward.get()
                                applyFastForwardState(next)
                            },
                            onToggleHardcoreMode = { targetHc -> requestRaModeSwitch(targetHc) },
                            onHardcoreBlocked = { msg -> showToast(msg) },
                            onOpenSkinPicker = { showSkinPickerState.value = true },
                            onOpenOverlayPicker = { showOverlayPickerState.value = true },
                            onOpenLayoutEditor = {
                                val intent = Intent(this@EmulatorActivity, LayoutEditorActivity::class.java).apply {
                                    putExtra("system", activeSystem.name)
                                }
                                startActivity(intent)
                            },
                            onOpenRamFinder = {
                                if (raHardcoreActive.get()) {
                                    showToast(getString(R.string.ra_hardcore_blocked_ram_finder))
                                } else {
                                    showRamFinderState.value = true
                                }
                            },
                            onOpenMultiplayer = { showMultiplayerState.value = true },
                            onOpenRaAccount = { showRaAccountState.value = true },
                            onToggleDrcSwap = {
                                val next = !drcSwappedState.value
                                drcSwappedState.value = next
                                coreLock.withLock {
                                    if (nativeHandle != 0L) NativeCore.nativeSetDrcSwap(nativeHandle, next)
                                }
                                showToast(if (next) getString(R.string.wiiu_view_gamepad_drc) else getString(R.string.wiiu_view_tv))
                                setPaused(false)
                            },
                            onConfigApplied = { applyCoreConfig() },
                            onCheatsUpdated = { list -> applyCheats(list) },
                            onApplySoftPatch = {
                                if (raHardcoreActive.get()) {
                                    showToast(getString(R.string.ra_hardcore_blocked_patch))
                                } else {
                                    patchPickerLauncher.launch(arrayOf("*/*"))
                                }
                            },
                            onTakeScreenshot = { captureScreenshot() },
                            onOpenSettings = {
                                startActivity(
                                    Intent(this@EmulatorActivity, SettingsActivity::class.java).apply {
                                        putExtra("in_game", true)
                                    }
                                )
                            },
                            onReset = {
                                coreLock.withLock {
                                    if (nativeHandle != 0L) {
                                        NativeCore.nativeReset(nativeHandle)
                                        NativeCore.raReset(nativeHandle)
                                    }
                                }
                                raPrimedMapState.value = emptyMap()
                                raMeasuredMapState.value = emptyMap()
                                raActiveLeaderboardState.value = null
                                setPaused(false)
                            },
                            onExit = {
                                flushSram()
                                finish()
                            },
                            liveFrameBitmap = livePauseFrameState.value,
                        )
                    }

                    if (showMultiplayerState.value) {
                        MultiplayerDialog(
                            nativeHandle = nativeHandle,
                            romTitle = rom.displayTitle,
                            onConfigChanged = { applyCoreConfig() },
                            onDismiss = { showMultiplayerState.value = false },
                        )
                    }

                    if (showSkinPickerState.value) {
                        ConsoleSkinPickerDialog(
                            initialSystem = activeSystem,
                            onDismiss = { showSkinPickerState.value = false },
                        )
                    }

                    if (showOverlayPickerState.value) {
                        OverlayPickerDialog(
                            initialSystem = activeSystem,
                            liveFrameBitmap = livePauseFrameState.value,
                            onShaderChanged = { sys, path ->
                                if (sys == activeSystem) {
                                    NativeCore.nativeSetRetroArchShader(path)
                                    requestVideoRender()
                                }
                            },
                            onDismiss = { showOverlayPickerState.value = false },
                        )
                    }

                    if (showRamFinderState.value) {
                        val romKey = remember(rom) { RomRepository.getRomStorageKey(rom) }
                        RamCheatFinderDialog(
                            system = activeSystem,
                            onResetSearch = { region, size ->
                                coreLock.withLock {
                                    if (nativeHandle != 0L) NativeCore.nativeMemSearchReset(nativeHandle, region, size) else 0
                                }
                            },
                            onFilterSearch = { op, target ->
                                coreLock.withLock {
                                    if (nativeHandle != 0L) NativeCore.nativeMemSearchFilter(nativeHandle, op, target) else 0
                                }
                            },
                            onFetchResults = {
                                coreLock.withLock {
                                    if (nativeHandle == 0L) emptyList() else {
                                        val addrs = IntArray(64)
                                        val vals = IntArray(64)
                                        val n = NativeCore.nativeMemSearchGetResults(nativeHandle, addrs, vals)
                                        (0 until n).map { idx -> RamSearchHit(addrs[idx], vals[idx]) }
                                    }
                                }
                            },
                            onWriteValue = { region, offset, value, size ->
                                coreLock.withLock {
                                    nativeHandle != 0L && NativeCore.nativeWriteMemory(nativeHandle, region, offset, value, size) == 0
                                }
                            },
                            onAddAsCheat = { name, code ->
                                val cur = WiiUPrefs.getCheatsForRom(romKey)
                                val next = cur + CheatItem(UUID.randomUUID().toString(), name, code, true)
                                WiiUPrefs.saveCheatsForRom(romKey, next)
                                applyCheats(next)
                            },
                            onDismiss = { showRamFinderState.value = false },
                        )
                    }

                    if (showRaAccountState.value) {
                        RetroAchievementsAccountDialog(
                            onHardcoreChanged = { wantsHardcore ->
                                if (raSessionState.value != null || RetroAchievementsClient.isLoggedIn()) {
                                    requestRaModeSwitch(wantsHardcore)
                                } else {
                                    WiiUPrefs.setRaHardcore(wantsHardcore)
                                    if (wantsHardcore) WiiUPrefs.setRaRichPresence(true)
                                }
                            },
                            onDismiss = {
                                showRaAccountState.value = false
                                refreshRaSessionAsync()
                            },
                        )
                    }

                    if (showSwitchToHardcoreDialogState.value) {
                        RaSwitchToHardcoreConfirmDialog(
                            onConfirm = {
                                showSwitchToHardcoreDialogState.value = false
                                executeSwitchToHardcore()
                            },
                            onDismiss = {
                                showSwitchToHardcoreDialogState.value = false
                                WiiUPrefs.setRaHardcore(false)
                            },
                        )
                    }
                }
            }
        }

        bootNativeCore(rom)
    }

    private fun ensureGlView(): GLSurfaceView = glView ?: createGlSurfaceView().also { glView = it }

    private fun ensureVkView(): SurfaceView = vkView ?: createVulkanSurfaceView().also { vkView = it }

    private fun createGlSurfaceView(): GLSurfaceView = GLSurfaceView(this).apply {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        setRenderer(object : GLSurfaceView.Renderer {
            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                NativeCore.nativeGlesInit(shaderSource)
                val playable = ShaderRepository.resolvePlayableSlangpPath(
                    this@EmulatorActivity,
                    romOverrides.effectiveShaderPath(WiiUPrefs.getOverlayProfile(activeSystem).retroArchShaderPath),
                )
                NativeCore.nativeSetRetroArchShader(playable)
                syncPostProcessConfig()
            }

            override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                glSurfaceW = width.coerceAtLeast(1)
                glSurfaceH = height.coerceAtLeast(1)
                syncViewportForSurface(glSurfaceW, glSurfaceH)
                NativeCore.nativeGlesResize(glSurfaceW, glSurfaceH)
                updateSurfaceFrameRateHint(WiiUPrefs.coreConfigState.value.frameGenerationEnabled)
            }

            override fun onDrawFrame(gl: GL10?) {
                val h = nativeHandle
                if (h == 0L) return
                val cfg = WiiUPrefs.coreConfigState.value
                val romOv = romOverrides
                val overlayProf = WiiUPrefs.getOverlayProfile(activeSystem)
                val displayMode = romOv.effectiveFilter(overlayProf.shaderOverlay)
                val ghosting = 0f
                val ccStrength = if (cfg.colorCorrectionMode == NativeCore.CC_DISABLED) 0f else 1f
                val isGray = false
                val effectiveAspect = romOv.effectiveAspect(cfg.aspectMode)
                val intScale = effectiveAspect == 1
                coreLock.withLock {
                    NativeCore.nativeGlesRender(
                        h, glVpX, glVpY, glVpW, glVpH,
                        displayMode, ghosting, ccStrength, isGray, intScale,
                    )
                }
                refreshDrcOverlayIfNeeded(cfg.displayMode)
            }
        })
        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
    }

    private fun createVulkanSurfaceView(): SurfaceView = SurfaceView(this).apply {
        holder.addCallback(object : SurfaceHolder.Callback {
            private fun tryInitVulkanSurface(holder: SurfaceHolder, fallbackOnFail: Boolean) {
                val driverPath = WiiUPrefs.coreConfigState.value.customVulkanDriverPath
                val ok = vkLock.withLock {
                    NativeCore.nativeVkInit(
                        holder.surface,
                        driverPath,
                        applicationInfo.nativeLibraryDir,
                        cacheDir.absolutePath,
                    )
                }
                if (ok) {
                    vkRenderFailures.set(0)
                    vulkanReady.set(true)
                    activeBackendLabelState.value = "Vulkan"
                    val playable = ShaderRepository.resolvePlayableSlangpPath(
                        this@EmulatorActivity,
                        romOverrides.effectiveShaderPath(WiiUPrefs.getOverlayProfile(activeSystem).retroArchShaderPath),
                    )
                    NativeCore.nativeSetRetroArchShader(playable)
                    syncPostProcessConfig()
                    pendingVkRender.set(true)
                    refreshTelemetryAsync(true)
                } else if (fallbackOnFail) {
                    vkRenderFailures.set(0)
                    vulkanReady.set(false)
                    useVulkanState.value = false
                    activeBackendLabelState.value = "GLES"
                    glView?.onResume()
                    showToast(getString(R.string.toast_vulkan_fallback))
                    refreshTelemetryAsync(false)
                }
            }

            override fun surfaceCreated(holder: SurfaceHolder) {
                val frame = holder.surfaceFrame
                if (frame != null && frame.width() > 0 && frame.height() > 0) {
                    tryInitVulkanSurface(holder, fallbackOnFail = false)
                }
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                glSurfaceW = width.coerceAtLeast(1)
                glSurfaceH = height.coerceAtLeast(1)
                syncViewportForSurface(glSurfaceW, glSurfaceH)
                refreshConnectedGamepadState()
        refreshDisplayHz()
                if (!vulkanReady.get() && useVulkanState.value && width > 0 && height > 0) {
                    tryInitVulkanSurface(holder, fallbackOnFail = true)
                }
                if (vulkanReady.get()) {
                    vkLock.withLock { NativeCore.nativeVkResize(glSurfaceW, glSurfaceH) }
                    updateSurfaceFrameRateHint(WiiUPrefs.coreConfigState.value.frameGenerationEnabled)
                    pendingVkRender.set(true)
                }
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                vulkanReady.set(false)
                vkLock.withLock { NativeCore.nativeVkDestroy() }
            }
        })
    }


    private fun syncViewportForSurface(width: Int, height: Int) {
        val cw = width.coerceAtLeast(1)
        val ch = height.coerceAtLeast(1)
        val isLand = cw > ch
        val cfg = WiiUPrefs.coreConfigState.value
        val romOv = romOverrides
        val ov = WiiUPrefs.getOverlayProfile(activeSystem)
        val activeScreen = if (isLand) ov.landscapeScreen else ov.portraitScreen
        val skinKey = romOv.effectiveSkinKey(WiiUPrefs.getSkinKey(activeSystem))
        val autoSkinBezel = WiiUPrefs.autoSkinBezelOrientationState.value
        val skinOn = romOv.effectiveSkinEnabled(cfg.consoleSkinEnabled, autoSkinBezel, isLand)
        val skinId = if (skinOn) com.stormwiiu.emulator.ui.emulator.skin.WiiUSkinId.fromKey(skinKey, activeSystem) else com.stormwiiu.emulator.ui.emulator.skin.WiiUSkinId.NONE
        val dual = com.stormwiiu.emulator.ui.emulator.skin.computeDualGameViewportRects(
            containerW = cw,
            containerH = ch,
            skinId = skinId,
            aspectMode = romOv.effectiveAspect(cfg.aspectMode),
            displayMode = cfg.displayMode,
            drcSwapped = drcSwappedState.value,
            nativeW = videoWidthState.intValue,
            nativeH = videoHeightState.intValue,
            customScreen = activeScreen,
        )
        val rect = dual.tvRect
        glVpX = kotlin.math.round(rect.left).toInt()
        glVpY = kotlin.math.round(ch - rect.bottom).toInt().coerceAtLeast(0)
        vkVpY = kotlin.math.round(rect.top).toInt().coerceAtLeast(0)
        glVpW = kotlin.math.round(rect.width).toInt().coerceAtLeast(1)
        glVpH = kotlin.math.round(rect.height).toInt().coerceAtLeast(1)
    }

    private fun refreshDisplayHz(): Float {
        val hz = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display?.refreshRate ?: 60f
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay?.refreshRate ?: 60f
            }
        }.getOrDefault(60f)
        displayRefreshHz = hz
        return hz
    }

    private fun refreshTelemetryAsync(@Suppress("UNUSED_PARAMETER") expectVulkan: Boolean) {
        activityScope.launch(Dispatchers.IO) {
            val tel = com.stormwiiu.emulator.vulkandriver.VulkanDriverRepository.readGraphicsTelemetry(this@EmulatorActivity)
            val vkLabel = tel.vulkanDeviceApi.ifBlank { tel.vulkanInstanceApi }.let { ver ->
                if (ver.isNotBlank()) "Vulkan $ver" else "Vulkan"
            }
            val glesLabel = if (tel.glesVersion.isNotBlank()) "GLES ${tel.glesVersion}" else "GLES"
            withContext(Dispatchers.Main) {
                activeBackendLabelState.value = if (useVulkanState.value) vkLabel else glesLabel
            }
        }
    }

    private fun fallbackToOpenGlFromVulkan() {
        vulkanReady.set(false)
        vkRenderFailures.set(0)
        vkLock.withLock { NativeCore.nativeVkDestroy() }
        runOnUiThread {
            if (useVulkanState.value) {
                useVulkanState.value = false
                activeBackendLabelState.value = "GLES"
                glView?.let { gl -> gl.post { gl.onResume() } }
                showToast(getString(R.string.toast_vulkan_fallback))
                refreshTelemetryAsync(false)
            }
        }
    }

    private fun renderVulkanFrame() {
        if (!vulkanReady.get() || nativeHandle == 0L) return
        val cfg = WiiUPrefs.coreConfigState.value
        val romOv = romOverrides
        val overlayProf = WiiUPrefs.getOverlayProfile(activeSystem)
        val displayMode = romOv.effectiveFilter(overlayProf.shaderOverlay)
        val ghosting = 0f
        val ccStrength = if (cfg.colorCorrectionMode == NativeCore.CC_DISABLED) 0f else 1f
        val isGray = false
        val effectiveAspect = romOv.effectiveAspect(cfg.aspectMode)
        val intScale = effectiveAspect == 1
        var rendered = true
        vkLock.withLock {
            if (vulkanReady.get()) {
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        rendered = NativeCore.nativeVkRender(
                            nativeHandle,
                            glVpX,
                            vkVpY,
                            glVpW,
                            glVpH,
                            displayMode,
                            activeRotationDeg,
                            ghosting,
                            ccStrength,
                            isGray,
                            intScale,
                        )
                    }
                }
            }
        }
        if (rendered) {
            pendingVkRender.set(false)
            vkRenderFailures.set(0)
            refreshDrcOverlayIfNeeded(cfg.displayMode)
        } else if (vkRenderFailures.incrementAndGet() >= 45) {
            fallbackToOpenGlFromVulkan()
        }
    }

    private fun refreshDrcOverlayIfNeeded(displayMode: Int) {
        if (displayMode != NativeCore.DISPLAY_MODE_PIP && displayMode != NativeCore.DISPLAY_MODE_SPLIT) {
            if (drcOverlayBitmapState.value != null) {
                drcOverlayBitmapState.value = null
            }
            return
        }
        val nowNs = System.nanoTime()
        if (nowNs - lastDrcCopyNs < 16_000_000L) return
        val h = nativeHandle
        if (h == 0L) return
        lastDrcCopyNs = nowNs
        val drcW = NativeCore.DRC_WIDTH
        val drcH = NativeCore.DRC_HEIGHT
        val count = drcW * drcH
        val buf = drcPixelBuffer?.takeIf { it.size == count } ?: IntArray(count).also { drcPixelBuffer = it }
        val rc = coreLock.withLock {
            if (nativeHandle != 0L) {
                NativeCore.nativeCopyDrcFrame(nativeHandle, buf, drcW, NativeCore.PIXEL_FORMAT_BGRA8888)
            } else -1
        }
        if (rc != 0) return
        for (i in 0 until count) {
            buf[i] = buf[i] or 0xFF000000.toInt()
        }
        synchronized(drcBitmapLock) {
            val pair = drcBitmaps ?: arrayOf(
                Bitmap.createBitmap(drcW, drcH, Bitmap.Config.ARGB_8888),
                Bitmap.createBitmap(drcW, drcH, Bitmap.Config.ARGB_8888),
            ).also { drcBitmaps = it }
            val slot = drcBitmapSlot and 1
            drcBitmapSlot = slot xor 1
            val bmp = pair[slot]
            bmp.setPixels(buf, 0, drcW, 0, 0, drcW, drcH)
            drcOverlayBitmapState.value = bmp.asImageBitmap()
        }
    }

    private fun copyAssetTreeIfMissing(assetSubPath: String, dstDir: java.io.File) {
        val entries = runCatching { assets.list(assetSubPath) }.getOrNull()
        if (entries == null || entries.isEmpty()) {
            if (!dstDir.exists() || dstDir.length() < 16L) {
                dstDir.parentFile?.mkdirs()
                runCatching {
                    assets.open(assetSubPath).use { inp ->
                        FileOutputStream(dstDir).use { out -> inp.copyTo(out) }
                    }
                }
            }
            return
        }
        dstDir.mkdirs()
        entries.forEach { child ->
            copyAssetTreeIfMissing("$assetSubPath/$child", java.io.File(dstDir, child))
        }
    }

    private fun ensureBiosAssetsExtracted(biosRoot: java.io.File) {
        biosRoot.mkdirs()
        val keysDst = java.io.File(biosRoot, "keys.txt")
        if (!keysDst.exists() || keysDst.length() < 512L) {
            runCatching {
                assets.open("bios/keys.txt").use { inp ->
                    FileOutputStream(keysDst).use { out -> inp.copyTo(out) }
                }
            }
        }
        copyAssetTreeIfMissing("bios/resources", java.io.File(biosRoot, "resources"))
        copyAssetTreeIfMissing("bios/mlc01", java.io.File(biosRoot, "mlc01"))
    }

    private fun requestVideoRender() {
        if (useVulkanState.value) {
            if (Thread.currentThread() === emuThread) {
                renderVulkanFrame()
            } else {
                pendingVkRender.set(true)
            }
        } else {
            glView?.requestRender()
        }
    }

    private fun bootNativeCore(rom: RomEntry) {
        isBootCompleted.set(false)
        val seedLoggedIn = RetroAchievementsClient.isLoggedIn()
        val seedHc = seedLoggedIn && WiiUPrefs.isRaHardcore()
        lastRaLoggedInState = seedLoggedIn
        raHardcoreActive.set(seedHc)
        raHardcoreActiveState.value = seedHc
        activityScope.launch(Dispatchers.IO) {
            val effectiveRom = if (rom.isCloudSgw || rom.uriString.startsWith("sgw://")) {
                withContext(Dispatchers.Main) { cloudLaunchPreparingState.value = true }
                val prepared = SgwDirectPlayManager.streamAndMaterializeCloudRom(this@EmulatorActivity, rom, onProgress = { _, _ -> }, isCancelled = { false }).getOrNull()?.let { f -> rom.copy(uriString = android.net.Uri.fromFile(f).toString(), isCloudSgw = false) }
                withContext(Dispatchers.Main) { cloudLaunchPreparingState.value = false }
                prepared ?: run {
                    activityScope.launch(Dispatchers.Main) {
                        Toast.makeText(this@EmulatorActivity, getString(R.string.toast_rom_read_error), Toast.LENGTH_LONG).show()
                        finish()
                    }
                    return@launch
                }
            } else {
                rom
            }
            romEntry = effectiveRom

            val cachedRom = RomRepository.materializeRomToCache(this@EmulatorActivity, effectiveRom)
            if (cachedRom == null) {
                activityScope.launch(Dispatchers.Main) {
                    Toast.makeText(this@EmulatorActivity, getString(R.string.toast_rom_read_error), Toast.LENGTH_LONG).show()
                    finish()
                }
                return@launch
            }

            val patchFile = if (effectiveRom.softPatchUri.isNotBlank()) {
                RomRepository.materializeUriToCache(
                    this@EmulatorActivity,
                    Uri.parse(effectiveRom.softPatchUri),
                    "patches",
                )
            } else null

            val biosRoot = java.io.File(filesDir, "bios")
            ensureBiosAssetsExtracted(biosRoot)
            val mlcDir = java.io.File(biosRoot, "mlc01").apply { mkdirs() }
            val fontsDir = java.io.File(biosRoot, "resources").apply { mkdirs() }
            val cfgKeys = WiiUPrefs.coreConfigState.value.wiiUKeysPath.takeIf { it.isNotBlank() && java.io.File(it).isFile }
                ?: java.io.File(biosRoot, "keys.txt").absolutePath
            NativeCore.nativeSetCacheDir(cacheDir.absolutePath)
            NativeCore.nativePreinitSystemPaths(mlcDir.absolutePath, cfgKeys, fontsDir.absolutePath)

            val h = NativeCore.nativeCreate()
            if (h == 0L) {
                activityScope.launch(Dispatchers.Main) { finish() }
                return@launch
            }

            val raActiveHardcore = RetroAchievementsClient.isLoggedIn() && RetroAchievementsClient.isHardcore()
            raHardcoreActive.set(raActiveHardcore)
            runOnUiThread { raHardcoreActiveState.value = raActiveHardcore }

            coreLock.withLock {
                nativeHandle = h
                NativeCore.nativeSetSystemPaths(h, mlcDir.absolutePath, cfgKeys, fontsDir.absolutePath)
                applyCoreConfigLocked(h, effectiveRom)
                NativeCore.nativeSetDrcSwap(h, drcSwappedState.value)
                val rc = NativeCore.nativeLoadRomFile(h, cachedRom.absolutePath)
                if (rc != 0) {
                    NativeCore.nativeDestroy(h)
                    nativeHandle = 0L
                    activityScope.launch(Dispatchers.Main) {
                        Toast.makeText(this@EmulatorActivity, getString(R.string.toast_core_start_fail), Toast.LENGTH_LONG).show()
                        finish()
                    }
                    return@launch
                }

                if (patchFile != null) {
                    NativeCore.nativeApplyPatchFile(h, patchFile.absolutePath)
                }

                val sramFile = RomRepository.getSramFile(this@EmulatorActivity, rom)
                if (sramFile.exists() && sramFile.length() > 0L) {
                    NativeCore.nativeLoadSramFile(h, sramFile.absolutePath)
                }

                val wh = IntArray(2)
                val nativeFps = NativeCore.nativeGetVideoInfo(h, wh)
                if (wh[0] > 0 && wh[1] > 0) {
                    videoWidthState.intValue = wh[0]
                    videoHeightState.intValue = wh[1]
                }
                if (nativeFps in 30f..120f) {
                    targetFrameDurationNs = (1_000_000_000.0 / nativeFps.toDouble()).toLong()
                } else {
                    targetFrameDurationNs = FRAME_DURATION_NS
                }

                NativeCore.getRomInfo(h)?.let { info ->
                    val coreName = info.activeCore.ifBlank { NativeCore.CORE_BRAND_NAME }
                    activeCoreLabelState.value = coreName
                    RetroAchievementsClient.currentCoreName = coreName
                }

                // Sync Hardcore gatekeeper BEFORE running any frames (never load save states or cheats in Hardcore)
                NativeCore.setHardcoreMode(h, raActiveHardcore)
                if (raActiveHardcore || !romOverrides.effectiveCheatsEnabled()) {
                    NativeCore.nativeCheatsClear(h)
                } else {
                    val cheats = WiiUPrefs.getCheatsForRom(RomRepository.getRomStorageKey(rom))
                    applyCheatsLocked(h, cheats)
                }

                if (WiiUPrefs.coreConfigState.value.autoLoadOnStart && !raActiveHardcore) {
                    val autoFile = RomRepository.getStateFile(this@EmulatorActivity, effectiveRom, 0)
                    if (autoFile.isFile) {
                        NativeCore.nativeLoadStateFile(h, autoFile.absolutePath)
                    }
                }

                NativeCore.nativeSetAudioLatencyMs(h, romOverrides.effectiveAudioLatencyMs(WiiUPrefs.coreConfigState.value.audioLatencyMs))
                NativeCore.nativeSetAudioStereoPanorama(h, romOverrides.effectiveStereoPanorama(WiiUPrefs.coreConfigState.value.audioStereoPanorama))
                NativeCore.nativeAudioStart(h)
                if (WiiUPrefs.coreConfigState.value.audioMuted) {
                    NativeCore.nativeAudioPause(true)
                }
            }

            sessionStartMs = System.currentTimeMillis()
            syncPostProcessConfig()
            startEmulationLoop()
                isBootCompleted.set(true)

            // Lookup RetroAchievements & activate live rcheevos runtime if signed in
            lastRaLoggedInState = RetroAchievementsClient.isLoggedIn()
            if (lastRaLoggedInState) {
                val loadedHash = coreLock.withLock {
                    if (nativeHandle != 0L) NativeCore.raGetLoadedRomHash(nativeHandle) else null
                }
                val raHash = loadedHash?.takeIf { it.isNotBlank() }
                    ?: NativeCore.nativeComputeRaHash(cachedRom.absolutePath, rom.platform)
                if (!raHash.isNullOrBlank()) {
                    activeRaHash = raHash
                    val session = RetroAchievementsClient.lookupGameSession(raHash)
                    if (session != null) {
                        raSessionState.value = session
                        val activeHc = raHardcoreActive.get()
                        RetroAchievementsClient.startSession(session.gameId, raHash, activeHc)
                        coreLock.withLock {
                            if (nativeHandle != 0L) {
                                activateRaRuntimeLocked(nativeHandle, session, activeHc)
                            }
                        }
                        showRaStartupBanner(session, activeHc)
                        startRaLoops()
                    }
                }
            }
        }
    }

    private fun refreshRaSessionAsync() {
        val rom = romEntry ?: return
        if (!RetroAchievementsClient.isLoggedIn()) {
            raPollJob?.cancel()
            raPingJob?.cancel()
            raSessionState.value = null
            if (raHardcoreActive.get()) {
                raHardcoreActive.set(false)
                runOnUiThread { raHardcoreActiveState.value = false }
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        NativeCore.setHardcoreMode(nativeHandle, false)
                        NativeCore.raClearAll(nativeHandle)
                    }
                }
            }
            return
        }
        activityScope.launch(Dispatchers.IO) {
            val loadedHash = coreLock.withLock {
                if (nativeHandle != 0L) NativeCore.raGetLoadedRomHash(nativeHandle) else null
            }
            val raHash = loadedHash?.takeIf { it.isNotBlank() }
                ?: RomRepository.materializeRomToCache(this@EmulatorActivity, rom)?.let { cachedRom ->
                    NativeCore.nativeComputeRaHash(cachedRom.absolutePath, rom.platform)
                }
                ?: return@launch
            activeRaHash = raHash
            val session = RetroAchievementsClient.lookupGameSession(raHash) ?: return@launch
            val wasNull = raSessionState.value == null
            raSessionState.value = session
            if (wasNull) {
                val activeHc = RetroAchievementsClient.isHardcore()
                raHardcoreActive.set(activeHc)
                runOnUiThread { raHardcoreActiveState.value = activeHc }
                RetroAchievementsClient.startSession(session.gameId, raHash, activeHc)
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        NativeCore.setHardcoreMode(nativeHandle, activeHc)
                        applyCoreConfigLocked(nativeHandle, rom)
                        if (activeHc) NativeCore.nativeCheatsClear(nativeHandle)
                        activateRaRuntimeLocked(nativeHandle, session, activeHc)
                    }
                }
                showRaStartupBanner(session, activeHc)
                startRaLoops()
            }
        }
    }

    private fun sleepUntilNs(targetNs: Long, thermalThrottle: Boolean) {
        var remainingNs = targetNs - System.nanoTime()
        if (remainingNs <= 0L) return
        if (thermalThrottle) {
            LockSupport.parkNanos(remainingNs)
            return
        }
        if (remainingNs > 2_000_000L) {
            LockSupport.parkNanos(remainingNs - 1_500_000L)
        }
        while (isRunning.get() && !isPaused.get()) {
            remainingNs = targetNs - System.nanoTime()
            if (remainingNs <= 0L) break
            if (remainingNs > 400_000L) {
                Thread.yield()
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Thread.onSpinWait()
            } else {
                Thread.yield()
            }
        }
    }

    @Volatile private var lastHintedFrameRate: Float = -1f

    private fun updateSurfaceFrameRateHint(frameGenEnabled: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || displayRefreshHz < 75f) return
        val targetRate = if (frameGenEnabled) 120f else 60f
        if (lastHintedFrameRate == targetRate) return
        runOnUiThread {
            val activeSurface = if (useVulkanState.value) {
                vkView?.holder?.surface
            } else {
                glView?.holder?.surface
            }
            if (activeSurface != null && activeSurface.isValid) {
                runCatching {
                    activeSurface.setFrameRate(targetRate, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
                    lastHintedFrameRate = targetRate
                }
            }
        }
    }

    private fun syncPostProcessConfig() {
        val cfg = WiiUPrefs.coreConfigState.value
        val overlayProf = WiiUPrefs.getOverlayProfile(activeSystem)
        val effectiveFilter = romOverrides.effectiveFilter(overlayProf.shaderOverlay)
        val fsrMode = when (effectiveFilter) {
            NativeCore.FILTER_FSR1 -> 1
            NativeCore.FILTER_FSR3 -> 2
            else -> 0
        }
        runCatching {
            NativeCore.nativeSetPostProcess(
                fsrMode,
                cfg.fsrSharpness.coerceIn(0, 100) / 100f,
                cfg.fsrQualityMode.coerceIn(0, 5),
                cfg.frameGenerationEnabled,
            )
        }
        if (!cfg.frameGenerationEnabled) {
            runCatching { NativeCore.nativeSetFrameGenAlpha(0.0f) }
        }
        val dMode = cfg.depth3dMode.coerceIn(0, 3)
        val dStrength = cfg.depth3dStrength.coerceIn(25, 100) / 100f
        runCatching { NativeCore.nativeSetDepth3d(dMode, dStrength) }
        if (dMode != NativeCore.DEPTH_3D_GYRO_PARALLAX) {
            smoothDepthTiltX = 0f
            smoothDepthTiltY = 0f
            hasDepthBaseline = false
            runCatching { NativeCore.nativeSetDepth3dTilt(0f, 0f) }
        }
        if (dMode != activeDepth3dMode) {
            activeDepth3dMode = dMode
            if (isActivityResumed) {
                registerMotionSensorsIfNeeded()
            }
        }
        updateSurfaceFrameRateHint(cfg.frameGenerationEnabled)
    }

    private fun startEmulationLoop() {
        isRunning.set(true)
        emuThread = Thread({
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY)
            runCatching { NativeCore.nativeSetEmulationThreadTuning(pinBigCores = true, adpfEnabled = true) }
            var nextTickNs = System.nanoTime()
            var frameCounter = 0
            var fpsFrameCount = 0
            var fpsLastMs = System.currentTimeMillis()
            var wasRewinding = false
            var lastFastForwardMult = 1.0f
            var ffFrameAccum = 0.0f
            var lastPeriodicSaveMs = System.currentTimeMillis()

            while (isRunning.get()) {
                if (isPaused.get() || nativeHandle == 0L) {
                    if (nativeHandle != 0L && useVulkanState.value && pendingVkRender.get()) {
                        renderVulkanFrame()
                    }
                    try {
                        Thread.sleep(16)
                    } catch (_: InterruptedException) {
                        break
                    }
                    nextTickNs = System.nanoTime()
                    continue
                }

                val ff = fastForward.get()
                val cfg = WiiUPrefs.coreConfigState.value
                val rawFf = WiiUPrefs.normalizeFastForwardMultiplier(cfg.fastForwardMultiplier)
                val ffTargetMult = if (ff) {
                    if (raHardcoreActive.get()) rawFf.coerceAtLeast(1.0f) else rawFf
                } else {
                    1.0f
                }
                val isUnlimitedFf = ff && (ffTargetMult <= 0.01f || ffTargetMult >= 10.0f)
                val isHalfSpeedFf = ff && !isUnlimitedFf && ffTargetMult < 0.75f
                val mult = when {
                    !ff -> { ffFrameAccum = 0.0f; 1 }
                    isUnlimitedFf -> { ffFrameAccum = 0.0f; 8 }
                    isHalfSpeedFf -> { ffFrameAccum = 0.0f; 1 }
                    else -> {
                        ffFrameAccum += ffTargetMult
                        val steps = ffFrameAccum.toInt().coerceAtLeast(1)
                        ffFrameAccum -= steps
                        steps
                    }
                }
                val isRewindingHeld = (rewindHeld.get() || rewindActive.get()) && !raHardcoreActive.get()

                if (isRewindingHeld) {
                    if (!wasRewinding) {
                        wasRewinding = true
                        NativeCore.nativeSetRewindActive(nativeHandle, true)
                        NativeCore.nativeAudioPause(shouldMuteAudio())
                    }
                    var didRewind = false
                    var emptyBuffer = false
                    coreLock.withLock {
                        if (nativeHandle != 0L) {
                            val m = cfg.rewindSpeed.coerceIn(0.5f, 4.0f)
                            val effInterval = cfg.rewindInterval.coerceAtLeast(1).toFloat()
                            val rwSpeed = (when {
                                m <= 0.55f -> 0.10f
                                m <= 1.05f -> 0.25f
                                m <= 1.55f -> 0.50f
                                m <= 2.05f -> 1.00f
                                m <= 3.05f -> 2.00f
                                else -> 3.50f
                            } / effInterval)
                            val rc = NativeCore.nativeRewindStepSpeed(nativeHandle, rwSpeed)
                            if (rc == 0) {
                                didRewind = true
                                rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(nativeHandle)
                            } else {
                                rewindFramesState.intValue = 0
                                emptyBuffer = true
                            }
                        }
                    }
                    if (emptyBuffer && rewindActive.get()) {
                        rewindActive.set(false)
                        runOnUiThread { rewindActiveState.value = false }
                        wasRewinding = false
                        NativeCore.nativeSetRewindActive(nativeHandle, false)
                        NativeCore.nativeAudioPause(shouldMuteAudio())
                        showToast(getString(R.string.toast_rewind_empty))
                    }
                    if (didRewind) {
                        requestVideoRender()
                    }
                    frameCounter++
                    val remainingNs = nextTickNs + targetFrameDurationNs - System.nanoTime()
                    if (remainingNs > 0L) {
                        sleepUntilNs(System.nanoTime() + remainingNs.coerceAtMost(targetFrameDurationNs), isThermalThrottled.get())
                    }
                    nextTickNs = System.nanoTime()
                    continue
                }
                if (wasRewinding) {
                    wasRewinding = false
                    NativeCore.nativeSetRewindActive(nativeHandle, false)
                    NativeCore.nativeAudioPause(shouldMuteAudio())
                }

                val effFfMult = ffTargetMult
                if (effFfMult != lastFastForwardMult) {
                    lastFastForwardMult = effFfMult
                    coreLock.withLock {
                        if (nativeHandle != 0L) NativeCore.nativeSetFastForward(nativeHandle, effFfMult)
                    }
                }

                val turboHz = cfg.turboRateHz.coerceIn(5, 30)
                val halfPeriod = (30 / turboHz).coerceAtLeast(1)
                val turboPulse = ((frameCounter / halfPeriod) % 2) == 0
                val activeTurboBits = if (turboPulse) {
                    touchTurboMask.get() or physicalTurboMask.get() or axisTurboMask.get()
                } else {
                    0
                }
                val combinedKeys = touchKeyMask.get() or physicalKeyMask.get() or sensorKeyMask.get() or axisKeyMask.get() or activeTurboBits
                val activeTurboBitsP2 = if (turboPulse) {
                    physicalTurboMaskP2.get() or axisTurboMaskP2.get()
                } else {
                    0
                }
                val combinedKeysP2 = physicalKeyMaskP2.get() or axisKeyMaskP2.get() or activeTurboBitsP2

                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        pushVpadState(combinedKeys)
                        NativeCore.nativeSetPlayerInput(nativeHandle, 1, combinedKeysP2, physLxP2, physLyP2, physRxP2, physRyP2)
                        for (i in 0 until mult) {
                            NativeCore.nativeRunFrame(nativeHandle)
                        }
                    }
                }

                val skip = cfg.frameSkip.coerceIn(0, 4)
                val thermalThrottle = isThermalThrottled.get()
                val shouldRender = skip == 0 || (frameCounter % (skip + 1)) == 0
                val canHalfFrameGen = !useVulkanState.value || displayRefreshHz >= 85f
                val frameGenActive = cfg.frameGenerationEnabled && canHalfFrameGen && !ff && !thermalThrottle && skip == 0

                if (shouldRender || (useVulkanState.value && pendingVkRender.get())) {
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                    requestVideoRender()
                } else if (!frameGenActive) {
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                }

                frameCounter++
                fpsFrameCount++
                val nowFpsMs = System.currentTimeMillis()
                val elapsedFpsMs = nowFpsMs - fpsLastMs
                if (elapsedFpsMs >= 500L) {
                    val measured = ((fpsFrameCount * 1000L) / elapsedFpsMs).toInt().coerceAtLeast(0)
                    fpsValueState.intValue = measured
                    fpsFrameCount = 0
                    fpsLastMs = nowFpsMs
                }
                if (frameCounter % 300 == 0) {
                    flushSramIfDirty()
                }
                val periodicMin = cfg.periodicAutoSaveMin
                if (periodicMin > 0 && !raHardcoreActive.get() && (nowFpsMs - lastPeriodicSaveMs) >= periodicMin * 60_000L) {
                    lastPeriodicSaveMs = nowFpsMs
                    saveStateSlot(0)
                }

                val stepDurationNs = when {
                    isHalfSpeedFf -> targetFrameDurationNs * 2L
                    slowMotion.get() && !ff -> targetFrameDurationNs * 2L
                    else -> targetFrameDurationNs
                }
                if (!isUnlimitedFf) {
                    nextTickNs += stepDurationNs
                    val remainingBefore = nextTickNs - System.nanoTime()
                    if (remainingBefore < -stepDurationNs * 4) {
                        nextTickNs = System.nanoTime()
                    } else if (remainingBefore > 0L) {
                        if (frameGenActive) {
                            val midTickNs = nextTickNs - (stepDurationNs / 2L)
                            sleepUntilNs(midTickNs, thermalThrottle)
                            if (isRunning.get() && !isPaused.get() && !fastForward.get()) {
                                NativeCore.nativeSetFrameGenAlpha(0.5f)
                                requestVideoRender()
                            }
                        }
                        sleepUntilNs(nextTickNs, thermalThrottle)
                    }
                } else {
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                    nextTickNs = System.nanoTime()
                }
            }
        }, "StormWiiUEmuThread").apply { start() }
    }

    private fun applyCoreConfig() {
        val rom = romEntry ?: return
        refreshRomOverrides()
        coreLock.withLock {
            if (nativeHandle != 0L) applyCoreConfigLocked(nativeHandle, rom)
        }
        NativeCore.nativeAudioPause(shouldMuteAudio())
        syncPostProcessConfig()
        requestVideoRender()
    }

    private fun applyCoreConfigLocked(h: Long, @Suppress("UNUSED_PARAMETER") rom: RomEntry) {
        val cfg = WiiUPrefs.coreConfigState.value
        val romOv = romOverrides
        val overlayProf = WiiUPrefs.getOverlayProfile(activeSystem)
        val effFilter = romOv.effectiveFilter(overlayProf.shaderOverlay)
        val hc = raHardcoreActive.get()
        val thermalThrottle = isThermalThrottled.get()
        val effRewindEnabled = if (hc) false else cfg.rewindEnabled
        val effCompilerMode = romOv.effectiveCompilerMode(cfg)
        val effResScale = romOv.effectiveResolutionScale(cfg.resolutionScale, thermalThrottle)

        NativeCore.nativeSetConfig(
            h,
            effCompilerMode,
            cfg.regionMode,
            cfg.tvResolutionMode,
            cfg.displayMode,
            cfg.fsr31QualityTier,
            cfg.asyncShaderCompile,
            cfg.colorCorrectionMode,
            effFilter,
            cfg.audioHighpassMode,
            cfg.audioInterpMode,
            cfg.masterVolume,
            effRewindEnabled,
            cfg.rewindBufferMb,
            cfg.rewindInterval,
            cfg.dynamicRateControl,
            cfg.drcMaxSkew,
            WiiUPrefs.getEffectiveOptimizationProfile(),
        )
        NativeCore.nativeSetUpscale(
            h,
            effResScale,
            if (thermalThrottle) NativeCore.UPSCALE_NONE else cfg.upscaleMode,
        )
        NativeCore.nativeSetAudioLatencyMs(h, romOv.effectiveAudioLatencyMs(cfg.audioLatencyMs))
        NativeCore.nativeSetAudioStereoPanorama(h, romOv.effectiveStereoPanorama(cfg.audioStereoPanorama))
        NativeCore.nativeSetPerformance(h, if (hc) 100 else cfg.cpuOverclockPct, cfg.frameSkip)
        NativeCore.nativeSetRunAheadFrames(h, if (thermalThrottle) 0 else cfg.runAheadFrames)
        val wh = IntArray(2)
        val nativeFps = NativeCore.nativeGetVideoInfo(h, wh)
        if (nativeFps in 30f..120f) {
            targetFrameDurationNs = (1_000_000_000.0 / nativeFps.toDouble()).toLong()
        }
        NativeCore.getRomInfo(h)?.let { info ->
            val coreName = info.activeCore.ifBlank { NativeCore.CORE_BRAND_NAME }
            activeCoreLabelState.value = coreName
            RetroAchievementsClient.currentCoreName = coreName
        }
    }

    private fun refreshLinkStatus(): LinkStatusInfo {
        val st = LinkStatusInfo()
        linkStatusState.value = st
        return st
    }

    private fun applyCheats(cheats: List<CheatItem>) {
        if (raHardcoreActive.get()) {
            coreLock.withLock {
                if (nativeHandle != 0L) NativeCore.nativeCheatsClear(nativeHandle)
            }
            showToast(getString(R.string.ra_hardcore_blocked_cheats))
            return
        }
        coreLock.withLock {
            if (nativeHandle != 0L) {
                if (romOverrides.effectiveCheatsEnabled()) applyCheatsLocked(nativeHandle, cheats)
                else NativeCore.nativeCheatsClear(nativeHandle)
            }
        }
    }

    private fun applyCheatsLocked(h: Long, cheats: List<CheatItem>) {
        NativeCore.nativeCheatsClear(h)
        cheats.forEach { c ->
            if (c.enabled) {
                c.code.split(Regex("\r?\n"))
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { line ->
                        NativeCore.nativeCheatAdd(h, c.name, line, true)
                    }
            }
        }
    }

    private fun saveStateSlot(slot: Int) {
        val rom = romEntry ?: return
        val file = RomRepository.getStateFile(this, rom, slot)
        val thumbFile = RomRepository.getStateThumbFile(this, rom, slot)
        coreLock.withLock {
            if (nativeHandle == 0L) return
            val rc = NativeCore.nativeSaveStateFile(nativeHandle, file.absolutePath)
            if (rc == 0) {
                val progFile = java.io.File("${file.absolutePath}.raprog")
                if (raSessionState.value != null) {
                    val progBytes = NativeCore.raSerializeProgress(nativeHandle)
                    if (progBytes != null && progBytes.isNotEmpty()) {
                        runCatching { progFile.writeBytes(progBytes) }
                    } else if (progFile.exists()) {
                        progFile.delete()
                    }
                }
                val wh = IntArray(2)
                NativeCore.nativeGetVideoInfo(nativeHandle, wh)
                val w = wh[0].coerceAtLeast(160)
                val h = wh[1].coerceAtLeast(144)
                val px = IntArray(w * h)
                if (NativeCore.nativeCopyFrame(nativeHandle, px, w, NativeCore.PIXEL_FORMAT_RGBA8888) == 0) {
                    for (i in px.indices) {
                        val v = px[i]
                        val r = v and 0xFF
                        val g = (v ushr 8) and 0xFF
                        val b = (v ushr 16) and 0xFF
                        px[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    }
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.setPixels(px, 0, w, 0, 0, w, h)
                    runCatching {
                        FileOutputStream(thumbFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
                    }
                    bmp.recycle()
                }
                showToast(if (slot == 0) getString(R.string.toast_quicksave_ok) else getString(R.string.toast_slot_saved_fmt, slot))
            }
        }
    }

    private fun captureLiveFrameBitmap(): Bitmap? {
        return coreLock.withLock {
            if (nativeHandle == 0L) return@withLock null
            val wh = IntArray(2)
            NativeCore.nativeGetVideoInfo(nativeHandle, wh)
            val w = wh[0].coerceAtLeast(160)
            val h = wh[1].coerceAtLeast(144)
            val px = IntArray(w * h)
            if (NativeCore.nativeCopyFrame(nativeHandle, px, w, NativeCore.PIXEL_FORMAT_RGBA8888) != 0) {
                return@withLock null
            }
            for (i in px.indices) {
                val v = px[i]
                val r = v and 0xFF
                val g = (v ushr 8) and 0xFF
                val b = (v ushr 16) and 0xFF
                px[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
            runCatching {
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                    setPixels(px, 0, w, 0, 0, w, h)
                }
            }.getOrNull()
        }
    }

    private fun captureScreenshot() {
        val rom = romEntry ?: return
        coreLock.withLock {
            if (nativeHandle == 0L) return
            val wh = IntArray(2)
            NativeCore.nativeGetVideoInfo(nativeHandle, wh)
            val w = wh[0].coerceAtLeast(160)
            val h = wh[1].coerceAtLeast(144)
            val px = IntArray(w * h)
            if (NativeCore.nativeCopyFrame(nativeHandle, px, w, NativeCore.PIXEL_FORMAT_RGBA8888) == 0) {
                for (i in px.indices) {
                    val v = px[i]
                    val r = v and 0xFF
                    val g = (v ushr 8) and 0xFF
                    val b = (v ushr 16) and 0xFF
                    px[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.setPixels(px, 0, w, 0, 0, w, h)
                val dir = StormUserStorage.resolveSubdir(this, "screenshots")
                val safeTitle = rom.displayTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "shot" }
                val outFile = java.io.File(dir, "${safeTitle}_${System.currentTimeMillis()}.png")
                val saved = runCatching {
                    FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    true
                }.getOrDefault(false)
                bmp.recycle()
                showToast(if (saved) getString(R.string.toast_screenshot_saved_fmt, outFile.name) else getString(R.string.toast_screenshot_fail))
            }
        }
    }

    private fun applySoftPatchFromUri(uri: Uri) {
        if (raHardcoreActive.get()) {
            showToast(getString(R.string.ra_hardcore_blocked_patch))
            return
        }
        val cachePatch = java.io.File(cacheDir, "active_soft_patch_${System.currentTimeMillis()}.patch")
        val copied = runCatching {
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(cachePatch).use { output -> input.copyTo(output) }
            }
            cachePatch.exists() && cachePatch.length() > 4L
        }.getOrDefault(false)
        if (!copied) {
            cachePatch.delete()
            showToast(getString(R.string.toast_patch_read_fail))
            return
        }
        val rc = coreLock.withLock {
            if (nativeHandle == 0L) -1 else NativeCore.nativeApplyPatchFile(nativeHandle, cachePatch.absolutePath)
        }
        cachePatch.delete()
        if (rc == 0) {
            setPaused(false)
            showToast(getString(R.string.toast_patch_applied))
        } else {
            showToast(getString(R.string.toast_patch_incompatible))
        }
    }

    private fun loadStateSlot(slot: Int) {
        if (raHardcoreActive.get()) {
            showToast(getString(R.string.ra_hardcore_blocked_load_state))
            return
        }
        val rom = romEntry ?: return
        val file = RomRepository.getStateFile(this, rom, slot)
        if (!file.exists()) {
            showToast(getString(R.string.toast_slot_empty_fmt, slot))
            return
        }
        coreLock.withLock {
            if (nativeHandle == 0L) return
            val rc = NativeCore.nativeLoadStateFile(nativeHandle, file.absolutePath)
            if (rc == NativeCore.STORM_ERR_HARDCORE_BLOCKED) {
                showToast(getString(R.string.ra_hardcore_blocked_load_state))
            } else if (rc == 0) {
                val progFile = java.io.File("${file.absolutePath}.raprog")
                if (progFile.exists() && raSessionState.value != null) {
                    runCatching {
                        val bytes = progFile.readBytes()
                        if (bytes.isNotEmpty()) {
                            NativeCore.raDeserializeProgress(nativeHandle, bytes)
                        }
                    }
                }
                requestVideoRender()
                showToast(if (slot == 0) getString(R.string.toast_quickload_ok) else getString(R.string.toast_slot_loaded_fmt, slot))
            }
        }
    }

    private fun performRewindStep() {
        if (raHardcoreActive.get()) {
            showToast(getString(R.string.ra_hardcore_blocked_rewind))
            return
        }
        coreLock.withLock {
            if (nativeHandle == 0L) return
            NativeCore.nativeFlushRewindAudio(nativeHandle)
            val rc = NativeCore.nativeRewindStepSpeed(
                nativeHandle,
                WiiUPrefs.coreConfigState.value.rewindSpeed.coerceIn(0.5f, 4.0f),
            )
            if (rc == NativeCore.STORM_ERR_HARDCORE_BLOCKED) {
                showToast(getString(R.string.ra_hardcore_blocked_rewind))
            } else if (rc == 0) {
                rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(nativeHandle)
                requestVideoRender()
            } else {
                showToast(getString(R.string.toast_rewind_empty))
            }
        }
    }

    private fun shouldMuteAudio(): Boolean {
        val cfg = WiiUPrefs.coreConfigState.value
        return isPaused.get() || cfg.audioMuted || rewindHeld.get() || rewindActive.get() || (fastForward.get() && cfg.muteAudioOnFastForward)
    }

    private fun applyRewindActiveState(enabled: Boolean) {
        if (enabled && raHardcoreActive.get()) {
            rewindActive.set(false)
            rewindActiveState.value = false
            showToast(getString(R.string.ra_hardcore_blocked_rewind))
            return
        }
        if (enabled && fastForward.get()) {
            applyFastForwardState(false)
        }
        rewindActive.set(enabled)
        rewindActiveState.value = enabled
        if (nativeHandle != 0L) {
            if (!enabled) {
                NativeCore.nativeSetRewindActive(nativeHandle, false)
            } else {
                NativeCore.nativeFlushRewindAudio(nativeHandle)
            }
        }
        NativeCore.nativeAudioPause(shouldMuteAudio())
    }

    private fun applyFastForwardState(enabled: Boolean): Float {
        if (enabled && (rewindActive.get() || rewindHeld.get())) {
            applyRewindActiveState(false)
        }
        fastForward.set(enabled)
        fastForwardState.value = enabled
        val cfg = WiiUPrefs.coreConfigState.value
        val rawMult = if (enabled) WiiUPrefs.normalizeFastForwardMultiplier(cfg.fastForwardMultiplier) else 1.0f
        val mult = if (raHardcoreActive.get()) rawMult.coerceAtLeast(1.0f) else rawMult
        val nativeMult = if (enabled) mult else 1.0f
        coreLock.withLock {
            if (nativeHandle != 0L) NativeCore.nativeSetFastForward(nativeHandle, nativeMult)
        }
        NativeCore.nativeAudioPause(shouldMuteAudio())
        return mult
    }

    private fun togglePauseMenu() {
        setPaused(!showPauseMenuState.value)
    }

    private fun setPaused(paused: Boolean) {
        if (paused && rewindActive.get()) {
            applyRewindActiveState(false)
        }
        isPaused.set(paused)
        showPauseMenuState.value = paused
        NativeCore.nativeAudioPause(shouldMuteAudio())
        if (paused) {
            coreLock.withLock {
                if (nativeHandle != 0L) {
                    rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(nativeHandle)
                }
            }
            livePauseFrameState.value = captureLiveFrameBitmap()
            flushSramIfDirty()
        } else if (!showOverlayPickerState.value) {
            livePauseFrameState.value = null
        }
    }

    private fun pushVpadState(mask: Int) {
        val h = nativeHandle
        if (h == 0L) return
        val lx = if (kotlin.math.abs(touchLx) >= kotlin.math.abs(physLx)) touchLx else physLx
        val ly = if (kotlin.math.abs(touchLy) >= kotlin.math.abs(physLy)) touchLy else physLy
        val rx = if (kotlin.math.abs(touchRx) >= kotlin.math.abs(physRx)) touchRx else physRx
        val ry = if (kotlin.math.abs(touchRy) >= kotlin.math.abs(physRy)) touchRy else physRy
        NativeCore.nativeSetVpadInput(
            h, mask,
            lx, ly, rx, ry,
            drcTouchX, drcTouchY, drcTouchDown,
            lastGyroX, lastGyroY, lastGyroZ,
            lastAccelX, lastAccelY, lastAccelZ,
        )
        NativeCore.nativeSetPlayerInput(h, 0, mask, lx, ly, rx, ry)
    }

    private fun pushCombinedKeys() {
        val combined = touchKeyMask.get() or physicalKeyMask.get() or sensorKeyMask.get() or axisKeyMask.get()
        pushVpadState(combined)
        val h = nativeHandle
        if (h != 0L) {
            val combinedP2 = physicalKeyMaskP2.get() or axisKeyMaskP2.get()
            NativeCore.nativeSetPlayerInput(h, 1, combinedP2, physLxP2, physLyP2, physRxP2, physRyP2)
        }
    }

    private fun flushSramIfDirty() {
        val rom = romEntry ?: return
        coreLock.withLock {
            if (nativeHandle != 0L && NativeCore.nativeIsSramDirty(nativeHandle)) {
                val sramFile = RomRepository.getSramFile(this, rom)
                NativeCore.nativeSaveSramFile(nativeHandle, sramFile.absolutePath)
            }
        }
    }

    private fun flushSram() {
        val rom = romEntry ?: return
        coreLock.withLock {
            if (nativeHandle != 0L) {
                val sramFile = RomRepository.getSramFile(this, rom)
                NativeCore.nativeSaveSramFile(nativeHandle, sramFile.absolutePath)
            }
        }
        if (sessionStartMs > 0L) {
            val deltaSec = ((System.currentTimeMillis() - sessionStartMs) / 1000L).coerceAtLeast(0L)
            sessionStartMs = System.currentTimeMillis()
            val list = WiiUPrefs.getCachedRoms().map {
                if (it.uriString == rom.uriString) {
                    it.copy(
                        lastPlayedEpochMs = System.currentTimeMillis(),
                        totalPlaySeconds = it.totalPlaySeconds + deltaSec,
                    )
                } else it
            }
            WiiUPrefs.saveCachedRoms(list)
        }
    }

    private fun showToast(msg: String) {
        activityScope.launch(Dispatchers.Main) {
            statusToastState.value = msg
            kotlinx.coroutines.delay(1800)
            if (statusToastState.value == msg) statusToastState.value = null
        }
    }

    private fun registerMotionSensorsIfNeeded() {
        val mgr = sensorManager ?: return
        mgr.unregisterListener(this)
        depthUsesRotationVector = false
        hasDepthBaseline = false
        smoothDepthTiltX = 0f
        smoothDepthTiltY = 0f
        val wantDepthParallax = WiiUPrefs.coreConfigState.value.depth3dMode == NativeCore.DEPTH_3D_GYRO_PARALLAX

        val rotSensor = if (wantDepthParallax) {
            mgr.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
                ?: mgr.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        } else null
        if (rotSensor != null) {
            depthUsesRotationVector = true
            mgr.registerListener(this, rotSensor, SensorManager.SENSOR_DELAY_GAME)
        }

        if (wantDepthParallax && !depthUsesRotationVector) {
            mgr.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
                mgr.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun registerThermalListenerApi29() {
        val pm = powerManager ?: return
        val initialThrottled = pm.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
        if (isThermalThrottled.getAndSet(initialThrottled) != initialThrottled) {
            applyCoreConfig()
        }
        val listener = (thermalListenerObj as? PowerManager.OnThermalStatusChangedListener)
            ?: PowerManager.OnThermalStatusChangedListener { status ->
                val throttle = status >= PowerManager.THERMAL_STATUS_MODERATE
                if (isThermalThrottled.getAndSet(throttle) != throttle) {
                    activityScope.launch(Dispatchers.IO) { applyCoreConfig() }
                }
            }.also { thermalListenerObj = it }
        runCatching { pm.addThermalStatusListener(listener) }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun unregisterThermalListenerApi29() {
        val pm = powerManager ?: return
        val listener = thermalListenerObj as? PowerManager.OnThermalStatusChangedListener ?: return
        runCatching { pm.removeThermalStatusListener(listener) }
    }

    override fun onResume() {
        super.onResume()
        isActivityResumed = true
        supportActionBar?.hide()
        if (AppOrientationManager.isLocked()) {
            AppOrientationManager.applyToActivity(this)
        }
        AppThemeManager.applyImmersiveFullscreen(this)
        refreshConnectedGamepadState()
        refreshDisplayHz()
        val resumeCfg = WiiUPrefs.coreConfigState.value
        val vkSupported = packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_VERSION) ||
            packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL) ||
            java.io.File("/system/lib64/libvulkan.so").exists() ||
            java.io.File("/system/lib/libvulkan.so").exists() ||
            java.io.File("/vendor/lib64/libvulkan.so").exists()
        val wantVulkanResume = resumeCfg.graphicsBackend == 1 && vkSupported
        val backendChanged = resumeCfg.graphicsBackend != activeGraphicsBackend
        val driverChanged = resumeCfg.customVulkanDriverPath != activeCustomDriverPath
        if (backendChanged || driverChanged) {
            activeGraphicsBackend = resumeCfg.graphicsBackend
            activeCustomDriverPath = resumeCfg.customVulkanDriverPath
            if (wantVulkanResume) {
                if (!useVulkanState.value) {
                    glView?.onPause()
                    useVulkanState.value = true
                    activeBackendLabelState.value = "Vulkan"
                    refreshTelemetryAsync(true)
                } else if (driverChanged) {
                    val surface = vkView?.holder?.surface
                    if (surface != null && surface.isValid) {
                        val ok = vkLock.withLock {
                            NativeCore.nativeVkDestroy()
                            NativeCore.nativeVkInit(
                                surface,
                                resumeCfg.customVulkanDriverPath,
                                applicationInfo.nativeLibraryDir,
                                cacheDir.absolutePath,
                            )
                        }
                        vkRenderFailures.set(0)
                        vulkanReady.set(ok)
                        if (ok) {
                            vkLock.withLock { NativeCore.nativeVkResize(glSurfaceW, glSurfaceH) }
                            pendingVkRender.set(true)
                            refreshTelemetryAsync(true)
                        } else {
                            useVulkanState.value = false
                            activeBackendLabelState.value = "GLES"
                            showToast(getString(R.string.toast_vulkan_fallback))
                            refreshTelemetryAsync(false)
                        }
                    } else {
                        showToast(getString(R.string.toast_vulkan_fallback))
                    }
                }
            } else if (useVulkanState.value) {
                vulkanReady.set(false)
                vkLock.withLock { NativeCore.nativeVkDestroy() }
                useVulkanState.value = false
                activeBackendLabelState.value = "GLES"
                refreshTelemetryAsync(false)
            }
        }
        if (!useVulkanState.value) glView?.onResume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            registerThermalListenerApi29()
        }
        if (isBootCompleted.get() && nativeHandle != 0L) {
            val isLoggedInNow = RetroAchievementsClient.isLoggedIn()
            val wantHardcore = isLoggedInNow && WiiUPrefs.isRaHardcore()
            val wasHardcore = raHardcoreActive.get()
            if (wantHardcore && !wasHardcore) {
                executeSwitchToHardcore()
            } else if (!wantHardcore && wasHardcore) {
                performSwitchToCasual(persistPref = false)
            } else if (!isLoggedInNow && raSessionState.value != null) {
                refreshRaSessionAsync()
            } else if (isLoggedInNow && !lastRaLoggedInState && raSessionState.value == null) {
                refreshRaSessionAsync()
            }
            lastRaLoggedInState = isLoggedInNow
        }
        refreshRomOverrides()
        val playableResumeShader = ShaderRepository.resolvePlayableSlangpPath(
            this,
            romOverrides.effectiveShaderPath(WiiUPrefs.getOverlayProfile(activeSystem).retroArchShaderPath),
        )
        NativeCore.nativeSetRetroArchShader(playableResumeShader)
        applyCoreConfig()
        requestVideoRender()
        if (!showPauseMenuState.value) {
            isPaused.set(false)
            NativeCore.nativeAudioPause(shouldMuteAudio())
        }
        registerMotionSensorsIfNeeded()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            AppThemeManager.applyImmersiveFullscreen(this)
        }
    }

    override fun onPause() {
        super.onPause()
        isActivityResumed = false
        isPaused.set(true)
        shakeReleaseJob?.cancel()
        sensorKeyMask.set(0)
        pushCombinedKeys()
        NativeCore.nativeAudioPause(true)
        flushSram()
        sensorManager?.unregisterListener(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            unregisterThermalListenerApi29()
        }
        if (!useVulkanState.value) glView?.onPause()
    }

    override fun onStop() {
        super.onStop()
        flushSram()
    }

    override fun onDestroy() {
        shakeReleaseJob?.cancel()
        sensorKeyMask.set(0)
        isRunning.set(false)
        isPaused.set(false)
        pendingVkRender.set(false)
        val thread = emuThread
        emuThread = null
        thread?.interrupt()
        val shouldAutoSave = isBootCompleted.get() && WiiUPrefs.coreConfigState.value.autoSaveOnExit && !isChangingConfigurations
        val glViewRef = glView
        glViewRef?.queueEvent { NativeCore.nativeGlesDestroy() }
        Thread({
            runCatching { thread?.join(2000L) }
            if (shouldAutoSave && nativeHandle != 0L) {
                runCatching { saveStateSlot(0) }
            }
            runCatching { flushSram() }
            coreLock.withLock {
                val h = nativeHandle
                if (h != 0L) {
                    nativeHandle = 0L
                    runCatching { NativeCore.nativeDestroy(h) }
                }
            }
            vulkanReady.set(false)
            vkLock.withLock { runCatching { NativeCore.nativeVkDestroy() } }
        }, "StormWiiUTeardown").start()
        RetroAchievementsClient.currentCoreName = null
        activityScope.cancel()
        inputDeviceListener?.let { l -> inputManagerRef?.unregisterInputDeviceListener(l) }
        super.onDestroy()
    }

    private fun updateDepthParallaxTilt(rawRoll: Float, rawPitch: Float) {
        if (!hasDepthBaseline) {
            baseDepthRoll = rawRoll
            baseDepthPitch = rawPitch
            hasDepthBaseline = true
            return
        }
        val targetX = ((rawRoll - baseDepthRoll) / 0.42f).coerceIn(-1f, 1f)
        val targetY = ((rawPitch - baseDepthPitch) / 0.42f).coerceIn(-1f, 1f)
        smoothDepthTiltX += (targetX - smoothDepthTiltX) * 0.18f
        smoothDepthTiltY += (targetY - smoothDepthTiltY) * 0.18f
        NativeCore.nativeSetDepth3dTilt(
            smoothDepthTiltX.coerceIn(-1f, 1f),
            smoothDepthTiltY.coerceIn(-1f, 1f),
        )
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || nativeHandle == 0L) return
        val cfg = WiiUPrefs.coreConfigState.value
        val wantDepthParallax = cfg.depth3dMode == NativeCore.DEPTH_3D_GYRO_PARALLAX
        when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR,
            Sensor.TYPE_ROTATION_VECTOR -> if (wantDepthParallax) {
                SensorManager.getRotationMatrixFromVector(depthRotMatrix, event.values)
                val dispRot = @Suppress("DEPRECATION") windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                val (axisX, axisY) = when (dispRot) {
                    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(depthRotMatrix, axisX, axisY, depthRemappedMatrix)
                SensorManager.getOrientation(depthRemappedMatrix, depthOrientAngles)
                updateDepthParallaxTilt(depthOrientAngles[2], depthOrientAngles[1])
            }
            Sensor.TYPE_ACCELEROMETER -> {
                if (wantDepthParallax && !depthUsesRotationVector) {
                    val dispRot = @Suppress("DEPRECATION") windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                    val ax = event.values[0] / 9.81f
                    val ay = event.values[1] / 9.81f
                    val (rx, ry) = when (dispRot) {
                        Surface.ROTATION_90 -> -ay to ax
                        Surface.ROTATION_180 -> -ax to -ay
                        Surface.ROTATION_270 -> ay to -ax
                        else -> ax to ay
                    }
                    updateDepthParallaxTilt(rx.coerceIn(-1f, 1f), ry.coerceIn(-1f, 1f))
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return super.onKeyDown(keyCode, event)
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_BUTTON_MODE) {
            togglePauseMenu()
            return true
        }
        val port = resolveDevicePort(event?.device)
        val matches = PhysicalAction.entries.filter {
            val mapped = WiiUPrefs.getKeyCodeForAction(it, port)
            mapped != 0 && !GamepadAxisBinding.isAxis(mapped) && mapped == keyCode
        }
        if (matches.isNotEmpty()) {
            var updatedMask = false
            matches.forEach { matched ->
                if (matched.isTurbo && matched.coreKeyMask != 0) {
                    if (port == 2) physicalTurboMaskP2.updateAndGet { it or matched.coreKeyMask }
                    else physicalTurboMask.updateAndGet { it or matched.coreKeyMask }
                    updatedMask = true
                } else if (matched.coreKeyMask != 0) {
                    if (port == 2) physicalKeyMaskP2.updateAndGet { it or matched.coreKeyMask }
                    else physicalKeyMask.updateAndGet { it or matched.coreKeyMask }
                    updatedMask = true
                } else if (event?.repeatCount == 0) {
                    handleHotkey(matched, pressed = true)
                }
            }
            if (updatedMask) pushCombinedKeys()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return super.onKeyUp(keyCode, event)
        val port = resolveDevicePort(event?.device)
        val matches = PhysicalAction.entries.filter {
            val mapped = WiiUPrefs.getKeyCodeForAction(it, port)
            mapped != 0 && !GamepadAxisBinding.isAxis(mapped) && mapped == keyCode
        }
        if (matches.isNotEmpty()) {
            var updatedMask = false
            matches.forEach { matched ->
                if (matched.isTurbo && matched.coreKeyMask != 0) {
                    if (port == 2) physicalTurboMaskP2.updateAndGet { it and matched.coreKeyMask.inv() }
                    else physicalTurboMask.updateAndGet { it and matched.coreKeyMask.inv() }
                    updatedMask = true
                } else if (matched.coreKeyMask != 0) {
                    if (port == 2) physicalKeyMaskP2.updateAndGet { it and matched.coreKeyMask.inv() }
                    else physicalKeyMask.updateAndGet { it and matched.coreKeyMask.inv() }
                    updatedMask = true
                } else {
                    handleHotkey(matched, pressed = false)
                }
            }
            if (updatedMask) pushCombinedKeys()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onGenericMotionEvent(event: MotionEvent?): Boolean {
        if (event != null &&
            ((event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
             (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD)
        ) {
            val port = resolveDevicePort(event.device)
            var customKeyBits = 0
            var customTurboBits = 0
            val boundAxes = HashSet<Int>()

            PhysicalAction.entries.forEach { action ->
                val mapped = WiiUPrefs.getKeyCodeForAction(action, port)
                if (!GamepadAxisBinding.isAxis(mapped)) return@forEach
                val axis = GamepadAxisBinding.axisCode(mapped)
                val positive = GamepadAxisBinding.isPositive(mapped)
                boundAxes.add(axis)

                val rangeMin = event.device?.getMotionRange(axis, event.source)?.min ?: 0f
                val value = event.getAxisValue(axis)
                val baseKey = event.deviceId to axis
                val baseline = axisRestBaselines.getOrPut(baseKey) {
                    GamepadAxisBinding.computeCaptureBaseline(axis, value, rangeMin)
                }
                val isTrigger = GamepadAxisBinding.isTriggerAxis(axis)
                val actKey = port to action
                val wasPressed = actKey in activeAxisActions
                val delta = value - baseline
                val pressed = if (isTrigger) {
                    if (wasPressed) delta > 0.30f else delta > 0.50f
                } else if (positive) {
                    if (wasPressed) value > 0.30f else value > 0.50f
                } else {
                    if (wasPressed) value < -0.30f else value < -0.50f
                }

                if (action.coreKeyMask != 0) {
                    if (action.isTurbo) {
                        if (pressed) customTurboBits = customTurboBits or action.coreKeyMask
                    } else if (pressed) {
                        customKeyBits = customKeyBits or action.coreKeyMask
                    }
                    if (pressed) activeAxisActions.add(actKey) else activeAxisActions.remove(actKey)
                } else {
                    if (pressed && !wasPressed) {
                        activeAxisActions.add(actKey)
                        handleHotkey(action, pressed = true)
                    } else if (!pressed && wasPressed) {
                        activeAxisActions.remove(actKey)
                        handleHotkey(action, pressed = false)
                    }
                }
            }

            // Automatic analog L2/R2 triggers -> Wii U ZL / ZR if not overridden
            val lTrig = maxOf(
                if (MotionEvent.AXIS_LTRIGGER in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
                if (MotionEvent.AXIS_BRAKE in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_BRAKE),
            )
            val rTrig = maxOf(
                if (MotionEvent.AXIS_RTRIGGER in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
                if (MotionEvent.AXIS_GAS in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_GAS),
            )
            if (lTrig > 0.45f) customKeyBits = customKeyBits or NativeCore.KEY_ZL
            if (rTrig > 0.45f) customKeyBits = customKeyBits or NativeCore.KEY_ZR

            if (port == 2) {
                axisKeyMaskP2.set(customKeyBits)
                axisTurboMaskP2.set(customTurboBits)
            } else {
                axisKeyMask.set(customKeyBits)
                axisTurboMask.set(customTurboBits)
            }

            val hatX = if (MotionEvent.AXIS_HAT_X in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_HAT_X)
            val hatY = if (MotionEvent.AXIS_HAT_Y in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            val stickX = if (MotionEvent.AXIS_X in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_X)
            val stickY = if (MotionEvent.AXIS_Y in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_Y)
            val rStickX = if (MotionEvent.AXIS_Z in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_Z)
            val rStickY = if (MotionEvent.AXIS_RZ in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_RZ)
            val nlx = if (kotlin.math.abs(stickX) > 0.08f) stickX.coerceIn(-1f, 1f) else 0f
            val nly = if (kotlin.math.abs(stickY) > 0.08f) (-stickY).coerceIn(-1f, 1f) else 0f
            val nrx = if (kotlin.math.abs(rStickX) > 0.08f) rStickX.coerceIn(-1f, 1f) else 0f
            val nry = if (kotlin.math.abs(rStickY) > 0.08f) (-rStickY).coerceIn(-1f, 1f) else 0f
            if (port == 2) {
                physLxP2 = nlx; physLyP2 = nly; physRxP2 = nrx; physRyP2 = nry
            } else {
                physLx = nlx; physLy = nly; physRx = nrx; physRy = nry
            }
            val ax = if (kotlin.math.abs(hatX) > 0.3f) hatX else 0f
            val ay = if (kotlin.math.abs(hatY) > 0.3f) hatY else 0f

            var maskBits = 0
            if (ax < -0.45f) maskBits = maskBits or NativeCore.KEY_LEFT
            if (ax > 0.45f) maskBits = maskBits or NativeCore.KEY_RIGHT
            if (ay < -0.45f) maskBits = maskBits or NativeCore.KEY_UP
            if (ay > 0.45f) maskBits = maskBits or NativeCore.KEY_DOWN

            val axisControlled = NativeCore.KEY_LEFT or NativeCore.KEY_RIGHT or
                NativeCore.KEY_UP or NativeCore.KEY_DOWN
            if (port == 2) {
                physicalKeyMaskP2.updateAndGet { (it and axisControlled.inv()) or maskBits }
            } else {
                physicalKeyMask.updateAndGet { (it and axisControlled.inv()) or maskBits }
            }
            pushCombinedKeys()
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    private fun handleHotkey(action: PhysicalAction, pressed: Boolean) {
        val cfg = WiiUPrefs.coreConfigState.value
        when (action) {
            PhysicalAction.FAST_FORWARD -> {
                if (cfg.fastForwardMode == com.stormwiiu.emulator.model.FastForwardMode.HOLD.prefValue) {
                    applyFastForwardState(pressed)
                } else if (pressed) {
                    val next = !fastForward.get()
                    val mult = applyFastForwardState(next)
                    showToast(if (next) getString(R.string.toast_ff_on_fmt, mult.toInt()) else getString(R.string.toast_ff_off))
                }
            }
            PhysicalAction.HOLD_FAST_FORWARD -> applyFastForwardState(pressed)
            PhysicalAction.SLOW_MOTION -> if (pressed) {
                val next = !slowMotion.get()
                slowMotion.set(next)
                showToast(getString(if (next) R.string.hotkey_slow_motion_on else R.string.hotkey_slow_motion_off))
            }
            PhysicalAction.FRAME_ADVANCE -> if (pressed) {
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        if (!isPaused.get()) setPaused(true)
                        NativeCore.nativeRunFrame(nativeHandle)
                    }
                }
                requestVideoRender()
            }
            PhysicalAction.OPEN_MENU, PhysicalAction.PAUSE_TOGGLE -> if (pressed) togglePauseMenu()
            PhysicalAction.TOGGLE_SOFT_INPUT -> if (pressed) {
                WiiUPrefs.updateCoreConfig { it.copy(showTouchControls = !it.showTouchControls) }
            }
            PhysicalAction.SCREEN_VIEW_LOCK -> if (pressed) {
                WiiUPrefs.updateCoreConfig { it.copy(screenViewLocked = !it.screenViewLocked) }
                showToast(getString(if (WiiUPrefs.coreConfigState.value.screenViewLocked) R.string.screen_view_locked_toast else R.string.screen_view_unlocked_toast))
            }
            PhysicalAction.LOCK_ROTATION -> if (pressed) {
                val next = if (cfg.appOrientation == "auto") "landscape" else "auto"
                WiiUPrefs.updateCoreConfig { it.copy(appOrientation = next) }
                AppOrientationManager.applyToActivity(this)
            }
            PhysicalAction.CYCLE_LAYOUT -> if (pressed) {
                val presets = OverlayLayoutPreset.entries
                val cur = OverlayLayoutPreset.fromKey(WiiUPrefs.getOverlayProfile(activeSystem).layoutPreset)
                val next = presets[(presets.indexOf(cur) + 1) % presets.size]
                WiiUPrefs.updateOverlayProfile(activeSystem) { it.copy(layoutPreset = next.key) }
                showToast(next.key.replace('_', ' '))
            }
            PhysicalAction.TAKE_SCREENSHOT -> if (pressed) captureScreenshot()
            PhysicalAction.RESET_ROM -> if (pressed) {
                val h = nativeHandle
                if (h != 0L) NativeCore.nativeReset(h)
            }
            PhysicalAction.REWIND -> {
                if (pressed && fastForward.get()) {
                    applyFastForwardState(false)
                }
                rewindHeld.set(pressed)
                rewindActiveState.value = pressed || rewindActive.get()
                if (nativeHandle != 0L) {
                    NativeCore.nativeSetRewindActive(nativeHandle, pressed)
                }
                NativeCore.nativeAudioPause(shouldMuteAudio())
                if (pressed) performRewindStep()
            }
            PhysicalAction.QUICK_SAVE -> if (pressed) saveStateSlot(WiiUPrefs.getActiveQuickSlot())
            PhysicalAction.QUICK_LOAD -> if (pressed) loadStateSlot(WiiUPrefs.getActiveQuickSlot())
            PhysicalAction.SAVE_SLOT_PREV -> if (pressed) {
                val nextSlot = (WiiUPrefs.getActiveQuickSlot() - 1).let { if (it < 1) 10 else it }
                WiiUPrefs.setActiveQuickSlot(nextSlot)
                showToast(getString(R.string.pause_quick_slot_fmt, nextSlot))
            }
            PhysicalAction.SAVE_SLOT_NEXT -> if (pressed) {
                val nextSlot = (WiiUPrefs.getActiveQuickSlot() + 1).let { if (it > 10) 1 else it }
                WiiUPrefs.setActiveQuickSlot(nextSlot)
                showToast(getString(R.string.pause_quick_slot_fmt, nextSlot))
            }
            PhysicalAction.DRC_SWAP -> if (pressed) {
                val next = !drcSwappedState.value
                drcSwappedState.value = next
                if (nativeHandle != 0L) NativeCore.nativeSetDrcSwap(nativeHandle, next)
                showToast(if (next) getString(R.string.wiiu_view_gamepad_drc) else getString(R.string.wiiu_view_tv))
            }
            else -> {}
        }
    }

    private fun activateRaRuntimeLocked(h: Long, session: RaGameSession, hardcore: Boolean) {
        NativeCore.raClearAll(h)
        for (ach in session.achievements) {
            val alreadyUnlocked = if (hardcore) ach.unlockedHardcore else ach.unlocked
            if (ach.flags == 3 && ach.memAddr.isNotBlank() && !alreadyUnlocked) {
                NativeCore.raActivateAchievement(h, ach.id, ach.memAddr)
            }
        }
        for (lb in session.leaderboards) {
            if (!lb.hidden && lb.mem.isNotBlank()) {
                NativeCore.raActivateLeaderboard(h, lb.id, lb.mem, lb.format)
            }
        }
        if (session.richPresencePatch.isNotBlank() && (hardcore || WiiUPrefs.isRaRichPresence())) {
            NativeCore.raActivateRichPresence(h, session.richPresencePatch)
        }
    }

    private fun showRaStartupBanner(session: RaGameSession, hardcore: Boolean) {
        raBannerJob?.cancel()
        raBannerJob = activityScope.launch(Dispatchers.Main) {
            raStartupBannerState.value = session to hardcore
            delay(4000L)
            raStartupBannerState.value = null
        }
    }

    private fun showRaUnlockToast(ach: RaAchievementBadge, hardcore: Boolean) {
        if (!WiiUPrefs.isRaNotifications()) return
        raUnlockToastJob?.cancel()
        raUnlockToastJob = activityScope.launch(Dispatchers.Main) {
            raUnlockToastState.value = RaUnlockToastData(ach, hardcore)
            delay(5000L)
            raUnlockToastState.value = null
        }
    }

    private fun showRaMeasuredPill(text: String) {
        if (!WiiUPrefs.isRaProgressIndicators()) return
        raMeasuredPillJob?.cancel()
        raMeasuredPillJob = activityScope.launch(Dispatchers.Main) {
            raMeasuredPillState.value = text
            delay(2800L)
            raMeasuredPillState.value = null
        }
    }

    private fun startRaLoops() {
        raPollJob?.cancel()
        raPingJob?.cancel()

        raPollJob = activityScope.launch(Dispatchers.Default) {
            while (isActive && isRunning.get()) {
                delay(100L)
                if (isPaused.get() || nativeHandle == 0L) continue
                val events = mutableListOf<String>()
                var rpText = ""
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        while (true) {
                            val ev = NativeCore.raPollEvent(nativeHandle) ?: break
                            events.add(ev)
                        }
                        rpText = NativeCore.raGetRichPresence(nativeHandle).orEmpty()
                    }
                }
                if (rpText.isNotBlank() || events.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        if (rpText.isNotBlank()) {
                            raRichPresenceState.value = rpText
                        }
                        for (ev in events) {
                            handleRaEvent(ev)
                        }
                    }
                }
            }
        }

        raPingJob = activityScope.launch(Dispatchers.IO) {
            delay(5_000L)
            while (isActive && isRunning.get()) {
                val sess = raSessionState.value
                val hash = activeRaHash
                if (sess != null && hash.isNotBlank() && nativeHandle != 0L) {
                    val rp = coreLock.withLock {
                        if (nativeHandle != 0L) NativeCore.raGetRichPresence(nativeHandle).orEmpty() else ""
                    }
                    if (rp.isNotBlank()) {
                        runOnUiThread { raRichPresenceState.value = rp }
                    }
                    runCatching { RetroAchievementsClient.sendPing(sess.gameId, hash, rp, raHardcoreActive.get()) }
                }
                delay(120_000L)
            }
        }
    }

    private fun handleRaEvent(rawEvent: String) {
        val parts = rawEvent.split('|', limit = 5)
        val type = parts.getOrNull(0)?.toIntOrNull() ?: return
        val id = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val value = parts.getOrNull(2)?.toLongOrNull() ?: 0L
        val target = parts.getOrNull(3)?.toLongOrNull() ?: 0L
        val formatted = parts.getOrNull(4) ?: ""
        val sess = raSessionState.value ?: return
        val isHc = raHardcoreActive.get()

        when (type) {
            NativeCore.RA_EVT_ACH_TRIGGERED -> {
                val ach = sess.achievements.firstOrNull { it.id == id } ?: return
                val updatedList = sess.achievements.map {
                    if (it.id == id) {
                        it.copy(
                            unlocked = true,
                            unlockedCasual = true,
                            unlockedHardcore = it.unlockedHardcore || isHc,
                        )
                    } else it
                }
                raSessionState.value = sess.copy(achievements = updatedList)
                raPrimedMapState.value = raPrimedMapState.value - id
                raMeasuredMapState.value = raMeasuredMapState.value - id
                coreLock.withLock {
                    if (nativeHandle != 0L) NativeCore.raDeactivateAchievement(nativeHandle, id)
                }
                showRaUnlockToast(ach, isHc)
                val hash = activeRaHash.ifBlank { sess.gameHash }
                activityScope.launch(Dispatchers.IO) {
                    RetroAchievementsClient.awardAchievement(id, isHc, hash)
                }
            }
            NativeCore.RA_EVT_ACH_PRIMED -> {
                val ach = sess.achievements.firstOrNull { it.id == id } ?: return
                raPrimedMapState.value = raPrimedMapState.value + (id to ach)
            }
            NativeCore.RA_EVT_ACH_UNPRIMED, NativeCore.RA_EVT_ACH_RESET -> {
                raPrimedMapState.value = raPrimedMapState.value - id
            }
            NativeCore.RA_EVT_ACH_MEASURED -> {
                val ach = sess.achievements.firstOrNull { it.id == id }
                raMeasuredMapState.value = raMeasuredMapState.value + (id to RaMeasuredProgress(value, target, formatted))
                val label = formatted.ifBlank { "$value/$target" }
                showRaMeasuredPill(if (ach != null) "${ach.title}: $label" else label)
            }
            NativeCore.RA_EVT_LBOARD_STARTED, NativeCore.RA_EVT_LBOARD_UPDATED -> {
                if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
                    val lb = sess.leaderboards.firstOrNull { it.id == id }
                    val scoreLabel = formatted.ifBlank { value.toString() }
                    raActiveLeaderboardState.value = RaActiveLeaderboardData(
                        id = id,
                        title = lb?.title ?: getString(R.string.ra_leaderboard_fallback_fmt, id),
                        scoreText = scoreLabel,
                    )
                }
            }
            NativeCore.RA_EVT_LBOARD_CANCELED -> {
                if (raActiveLeaderboardState.value?.id == id) {
                    raActiveLeaderboardState.value = null
                }
            }
            NativeCore.RA_EVT_LBOARD_TRIGGERED -> {
                if (raActiveLeaderboardState.value?.id == id) {
                    raActiveLeaderboardState.value = null
                }
                val lb = sess.leaderboards.firstOrNull { it.id == id }
                val scoreLabel = formatted.ifBlank { value.toString() }
                if (isHc) {
                    val hash = activeRaHash.ifBlank { sess.gameHash }
                    activityScope.launch(Dispatchers.IO) {
                        RetroAchievementsClient.submitLeaderboard(id, value.toInt(), hash, true)
                    }
                    if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
                        showToast(getString(R.string.ra_lb_submitted_fmt, lb?.title ?: getString(R.string.ra_leaderboard_fallback_fmt, id), scoreLabel))
                    }
                }
            }
        }
    }

    private fun requestRaModeSwitch(targetHardcore: Boolean) {
        if (targetHardcore == raHardcoreActive.get()) {
            WiiUPrefs.setRaHardcore(targetHardcore)
            return
        }
        if (!targetHardcore) {
            // Hardcore -> Casual allowed immediately without console reset
            performSwitchToCasual(persistPref = true)
        } else {
            // Casual -> Hardcore MUST confirm full console reset
            showSwitchToHardcoreDialogState.value = true
        }
    }

    private fun performSwitchToCasual(persistPref: Boolean = true) {
        if (persistPref) {
            WiiUPrefs.setRaHardcore(false)
        }
        raHardcoreActive.set(false)
        raHardcoreActiveState.value = false
        coreLock.withLock {
            if (nativeHandle != 0L) {
                NativeCore.setHardcoreMode(nativeHandle, false)
                romEntry?.let { rom ->
                    applyCoreConfigLocked(nativeHandle, rom)
                    if (romOverrides.effectiveCheatsEnabled()) {
                        val cheats = WiiUPrefs.getCheatsForRom(RomRepository.getRomStorageKey(rom))
                        applyCheatsLocked(nativeHandle, cheats)
                    } else {
                        NativeCore.nativeCheatsClear(nativeHandle)
                    }
                }
                raSessionState.value?.let { activateRaRuntimeLocked(nativeHandle, it, false) }
            }
        }
        showToast(getString(R.string.ra_switched_casual_toast))
        val sess = raSessionState.value
        if (RetroAchievementsClient.isLoggedIn()) {
            if (sess != null) {
                showRaStartupBanner(sess, false)
                val hash = activeRaHash.ifBlank { sess.gameHash }
                if (hash.isNotBlank()) {
                    activityScope.launch(Dispatchers.IO) {
                        RetroAchievementsClient.startSession(sess.gameId, hash, false)
                    }
                }
            } else {
                refreshRaSessionAsync()
            }
        } else {
            refreshRaSessionAsync()
        }
    }

    private fun executeSwitchToHardcore() {
        WiiUPrefs.setRaHardcore(true)
        WiiUPrefs.setRaRichPresence(true)
        raHardcoreActive.set(true)
        raHardcoreActiveState.value = true
        raPrimedMapState.value = emptyMap()
        raMeasuredMapState.value = emptyMap()
        raActiveLeaderboardState.value = null

        coreLock.withLock {
            if (nativeHandle != 0L) {
                NativeCore.nativeCheatsClear(nativeHandle)
                if (fastForward.get()) {
                    val clamped = WiiUPrefs.coreConfigState.value.fastForwardMultiplier.coerceAtLeast(1.0f)
                    NativeCore.nativeSetFastForward(nativeHandle, clamped)
                }
                romEntry?.let { applyCoreConfigLocked(nativeHandle, it) }
                NativeCore.setHardcoreMode(nativeHandle, true)
                NativeCore.nativeReset(nativeHandle)
                NativeCore.raReset(nativeHandle)
                raSessionState.value?.let { activateRaRuntimeLocked(nativeHandle, it, true) }
            }
        }

        refreshLinkStatus()
        requestVideoRender()
        showToast(getString(R.string.ra_switched_hardcore_toast))
        val sess = raSessionState.value
        if (sess != null) {
            showRaStartupBanner(sess, true)
            val hash = activeRaHash.ifBlank { sess.gameHash }
            if (hash.isNotBlank()) {
                activityScope.launch(Dispatchers.IO) {
                    RetroAchievementsClient.startSession(sess.gameId, hash, true)
                }
            }
            startRaLoops()
        } else if (RetroAchievementsClient.isLoggedIn()) {
            refreshRaSessionAsync()
        }
    }
}

@Composable
private fun EmulatorFpsBadge(
    fpsState: androidx.compose.runtime.IntState,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xAA05070E))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = "${fpsState.intValue} FPS",
            color = Color(0xFF00E5FF),
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
        )
    }
}
