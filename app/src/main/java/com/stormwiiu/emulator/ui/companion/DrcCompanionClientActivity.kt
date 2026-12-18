package com.stormwiiu.emulator.ui.companion

import android.content.Context
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.util.Base64
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormwiiu.emulator.R
import com.stormwiiu.emulator.data.WiiUPrefs
import com.stormwiiu.emulator.netplay.StormInternetRelayClient
import com.stormwiiu.emulator.ui.common.StormBottomBackBar
import com.stormwiiu.emulator.ui.common.stormAllSystemBarsPadding
import com.stormwiiu.emulator.ui.theme.AppThemeManager
import com.stormwiiu.emulator.ui.theme.Manrope
import com.stormwiiu.emulator.ui.theme.SpaceGrotesk
import com.stormwiiu.emulator.ui.theme.StormWatermelonTheme
import com.stormwiiu.emulator.ui.theme.WatermelonMono
import com.stormwiiu.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import ru.stormgames.wiiu.NativeCore
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt

/**
 * Mobile 2nd Screen (Wii U GamePad DRC Companion Client):
 * - Auto-discovers PC hosts running STORM WII U on LAN (UDP 34810) or connects by 6-char SGW room code
 * - Displays live 854x480 DRC GamePad stream fullscreen with mapped multi-touch input
 * - Renders touch/physical Wii U GamePad buttons (A/B/X/Y/L/R/ZL/ZR/+/-/D-Pad) + dual sticks
 * - Plays 48kHz stereo GamePad PCM audio and streams real SensorManager gyro + accel back to PC
 */
class DrcCompanionClientActivity : AppCompatActivity(), SensorEventListener {
    companion object {
        private const val DRC_W = NativeCore.DRC_WIDTH
        private const val DRC_H = NativeCore.DRC_HEIGHT
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    private val hardwareButtonMask = AtomicInteger(0)
    private val stickAxes = AtomicReference(FloatArray(4)) // lx, ly, rx, ry
    private val gyroAccel = AtomicReference(FloatArray(6)) // gx, gy, gz, ax, ay, az

    private var sensorManager: SensorManager? = null
    private var gyroSensor: Sensor? = null
    private var accelSensor: Sensor? = null

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WiiUPrefs.init(applicationContext)
        AppThemeManager.applyImmersiveFullscreen(this)

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        gyroSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        setContent {
            StormWatermelonTheme {
                DrcCompanionScreen(
                    hardwareButtonMask = hardwareButtonMask,
                    stickAxes = stickAxes,
                    gyroAccel = gyroAccel,
                    httpClient = httpClient,
                    onBack = { finish() },
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) AppThemeManager.applyImmersiveFullscreen(this)
    }

    override fun onResume() {
        super.onResume()
        gyroSensor?.let { sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        accelSensor?.let { sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    override fun onPause() {
        sensorManager?.unregisterListener(this)
        super.onPause()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        val cur = gyroAccel.get()
        val next = cur.copyOf()
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                next[0] = event.values.getOrElse(0) { 0f }
                next[1] = event.values.getOrElse(1) { 0f }
                next[2] = event.values.getOrElse(2) { 0f }
            }
            Sensor.TYPE_ACCELEROMETER -> {
                next[3] = event.values.getOrElse(0) { 0f }
                next[4] = event.values.getOrElse(1) { 0f }
                next[5] = event.values.getOrElse(2) { 0f }
            }
        }
        gyroAccel.set(next)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val bit = when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> NativeCore.KEY_A
            KeyEvent.KEYCODE_BUTTON_B -> NativeCore.KEY_B
            KeyEvent.KEYCODE_BUTTON_X -> NativeCore.KEY_X
            KeyEvent.KEYCODE_BUTTON_Y -> NativeCore.KEY_Y
            KeyEvent.KEYCODE_BUTTON_L1 -> NativeCore.KEY_L
            KeyEvent.KEYCODE_BUTTON_R1 -> NativeCore.KEY_R
            KeyEvent.KEYCODE_BUTTON_L2 -> NativeCore.KEY_ZL
            KeyEvent.KEYCODE_BUTTON_R2 -> NativeCore.KEY_ZR
            KeyEvent.KEYCODE_BUTTON_START -> NativeCore.KEY_PLUS
            KeyEvent.KEYCODE_BUTTON_SELECT -> NativeCore.KEY_MINUS
            KeyEvent.KEYCODE_DPAD_UP -> NativeCore.KEY_UP
            KeyEvent.KEYCODE_DPAD_DOWN -> NativeCore.KEY_DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> NativeCore.KEY_LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> NativeCore.KEY_RIGHT
            KeyEvent.KEYCODE_BUTTON_THUMBL -> NativeCore.KEY_L3
            KeyEvent.KEYCODE_BUTTON_THUMBR -> NativeCore.KEY_R3
            else -> 0
        }
        if (bit != 0) {
            val down = event.action == KeyEvent.ACTION_DOWN
            hardwareButtonMask.updateAndGet { cur -> if (down) (cur or bit) else (cur and bit.inv()) }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if ((event.source and android.view.InputDevice.SOURCE_JOYSTICK) != 0) {
            val lx = event.getAxisValue(MotionEvent.AXIS_X)
            val ly = event.getAxisValue(MotionEvent.AXIS_Y)
            val rx = event.getAxisValue(MotionEvent.AXIS_Z)
            val ry = event.getAxisValue(MotionEvent.AXIS_RZ)
            stickAxes.set(floatArrayOf(lx, ly, rx, ry))
            val lTrig = maxOf(
                event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
                event.getAxisValue(MotionEvent.AXIS_BRAKE),
            ) > 0.35f
            val rTrig = maxOf(
                event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
                event.getAxisValue(MotionEvent.AXIS_GAS),
            ) > 0.35f
            val hx = event.getAxisValue(MotionEvent.AXIS_HAT_X)
            val hy = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            val triggerBits = (if (lTrig) NativeCore.KEY_ZL else 0) or
                (if (rTrig) NativeCore.KEY_ZR else 0) or
                (if (hx < -0.5f) NativeCore.KEY_LEFT else 0) or
                (if (hx > 0.5f) NativeCore.KEY_RIGHT else 0) or
                (if (hy < -0.5f) NativeCore.KEY_UP else 0) or
                (if (hy > 0.5f) NativeCore.KEY_DOWN else 0)
            val dynamicMask = NativeCore.KEY_ZL or NativeCore.KEY_ZR or
                NativeCore.KEY_LEFT or NativeCore.KEY_RIGHT or NativeCore.KEY_UP or NativeCore.KEY_DOWN
            hardwareButtonMask.updateAndGet { cur -> (cur and dynamicMask.inv()) or triggerBits }
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    @Composable
    private fun DrcCompanionScreen(
        hardwareButtonMask: AtomicInteger,
        stickAxes: AtomicReference<FloatArray>,
        gyroAccel: AtomicReference<FloatArray>,
        httpClient: OkHttpClient,
        onBack: () -> Unit,
    ) {
        val colors = watermelon
        val scope = rememberCoroutineScope()
        val nativeClient = remember { NativeCore.nativeDrcClientCreate() }
        val peerId = remember { "drc-mob-${UUID.randomUUID().toString().take(8)}" }

        var hosts by remember { mutableStateOf<List<NativeCore.DrcHostInfo>>(emptyList()) }
        var isScanning by remember { mutableStateOf(false) }
        var manualIp by remember { mutableStateOf("192.168.1.100") }
        var manualPort by remember { mutableStateOf("34811") }
        var roomCodeInput by remember { mutableStateOf("") }
        var isConnected by remember { mutableStateOf(false) }
        var activeRelayRoom by remember { mutableStateOf("") }
        val readyLabel = stringResource(R.string.drc_companion_ready)
        var statusText by remember { mutableStateOf(readyLabel) }

        val framePixels = remember { IntArray(DRC_W * DRC_H) }
        val frameBitmap = remember { Bitmap.createBitmap(DRC_W, DRC_H, Bitmap.Config.ARGB_8888) }
        var renderImage by remember { mutableStateOf<ImageBitmap?>(null) }
        var frameSeq by remember { mutableIntStateOf(0) }

        val touchButtonsMask = remember { AtomicInteger(0) }
        val touchX = remember { AtomicReference(0f) }
        val touchY = remember { AtomicReference(0f) }
        val touchDown = remember { AtomicInteger(0) }

        DisposableEffect(Unit) {
            onDispose {
                NativeCore.nativeDrcClientDisconnect(nativeClient)
                NativeCore.nativeDrcClientDestroy(nativeClient)
            }
        }

        // Initial LAN scan
        LaunchedEffect(Unit) {
            isScanning = true
            hosts = withContext(Dispatchers.IO) {
                NativeCore.parseDrcHosts(NativeCore.nativeDrcClientDiscover(800, 34810))
            }
            isScanning = false
        }

        // Streaming loop (video + audio + gyro + input) when connected via LAN TCP or SGW Relay
        LaunchedEffect(isConnected, activeRelayRoom) {
            if (!isConnected) return@LaunchedEffect
            val minBuf = AudioTrack.getMinBufferSize(48000, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
            val audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(48000)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build(),
                )
                .setBufferSizeInBytes(minBuf.coerceAtLeast(4096))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            runCatching { audioTrack.play() }

            val pcmBuf = ShortArray(2048 * 2)
            var lastSeq = 0L
            try {
                while (isActive && isConnected) {
                    if (activeRelayRoom.isNotBlank()) {
                        withContext(Dispatchers.IO) {
                            runCatching {
                                val pullReq = JSONObject().apply {
                                    put("action", "RELAY_PULL")
                                    put("roomCode", activeRelayRoom)
                                    put("peerId", peerId)
                                    put("afterSeq", lastSeq)
                                }
                                val body = pullReq.toString().toRequestBody(JSON_MEDIA)
                                val req = Request.Builder().url(StormInternetRelayClient.SGW_NETPLAY_API_URL).post(body).build()
                                httpClient.newCall(req).execute().use { resp ->
                                    if (resp.isSuccessful) {
                                        val root = JSONObject(resp.body?.string() ?: "{}")
                                        lastSeq = maxOf(lastSeq, root.optLong("latestSeq", lastSeq))
                                        val arr = root.optJSONArray("packets") ?: JSONArray()
                                        for (i in 0 until arr.length()) {
                                            val p = arr.optJSONObject(i) ?: continue
                                            if (p.optString("senderId") == peerId) continue
                                            val b64 = p.optString("payload")
                                            if (b64.isNotBlank()) {
                                                val raw = Base64.decode(b64, Base64.DEFAULT)
                                                NativeCore.nativeDrcClientPushRelayBytes(nativeClient, raw)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        withContext(Dispatchers.IO) {
                            NativeCore.nativeDrcClientPoll(nativeClient, 4)
                        }
                    }

                    val rxFrames = NativeCore.nativeDrcClientCopyFrame(nativeClient, framePixels)
                    if (rxFrames > 0L) {
                        frameBitmap.setPixels(framePixels, 0, DRC_W, 0, 0, DRC_W, DRC_H)
                        renderImage = frameBitmap.asImageBitmap()
                        frameSeq++
                    }

                    val pcmFrames = NativeCore.nativeDrcClientPopAudio(nativeClient, pcmBuf, 2048)
                    if (pcmFrames > 0) {
                        audioTrack.write(pcmBuf, 0, pcmFrames * 2, AudioTrack.WRITE_NON_BLOCKING)
                    }

                    val combinedMask = hardwareButtonMask.get() or touchButtonsMask.get()
                    val axes = stickAxes.get()
                    val ga = gyroAccel.get()
                    NativeCore.nativeDrcClientSendInput(
                        nativeClient,
                        touchX.get(),
                        touchY.get(),
                        touchDown.get() != 0,
                        combinedMask,
                        axes[0],
                        axes[1],
                        axes[2],
                        axes[3],
                    )
                    NativeCore.nativeDrcClientSendGyroAccel(
                        nativeClient,
                        ga[0],
                        ga[1],
                        ga[2],
                        ga[3],
                        ga[4],
                        ga[5],
                    )
                    delay(12L)
                }
            } finally {
                runCatching {
                    audioTrack.stop()
                    audioTrack.release()
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF060910))
                .stormAllSystemBarsPadding(),
        ) {
            if (!isConnected) {
                // Connection Hub
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.drc_companion_title),
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = statusText,
                            color = colors.green,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        enabled = !isScanning,
                        onClick = {
                            scope.launch {
                                isScanning = true
                                hosts = withContext(Dispatchers.IO) {
                                    NativeCore.parseDrcHosts(NativeCore.nativeDrcClientDiscover(800, 34810))
                                }
                                isScanning = false
                            }
                        },
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.retry), tint = colors.green)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.drc_companion_lan_hosts),
                        color = colors.text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                    if (hosts.isEmpty()) {
                        Text(
                            text = stringResource(R.string.drc_companion_no_hosts),
                            color = colors.text2,
                            fontSize = 12.sp,
                        )
                    } else {
                        hosts.forEach { host ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surface)
                                    .border(1.dp, Color(0xFF009AC7).copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                    .clickable {
                                        scope.launch {
                                            val rc = withContext(Dispatchers.IO) {
                                                NativeCore.nativeDrcClientConnectTcp(nativeClient, host.ip, host.streamPort)
                                            }
                                            if (rc == 0) {
                                                activeRelayRoom = ""
                                                isConnected = true
                                                statusText = "LAN ${host.hostName} (${host.ip}:${host.streamPort})"
                                            } else {
                                                statusText = "Failed to connect ${host.ip}:${host.streamPort}"
                                            }
                                        }
                                    }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.CastConnected, contentDescription = null, tint = Color(0xFF009AC7))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(host.hostName, color = colors.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                    Text("${host.ip}:${host.streamPort}", color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.5.sp)
                                }
                            }
                        }
                    }

                    // Manual LAN IP:Port
                    Text(
                        text = stringResource(R.string.drc_companion_manual_lan),
                        color = colors.text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1.8f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            BasicTextField(
                                value = manualIp,
                                onValueChange = { manualIp = it },
                                singleLine = true,
                                textStyle = TextStyle(color = colors.text, fontFamily = WatermelonMono, fontSize = 13.sp),
                                cursorBrush = SolidColor(colors.green),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            BasicTextField(
                                value = manualPort,
                                onValueChange = { manualPort = it },
                                singleLine = true,
                                textStyle = TextStyle(color = colors.text, fontFamily = WatermelonMono, fontSize = 13.sp),
                                cursorBrush = SolidColor(colors.green),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF009AC7))
                                .clickable {
                                    val port = manualPort.trim().toIntOrNull() ?: 34811
                                    scope.launch {
                                        val rc = withContext(Dispatchers.IO) {
                                            NativeCore.nativeDrcClientConnectTcp(nativeClient, manualIp.trim(), port)
                                        }
                                        if (rc == 0) {
                                            activeRelayRoom = ""
                                            isConnected = true
                                            statusText = "LAN ${manualIp.trim()}:$port"
                                        } else {
                                            statusText = "Connection failed"
                                        }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(stringResource(R.string.drc_companion_join_btn), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }

                    // SGW Internet Room Code (mode=drc_companion)
                    Text(
                        text = stringResource(R.string.drc_companion_room_code_title),
                        color = colors.text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            if (roomCodeInput.isEmpty()) {
                                Text("6-CHAR CODE", color = colors.text3, fontFamily = WatermelonMono, fontSize = 13.sp)
                            }
                            BasicTextField(
                                value = roomCodeInput,
                                onValueChange = { roomCodeInput = it.uppercase().take(8) },
                                singleLine = true,
                                textStyle = TextStyle(color = colors.text, fontFamily = WatermelonMono, fontSize = 13.sp),
                                cursorBrush = SolidColor(colors.green),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.green)
                                .clickable {
                                    val code = roomCodeInput.trim().uppercase()
                                    if (code.length >= 4) {
                                        scope.launch {
                                            val joined = withContext(Dispatchers.IO) {
                                                runCatching {
                                                    val joinObj = JSONObject().apply {
                                                        put("action", "JOIN_ROOM")
                                                        put("roomCode", code)
                                                        put("peerId", peerId)
                                                        put("mode", "drc_companion")
                                                    }
                                                    val req = Request.Builder()
                                                        .url(StormInternetRelayClient.SGW_NETPLAY_API_URL)
                                                        .post(joinObj.toString().toRequestBody(JSON_MEDIA))
                                                        .build()
                                                    httpClient.newCall(req).execute().use { it.isSuccessful }
                                                }.getOrDefault(false)
                                            }
                                            if (joined) {
                                                activeRelayRoom = code
                                                isConnected = true
                                                statusText = "SGW DRC Room $code"
                                            } else {
                                                statusText = "Failed to join room $code"
                                            }
                                        }
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Text(stringResource(R.string.drc_companion_join_btn), color = Color(0xFF05060A), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
                StormBottomBackBar(onBack = onBack, showDivider = true, applyNavigationBarPadding = false)
            } else {
                // Active Fullscreen Wii U GamePad 2nd Screen + Controls
                Box(modifier = Modifier.fillMaxSize()) {
                    // Left-Center-Right Wii U GamePad Ergonomic Shell
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Left Controls: L/ZL + D-Pad + Left Stick
                        Column(
                            modifier = Modifier
                                .width(108.dp)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DrcButton("L", NativeCore.KEY_L, touchButtonsMask)
                                DrcButton("ZL", NativeCore.KEY_ZL, touchButtonsMask)
                            }
                            DrcPadCluster(touchButtonsMask)
                            DrcButton("-", NativeCore.KEY_MINUS, touchButtonsMask)
                        }

                        // Center: Live 854x480 GamePad Touchscreen Display
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val bmp = renderImage
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(DRC_W.toFloat() / DRC_H.toFloat())
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF0B111C))
                                    .border(2.dp, Color(0xFF009AC7), RoundedCornerShape(10.dp))
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onPress = { off ->
                                                touchX.set((off.x / size.width.coerceAtLeast(1) * DRC_W).coerceIn(0f, DRC_W.toFloat()))
                                                touchY.set((off.y / size.height.coerceAtLeast(1) * DRC_H).coerceIn(0f, DRC_H.toFloat()))
                                                touchDown.set(1)
                                                tryAwaitRelease()
                                                touchDown.set(0)
                                            },
                                        )
                                    }
                                    .pointerInput(Unit) {
                                        detectDragGestures(
                                            onDragStart = { off ->
                                                touchX.set((off.x / size.width.coerceAtLeast(1) * DRC_W).coerceIn(0f, DRC_W.toFloat()))
                                                touchY.set((off.y / size.height.coerceAtLeast(1) * DRC_H).coerceIn(0f, DRC_H.toFloat()))
                                                touchDown.set(1)
                                            },
                                            onDragEnd = { touchDown.set(0) },
                                            onDragCancel = { touchDown.set(0) },
                                            onDrag = { change, _ ->
                                                val p = change.position
                                                touchX.set((p.x / size.width.coerceAtLeast(1) * DRC_W).coerceIn(0f, DRC_W.toFloat()))
                                                touchY.set((p.y / size.height.coerceAtLeast(1) * DRC_H).coerceIn(0f, DRC_H.toFloat()))
                                            },
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (bmp != null && frameSeq > 0) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        drawImage(
                                            image = bmp,
                                            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                                        )
                                    }
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Filled.Gamepad, contentDescription = null, tint = Color(0xFF009AC7), modifier = Modifier.size(36.dp))
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = statusText,
                                            color = colors.text2,
                                            fontSize = 12.sp,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }

                        // Right Controls: R/ZR + ABXY + Plus + Disconnect
                        Column(
                            modifier = Modifier
                                .width(108.dp)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                DrcButton("ZR", NativeCore.KEY_ZR, touchButtonsMask)
                                DrcButton("R", NativeCore.KEY_R, touchButtonsMask)
                                IconButton(
                                    onClick = {
                                        NativeCore.nativeDrcClientDisconnect(nativeClient)
                                        isConnected = false
                                        activeRelayRoom = ""
                                    },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = colors.text2, modifier = Modifier.size(16.dp))
                                }
                            }
                            DrcFaceButtons(touchButtonsMask)
                            DrcButton("+", NativeCore.KEY_PLUS, touchButtonsMask)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun DrcButton(label: String, keyBit: Int, maskRef: AtomicInteger) {
        var pressed by remember { mutableStateOf(false) }
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (pressed) Color(0xFF009AC7) else Color(0xFF1A2230))
                .border(1.5.dp, Color(0xFF009AC7), CircleShape)
                .pointerInput(keyBit) {
                    detectTapGestures(
                        onPress = {
                            pressed = true
                            maskRef.updateAndGet { it or keyBit }
                            tryAwaitRelease()
                            pressed = false
                            maskRef.updateAndGet { it and keyBit.inv() }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }

    @Composable
    private fun DrcPadCluster(maskRef: AtomicInteger) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DrcButton("▲", NativeCore.KEY_UP, maskRef)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DrcButton("◀", NativeCore.KEY_LEFT, maskRef)
                DrcButton("▶", NativeCore.KEY_RIGHT, maskRef)
            }
            DrcButton("▼", NativeCore.KEY_DOWN, maskRef)
        }
    }

    @Composable
    private fun DrcFaceButtons(maskRef: AtomicInteger) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DrcButton("X", NativeCore.KEY_X, maskRef)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DrcButton("Y", NativeCore.KEY_Y, maskRef)
                DrcButton("A", NativeCore.KEY_A, maskRef)
            }
            DrcButton("B", NativeCore.KEY_B, maskRef)
        }
    }
}
