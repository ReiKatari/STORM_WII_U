package com.stormwiiu.emulator.ui.emulator.overlay
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.IconButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.ui.graphics.RectangleShape
import com.stormwiiu.emulator.R
import com.stormwiiu.emulator.data.WiiUPrefs

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.MotionEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Upload
import com.stormwiiu.emulator.model.CustomControlPos
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.input.pointer.pointerInput
import com.stormwiiu.emulator.model.ConsoleSystem
import com.stormwiiu.emulator.model.LeftControlMode
import com.stormwiiu.emulator.model.OverlayLayoutPreset
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.stormwiiu.emulator.model.RightStickMapping
import com.stormwiiu.emulator.model.SystemOverlayProfile
import com.stormwiiu.emulator.ui.theme.SpaceGrotesk
import com.stormwiiu.emulator.ui.theme.WatermelonMono
import ru.stormgames.wiiu.NativeCore
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import androidx.compose.material.icons.filled.ControlCamera
import androidx.compose.material.icons.filled.Gamepad

private const val DPAD_DIRECTION_MASK =
    NativeCore.KEY_UP or NativeCore.KEY_DOWN or NativeCore.KEY_LEFT or NativeCore.KEY_RIGHT

private fun resolveVibrator(context: Context): Vibrator? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
}.getOrNull()

private fun triggerHapticTick(vibrator: Vibrator?, enabled: Boolean) {
    if (!enabled || vibrator == null) return
    runCatching {
        if (vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createOneShot(14L, 90))
        }
    }
}

private enum class QuickActionId {
    REWIND,
    FAST_FORWARD,
    QUICK_SAVE,
    QUICK_LOAD,
    SCREENSHOT,
    MENU,
    TV_SWAP,
}

data class ResolvedControlRects(
    val dpadCenter: Offset,
    val dpadRadius: Float,
    val leftStickCenter: Offset,
    val leftStickRadius: Float,
    val rightStickCenter: Offset,
    val rightStickRadius: Float,
    val btnACenter: Offset,
    val btnARadius: Float,
    val btnBCenter: Offset,
    val btnBRadius: Float,
    val btnXCenter: Offset,
    val btnXRadius: Float,
    val btnYCenter: Offset,
    val btnYRadius: Float,
    val turboACenter: Offset,
    val turboARadius: Float,
    val turboBCenter: Offset,
    val turboBRadius: Float,
    val selectCenter: Offset,
    val selectW: Float,
    val selectH: Float,
    val startCenter: Offset,
    val startW: Float,
    val startH: Float,
    val shoulderLCenter: Offset,
    val shoulderLW: Float,
    val shoulderLH: Float,
    val shoulderRCenter: Offset,
    val shoulderRW: Float,
    val shoulderRH: Float,
    val zlCenter: Offset,
    val zlW: Float,
    val zlH: Float,
    val zrCenter: Offset,
    val zrW: Float,
    val zrH: Float,
    val l3Center: Offset,
    val l3Radius: Float,
    val r3Center: Offset,
    val r3Radius: Float,
    val homeCenter: Offset,
    val homeW: Float,
    val homeH: Float,
    val tvCenter: Offset,
    val tvW: Float,
    val tvH: Float,
    val micCenter: Offset,
    val micW: Float,
    val micH: Float,
    val menuCenter: Offset,
    val menuRadius: Float,
    val rewindCenter: Offset,
    val rewindRadius: Float,
    val fastForwardCenter: Offset,
    val fastForwardRadius: Float,
    val quickSaveCenter: Offset,
    val quickSaveRadius: Float,
    val quickLoadCenter: Offset,
    val quickLoadRadius: Float,
    val screenshotCenter: Offset,
    val screenshotRadius: Float,
)

private fun applySkin3DRegions(
    base: ResolvedControlRects,
    regions: Map<String, android.graphics.RectF>,
): ResolvedControlRects {
    if (regions.isEmpty()) return base
    fun circleCenter(key: String, fallbackC: Offset, fallbackR: Float): Pair<Offset, Float> {
        val r = regions[key] ?: return fallbackC to fallbackR
        return Offset(r.centerX(), r.centerY()) to (minOf(r.width(), r.height()) * 0.5f).coerceAtLeast(14f)
    }
    fun pillRect(key: String, fallbackC: Offset, fallbackW: Float, fallbackH: Float): Triple<Offset, Float, Float> {
        val r = regions[key] ?: return Triple(fallbackC, fallbackW, fallbackH)
        return Triple(Offset(r.centerX(), r.centerY()), r.width().coerceAtLeast(24f), r.height().coerceAtLeast(14f))
    }
    val (dpadC, dpadR) = circleCenter("dpad", base.dpadCenter, base.dpadRadius)
    val (lStickC, lStickR) = circleCenter("stick", base.leftStickCenter, base.leftStickRadius)
    val (rStickC, rStickR) = circleCenter("rstick", base.rightStickCenter, base.rightStickRadius)
    val (aC, aR) = circleCenter("a", base.btnACenter, base.btnARadius)
    val (bC, bR) = circleCenter("b", base.btnBCenter, base.btnBRadius)
    val (xC, xR) = circleCenter("x", base.btnXCenter, base.btnXRadius)
    val (yC, yR) = circleCenter("y", base.btnYCenter, base.btnYRadius)
    val (selC, selW, selH) = pillRect("select", base.selectCenter, base.selectW, base.selectH)
    val (stC, stW, stH) = pillRect("start", base.startCenter, base.startW, base.startH)
    val (shLC, shLW, shLH) = pillRect("l", base.shoulderLCenter, base.shoulderLW, base.shoulderLH)
    val (shRC, shRW, shRH) = pillRect("r", base.shoulderRCenter, base.shoulderRW, base.shoulderRH)
    val (zlC, zlW, zlH) = pillRect("zl", base.zlCenter, base.zlW, base.zlH)
    val (zrC, zrW, zrH) = pillRect("zr", base.zrCenter, base.zrW, base.zrH)
    return base.copy(
        dpadCenter = dpadC, dpadRadius = dpadR,
        leftStickCenter = lStickC, leftStickRadius = lStickR,
        rightStickCenter = rStickC, rightStickRadius = rStickR,
        btnACenter = aC, btnARadius = aR,
        btnBCenter = bC, btnBRadius = bR,
        btnXCenter = xC, btnXRadius = xR,
        btnYCenter = yC, btnYRadius = yR,
        selectCenter = selC, selectW = selW, selectH = selH,
        startCenter = stC, startW = stW, startH = stH,
        shoulderLCenter = shLC, shoulderLW = shLW, shoulderLH = shLH,
        shoulderRCenter = shRC, shoulderRW = shRW, shoulderRH = shRH,
        zlCenter = zlC, zlW = zlW, zlH = zlH,
        zrCenter = zrC, zrW = zrW, zrH = zrH,
    )
}

fun computeOverlayControlRects(
    width: Float,
    height: Float,
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    safeLeftPx: Float = 0f,
    safeTopPx: Float = 0f,
    safeRightPx: Float = 0f,
    safeBottomPx: Float = 0f,
    densityPx: Float = 3.0f,
): ResolvedControlRects {
    val w = width.coerceAtLeast(1f)
    val h = height.coerceAtLeast(1f)
    val isLandscape = w > h
    val preset = OverlayLayoutPreset.fromKey(profile.layoutPreset)
    val baseScale = (profile.scalePercent.coerceIn(70, 140) / 100f)
    val activeControls = if (isLandscape) profile.landscapeControls else profile.portraitControls

    val safeW = (w - safeLeftPx - safeRightPx).coerceAtLeast(1f)
    val safeH = (h - safeTopPx - safeBottomPx).coerceAtLeast(1f)

    fun dpPx(v: Float): Float = v * densityPx.coerceIn(1.5f, 4.5f)
    // E295: Bezel-invariant outer-edge rail anchoring (D-Pad/L left edge, Face/R right edge regardless of bezel/3D-skin)
    val edgeAnchorMargin = dpPx(8f)
    val bezelInvariantRail = isLandscape && preset != OverlayLayoutPreset.CUSTOM
    fun ctrlScale(s: Float): Float = s.coerceIn(0.60f, 1.60f)
    val minDim = minOf(w, h)
    val dpadR = (minDim * (if (isLandscape) 0.130f else 0.138f) * baseScale * ctrlScale(activeControls.dpadPos.scale)).coerceIn(dpPx(38f), dpPx(70f))
    val lStickR = (minDim * (if (isLandscape) 0.118f else 0.124f) * baseScale * ctrlScale(activeControls.leftStickPos.scale)).coerceIn(dpPx(36f), dpPx(64f))
    val rStickR = (minDim * (if (isLandscape) 0.100f else 0.118f) * baseScale * ctrlScale(activeControls.rightStickPos.scale)).coerceIn(dpPx(28f), dpPx(62f))
    val baseAbR = (minDim * (if (isLandscape) 0.056f else 0.068f) * baseScale).coerceIn(dpPx(17f), dpPx(32f))
    val abClusterScale = ctrlScale(activeControls.abPos.scale)
    val btnAR = (baseAbR * if (profile.separateABButtons) ctrlScale(activeControls.btnAPos.scale) else abClusterScale).coerceIn(dpPx(14f), dpPx(32f))
    val btnBR = (baseAbR * if (profile.separateABButtons) ctrlScale(activeControls.btnBPos.scale) else abClusterScale).coerceIn(dpPx(14f), dpPx(32f))
    val btnXR = (baseAbR * if (profile.separateABButtons) ctrlScale(activeControls.btnXPos.scale) else abClusterScale).coerceIn(dpPx(14f), dpPx(32f))
    val btnYR = (baseAbR * if (profile.separateABButtons) ctrlScale(activeControls.btnYPos.scale) else abClusterScale).coerceIn(dpPx(14f), dpPx(32f))
    val basePillW = (minDim * (if (isLandscape) 0.122f else 0.130f) * baseScale).coerceIn(dpPx(36f), dpPx(56f))
    val selectW = (basePillW * ctrlScale(activeControls.selectPos.scale)).coerceIn(dpPx(30f), dpPx(72f))
    val selectH = selectW * 0.42f
    val startW = (basePillW * ctrlScale(activeControls.startPos.scale)).coerceIn(dpPx(30f), dpPx(72f))
    val startH = startW * 0.42f
    val homeW = (basePillW * ctrlScale(activeControls.homeBtnPos.scale)).coerceIn(dpPx(32f), dpPx(72f))
    val homeH = homeW * 0.44f
    val tvW = (basePillW * ctrlScale(activeControls.tvBtnPos.scale)).coerceIn(dpPx(30f), dpPx(70f))
    val tvH = tvW * 0.44f
    val micW = minOf(tvW, homeW).coerceIn(dpPx(28f), dpPx(56f))
    val micH = minOf(tvH, homeH).coerceIn(dpPx(14f), dpPx(26f))
    val baseShW = (minDim * (if (isLandscape) 0.136f else 0.145f) * baseScale).coerceIn(dpPx(38f), dpPx(64f))
    val shLW = (baseShW * ctrlScale(activeControls.lPos.scale)).coerceIn(dpPx(32f), dpPx(82f))
    val shLH = shLW * 0.44f
    val shRW = (baseShW * ctrlScale(activeControls.rPos.scale)).coerceIn(dpPx(32f), dpPx(82f))
    val shRH = shRW * 0.44f
    val zlW = (baseShW * ctrlScale(activeControls.zlPos.scale)).coerceIn(dpPx(32f), dpPx(82f))
    val zlH = zlW * 0.44f
    val zrW = (baseShW * ctrlScale(activeControls.zrPos.scale)).coerceIn(dpPx(32f), dpPx(82f))
    val zrH = zrW * 0.44f
    val l3R = (minDim * 0.044f * baseScale * ctrlScale(activeControls.l3Pos.scale)).coerceIn(dpPx(12f), dpPx(22f))
    val r3R = (minDim * 0.044f * baseScale * ctrlScale(activeControls.r3Pos.scale)).coerceIn(dpPx(12f), dpPx(22f))
    val baseQBtnR = (minDim * (if (isLandscape) 0.036f else 0.044f) * baseScale).coerceIn(dpPx(12f), dpPx(20f))

    val dpadC: Offset
    val lStickC: Offset
    val rStickC: Offset
    val abBase: Offset
    val selectC: Offset
    val startC: Offset
    val lC: Offset
    val rC: Offset
    val zlC: Offset
    val zrC: Offset
    val l3C: Offset
    val r3C: Offset
    val homeC: Offset
    val tvC: Offset

    fun ptAt(pos: CustomControlPos): Offset =
        Offset(safeLeftPx + safeW * pos.xFraction, safeTopPx + safeH * pos.yFraction)

    when (preset) {
        OverlayLayoutPreset.CUSTOM, OverlayLayoutPreset.CLASSIC_HANDHELD -> {
            dpadC = ptAt(activeControls.dpadPos)
            lStickC = ptAt(activeControls.leftStickPos)
            rStickC = ptAt(activeControls.rightStickPos)
            abBase = ptAt(activeControls.abPos)
            selectC = ptAt(activeControls.selectPos)
            startC = ptAt(activeControls.startPos)
            lC = ptAt(activeControls.lPos)
            rC = ptAt(activeControls.rPos)
            zlC = ptAt(activeControls.zlPos)
            zrC = ptAt(activeControls.zrPos)
            l3C = ptAt(activeControls.l3Pos)
            r3C = ptAt(activeControls.r3Pos)
            homeC = ptAt(activeControls.homeBtnPos)
            tvC = ptAt(activeControls.tvBtnPos)
        }
        OverlayLayoutPreset.WIDE_GRIP, OverlayLayoutPreset.COMPACT_MINIMAL, OverlayLayoutPreset.FLOATING_GLASS -> {
            val edgePull = when (preset) {
                OverlayLayoutPreset.WIDE_GRIP -> 0.008f
                OverlayLayoutPreset.COMPACT_MINIMAL -> -0.004f
                else -> 0.0f
            }
            fun shiftEdge(pos: CustomControlPos, isRight: Boolean): Offset {
                val x = (pos.xFraction + (if (isRight) edgePull else -edgePull)).coerceIn(0.035f, 0.965f)
                return Offset(safeLeftPx + safeW * x, safeTopPx + safeH * pos.yFraction)
            }
            dpadC = shiftEdge(activeControls.dpadPos, false)
            lStickC = shiftEdge(activeControls.leftStickPos, false)
            rStickC = shiftEdge(activeControls.rightStickPos, true)
            abBase = shiftEdge(activeControls.abPos, true)
            selectC = ptAt(activeControls.selectPos)
            startC = ptAt(activeControls.startPos)
            lC = shiftEdge(activeControls.lPos, false)
            rC = shiftEdge(activeControls.rPos, true)
            zlC = shiftEdge(activeControls.zlPos, false)
            zrC = shiftEdge(activeControls.zrPos, true)
            l3C = shiftEdge(activeControls.l3Pos, false)
            r3C = shiftEdge(activeControls.r3Pos, true)
            homeC = ptAt(activeControls.homeBtnPos)
            tvC = ptAt(activeControls.tvBtnPos)
        }
    }

    val sidePad = if (bezelInvariantRail) edgeAnchorMargin else 6f
    fun clampCircle(pos: Offset, radius: Float): Offset = Offset(
        pos.x.coerceIn(safeLeftPx + radius + sidePad, (w - safeRightPx - radius - sidePad).coerceAtLeast(safeLeftPx + radius + sidePad)),
        pos.y.coerceIn(safeTopPx + radius + 6f, (h - safeBottomPx - radius - 6f).coerceAtLeast(safeTopPx + radius + 6f)),
    )
    // Reserve exact 2x2 landscape wing hotkey height (6 top + 46 max btn + 6 gap + 46 max btn) + 12dp clearance
    val landscapeHotkeyReservePx = if (isLandscape && profile.showQuickStrip) dpPx(116f) else 0f
    fun clampBox(pos: Offset, boxW: Float, boxH: Float, extraTopPx: Float = 0f): Offset = Offset(
        pos.x.coerceIn(safeLeftPx + boxW * 0.52f + 4f, (w - safeRightPx - boxW * 0.52f - 4f).coerceAtLeast(safeLeftPx + boxW * 0.52f + 4f)),
        pos.y.coerceIn(safeTopPx + extraTopPx + boxH * 0.52f + 4f, (h - safeBottomPx - boxH * 0.52f - 4f).coerceAtLeast(safeTopPx + extraTopPx + boxH * 0.52f + 4f)),
    )

    val shLBox = clampBox(lC, shLW, shLH, if (preset != OverlayLayoutPreset.CUSTOM) landscapeHotkeyReservePx else 0f)
    val shRBox = clampBox(rC, shRW, shRH, if (preset != OverlayLayoutPreset.CUSTOM) landscapeHotkeyReservePx else 0f)
    val zlBox = clampBox(zlC, zlW, zlH, if (preset != OverlayLayoutPreset.CUSTOM) landscapeHotkeyReservePx else 0f)
    val zrBox = clampBox(zrC, zrW, zrH, if (preset != OverlayLayoutPreset.CUSTOM) landscapeHotkeyReservePx else 0f)
    val selBox = clampBox(selectC, selectW, selectH)
    val stBox = clampBox(startC, startW, startH)

    val btnA: Offset
    val btnB: Offset
    val btnX: Offset
    val btnY: Offset
    if (profile.separateABButtons || preset == OverlayLayoutPreset.CUSTOM) {
        btnA = clampCircle(ptAt(activeControls.btnAPos), btnAR)
        btnB = clampCircle(ptAt(activeControls.btnBPos), btnBR)
        btnX = clampCircle(ptAt(activeControls.btnXPos), btnXR)
        btnY = clampCircle(ptAt(activeControls.btnYPos), btnYR)
    } else {
        // Authentic Wii U 4-button diamond (X top, Y left, A right, B bottom) centered cleanly on abBase
        val spacing = (profile.abSpacingPercent.coerceIn(100, 180) / 100f)
        val rawDr = (baseAbR * 1.48f * spacing).coerceIn(dpPx(30f), dpPx(56f))
        val dR = if (isLandscape) {
            val shRBot = maxOf(shRBox.y + shRH * 0.5f, zrBox.y + zrH * 0.5f)
            val stTop = minOf(stBox.y - startH * 0.5f, clampCircle(r3C, r3R).y - r3R)
            val availRightH = (stTop - shRBot).coerceAtLeast(dpPx(120f))
            val maxFitDr = ((availRightH - rStickR * 2f - dpPx(18f)) * 0.5f - maxOf(btnXR, btnBR))
                .coerceAtLeast(maxOf(btnAR, btnBR, btnXR, btnYR) * 2f + dpPx(2f))
            minOf(rawDr, maxFitDr)
        } else {
            rawDr
        }
        val cX = abBase.x.coerceIn(safeLeftPx + dR + btnYR + 8f, (w - safeRightPx - dR - btnAR - 8f).coerceAtLeast(safeLeftPx + dR + btnYR + 8f))
        val cY = abBase.y.coerceIn(safeTopPx + dR + btnXR + 8f, (h - safeBottomPx - dR - btnBR - 8f).coerceAtLeast(safeTopPx + dR + btnXR + 8f))
        btnX = clampCircle(Offset(cX, cY - dR), btnXR)
        btnB = clampCircle(Offset(cX, cY + dR), btnBR)
        btnY = clampCircle(Offset(cX - dR, cY), btnYR)
        btnA = clampCircle(Offset(cX + dR, cY), btnAR)
    }

    fun clampQuick(pos: CustomControlPos): Pair<Offset, Float> {
        val r = (baseQBtnR * ctrlScale(pos.scale)).coerceIn(18f, 76f)
        val minX = safeLeftPx + r + 4f
        val maxX = (w - safeRightPx - r - 4f).coerceAtLeast(minX)
        val minY = safeTopPx + r + 4f
        val maxY = (h - safeBottomPx - r - 4f).coerceAtLeast(minY)
        return Offset(
            (safeLeftPx + safeW * pos.xFraction).coerceIn(minX, maxX),
            (safeTopPx + safeH * pos.yFraction).coerceIn(minY, maxY),
        ) to r
    }

    var (menuC, menuR) = clampQuick(activeControls.menuBtnPos)
    var (rewC, rewR) = clampQuick(activeControls.rewindBtnPos)
    var (ffC, ffR) = clampQuick(activeControls.fastForwardBtnPos)
    var (qsC, qsR) = clampQuick(activeControls.quickSaveBtnPos)
    var (qlC, qlR) = clampQuick(activeControls.quickLoadBtnPos)
    var (shC, shR) = clampQuick(activeControls.screenshotBtnPos)

    // Guarantee zero horizontal collision between adjacent top-bar quick buttons even on compact/cutout screens
    if (isLandscape) {
        val minGap = 6f
        if (rewC.x - rewR < menuC.x + menuR + minGap && kotlin.math.abs(rewC.y - menuC.y) < rewR + menuR) {
            rewC = rewC.copy(x = (menuC.x + menuR + minGap + rewR).coerceAtMost(w - safeRightPx - rewR - 4f))
        }
        if (ffC.x - ffR < rewC.x + rewR + minGap && kotlin.math.abs(ffC.y - rewC.y) < ffR + rewR) {
            ffC = ffC.copy(x = (rewC.x + rewR + minGap + ffR).coerceAtMost(w - safeRightPx - ffR - 4f))
        }
        if (qlC.x + qlR + minGap > shC.x - shR && kotlin.math.abs(qlC.y - shC.y) < qlR + shR) {
            qlC = qlC.copy(x = (shC.x - shR - minGap - qlR).coerceAtLeast(safeLeftPx + qlR + 4f))
        }
        if (qsC.x + qsR + minGap > qlC.x - qlR && kotlin.math.abs(qsC.y - qlC.y) < qsR + qlR) {
            qsC = qsC.copy(x = (qlC.x - qlR - minGap - qsR).coerceAtLeast(safeLeftPx + qsR + 4f))
        }
    }

    val baseTurboR = if (isLandscape) (baseAbR * 0.80f).coerceIn(dpPx(14f), dpPx(16f)) else (baseAbR * 0.92f).coerceIn(dpPx(20f), dpPx(30f))
    val turboAR = (baseTurboR * ctrlScale(activeControls.turboAPos.scale)).coerceIn(dpPx(14f), if (isLandscape) dpPx(16f) else dpPx(32f))
    val turboBR = (baseTurboR * ctrlScale(activeControls.turboBPos.scale)).coerceIn(dpPx(14f), if (isLandscape) dpPx(16f) else dpPx(32f))

    val tvHomeGap = kotlin.math.abs(homeC.x - tvC.x) - (tvW + homeW) * 0.5f
    val selectStartGap = kotlin.math.abs(startC.x - selectC.x) - (selectW + startW) * 0.5f
    val micC = when {
        tvHomeGap >= micW + dpPx(8f) -> Offset((tvC.x + homeC.x) * 0.5f, (tvC.y + homeC.y) * 0.5f)
        selectStartGap >= micW + dpPx(8f) -> Offset((selectC.x + startC.x) * 0.5f, (selectC.y + startC.y) * 0.5f)
        tvC.y <= h * 0.5f -> Offset((tvC.x + homeC.x) * 0.5f, maxOf(tvC.y, homeC.y) + maxOf(tvH, homeH) + dpPx(6f))
        else -> Offset((tvC.x + homeC.x) * 0.5f, minOf(tvC.y, homeC.y) - maxOf(tvH, homeH) - dpPx(6f))
    }

    fun mx(pt: Offset): Offset = if (profile.leftHandedMirror) pt.copy(x = w - pt.x) else pt

    var resolvedDpadC = clampCircle(if (profile.swapDpadAndStick) lStickC else dpadC, dpadR)
    var resolvedLStickC = clampCircle(if (profile.swapDpadAndStick) dpadC else lStickC, lStickR)
    var resolvedRStickC = clampCircle(rStickC, rStickR)
    var resolvedBtnA = btnA
    var resolvedBtnB = btnB
    var resolvedBtnX = btnX
    var resolvedBtnY = btnY

    val l3Box = clampCircle(l3C, l3R)
    val r3Box = clampCircle(r3C, r3R)

    if (isLandscape && preset != OverlayLayoutPreset.CUSTOM) {
        val shLBot = maxOf(shLBox.y + shLH * 0.5f, zlBox.y + zlH * 0.5f)
        val selTop = minOf(selBox.y - selectH * 0.5f, l3Box.y - l3R)
        val topLeftCtrlIsStick = !profile.swapDpadAndStick
        if (topLeftCtrlIsStick) {
            val minLsY = shLBot + lStickR + dpPx(6f)
            val maxDpadY = (selTop - dpadR - dpPx(6f)).coerceAtLeast(minLsY)
            resolvedLStickC = resolvedLStickC.copy(y = resolvedLStickC.y.coerceIn(minLsY, maxDpadY))
            val minDpadY = resolvedLStickC.y + lStickR + dpadR + dpPx(6f)
            resolvedDpadC = resolvedDpadC.copy(y = resolvedDpadC.y.coerceIn(minDpadY.coerceAtMost(maxDpadY), maxDpadY))
        } else {
            val minDpY = shLBot + dpadR + dpPx(6f)
            val maxLsY = (selTop - lStickR - dpPx(6f)).coerceAtLeast(minDpY)
            resolvedDpadC = resolvedDpadC.copy(y = resolvedDpadC.y.coerceIn(minDpY, maxLsY))
            val minLsY = resolvedDpadC.y + dpadR + lStickR + dpPx(6f)
            resolvedLStickC = resolvedLStickC.copy(y = resolvedLStickC.y.coerceIn(minLsY.coerceAtMost(maxLsY), maxLsY))
        }

        val shRBot = maxOf(shRBox.y + shRH * 0.5f, zrBox.y + zrH * 0.5f)
        val minDiamondTop = shRBot + dpPx(6f)
        val diamondTop = resolvedBtnX.y - btnXR
        if (diamondTop < minDiamondTop) {
            val dyShift = minDiamondTop - diamondTop
            resolvedBtnA = resolvedBtnA.copy(y = resolvedBtnA.y + dyShift)
            resolvedBtnB = resolvedBtnB.copy(y = resolvedBtnB.y + dyShift)
            resolvedBtnX = resolvedBtnX.copy(y = resolvedBtnX.y + dyShift)
            resolvedBtnY = resolvedBtnY.copy(y = resolvedBtnY.y + dyShift)
        }
        val stTop = minOf(stBox.y - startH * 0.5f, r3Box.y - r3R)
        val minRsY = resolvedBtnB.y + btnBR + rStickR + dpPx(6f)
        val maxRsY = (stTop - rStickR - dpPx(4f)).coerceAtLeast(safeTopPx + rStickR + 6f)
        resolvedRStickC = resolvedRStickC.copy(y = resolvedRStickC.y.coerceIn(minRsY.coerceAtMost(maxRsY), maxRsY))
    }

    // Place optional user-enabled TA/TB flanking X inside the diamond's upper corners (clear of X/Y/A/B, R/ZR, and vp.right).
    val turboA = when {
        preset == OverlayLayoutPreset.CUSTOM -> clampCircle(ptAt(activeControls.turboAPos), turboAR)
        isLandscape -> clampCircle(Offset(resolvedBtnX.x + btnXR + turboAR + dpPx(2f), resolvedBtnX.y), turboAR)
        else -> clampCircle(Offset(resolvedBtnA.x, resolvedBtnX.y - btnXR - turboAR - dpPx(10f)), turboAR)
    }
    val turboB = when {
        preset == OverlayLayoutPreset.CUSTOM -> clampCircle(ptAt(activeControls.turboBPos), turboBR)
        isLandscape -> clampCircle(Offset(resolvedBtnX.x - btnXR - turboBR - dpPx(2f), resolvedBtnX.y), turboBR)
        else -> clampCircle(Offset(resolvedBtnY.x, resolvedBtnX.y - btnXR - turboBR - dpPx(10f)), turboBR)
    }

    return ResolvedControlRects(
        dpadCenter = mx(resolvedDpadC),
        dpadRadius = dpadR,
        leftStickCenter = mx(resolvedLStickC),
        leftStickRadius = lStickR,
        rightStickCenter = mx(resolvedRStickC),
        rightStickRadius = rStickR,
        btnACenter = mx(resolvedBtnA),
        btnARadius = btnAR,
        btnBCenter = mx(resolvedBtnB),
        btnBRadius = btnBR,
        btnXCenter = mx(resolvedBtnX),
        btnXRadius = btnXR,
        btnYCenter = mx(resolvedBtnY),
        btnYRadius = btnYR,
        turboACenter = mx(turboA),
        turboARadius = turboAR,
        turboBCenter = mx(turboB),
        turboBRadius = turboBR,
        selectCenter = mx(selBox),
        selectW = selectW,
        selectH = selectH,
        startCenter = mx(stBox),
        startW = startW,
        startH = startH,
        shoulderLCenter = mx(shLBox),
        shoulderLW = shLW,
        shoulderLH = shLH,
        shoulderRCenter = mx(shRBox),
        shoulderRW = shRW,
        shoulderRH = shRH,
        zlCenter = mx(zlBox),
        zlW = zlW,
        zlH = zlH,
        zrCenter = mx(zrBox),
        zrW = zrW,
        zrH = zrH,
        l3Center = mx(l3Box),
        l3Radius = l3R,
        r3Center = mx(r3Box),
        r3Radius = r3R,
        homeCenter = mx(clampBox(homeC, homeW, homeH)),
        homeW = homeW,
        homeH = homeH,
        tvCenter = mx(clampBox(tvC, tvW, tvH)),
        tvW = tvW,
        tvH = tvH,
        micCenter = mx(clampBox(micC, micW, micH)),
        micW = micW,
        micH = micH,
        menuCenter = menuC,
        menuRadius = menuR,
        rewindCenter = rewC,
        rewindRadius = rewR,
        fastForwardCenter = ffC,
        fastForwardRadius = ffR,
        quickSaveCenter = qsC,
        quickSaveRadius = qsR,
        quickLoadCenter = qlC,
        quickLoadRadius = qlR,
        screenshotCenter = shC,
        screenshotRadius = shR,
    )
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun VirtualGamepadOverlay(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    fastForwardActive: Boolean,
    onKeyMaskChanged: (Int) -> Unit,
    onQuickSave: () -> Unit,
    onQuickLoad: () -> Unit,
    onToggleFastForward: () -> Unit,
    onRewindTap: () -> Unit,
    onOpenMenu: () -> Unit,
    onTakeScreenshot: () -> Unit = {},
    modifier: Modifier = Modifier,
    onTurboMaskChanged: (Int) -> Unit = {},
    hideGameplayControls: Boolean = false,
    onAnalogChanged: (lx: Float, ly: Float, rx: Float, ry: Float) -> Unit = { _, _, _, _ -> },
    onDrcSwap: () -> Unit = {},
    drcSwapped: Boolean = false,
    rewindActive: Boolean = false,
    onSetFastForwardActive: (Boolean) -> Unit = { if (it != fastForwardActive) onToggleFastForward() },
    onSetRewindActive: (Boolean) -> Unit = { if (it) onRewindTap() },
    onSelectFastForwardSpeed: (Float) -> Unit = { WiiUPrefs.setFastForwardMultiplier(it) },
    onSelectRewindSpeed: (Float) -> Unit = { WiiUPrefs.setRewindSpeed(it) },
    gameRect: Rect? = null,
) {
    val context = LocalContext.current
    val vibrator = remember(context) { resolveVibrator(context) }
    val style = remember(profile.buttonStyle, profile.customAccentColorHex) { OverlayCustomizationKit.applyAccentTint(ButtonThemeManager.resolve(profile.buttonStyle), profile.customAccentColorHex) }
    val alpha = (profile.opacityPercent.coerceIn(20, 100) / 100f)
    val baseScale = (profile.scalePercent.coerceIn(70, 140) / 100f)
    val preset = OverlayLayoutPreset.fromKey(profile.layoutPreset)
    val showPlatActions = profile.showPlatformActions || profile.showShoulders
    val leftActionBit = NativeCore.KEY_L
    val leftActionLabel = "L"
    val rightActionBit = NativeCore.KEY_R
    val rightActionLabel = "R"
    val rightStickMapping = remember(profile.rightStickMapping) { RightStickMapping.fromKey(profile.rightStickMapping) }

    var activeTouchMask by remember { mutableIntStateOf(0) }
    val touchMaskProvider = remember { { activeTouchMask } }
    var activeTurboMask by remember { mutableIntStateOf(0) }
    val turboMaskProvider = remember { { activeTurboMask } }
    val pointerButtons = remember { mutableMapOf<Int, Int>() }
    val pointerTurboButtons = remember { mutableMapOf<Int, Int>() }
    val quickBounds = remember { mutableStateMapOf<QuickActionId, Rect>() }
    val pointerQuickButtons = remember { mutableMapOf<Int, QuickActionId>() }
    val quickCallbacks = remember { mutableMapOf<QuickActionId, () -> Unit>() }

    val leftMode = profile.effectiveLeftControlMode
    val isFloatingStickMode = leftMode == LeftControlMode.FLOATING_STICK
    var floatingAnchor by remember { mutableStateOf<Offset?>(null) }

    var leftStickDx by remember { mutableFloatStateOf(0f) }
    var leftStickDy by remember { mutableFloatStateOf(0f) }
    var leftStickPointerId by remember { mutableIntStateOf(-1) }
    val leftStickDxProvider = remember { { leftStickDx } }
    val leftStickDyProvider = remember { { leftStickDy } }

    var dpadPointerId by remember { mutableIntStateOf(-1) }
    val rewindRadialState = remember { StormRewindRadialState() }
    val ffRadialState = remember { StormFastForwardRadialState() }
    val coreCfg = WiiUPrefs.coreConfigState.value
    val currentRewindSpeed = coreCfg.rewindSpeed
    val currentFfSpeed = coreCfg.fastForwardMultiplier

    var rightStickDx by remember { mutableFloatStateOf(0f) }
    var rightStickDy by remember { mutableFloatStateOf(0f) }
    var rightStickPointerId by remember { mutableIntStateOf(-1) }
    var rightStickHotkeyDir by remember { mutableIntStateOf(0) }
    val rightStickDxProvider = remember { { rightStickDx } }
    val rightStickDyProvider = remember { { rightStickDy } }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val isLandscape = w > h
        val activeControls = if (isLandscape) profile.landscapeControls else profile.portraitControls

        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val safeDrawing = WindowInsets.safeDrawing
        val safeLeftPx = safeDrawing.getLeft(density, layoutDirection).toFloat()
        val safeTopPx = safeDrawing.getTop(density).toFloat()
        val safeRightPx = safeDrawing.getRight(density, layoutDirection).toFloat()
        val safeBottomPx = safeDrawing.getBottom(density).toFloat()

        val densityPx = density.density
        val autoSkinBezel = WiiUPrefs.autoSkinBezelOrientationState.value
        // E295: Keep overlay rects bezel- and 3D-skin-invariant so L/R/ZL/ZR stay below hotkeys and all controls keep uniform sizing.
        val rects = remember(
            w, h, system, isLandscape, preset, profile, baseScale, activeControls,
            safeLeftPx, safeTopPx, safeRightPx, safeBottomPx, densityPx,
        ) {
            computeOverlayControlRects(
                width = w,
                height = h,
                system = system,
                profile = profile,
                safeLeftPx = safeLeftPx,
                safeTopPx = safeTopPx,
                safeRightPx = safeRightPx,
                safeBottomPx = safeBottomPx,
                densityPx = densityPx,
            )
        }
        fun resolveDirectionalMask(dx: Float, dy: Float): Int {
            val dead = rects.dpadRadius * 0.22f
            var mask = 0
            if (dx < -dead) mask = mask or NativeCore.KEY_LEFT
            if (dx > dead) mask = mask or NativeCore.KEY_RIGHT
            if (dy < -dead) mask = mask or NativeCore.KEY_UP
            if (dy > dead) mask = mask or NativeCore.KEY_DOWN
            return mask
        }

        fun updateLeftStickDisplacement(dx: Float, dy: Float) {
            val maxTravel = (rects.leftStickRadius * 0.44f).coerceAtLeast(1f)
            val dist = hypot(dx, dy)
            if (dist > maxTravel && dist > 0.001f) {
                val s = maxTravel / dist
                leftStickDx = dx * s
                leftStickDy = dy * s
            } else {
                leftStickDx = dx
                leftStickDy = dy
            }
        }

        fun emitAnalogSticks() {
            val lMax = (rects.leftStickRadius * 0.44f).coerceAtLeast(1f)
            val rMax = (rects.rightStickRadius * 0.44f).coerceAtLeast(1f)
            val lx = (leftStickDx / lMax).coerceIn(-1f, 1f)
            val ly = (-leftStickDy / lMax).coerceIn(-1f, 1f)
            val rx = (rightStickDx / rMax).coerceIn(-1f, 1f)
            val ry = (-rightStickDy / rMax).coerceIn(-1f, 1f)
            onAnalogChanged(lx, ly, rx, ry)
        }

        fun updateRightStickDisplacement(dx: Float, dy: Float) {
            val maxTravel = (rects.rightStickRadius * 0.44f).coerceAtLeast(1f)
            val dist = hypot(dx, dy)
            if (dist > maxTravel && dist > 0.001f) {
                val s = maxTravel / dist
                rightStickDx = dx * s
                rightStickDy = dy * s
            } else {
                rightStickDx = dx
                rightStickDy = dy
            }
        }

        fun resolveRightStickKeyMasks(dx: Float, dy: Float): Pair<Int, Int> {
            val dist = hypot(dx, dy)
            val deadzone = rects.rightStickRadius * 0.18f
            if (dist < deadzone) {
                rightStickHotkeyDir = 0
                return 0 to 0
            }
            var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
            if (angle < 0.0) angle += 360.0

            return when (rightStickMapping) {
                RightStickMapping.DPAD -> {
                    val m = when {
                        angle >= 337.5 || angle < 22.5 -> NativeCore.KEY_RIGHT
                        angle < 67.5 -> NativeCore.KEY_RIGHT or NativeCore.KEY_DOWN
                        angle < 112.5 -> NativeCore.KEY_DOWN
                        angle < 157.5 -> NativeCore.KEY_DOWN or NativeCore.KEY_LEFT
                        angle < 202.5 -> NativeCore.KEY_LEFT
                        angle < 247.5 -> NativeCore.KEY_LEFT or NativeCore.KEY_UP
                        angle < 292.5 -> NativeCore.KEY_UP
                        else -> NativeCore.KEY_UP or NativeCore.KEY_RIGHT
                    }
                    m to 0
                }
                RightStickMapping.AB_LR -> {
                    val leftBit = if (leftActionBit != 0) leftActionBit else NativeCore.KEY_A
                    val upBit = if (rightActionBit != 0) rightActionBit else NativeCore.KEY_B
                    val m = when {
                        angle >= 337.5 || angle < 22.5 -> NativeCore.KEY_A
                        angle < 67.5 -> NativeCore.KEY_A or NativeCore.KEY_B
                        angle < 112.5 -> NativeCore.KEY_B
                        angle < 157.5 -> NativeCore.KEY_B or leftBit
                        angle < 202.5 -> leftBit
                        angle < 247.5 -> leftBit or upBit
                        angle < 292.5 -> upBit
                        else -> upBit or NativeCore.KEY_A
                    }
                    m to 0
                }
                RightStickMapping.TURBO_AB -> {
                    val leftBit = if (leftActionBit != 0) leftActionBit else NativeCore.KEY_A
                    val upBit = if (rightActionBit != 0) rightActionBit else NativeCore.KEY_B
                    val t = when {
                        angle >= 337.5 || angle < 22.5 -> NativeCore.KEY_A
                        angle < 67.5 -> NativeCore.KEY_A or NativeCore.KEY_B
                        angle < 112.5 -> NativeCore.KEY_B
                        angle < 157.5 -> NativeCore.KEY_B or leftBit
                        angle < 202.5 -> leftBit
                        angle < 247.5 -> leftBit or upBit
                        angle < 292.5 -> upBit
                        else -> upBit or NativeCore.KEY_A
                    }
                    0 to t
                }
                RightStickMapping.HOTKEYS -> {
                    val activateThreshold = rects.rightStickRadius * 0.50f
                    val releaseThreshold = rects.rightStickRadius * 0.24f
                    if (dist < releaseThreshold) {
                        rightStickHotkeyDir = 0
                    } else if (dist >= activateThreshold) {
                        val dir = if (abs(dx) >= abs(dy)) {
                            if (dx >= 0f) 1 else 2
                        } else {
                            if (dy < 0f) 3 else 4
                        }
                        if (rightStickHotkeyDir != dir) {
                            rightStickHotkeyDir = dir
                            triggerHapticTick(vibrator, profile.hapticsEnabled)
                            when (dir) {
                                1 -> onToggleFastForward()
                                2 -> onRewindTap()
                                3 -> onQuickSave()
                                4 -> onQuickLoad()
                                5 -> onTakeScreenshot()
                            }
                        }
                    }
                    0 to 0
                }
            }
        }

        fun resolveNonDpadMaskAt(pt: Offset): Int {
            fun distSqTo(c: Offset): Float {
                val cx = pt.x - c.x
                val cy = pt.y - c.y
                return cx * cx + cy * cy
            }
            if (profile.showABButtons) {
                val candidates = buildList {
                    add(NativeCore.KEY_A to (rects.btnACenter to rects.btnARadius))
                    add(NativeCore.KEY_B to (rects.btnBCenter to rects.btnBRadius))
                    if (profile.showXYButtons) {
                        add(NativeCore.KEY_X to (rects.btnXCenter to rects.btnXRadius))
                        add(NativeCore.KEY_Y to (rects.btnYCenter to rects.btnYRadius))
                    }
                }
                var bestKey = 0
                var bestDist = Float.MAX_VALUE
                for ((bit, geo) in candidates) {
                    val (c, r) = geo
                    val hitR2 = (r * 1.15f) * (r * 1.15f)
                    val d2 = distSqTo(c)
                    if (d2 <= hitR2 && d2 < bestDist) {
                        bestDist = d2
                        bestKey = bit
                    }
                }
                if (bestKey != 0) return bestKey
            }

            fun insideRect(c: Offset, rw: Float, rh: Float): Boolean {
                return abs(pt.x - c.x) <= rw * 0.60f && abs(pt.y - c.y) <= rh * 0.85f
            }
            if (profile.showStartSelect) {
                if (insideRect(rects.selectCenter, rects.selectW, rects.selectH)) return NativeCore.KEY_MINUS
                if (insideRect(rects.startCenter, rects.startW, rects.startH)) return NativeCore.KEY_PLUS
            }
            if (profile.showHomeTvButtons) {
                if (insideRect(rects.homeCenter, rects.homeW, rects.homeH)) return NativeCore.KEY_HOME
                if (insideRect(rects.micCenter, rects.micW, rects.micH)) return NativeCore.KEY_MIC
            }
            if (showPlatActions) {
                if (leftActionBit != 0 && insideRect(rects.shoulderLCenter, rects.shoulderLW, rects.shoulderLH)) return leftActionBit
                if (rightActionBit != 0 && insideRect(rects.shoulderRCenter, rects.shoulderRW, rects.shoulderRH)) return rightActionBit
                if (profile.showZTriggers) {
                    if (insideRect(rects.zlCenter, rects.zlW, rects.zlH)) return NativeCore.KEY_ZL
                    if (insideRect(rects.zrCenter, rects.zrW, rects.zrH)) return NativeCore.KEY_ZR
                }
            }
            if (profile.showStickClicks) {
                val hitL3 = (rects.l3Radius * 1.25f) * (rects.l3Radius * 1.25f)
                val hitR3 = (rects.r3Radius * 1.25f) * (rects.r3Radius * 1.25f)
                if (distSqTo(rects.l3Center) <= hitL3) return NativeCore.KEY_L3
                if (distSqTo(rects.r3Center) <= hitR3) return NativeCore.KEY_R3
            }
            return 0
        }

        fun resolveTurboMaskAt(pt: Offset): Int {
            if (!profile.showTurboButtons) return 0
            fun distSqTo(c: Offset): Float {
                val cx = pt.x - c.x
                val cy = pt.y - c.y
                return cx * cx + cy * cy
            }
            val hitR2A = (rects.turboARadius * 1.24f) * (rects.turboARadius * 1.24f)
            val hitR2B = (rects.turboBRadius * 1.24f) * (rects.turboBRadius * 1.24f)
            if (distSqTo(rects.turboACenter) <= hitR2A) return NativeCore.KEY_A
            if (distSqTo(rects.turboBCenter) <= hitR2B) return NativeCore.KEY_B
            return 0
        }

        fun isInsideLeftStickArea(pt: Offset, radiusMultiplier: Float = 1.20f): Boolean {
            if (!profile.showLeftStick) return false
            val dx = pt.x - rects.leftStickCenter.x
            val dy = pt.y - rects.leftStickCenter.y
            val hitR = rects.leftStickRadius * radiusMultiplier
            return dx * dx + dy * dy <= hitR * hitR
        }

        fun isInsideDpadArea(pt: Offset, radiusMultiplier: Float = 1.20f): Boolean {
            if (!profile.showDpad) return false
            val dx = pt.x - rects.dpadCenter.x
            val dy = pt.y - rects.dpadCenter.y
            val hitR = rects.dpadRadius * radiusMultiplier
            return dx * dx + dy * dy <= hitR * hitR
        }

        fun isInsideRightStickArea(pt: Offset, radiusMultiplier: Float = 1.20f): Boolean {
            if (!profile.showRightStick) return false
            val dx = pt.x - rects.rightStickCenter.x
            val dy = pt.y - rects.rightStickCenter.y
            val hitR = rects.rightStickRadius * radiusMultiplier
            return dx * dx + dy * dy <= hitR * hitR
        }

        fun dispatchQuickActionAt(pt: Offset): QuickActionId? {
            if (profile.showHomeTvButtons) {
                val tvdx = abs(pt.x - rects.tvCenter.x)
                val tvdy = abs(pt.y - rects.tvCenter.y)
                if (tvdx <= rects.tvW * 0.62f && tvdy <= rects.tvH * 0.90f) {
                    triggerHapticTick(vibrator, profile.hapticsEnabled)
                    onDrcSwap()
                    return QuickActionId.TV_SWAP
                }
            }
            for ((id, rect) in quickBounds) {
                if (rect.contains(pt)) {
                    quickCallbacks[id]?.invoke()
                    return id
                }
            }
            return null
        }

        // Multi-touch surface capturing all physical-style virtual buttons + dual analog sticks
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(alpha)
                .pointerInteropFilter { ev ->
                    val action = ev.actionMasked
                    val idx = ev.actionIndex
                    var changed = false
                    var analogChanged = false
                    when (action) {
                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                            val pid = ev.getPointerId(idx)
                            val pt = Offset(ev.getX(idx), ev.getY(idx))
                            val quickId = dispatchQuickActionAt(pt)
                            if (quickId != null) {
                                pointerQuickButtons[pid] = quickId
                            } else if (!hideGameplayControls) {
                                if (leftStickPointerId == -1 && isFloatingStickMode &&
                                    ((!profile.leftHandedMirror && pt.x < w * 0.46f) || (profile.leftHandedMirror && pt.x > w * 0.54f)) &&
                                    pt.y > (if (isLandscape) h * 0.22f else h * 0.52f) &&
                                    !isInsideDpadArea(pt, 1.05f) &&
                                    resolveNonDpadMaskAt(pt) == 0 && resolveTurboMaskAt(pt) == 0
                                ) {
                                    leftStickPointerId = pid
                                    floatingAnchor = pt
                                    updateLeftStickDisplacement(0f, 0f)
                                    triggerHapticTick(vibrator, profile.hapticsEnabled)
                                    analogChanged = true
                                } else if (leftStickPointerId == -1 && !isFloatingStickMode && isInsideLeftStickArea(pt, 1.18f)) {
                                    leftStickPointerId = pid
                                    updateLeftStickDisplacement(pt.x - rects.leftStickCenter.x, pt.y - rects.leftStickCenter.y)
                                    triggerHapticTick(vibrator, profile.hapticsEnabled)
                                    analogChanged = true
                                } else if (dpadPointerId == -1 && isInsideDpadArea(pt, 1.18f)) {
                                    dpadPointerId = pid
                                    pointerButtons[pid] = resolveDirectionalMask(pt.x - rects.dpadCenter.x, pt.y - rects.dpadCenter.y)
                                    changed = true
                                } else if (rightStickPointerId == -1 && isInsideRightStickArea(pt, 1.18f)) {
                                    rightStickPointerId = pid
                                    val dx = pt.x - rects.rightStickCenter.x
                                    val dy = pt.y - rects.rightStickCenter.y
                                    updateRightStickDisplacement(dx, dy)
                                    triggerHapticTick(vibrator, profile.hapticsEnabled)
                                    analogChanged = true
                                } else {
                                    val mask = resolveNonDpadMaskAt(pt)
                                    if (mask != 0) {
                                        pointerButtons[pid] = mask
                                        changed = true
                                    } else {
                                        val tMask = resolveTurboMaskAt(pt)
                                        if (tMask != 0) {
                                            pointerTurboButtons[pid] = tMask
                                            changed = true
                                        }
                                    }
                                }
                            }
                        }
                        MotionEvent.ACTION_MOVE -> {
                            for (i in 0 until ev.pointerCount) {
                                val pid = ev.getPointerId(i)
                                if (pid in pointerQuickButtons || hideGameplayControls) continue
                                val pt = Offset(ev.getX(i), ev.getY(i))
                                if (pid == leftStickPointerId) {
                                    val anchorCenter = floatingAnchor ?: rects.leftStickCenter
                                    updateLeftStickDisplacement(pt.x - anchorCenter.x, pt.y - anchorCenter.y)
                                    analogChanged = true
                                } else if (pid == dpadPointerId) {
                                    val dx = pt.x - rects.dpadCenter.x
                                    val dy = pt.y - rects.dpadCenter.y
                                    if (isInsideDpadArea(pt, 1.32f)) {
                                        val mask = resolveDirectionalMask(dx, dy)
                                        val prev = pointerButtons[pid] ?: 0
                                        if (mask != prev) {
                                            pointerButtons[pid] = mask
                                            changed = true
                                        }
                                    } else {
                                        dpadPointerId = -1
                                        if (pointerButtons.remove(pid) != null) changed = true
                                    }
                                } else if (pid == rightStickPointerId) {
                                    updateRightStickDisplacement(pt.x - rects.rightStickCenter.x, pt.y - rects.rightStickCenter.y)
                                    analogChanged = true
                                } else if (dpadPointerId == -1 && isInsideDpadArea(pt, 1.15f)) {
                                    dpadPointerId = pid
                                    val mask = resolveDirectionalMask(pt.x - rects.dpadCenter.x, pt.y - rects.dpadCenter.y)
                                    val prev = pointerButtons[pid] ?: 0
                                    if (mask != prev) {
                                        pointerButtons[pid] = mask
                                        changed = true
                                    }
                                } else {
                                    val mask = resolveNonDpadMaskAt(pt)
                                    val prev = pointerButtons[pid] ?: 0
                                    if (mask != prev) {
                                        if (mask == 0) pointerButtons.remove(pid) else pointerButtons[pid] = mask
                                        changed = true
                                    }
                                    val tMask = if (mask == 0) resolveTurboMaskAt(pt) else 0
                                    val prevTurbo = pointerTurboButtons[pid] ?: 0
                                    if (tMask != prevTurbo) {
                                        if (tMask == 0) pointerTurboButtons.remove(pid) else pointerTurboButtons[pid] = tMask
                                        changed = true
                                    }
                                }
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                            val pid = ev.getPointerId(idx)
                            pointerQuickButtons.remove(pid)
                            if (pid == leftStickPointerId) {
                                leftStickPointerId = -1
                                floatingAnchor = null
                                leftStickDx = 0f
                                leftStickDy = 0f
                                analogChanged = true
                            }
                            if (pid == dpadPointerId) {
                                dpadPointerId = -1
                            }
                            if (pid == rightStickPointerId) {
                                rightStickPointerId = -1
                                rightStickDx = 0f
                                rightStickDy = 0f
                                rightStickHotkeyDir = 0
                                analogChanged = true
                            }
                            if (pointerButtons.remove(pid) != null) changed = true
                            if (pointerTurboButtons.remove(pid) != null) changed = true
                        }
                        MotionEvent.ACTION_CANCEL -> {
                            pointerQuickButtons.clear()
                            leftStickPointerId = -1
                            floatingAnchor = null
                            leftStickDx = 0f
                            leftStickDy = 0f
                            dpadPointerId = -1
                            rightStickPointerId = -1
                            rightStickDx = 0f
                            rightStickDy = 0f
                            rightStickHotkeyDir = 0
                            analogChanged = true
                            if (pointerButtons.isNotEmpty()) {
                                pointerButtons.clear()
                                changed = true
                            }
                            if (pointerTurboButtons.isNotEmpty()) {
                                pointerTurboButtons.clear()
                                changed = true
                            }
                        }
                    }
                    if (analogChanged) {
                        emitAnalogSticks()
                    }
                    if (changed) {
                        var combined = 0
                        for (m in pointerButtons.values) combined = combined or m
                        val prevCombined = activeTouchMask
                        if (combined != prevCombined) {
                            val newlyPressed = combined and prevCombined.inv()
                            if (newlyPressed != 0) {
                                triggerHapticTick(vibrator, profile.hapticsEnabled)
                            }
                            activeTouchMask = combined
                            onKeyMaskChanged(combined)
                        }
                        var combinedTurbo = 0
                        for (m in pointerTurboButtons.values) combinedTurbo = combinedTurbo or m
                        if (combinedTurbo != activeTurboMask) {
                            if ((combinedTurbo and activeTurboMask.inv()) != 0) {
                                triggerHapticTick(vibrator, profile.hapticsEnabled)
                            }
                            activeTurboMask = combinedTurbo
                            onTurboMaskChanged(combinedTurbo)
                        }
                    }
                    pointerButtons.isNotEmpty() || pointerTurboButtons.isNotEmpty() || leftStickPointerId != -1 || dpadPointerId != -1 || rightStickPointerId != -1 || pointerQuickButtons.isNotEmpty()
                },
        ) {
            val gameplayAlpha by animateFloatAsState(
                targetValue = if (hideGameplayControls) 0f else 1f,
                animationSpec = tween(200),
                label = "gameplayOverlayFade",
            )
            if (gameplayAlpha > 0.01f) {
            Box(modifier = Modifier.fillMaxSize().alpha(gameplayAlpha)) {
            if (profile.showLeftStick) {
                if (isFloatingStickMode) {
                    floatingAnchor?.let { anchor ->
                        ModernAnalogStick(
                            center = anchor,
                            radius = rects.leftStickRadius,
                            stickDxProvider = leftStickDxProvider,
                            stickDyProvider = leftStickDyProvider,
                            style = style,
                            touchMaskProvider = touchMaskProvider,
                            stickStyle = profile.stickStyle,
                            centerBadge = "L",
                        )
                    }
                } else {
                    ModernAnalogStick(
                        center = rects.leftStickCenter,
                        radius = rects.leftStickRadius,
                        stickDxProvider = leftStickDxProvider,
                        stickDyProvider = leftStickDyProvider,
                        style = style,
                        touchMaskProvider = touchMaskProvider,
                        stickStyle = profile.stickStyle,
                        centerBadge = "L",
                    )
                }
            }

            if (profile.showDpad) {
                Modern3DDpad(
                    center = rects.dpadCenter,
                    radius = rects.dpadRadius,
                    style = style,
                    touchMaskProvider = touchMaskProvider,
                )
            }

            if (profile.showRightStick) {
                ModernAnalogStick(
                    center = rects.rightStickCenter,
                    radius = rects.rightStickRadius,
                    stickDxProvider = rightStickDxProvider,
                    stickDyProvider = rightStickDyProvider,
                    style = style,
                    touchMaskProvider = touchMaskProvider,
                        stickStyle = profile.stickStyle,
                    centerBadge = "R",
                )
            }

            if (profile.showABButtons) {
                ConcaveCircleButton(
                    label = "B",
                    center = rects.btnBCenter,
                    radius = rects.btnBRadius,
                    topColor = style.btnBTop,
                    bottomColor = style.btnBBottom,
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_B,
                    touchMaskProvider = touchMaskProvider,
                    overrideIcon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["B"]),
                )
                ConcaveCircleButton(
                    label = "A",
                    center = rects.btnACenter,
                    radius = rects.btnARadius,
                    topColor = style.btnATop,
                    bottomColor = style.btnABottom,
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_A,
                    touchMaskProvider = touchMaskProvider,
                    overrideIcon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["A"]),
                )
                if (profile.showXYButtons) {
                    ConcaveCircleButton(
                        label = "X",
                        center = rects.btnXCenter,
                        radius = rects.btnXRadius,
                        topColor = style.btnATop,
                        bottomColor = style.btnABottom,
                        borderGlow = style.glow,
                        textColor = style.labelColor,
                        keyBit = NativeCore.KEY_X,
                        touchMaskProvider = touchMaskProvider,
                    overrideIcon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["X"]),
                    )
                    ConcaveCircleButton(
                        label = "Y",
                        center = rects.btnYCenter,
                        radius = rects.btnYRadius,
                        topColor = style.btnBTop,
                        bottomColor = style.btnBBottom,
                        borderGlow = style.glow,
                        textColor = style.labelColor,
                        keyBit = NativeCore.KEY_Y,
                        touchMaskProvider = touchMaskProvider,
                    overrideIcon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["Y"]),
                    )
                }
            }

            if (profile.showStickClicks) {
                ConcaveCircleButton(
                    label = "L3",
                    center = rects.l3Center,
                    radius = rects.l3Radius,
                    topColor = style.shoulderTop,
                    bottomColor = style.shoulderBottom,
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_L3,
                    touchMaskProvider = touchMaskProvider,
                )
                ConcaveCircleButton(
                    label = "R3",
                    center = rects.r3Center,
                    radius = rects.r3Radius,
                    topColor = style.shoulderTop,
                    bottomColor = style.shoulderBottom,
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_R3,
                    touchMaskProvider = touchMaskProvider,
                )
            }

            if (profile.showHomeTvButtons) {
                PillButton(
                    label = "TV",
                    center = rects.tvCenter,
                    widthPx = rects.tvW,
                    heightPx = rects.tvH,
                    bgColor = if (drcSwapped) style.glow.copy(alpha = 0.55f) else style.pillBg,
                    borderColor = if (drcSwapped) style.glow else style.dpadBorder,
                    glowColor = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_TV,
                    touchMaskProvider = touchMaskProvider,
                )
                PillButton(
                    label = "HOME",
                    center = rects.homeCenter,
                    widthPx = rects.homeW,
                    heightPx = rects.homeH,
                    bgColor = style.pillBg,
                    borderColor = style.dpadBorder,
                    glowColor = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_HOME,
                    touchMaskProvider = touchMaskProvider,
                )
                PillButton(
                    label = "MIC",
                    center = rects.micCenter,
                    widthPx = rects.micW,
                    heightPx = rects.micH,
                    bgColor = style.pillBg,
                    borderColor = style.dpadBorder,
                    glowColor = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_MIC,
                    touchMaskProvider = touchMaskProvider,
                )
            }

            if (profile.showTurboButtons) {
                ConcaveCircleButton(
                    label = "TB",
                    center = rects.turboBCenter,
                    radius = rects.turboBRadius,
                    topColor = style.btnBTop.copy(alpha = 0.88f),
                    bottomColor = style.btnBBottom.copy(alpha = 0.88f),
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_B,
                    touchMaskProvider = turboMaskProvider,
                )
                ConcaveCircleButton(
                    label = "TA",
                    center = rects.turboACenter,
                    radius = rects.turboARadius,
                    topColor = style.btnATop.copy(alpha = 0.88f),
                    bottomColor = style.btnABottom.copy(alpha = 0.88f),
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_A,
                    touchMaskProvider = turboMaskProvider,
                )
            }

            if (profile.showStartSelect) {
                PillButton(
                    label = "-",
                    center = rects.selectCenter,
                    widthPx = rects.selectW,
                    heightPx = rects.selectH,
                    bgColor = style.pillBg,
                    borderColor = style.dpadBorder,
                    glowColor = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_MINUS,
                    touchMaskProvider = touchMaskProvider,
                )
                PillButton(
                    label = "+",
                    center = rects.startCenter,
                    widthPx = rects.startW,
                    heightPx = rects.startH,
                    bgColor = style.pillBg,
                    borderColor = style.dpadBorder,
                    glowColor = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_PLUS,
                    touchMaskProvider = touchMaskProvider,
                )
            }

            if (showPlatActions && leftActionBit != 0) {
                ShoulderButton(
                    label = leftActionLabel,
                    isLeft = true,
                    center = rects.shoulderLCenter,
                    widthPx = rects.shoulderLW,
                    heightPx = rects.shoulderLH,
                    topColor = style.shoulderTop,
                    bottomColor = style.shoulderBottom,
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = leftActionBit,
                    touchMaskProvider = touchMaskProvider,
                )
            }
            if (showPlatActions && rightActionBit != 0) {
                ShoulderButton(
                    label = rightActionLabel,
                    isLeft = false,
                    center = rects.shoulderRCenter,
                    widthPx = rects.shoulderRW,
                    heightPx = rects.shoulderRH,
                    topColor = style.shoulderTop,
                    bottomColor = style.shoulderBottom,
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = rightActionBit,
                    touchMaskProvider = touchMaskProvider,
                )
            }
            if (showPlatActions && profile.showZTriggers) {
                ShoulderButton(
                    label = "ZL",
                    isLeft = true,
                    center = rects.zlCenter,
                    widthPx = rects.zlW,
                    heightPx = rects.zlH,
                    topColor = style.shoulderTop,
                    bottomColor = style.shoulderBottom,
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_ZL,
                    touchMaskProvider = touchMaskProvider,
                )
                ShoulderButton(
                    label = "ZR",
                    isLeft = false,
                    center = rects.zrCenter,
                    widthPx = rects.zrW,
                    heightPx = rects.zrH,
                    topColor = style.shoulderTop,
                    bottomColor = style.shoulderBottom,
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_ZR,
                    touchMaskProvider = touchMaskProvider,
                )
            }
            }
            }
        }

        // Unified STORM Hotkey Bar: full-width edge-to-edge sharp rectangular PortraitDockBar
        // in portrait and symmetric 2x2 LandscapeWingHotkeysGrid (>= 46dp base) in landscape.
        quickBounds.clear()
        quickCallbacks.clear()
        val showAnyQuick = profile.showQuickStrip
        val hotkeyScale = (profile.scalePercent.coerceIn(70, 140) / 100f)
        val desiredBtnDp = (44.dp * hotkeyScale).coerceIn(38.dp, 46.dp)
        val symmetricBtnDp = desiredBtnDp.coerceIn(38.dp, 46.dp)
        val dockHeightDp = 46.dp
        val dockHeightPx = with(density) { dockHeightDp.toPx() }
        val dockGapPx = with(density) { 6.dp.toPx() }
        val safeH = (h - safeTopPx - safeBottomPx).coerceAtLeast(1f)
        val isStretchMode = gameRect != null && !gameRect.isEmpty && gameRect.height >= h * 0.82f
        val rawDockTop = if (isStretchMode) {
            safeTopPx + dockGapPx
        } else {
            (gameRect?.takeIf { !it.isEmpty }?.bottom ?: (safeTopPx + safeH * 0.44f)) + dockGapPx
        }
        val minDockTop = safeTopPx + dockGapPx
        val maxDockTop = (h - safeBottomPx - dockHeightPx - with(density) { 80.dp.toPx() }).coerceAtLeast(minDockTop)
        val dockTopPx = rawDockTop.coerceIn(minDockTop, maxDockTop)
        val dockBarRect = Rect(0f, dockTopPx, w, dockTopPx + dockHeightPx)

        val cycleLeftModeAction: () -> Unit = {
            triggerHapticTick(vibrator, profile.hapticsEnabled)
            val nextMode = when (leftMode) {
                LeftControlMode.DPAD -> LeftControlMode.STICK
                LeftControlMode.STICK -> LeftControlMode.FLOATING_STICK
                LeftControlMode.FLOATING_STICK -> LeftControlMode.DPAD
            }
            WiiUPrefs.saveOverlayProfile(
                system,
                profile.copy(
                    leftControlMode = nextMode.key,
                    useAnalogStick = nextMode != LeftControlMode.DPAD,
                ),
            )
        }
        val toggleLeftHandedAction: () -> Unit = {
            triggerHapticTick(vibrator, profile.hapticsEnabled)
            WiiUPrefs.saveOverlayProfile(system, profile.copy(leftHandedMirror = !profile.leftHandedMirror))
        }
        val rwController = rememberSpeedHotkeyGestureController(
            active = rewindActive,
            onActiveChanged = { active -> onSetRewindActive(active) },
            onOpenRadialWheel = {
                ffRadialState.dismiss()
                rewindRadialState.openFromDoubleTap(Offset(w * 0.5f, h * 0.24f))
            },
            onHapticTick = { triggerHapticTick(vibrator, profile.hapticsEnabled) },
        )
        val ffController = rememberSpeedHotkeyGestureController(
            active = fastForwardActive,
            onActiveChanged = { active -> onSetFastForwardActive(active) },
            onOpenRadialWheel = {
                rewindRadialState.dismiss()
                ffRadialState.openFromDoubleTap(Offset(w * 0.5f, h * 0.24f))
            },
            onHapticTick = { triggerHapticTick(vibrator, profile.hapticsEnabled) },
        )

        val crimsonAccent = Color(0xFFEF4444)
        val stickModeIcon = when (leftMode) {
            LeftControlMode.FLOATING_STICK -> Icons.Filled.ControlCamera
            LeftControlMode.STICK -> Icons.Filled.SportsEsports
            LeftControlMode.DPAD -> Icons.Filled.Gamepad
        }

        val menuDesc = stringResource(R.string.a11y_hotkey_menu)
        val saveDesc = stringResource(R.string.a11y_hotkey_save)
        val loadDesc = stringResource(R.string.a11y_hotkey_load)
        val ffDesc = stringResource(R.string.a11y_hotkey_ff)
        val rwDesc = stringResource(R.string.a11y_hotkey_rewind)
        val shotDesc = stringResource(R.string.a11y_hotkey_screenshot)
        val modeDesc = stringResource(R.string.a11y_hotkey_mode)
        val drcSwapDesc = stringResource(R.string.a11y_hotkey_drc_swap)
        val swapSidesDesc = stringResource(R.string.a11y_hotkey_swap)

        if (!isLandscape) {
            val dockWDp = with(density) { w.toDp() }
            val portraitSlots = listOfNotNull(
                "MENU".takeIf { profile.showMenuBtn || !showAnyQuick },
                "QUICK_SAVE".takeIf { showAnyQuick && profile.showQuickSaveBtn },
                "QUICK_LOAD".takeIf { showAnyQuick && profile.showQuickLoadBtn },
                "FAST_FORWARD".takeIf { showAnyQuick && profile.showFastForwardBtn },
                "REWIND".takeIf { showAnyQuick && profile.showRewindBtn },
                "SCREENSHOT".takeIf { showAnyQuick && profile.showScreenshotBtn },
                "MODE".takeIf { showAnyQuick },
                "SWAP".takeIf { showAnyQuick },
            ).take(8).toSet()
            val portraitCount = portraitSlots.size.coerceIn(1, 8)
            val availW = (dockWDp - 16.dp).coerceAtLeast(80.dp)
            val desiredGap = (6.dp * hotkeyScale).coerceIn(3.dp, 8.dp)
            val desiredPortBtn = (34.dp * hotkeyScale).coerceIn(28.dp, 38.dp)
            val portGap = if (portraitCount <= 1) 0.dp else ((availW - desiredPortBtn * portraitCount) / (portraitCount - 1)).coerceIn(3.dp, desiredGap)
            val maxFitPortBtn = if (portraitCount <= 1) availW else (availW - portGap * (portraitCount - 1)) / portraitCount
            val portBtnDp = if (maxFitPortBtn >= 28.dp) minOf(desiredPortBtn, maxFitPortBtn).coerceIn(28.dp, 38.dp) else maxFitPortBtn.coerceAtLeast(22.dp)

            // PortraitDockBar: full-width edge-to-edge sharp rectangular hotkey dock strictly capped at 8 buttons
            Row(
                modifier = Modifier
                    .offset { IntOffset(0, dockBarRect.top.roundToInt()) }
                    .fillMaxWidth()
                    .height(dockHeightDp)
                    .background(Color(0xEB0B0F1A), RectangleShape)
                    .drawBehind {
                        val strokePx = 0.8.dp.toPx()
                        val hairline = crimsonAccent.copy(alpha = 0.28f)
                        drawLine(hairline, Offset(0f, strokePx * 0.5f), Offset(size.width, strokePx * 0.5f), strokePx)
                        drawLine(hairline, Offset(0f, size.height - strokePx * 0.5f), Offset(size.width, size.height - strokePx * 0.5f), strokePx)
                    }
                    .padding(horizontal = 8.dp)
                    .alpha(alpha.coerceIn(0.55f, 1.0f)),
                horizontalArrangement = Arrangement.spacedBy(portGap, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if ("MENU" in portraitSlots) {
                    StormDrawerIconButton(
                        icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["MENU"]) ?: Icons.Filled.Menu,
                        accent = Color.White,
                        borderGlow = crimsonAccent,
                        active = false,
                        sizeDp = portBtnDp,
                        contentDescription = menuDesc,
                        onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onOpenMenu() },
                    )
                }
                if ("QUICK_SAVE" in portraitSlots) {
                    StormDrawerIconButton(
                        icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["QUICK_SAVE"]) ?: Icons.Filled.Save,
                        accent = Color(0xFF38BDF8),
                        borderGlow = crimsonAccent,
                        active = false,
                        sizeDp = portBtnDp,
                        contentDescription = saveDesc,
                        onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onQuickSave() },
                    )
                }
                if ("QUICK_LOAD" in portraitSlots) {
                    StormDrawerIconButton(
                        icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["QUICK_LOAD"]) ?: Icons.Filled.Upload,
                        accent = Color(0xFFA855F7),
                        borderGlow = crimsonAccent,
                        active = false,
                        sizeDp = portBtnDp,
                        contentDescription = loadDesc,
                        onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onQuickLoad() },
                    )
                }
                if ("FAST_FORWARD" in portraitSlots) {
                    StormSpeedHotkeyDrawerButton(
                        icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["FAST_FORWARD"]) ?: Icons.Filled.FastForward,
                        accent = crimsonAccent,
                        borderGlow = crimsonAccent,
                        active = fastForwardActive || ffRadialState.visible,
                        controller = ffController,
                        sizeDp = portBtnDp,
                        contentDescription = ffDesc,
                    )
                }
                if ("REWIND" in portraitSlots) {
                    StormSpeedHotkeyDrawerButton(
                        icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["REWIND"]) ?: Icons.Filled.History,
                        accent = Color(0xFFA855F7),
                        borderGlow = crimsonAccent,
                        activeGlow = Color(0xFF00E5FF),
                        active = rewindActive || rewindRadialState.visible,
                        controller = rwController,
                        sizeDp = portBtnDp,
                        contentDescription = rwDesc,
                    )
                }
                if ("SCREENSHOT" in portraitSlots) {
                    StormDrawerIconButton(
                        icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["SCREENSHOT"]) ?: Icons.Filled.CameraAlt,
                        accent = Color(0xFF00E5FF),
                        borderGlow = crimsonAccent,
                        active = false,
                        sizeDp = portBtnDp,
                        contentDescription = shotDesc,
                        onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onTakeScreenshot() },
                    )
                }
                if ("MODE" in portraitSlots) {
                    StormDrawerIconButton(
                        icon = stickModeIcon,
                        accent = crimsonAccent,
                        borderGlow = crimsonAccent,
                        active = leftMode != LeftControlMode.DPAD,
                        sizeDp = portBtnDp,
                        contentDescription = modeDesc,
                        onClick = cycleLeftModeAction,
                    )
                }
                if ("SWAP" in portraitSlots) {
                    StormDrawerIconButton(
                        icon = Icons.Filled.SwapHoriz,
                        accent = crimsonAccent,
                        borderGlow = crimsonAccent,
                        active = profile.leftHandedMirror,
                        sizeDp = portBtnDp,
                        contentDescription = swapSidesDesc,
                        onClick = toggleLeftHandedAction,
                    )
                }
            }
            if (showAnyQuick) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(0, (dockBarRect.bottom + with(density) { 4.dp.toPx() }).roundToInt()) }
                        .fillMaxWidth()
                        .alpha(alpha.coerceIn(0.6f, 1.0f)),
                    contentAlignment = Alignment.Center,
                ) {
                    StormDrawerIconButton(
                        icon = Icons.Filled.SwapVert,
                        accent = Color(0xFF00E5FF),
                        borderGlow = crimsonAccent,
                        active = drcSwapped,
                        sizeDp = 30.dp,
                        contentDescription = drcSwapDesc,
                        onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onDrcSwap() },
                    )
                }
            }
        } else {
            // LandscapeWingHotkeysGrid: Symmetric 4+4 (2x2 top-left and 2x2 top-right wings)
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 6.dp).padding(top = 6.dp)
                    .alpha(alpha.coerceIn(0.55f, 1.0f)),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (profile.showMenuBtn || !showAnyQuick) {
                            StormDrawerIconButton(
                                icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["MENU"]) ?: Icons.Filled.Menu,
                                accent = Color.White,
                                borderGlow = crimsonAccent,
                                active = false,
                                sizeDp = symmetricBtnDp,
                                contentDescription = menuDesc,
                                onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onOpenMenu() },
                            )
                        }
                        if (showAnyQuick && profile.showQuickSaveBtn) {
                            StormDrawerIconButton(
                                icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["QUICK_SAVE"]) ?: Icons.Filled.Save,
                                accent = Color(0xFF38BDF8),
                                borderGlow = crimsonAccent,
                                active = false,
                                sizeDp = symmetricBtnDp,
                                contentDescription = saveDesc,
                                onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onQuickSave() },
                            )
                        }
                    }
                    if (showAnyQuick) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (profile.showQuickLoadBtn) {
                                StormDrawerIconButton(
                                    icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["QUICK_LOAD"]) ?: Icons.Filled.Upload,
                                    accent = Color(0xFFA855F7),
                                    borderGlow = crimsonAccent,
                                    active = false,
                                    sizeDp = symmetricBtnDp,
                                    contentDescription = loadDesc,
                                    onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onQuickLoad() },
                                )
                            }
                            if (profile.showFastForwardBtn) {
                                StormSpeedHotkeyDrawerButton(
                                    icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["FAST_FORWARD"]) ?: Icons.Filled.FastForward,
                                    accent = crimsonAccent,
                                    borderGlow = crimsonAccent,
                                    active = fastForwardActive || ffRadialState.visible,
                                    controller = ffController,
                                    sizeDp = symmetricBtnDp,
                                    contentDescription = ffDesc,
                                )
                            }
                        }
                    }
                }
                if (showAnyQuick) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (profile.showRewindBtn) {
                                StormSpeedHotkeyDrawerButton(
                                    icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["REWIND"]) ?: Icons.Filled.History,
                                    accent = Color(0xFFA855F7),
                                    borderGlow = crimsonAccent,
                                    activeGlow = Color(0xFF00E5FF),
                                    active = rewindActive || rewindRadialState.visible,
                                    controller = rwController,
                                    sizeDp = symmetricBtnDp,
                                    contentDescription = rwDesc,
                                )
                            }
                            if (profile.showScreenshotBtn) {
                                StormDrawerIconButton(
                                    icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["SCREENSHOT"]) ?: Icons.Filled.CameraAlt,
                                    accent = Color(0xFF00E5FF),
                                    borderGlow = crimsonAccent,
                                    active = false,
                                    sizeDp = symmetricBtnDp,
                                    contentDescription = shotDesc,
                                    onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onTakeScreenshot() },
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StormDrawerIconButton(
                                icon = stickModeIcon,
                                accent = crimsonAccent,
                                borderGlow = crimsonAccent,
                                active = leftMode != LeftControlMode.DPAD,
                                sizeDp = symmetricBtnDp,
                                contentDescription = modeDesc,
                                onClick = cycleLeftModeAction,
                            )
                            StormDrawerIconButton(
                                icon = Icons.Filled.SwapHoriz,
                                accent = crimsonAccent,
                                borderGlow = crimsonAccent,
                                active = profile.leftHandedMirror,
                                sizeDp = symmetricBtnDp,
                                contentDescription = swapSidesDesc,
                                onClick = toggleLeftHandedAction,
                            )
                        }
                    }
                }
            }
            if (showAnyQuick) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 8.dp)
                        .alpha(alpha.coerceIn(0.6f, 1.0f)),
                ) {
                    StormDrawerIconButton(
                        icon = Icons.Filled.SwapVert,
                        accent = Color(0xFF00E5FF),
                        borderGlow = crimsonAccent,
                        active = drcSwapped,
                        sizeDp = 34.dp,
                        contentDescription = drcSwapDesc,
                        onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onDrcSwap() },
                    )
                }
            }
        }
        @Suppress("UNUSED_VARIABLE")
        val unusedDockBarRect = dockBarRect

        StormRewindRadialMenu(
            state = rewindRadialState,
            currentSpeed = currentRewindSpeed,
            accentColor = Color(0xFF00E5FF),
            viewportW = w,
            viewportH = h,
            safeLeftPx = safeLeftPx,
            safeTopPx = safeTopPx,
            safeRightPx = safeRightPx,
            safeBottomPx = safeBottomPx,
            onSelectSpeed = { spd -> onSelectRewindSpeed(spd) },
        )
        StormFastForwardRadialMenu(
            state = ffRadialState,
            currentSpeed = currentFfSpeed,
            accentColor = crimsonAccent,
            viewportW = w,
            viewportH = h,
            safeLeftPx = safeLeftPx,
            safeTopPx = safeTopPx,
            safeRightPx = safeRightPx,
            safeBottomPx = safeBottomPx,
            onSelectSpeed = { mult -> onSelectFastForwardSpeed(mult) },
        )
    }
}

@Composable
private fun StormSpeedHotkeyDrawerButton(
    icon: ImageVector,
    accent: Color,
    borderGlow: Color,
    active: Boolean,
    controller: SpeedHotkeyGestureController,
    sizeDp: androidx.compose.ui.unit.Dp = 42.dp,
    activeGlow: Color = borderGlow,
    contentDescription: String? = null,
) {
    val shape = CircleShape
    var isPressed by remember { mutableStateOf(false) }
    val highlighted = active || isPressed
    val activeAccent = lerp(activeGlow, accent, 0.35f)
    val idleBg = Color(0xCC111827)

    val bgColor by animateColorAsState(
        targetValue = if (highlighted) lerp(idleBg, activeAccent, 0.30f) else idleBg,
        animationSpec = tween(220),
        label = "speed_btn_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) activeAccent else borderGlow.copy(alpha = 0.44f),
        animationSpec = tween(220),
        label = "speed_btn_border",
    )
    val tintColor by animateColorAsState(
        targetValue = if (highlighted) lerp(activeAccent, Color.White, 0.25f) else accent,
        animationSpec = tween(220),
        label = "speed_btn_tint",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (highlighted) 1f else 0f,
        animationSpec = tween(220),
        label = "speed_btn_glow",
    )
    val scaleAnim by animateFloatAsState(
        targetValue = when {
            isPressed -> 1.08f
            active -> 1.05f
            else -> 1.0f
        },
        animationSpec = tween(220),
        label = "speed_btn_scale",
    )
    val pulseAlpha = if (active) {
        val transition = rememberInfiniteTransition(label = "speed_pulse")
        val p by transition.animateFloat(
            initialValue = 0.48f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "speed_pulse_phase",
        )
        p
    } else 1.0f

    Box(
        modifier = Modifier
            .size(sizeDp)
            .semantics {
                if (!contentDescription.isNullOrBlank()) {
                    this.contentDescription = contentDescription
                }
            }
            .graphicsLayer {
                scaleX = scaleAnim
                scaleY = scaleAnim
            }
            .drawBehind {
                if (glowAlpha > 0.01f) {
                    val haloR = size.minDimension * (0.68f + 0.14f * pulseAlpha)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(activeAccent.copy(alpha = 0.42f * glowAlpha * pulseAlpha), Color.Transparent),
                            center = center,
                            radius = haloR,
                        ),
                        radius = haloR,
                        center = center,
                    )
                }
            }
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (highlighted) 1.6.dp else 1.0.dp,
                color = borderColor,
                shape = shape,
            )
            .speedHotkeyGestures(controller, onPressedChanged = { isPressed = it }),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tintColor,
            modifier = Modifier.size((sizeDp * 0.54f).coerceIn(15.dp, 21.dp)),
        )
    }
}


@Composable
private fun StormDrawerIconButton(
    icon: ImageVector,
    accent: Color,
    borderGlow: Color,
    active: Boolean,
    onClick: () -> Unit,
    sizeDp: androidx.compose.ui.unit.Dp = 42.dp,
    contentDescription: String? = null,
) {
    val shape = CircleShape
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val highlighted = active || isPressed
    val activeAccent = lerp(borderGlow, accent, 0.35f)
    val idleBg = Color(0xCC111827)

    val bgColor by animateColorAsState(
        targetValue = if (highlighted) lerp(idleBg, activeAccent, 0.30f) else idleBg,
        animationSpec = tween(220),
        label = "hk_btn_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) activeAccent else borderGlow.copy(alpha = 0.44f),
        animationSpec = tween(220),
        label = "hk_btn_border",
    )
    val tintColor by animateColorAsState(
        targetValue = if (highlighted) lerp(activeAccent, Color.White, 0.25f) else accent,
        animationSpec = tween(220),
        label = "hk_btn_tint",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (highlighted) 1f else 0f,
        animationSpec = tween(220),
        label = "hk_btn_glow",
    )
    val scaleAnim by animateFloatAsState(
        targetValue = when {
            isPressed -> 1.08f
            active -> 1.05f
            else -> 1.0f
        },
        animationSpec = tween(220),
        label = "hk_btn_scale",
    )

    Box(
        modifier = Modifier
            .size(sizeDp)
            .semantics { if (!contentDescription.isNullOrBlank()) this.contentDescription = contentDescription }
            .graphicsLayer {
                scaleX = scaleAnim
                scaleY = scaleAnim
            }
            .drawBehind {
                if (glowAlpha > 0.01f) {
                    val haloR = size.minDimension * 0.68f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(activeAccent.copy(alpha = 0.42f * glowAlpha), Color.Transparent),
                            center = center,
                            radius = haloR,
                        ),
                        radius = haloR,
                        center = center,
                    )
                }
            }
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (highlighted) 1.6.dp else 1.0.dp,
                color = borderColor,
                shape = shape,
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tintColor,
            modifier = Modifier.size((sizeDp * 0.54f).coerceIn(15.dp, 21.dp)),
        )
    }
}

private fun buildUnifiedCrossPath(
    cx: Float,
    cy: Float,
    armWidth: Float,
    armLen: Float,
    outerCornerRadius: Float,
    innerFilletRadius: Float,
): Path {
    val hw = armWidth * 0.5f
    val hl = armLen * 0.5f
    val maxCorner = (hl - hw) * 0.45f
    val rOut = outerCornerRadius.coerceIn(1f, minOf(hw * 0.85f, maxCorner))
    val rIn = innerFilletRadius.coerceIn(1f, (hl - hw - rOut).coerceAtLeast(1f))

    val x0 = cx - hl
    val x1 = cx - hw
    val x2 = cx + hw
    val x3 = cx + hl
    val y0 = cy - hl
    val y1 = cy - hw
    val y2 = cy + hw
    val y3 = cy + hl

    return Path().apply {
        moveTo(x1 + rOut, y0)
        lineTo(x2 - rOut, y0)
        quadraticTo(x2, y0, x2, y0 + rOut)
        lineTo(x2, y1 - rIn)
        quadraticTo(x2, y1, x2 + rIn, y1)
        lineTo(x3 - rOut, y1)
        quadraticTo(x3, y1, x3, y1 + rOut)
        lineTo(x3, y2 - rOut)
        quadraticTo(x3, y2, x3 - rOut, y2)
        lineTo(x2 + rIn, y2)
        quadraticTo(x2, y2, x2, y2 + rIn)
        lineTo(x2, y3 - rOut)
        quadraticTo(x2, y3, x2 - rOut, y3)
        lineTo(x1 + rOut, y3)
        quadraticTo(x1, y3, x1, y3 - rOut)
        lineTo(x1, y2 + rIn)
        quadraticTo(x1, y2, x1 - rIn, y2)
        lineTo(x0 + rOut, y2)
        quadraticTo(x0, y2, x0, y2 - rOut)
        lineTo(x0, y1 + rOut)
        quadraticTo(x0, y1, x0 + rOut, y1)
        lineTo(x1 - rIn, y1)
        quadraticTo(x1, y1, x1, y1 - rIn)
        lineTo(x1, y0 + rOut)
        quadraticTo(x1, y0, x1 + rOut, y0)
        close()
    }
}

@Composable
private fun Modern3DDpad(
    center: Offset,
    radius: Float,
    style: WiiUButtonStyle,
    touchMaskProvider: () -> Int,
    overrideIcon: ImageVector? = null,
) {
    val density = LocalDensity.current
    val upPressed by remember { derivedStateOf { (touchMaskProvider() and NativeCore.KEY_UP) != 0 } }
    val downPressed by remember { derivedStateOf { (touchMaskProvider() and NativeCore.KEY_DOWN) != 0 } }
    val leftPressed by remember { derivedStateOf { (touchMaskProvider() and NativeCore.KEY_LEFT) != 0 } }
    val rightPressed by remember { derivedStateOf { (touchMaskProvider() and NativeCore.KEY_RIGHT) != 0 } }

    val dpadSpring = remember { spring<Float>(stiffness = 780f, dampingRatio = 0.72f) }
    val upAnim by animateFloatAsState(if (upPressed) 1f else 0f, dpadSpring, label = "dpadUp")
    val downAnim by animateFloatAsState(if (downPressed) 1f else 0f, dpadSpring, label = "dpadDown")
    val leftAnim by animateFloatAsState(if (leftPressed) 1f else 0f, dpadSpring, label = "dpadLeft")
    val rightAnim by animateFloatAsState(if (rightPressed) 1f else 0f, dpadSpring, label = "dpadRight")

    val skirtDepthPx = with(density) { 5.5.dp.toPx() }
    val armWidth = radius * 0.56f
    val armLen = radius * 1.80f
    val outerCornerR = armWidth * 0.21f
    val innerFilletR = armWidth * 0.16f
    val bevelInsetPx = with(density) { 2.8.dp.toPx() }
    val boxHalf = radius * 1.18f
    val boxDp = with(density) { (boxHalf * 2f).toDp() }
    val normalStrokePx = with(density) { 1.4.dp.toPx() }
    val pressedStrokePx = with(density) { 2.3.dp.toPx() }

    val crossPathLocal = remember(boxHalf, armWidth, armLen, outerCornerR, innerFilletR) {
        buildUnifiedCrossPath(boxHalf, boxHalf, armWidth, armLen, outerCornerR, innerFilletR)
    }
    val innerCrossPathLocal = remember(boxHalf, armWidth, armLen, outerCornerR, innerFilletR, bevelInsetPx) {
        buildUnifiedCrossPath(
            cx = boxHalf,
            cy = boxHalf,
            armWidth = (armWidth - bevelInsetPx * 2f).coerceAtLeast(8f),
            armLen = (armLen - bevelInsetPx * 2f).coerceAtLeast(16f),
            outerCornerRadius = (outerCornerR - bevelInsetPx * 0.4f).coerceAtLeast(1f),
            innerFilletRadius = (innerFilletR + bevelInsetPx * 0.3f).coerceAtLeast(1f),
        )
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val tiltX = rightAnim - leftAnim
        val tiltY = downAnim - upAnim
        val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)

        val pad = (armWidth * 0.14f).coerceIn(4f, 11f)
        val sockPath = buildUnifiedCrossPath(
            cx = center.x,
            cy = center.y + 1.5f,
            armWidth = armWidth + pad * 2f,
            armLen = armLen + pad * 2f,
            outerCornerRadius = outerCornerR + pad * 0.35f,
            innerFilletRadius = (innerFilletR - pad * 0.15f).coerceAtLeast(1.5f),
        )
        drawPath(sockPath, Color(0xD805070B))
        drawPath(sockPath, Color.Black.copy(alpha = 0.72f), style = Stroke(width = 2.4f))
        drawPath(sockPath, lerp(style.dpadBorder.copy(alpha = 0.38f), style.glow.copy(alpha = 0.70f), press * 0.50f), style = Stroke(width = 1.5f))

        val capAnchor = Offset(
            center.x + tiltX * skirtDepthPx * 0.14f,
            center.y + press * skirtDepthPx * 0.36f + tiltY * skirtDepthPx * 0.22f,
        )
        val skirtBase = Offset(
            center.x - tiltX * skirtDepthPx * 0.24f,
            center.y + skirtDepthPx * (1f - 0.30f * downAnim + 0.22f * upAnim),
        )
        val skirtDark = lerp(style.dpadBgBottom, Color.Black, 0.62f)
        val skirtMid = lerp(style.dpadBgBottom, Color.Black, 0.38f)

        drawPath(buildUnifiedCrossPath(skirtBase.x, skirtBase.y + 3f, armWidth, armLen, outerCornerR, innerFilletR), Color.Black.copy(alpha = 0.56f))
        for (step in 5 downTo 1) {
            val t = step / 5f
            val lx = skirtBase.x + (capAnchor.x - skirtBase.x) * (1f - t)
            val ly = skirtBase.y + (capAnchor.y - skirtBase.y) * (1f - t)
            drawPath(buildUnifiedCrossPath(lx, ly, armWidth, armLen, outerCornerR, innerFilletR), lerp(skirtMid, skirtDark, t))
        }
    }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxHalf).roundToInt(), (center.y - boxHalf).roundToInt()) }
            .size(boxDp)
            .graphicsLayer {
                val tiltX = rightAnim - leftAnim
                val tiltY = downAnim - upAnim
                val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)
                rotationX = -tiltY * 8.5f
                rotationY = tiltX * 8.5f
                cameraDistance = 28f * density.density
                scaleX = 1f - 0.015f * press
                scaleY = 1f - 0.015f * press
                translationX = tiltX * skirtDepthPx * 0.14f
                translationY = press * skirtDepthPx * 0.36f + tiltY * skirtDepthPx * 0.22f
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(boxHalf, boxHalf)
            val tiltX = rightAnim - leftAnim
            val tiltY = downAnim - upAnim
            val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)
            val halfArmL = armLen * 0.5f
            val armDist = armLen * 0.33f
            val lightTop = lerp(style.dpadBgTop, Color.White, 0.14f)
            val darkBot = lerp(style.dpadBgBottom, Color.Black, 0.20f)
            val lx = (-tiltX).coerceIn(-1f, 1f)
            val ly = (-1f - tiltY * 0.6f).coerceIn(-1.4f, 0.6f)

            clipPath(crossPathLocal) {
                drawPath(
                    path = crossPathLocal,
                    brush = Brush.linearGradient(
                        colors = listOf(lightTop, style.dpadBgTop, darkBot),
                        start = Offset(c.x + lx * halfArmL, c.y + ly * halfArmL),
                        end = Offset(c.x - lx * halfArmL, c.y - ly * halfArmL),
                    ),
                )
                if (press > 0.01f) {
                    val glowCenter = Offset(c.x + tiltX * halfArmL * 0.62f, c.y + tiltY * halfArmL * 0.62f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(style.glow.copy(alpha = 0.50f * press), Color.Transparent),
                            center = glowCenter,
                            radius = armLen * 0.50f,
                        ),
                        radius = armLen * 0.50f,
                        center = glowCenter,
                    )
                }
            }

            val satinTop = lerp(style.dpadBgTop, style.dpadBgBottom, 0.25f)
            val satinBot = lerp(style.dpadBgBottom, Color.Black, 0.12f)
            clipPath(innerCrossPathLocal) {
                drawPath(
                    path = innerCrossPathLocal,
                    brush = Brush.linearGradient(
                        colors = listOf(satinTop, satinBot),
                        start = Offset(c.x - tiltX * halfArmL * 0.4f, c.y - halfArmL * 0.85f - tiltY * 14f),
                        end = Offset(c.x + tiltX * halfArmL * 0.4f, c.y + halfArmL * 0.85f + tiltY * 14f),
                    ),
                )
            }
            drawPath(innerCrossPathLocal, color = Color.White.copy(alpha = 0.10f), style = Stroke(width = 1.2f, join = StrokeJoin.Round))
            val strokeW = normalStrokePx + (pressedStrokePx - normalStrokePx) * press
            drawPath(crossPathLocal, color = lerp(style.dpadBorder.copy(alpha = 0.68f), style.glow, press), style = Stroke(width = strokeW, join = StrokeJoin.Round))

            fun drawWedge(dirX: Float, dirY: Float, anim: Float) {
                val armCenter = Offset(c.x + dirX * armDist, c.y + dirY * armDist)
                val w = armWidth * 0.34f
                val d = armWidth * 0.21f
                val px = -dirY
                val py = dirX
                fun wedgePath(ac: Offset): Path {
                    val tip = Offset(ac.x + dirX * d * 0.72f, ac.y + dirY * d * 0.72f)
                    val baseL = Offset(ac.x - dirX * d * 0.48f + px * w * 0.5f, ac.y - dirY * d * 0.48f + py * w * 0.5f)
                    val baseR = Offset(ac.x - dirX * d * 0.48f - px * w * 0.5f, ac.y - dirY * d * 0.48f - py * w * 0.5f)
                    return Path().apply {
                        moveTo(tip.x, tip.y); lineTo(baseL.x, baseL.y); lineTo(baseR.x, baseR.y); close()
                    }
                }
                drawPath(wedgePath(Offset(armCenter.x, armCenter.y + 1.2f)), Color.Black.copy(alpha = 0.52f))
                val wedge = wedgePath(armCenter)
                drawPath(wedge, color = lerp(lerp(style.dpadBgBottom, style.labelColor, 0.24f), style.glow, anim))
                if (anim > 0.01f) {
                    drawPath(wedge, color = style.glow.copy(alpha = 0.85f * anim), style = Stroke(width = 1.6f, join = StrokeJoin.Round))
                }
            }
            drawWedge(0f, -1f, upAnim)
            drawWedge(0f, 1f, downAnim)
            drawWedge(-1f, 0f, leftAnim)
            drawWedge(1f, 0f, rightAnim)

            val cradleR = armWidth * 0.35f
            val focus = Offset(c.x - tiltX * cradleR * 0.24f, c.y + 1.4f - tiltY * cradleR * 0.24f)
            drawCircle(
                brush = Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.54f), style.dpadBgBottom.copy(alpha = 0.82f)), center = focus, radius = cradleR),
                radius = cradleR,
                center = c,
            )
            val crescentAngle = if (hypot(tiltX, tiltY) > 0.05f) {
                Math.toDegrees(atan2((-tiltY).toDouble(), (-tiltX).toDouble())).toFloat() - 55f
            } else 205f
            drawArc(
                color = lerp(Color.White.copy(alpha = 0.18f), style.glow.copy(alpha = 0.45f), press * 0.5f),
                startAngle = crescentAngle,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(c.x - cradleR, c.y - cradleR),
                size = Size(cradleR * 2f, cradleR * 2f),
                style = Stroke(width = 1.5f, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
private fun ModernAnalogStick(
    center: Offset,
    radius: Float,
    stickDxProvider: () -> Float,
    stickDyProvider: () -> Float,
    style: WiiUButtonStyle,
    touchMaskProvider: () -> Int,
    centerBadge: String? = null,
    stickStyle: String = "classic",
    isArcadeLever: Boolean = false,
) {
    val targetDx = stickDxProvider()
    val targetDy = stickDyProvider()
    val stickSpring = remember { spring<Float>(stiffness = 680f, dampingRatio = 0.68f) }
    val animDx by animateFloatAsState(targetDx, stickSpring, label = "stickDx")
    val animDy by animateFloatAsState(targetDy, stickSpring, label = "stickDy")

    val isDeflected by remember(radius, centerBadge) {
        derivedStateOf {
            hypot(stickDxProvider(), stickDyProvider()) > radius * 0.06f
        }
    }
    val activeGlowAnim by animateFloatAsState(
        targetValue = if (isDeflected) 1f else 0f,
        animationSpec = spring(stiffness = 680f, dampingRatio = 0.72f),
        label = "stickActiveGlow",
    )

    val socketR = radius * 0.98f
    val thumbR = radius * 0.52f

    val socketWellBrush = remember(center, socketR, style) {
        Brush.radialGradient(
            colors = listOf(
                Color(0xCC04060B),
                style.dpadBgBottom.copy(alpha = 0.66f),
                style.dpadBgBottom.copy(alpha = 0.34f),
            ),
            center = center,
            radius = socketR,
        )
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val isArcadeBallTop = isArcadeLever || stickStyle == "arcade_octo"
        if (isArcadeBallTop) {
            // Authentic 8-Way Arcade Lever: metallic octagonal restrictor gate + dust washer + steel shaft + 3D glossy ball-top
            drawCircle(brush = socketWellBrush, radius = socketR, center = center)
            val octo = Path().apply {
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0 + 22.5)
                    val px = center.x + (kotlin.math.cos(a) * socketR * 0.94f).toFloat()
                    val py = center.y + (kotlin.math.sin(a) * socketR * 0.94f).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(octo, color = Color(0xCC060911))
            drawPath(
                octo,
                color = lerp(style.dpadBorder.copy(alpha = 0.75f), style.glow, 0.30f + 0.70f * activeGlowAnim),
                style = Stroke(width = 3.2f, join = StrokeJoin.Round),
            )
            // 8 directional gate notches (N, NE, E, SE, S, SW, W, NW)
            val deflDist8 = hypot(animDx, animDy)
            val deflAngle = if (deflDist8 > radius * 0.10f) {
                var deg = Math.toDegrees(kotlin.math.atan2(animDy.toDouble(), animDx.toDouble()))
                if (deg < 0.0) deg += 360.0
                deg
            } else -1.0
            for (i in 0 until 8) {
                val deg = i * 45.0
                val rad = Math.toRadians(deg)
                val cosA = kotlin.math.cos(rad).toFloat()
                val sinA = kotlin.math.sin(rad).toFloat()
                val diff = if (deflAngle >= 0.0) {
                    val d = kotlin.math.abs(deflAngle - deg)
                    minOf(d, 360.0 - d)
                } else 999.0
                val gateLit = diff < 26.0
                val notchIn = socketR * (if (i % 2 == 0) 0.74f else 0.80f)
                val notchOut = socketR * 0.92f
                drawLine(
                    color = if (gateLit) style.glow else style.dpadBorder.copy(alpha = 0.55f),
                    start = Offset(center.x + cosA * notchIn, center.y + sinA * notchIn),
                    end = Offset(center.x + cosA * notchOut, center.y + sinA * notchOut),
                    strokeWidth = if (gateLit) 3.8f else 2.2f,
                    cap = StrokeCap.Round,
                )
            }

            // Dark arcade dust-washer disc sliding subtly with lever
            val washerC = Offset(center.x + animDx * 0.24f, center.y + animDy * 0.24f)
            val washerR = socketR * 0.42f
            drawCircle(color = Color(0xE00A0D16), radius = washerR, center = washerC)
            drawCircle(color = Color.White.copy(alpha = 0.14f), radius = washerR, center = washerC, style = Stroke(width = 1.6f))
            drawCircle(color = Color(0xFF030508), radius = washerR * 0.42f, center = washerC)

            // Brushed chrome steel lever shaft from center pivot to tilted ball-top
            val ballCenter = Offset(center.x + animDx * 1.08f, center.y + animDy * 1.08f)
            val ballR = radius * 0.46f
            drawLine(
                color = Color.Black.copy(alpha = 0.55f),
                start = Offset(washerC.x + 2f, washerC.y + 4f),
                end = Offset(ballCenter.x + 2f, ballCenter.y + 5f),
                strokeWidth = radius * 0.20f,
                cap = StrokeCap.Round,
            )
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF475569), Color(0xFFE2E8F0), Color(0xFF64748B)),
                    start = washerC,
                    end = ballCenter,
                ),
                start = washerC,
                end = ballCenter,
                strokeWidth = radius * 0.17f,
                cap = StrokeCap.Round,
            )

            // Drop shadow under glossy arcade ball-top
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                    center = Offset(ballCenter.x + animDx * 0.15f + 2f, ballCenter.y + 6f + animDy * 0.15f),
                    radius = ballR * 1.25f,
                ),
                radius = ballR * 1.25f,
                center = Offset(ballCenter.x + animDx * 0.15f + 2f, ballCenter.y + 6f + animDy * 0.15f),
            )
            // Active neon aura behind ball-top
            if (activeGlowAnim > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(style.glow.copy(alpha = 0.52f * activeGlowAnim), Color.Transparent),
                        center = ballCenter,
                        radius = ballR * 1.32f,
                    ),
                    radius = ballR * 1.32f,
                    center = ballCenter,
                )
            }
            // Glossy 3D spherical arcade ball-top
            val ballHighlight = Offset(ballCenter.x - ballR * 0.30f, ballCenter.y - ballR * 0.32f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        lerp(style.btnATop, Color.White, 0.35f),
                        style.btnATop,
                        style.btnABottom,
                        Color(0xFF0A0D16),
                    ),
                    center = ballHighlight,
                    radius = ballR * 1.55f,
                ),
                radius = ballR,
                center = ballCenter,
            )
            // Crisp glass specular reflection dot on top-left of arcade ball
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.72f), Color.Transparent),
                    center = ballHighlight,
                    radius = ballR * 0.42f,
                ),
                radius = ballR * 0.42f,
                center = ballHighlight,
            )
            drawCircle(
                color = lerp(style.dpadBorder.copy(alpha = 0.75f), style.glow, activeGlowAnim),
                radius = ballR,
                center = ballCenter,
                style = Stroke(width = 2.0f + 1.2f * activeGlowAnim),
            )
            return@Canvas
        }
        // 1. Socket ring (supports classic, neon_ring, arcade_octo, tactile_concave, minimal_dot)
        val isMinimalStick = stickStyle == "minimal_dot"
        val isNeonStick = stickStyle == "neon_ring"
        val isOctoStick = stickStyle == "arcade_octo"
        if (!isMinimalStick) {
            drawCircle(brush = socketWellBrush, radius = socketR, center = center)
        }
        if (isOctoStick) {
            val octo = Path().apply {
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0 + 22.5)
                    val px = center.x + (kotlin.math.cos(a) * socketR).toFloat()
                    val py = center.y + (kotlin.math.sin(a) * socketR).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(octo, color = lerp(style.dpadBorder, style.glow, 0.35f + 0.65f * activeGlowAnim), style = Stroke(width = 3.2f))
        } else if (isNeonStick) {
            drawCircle(
                color = style.glow.copy(alpha = 0.72f + 0.28f * activeGlowAnim),
                radius = socketR,
                center = center,
                style = Stroke(width = 3.6f),
            )
        }
        drawCircle(
            color = lerp(style.dpadBorder.copy(alpha = 0.52f), style.glow.copy(alpha = 0.85f), activeGlowAnim * 0.55f),
            radius = socketR,
            center = center,
            style = Stroke(width = 2.4f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.10f),
            radius = socketR - 3f,
            center = center,
            style = Stroke(width = 1.1f),
        )

        val tickInner = socketR * 0.82f
        val tickOuter = socketR * 0.94f
        val tickColor = style.dpadBorder.copy(alpha = 0.68f)
        // North, South, East, West ticks
        drawLine(tickColor, Offset(center.x, center.y - tickInner), Offset(center.x, center.y - tickOuter), strokeWidth = 2.4f, cap = StrokeCap.Round)
        drawLine(tickColor, Offset(center.x, center.y + tickInner), Offset(center.x, center.y + tickOuter), strokeWidth = 2.4f, cap = StrokeCap.Round)
        drawLine(tickColor, Offset(center.x - tickInner, center.y), Offset(center.x - tickOuter, center.y), strokeWidth = 2.4f, cap = StrokeCap.Round)
        drawLine(tickColor, Offset(center.x + tickInner, center.y), Offset(center.x + tickOuter, center.y), strokeWidth = 2.4f, cap = StrokeCap.Round)

        // 2. Active directional radial rim glow along deflected direction
        val deflDist = hypot(animDx, animDy)
        if (activeGlowAnim > 0.02f && deflDist > 1f) {
            val nx = animDx / deflDist
            val ny = animDy / deflDist
            val rimGlowCenter = Offset(center.x + nx * socketR * 0.88f, center.y + ny * socketR * 0.88f)
            val rimGlowR = socketR * 0.62f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(style.glow.copy(alpha = 0.42f * activeGlowAnim), Color.Transparent),
                    center = rimGlowCenter,
                    radius = rimGlowR,
                ),
                radius = rimGlowR,
                center = rimGlowCenter,
            )
        }

        // 3. 3D Thumb Cap at (c.x + animDx, c.y + animDy)
        val thumbCenter = Offset(center.x + animDx, center.y + animDy)

        // Dynamic offset drop shadow
        val shadowCenter = Offset(thumbCenter.x + animDx * 0.14f, thumbCenter.y + 5f + animDy * 0.14f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                center = shadowCenter,
                radius = thumbR * 1.15f,
            ),
            radius = thumbR * 1.15f,
            center = shadowCenter,
        )

        // Expanding active aura ring
        if (activeGlowAnim > 0.01f) {
            val auraR = thumbR * (1.08f + 0.12f * activeGlowAnim)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(style.glow.copy(alpha = 0.40f * activeGlowAnim), Color.Transparent),
                    center = thumbCenter,
                    radius = auraR,
                ),
                radius = auraR,
                center = thumbCenter,
            )
        }

        // 3D vertical dome gradient + glossy top bevel rim
        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(style.dpadBgTop, style.dpadBgBottom),
                startY = thumbCenter.y - thumbR,
                endY = thumbCenter.y + thumbR,
            ),
            radius = thumbR,
            center = thumbCenter,
        )
        drawCircle(
            color = lerp(style.dpadBorder.copy(alpha = 0.72f), style.glow, activeGlowAnim),
            radius = thumbR,
            center = thumbCenter,
            style = Stroke(width = 2.0f + 1.0f * activeGlowAnim),
        )
        // Glossy top bevel highlight
        drawArc(
            color = Color.White.copy(alpha = 0.30f),
            startAngle = 210f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(thumbCenter.x - thumbR + 2f, thumbCenter.y - thumbR + 2f),
            size = Size((thumbR - 2f) * 2f, (thumbR - 2f) * 2f),
            style = Stroke(width = 2.2f, cap = StrokeCap.Round),
        )

        // Inner concave thumb dish + inner rim highlight
        val dishR = thumbR * 0.66f
        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(style.dpadBgBottom, style.dpadBgTop.copy(alpha = 0.92f)),
                startY = thumbCenter.y - dishR,
                endY = thumbCenter.y + dishR,
            ),
            radius = dishR,
            center = thumbCenter,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.14f),
            radius = dishR,
            center = thumbCenter,
            style = Stroke(width = 1.2f),
        )

        // Central grip ring
        val gripR = thumbR * 0.24f
        drawCircle(
            color = lerp(style.dpadBorder.copy(alpha = 0.45f), style.glow.copy(alpha = 0.90f), activeGlowAnim),
            radius = gripR,
            center = thumbCenter,
            style = Stroke(width = 1.8f),
        )
        if (!centerBadge.isNullOrBlank()) {
            drawIntoCanvas { canvas ->
                val txtP = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = style.labelColor.copy(alpha = 0.85f).toArgb()
                    textAlign = android.graphics.Paint.Align.CENTER
                    textSize = (thumbR * 0.42f).coerceIn(10f, 22f)
                    typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
                }
                canvas.nativeCanvas.drawText(centerBadge, thumbCenter.x, thumbCenter.y + txtP.textSize * 0.36f, txtP)
            }
        }
    }
}

@Composable
private fun FloatingQuickActionButton(
    icon: ImageVector,
    center: Offset,
    radiusPx: Float,
    accent: Color,
    borderGlow: Color,
    active: Boolean,
    alpha: Float,
    onBoundsChanged: (Rect) -> Unit,
    hotkeyStyle: String = "circle",
    contentDescription: String? = null,
    onClick: () -> Unit,
) {
    val density = LocalDensity.current
    val diameterDp = with(density) { (radiusPx * 2f).toDp() }
    val iconDp = with(density) { (radiusPx * 1.05f).toDp() }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressAnim by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = spring(stiffness = 900f, dampingRatio = 0.68f),
        label = "quickBtnPress",
    )
    val bgBrush = remember(active, accent) {
        Brush.verticalGradient(
            if (active) {
                listOf(accent.copy(alpha = 0.42f), Color(0xDD0A0E1A))
            } else {
                listOf(Color(0xCC161C2E), Color(0xCC090C14))
            },
        )
    }
    val hkShape = remember(hotkeyStyle) { OverlayCustomizationKit.resolveHotkeyShape(hotkeyStyle) }
    val isMinimalHk = hotkeyStyle == "minimal"
    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - radiusPx).roundToInt(), (center.y - radiusPx).roundToInt()) }
            .size(diameterDp)
            .onGloballyPositioned { coords -> onBoundsChanged(coords.boundsInParent()) }
            .graphicsLayer {
                val s = 1f - 0.13f * pressAnim
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                if (pressAnim > 0.01f) {
                    val ringR = radiusPx * (1.05f + 0.28f * pressAnim)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.42f * pressAnim), Color.Transparent),
                            center = Offset(radiusPx, radiusPx),
                            radius = ringR,
                        ),
                        radius = ringR,
                    )
                }
            }
            .alpha(if (active) 1f else alpha.coerceIn(0.45f, 0.96f))
            .shadow(if (isMinimalHk) 0.dp else if (active) 10.dp else 4.dp, hkShape, spotColor = if (active) accent else borderGlow)
            .clip(hkShape)
            .background(if (isMinimalHk && !active) Color(0x550A0E1A) else Color.Transparent)
            .then(if (isMinimalHk && !active) Modifier else Modifier.background(bgBrush))
            .border(
                width = if (active || isPressed) 1.8.dp else 1.1.dp,
                color = if (active || isPressed) accent else borderGlow.copy(alpha = 0.55f),
                shape = hkShape,
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription ?: stringResource(R.string.a11y_hotkey_menu),
            tint = if (active || isPressed) accent else Color.White,
            modifier = Modifier.size(iconDp),
        )
    }
}

@Composable
private fun ConcaveCircleButton(
    label: String,
    center: Offset,
    radius: Float,
    topColor: Color,
    bottomColor: Color,
    borderGlow: Color,
    textColor: Color,
    keyBit: Int,
    touchMaskProvider: () -> Int,
    overrideIcon: ImageVector? = null,
) {
    val density = LocalDensity.current
    val padPx = with(density) { 6.dp.toPx() }
    val boxR = radius + padPx
    val boxDp = with(density) { (boxR * 2f).toDp() }
    val skirtDepthPx = with(density) { 4.4.dp.toPx() }.coerceAtMost(radius * 0.20f)
    val pressed by remember(keyBit) { derivedStateOf { (touchMaskProvider() and keyBit) != 0 } }
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = 780f, dampingRatio = 0.72f),
        label = "circlePress_$label",
    )
    val normalStrokePx = with(density) { 1.4.dp.toPx() }
    val pressedStrokePx = with(density) { 2.5.dp.toPx() }
    val skirtDark = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.58f) }
    val skirtMid = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.34f) }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxR).roundToInt(), (center.y - boxR).roundToInt()) }
            .size(boxDp)
            .drawBehind {
                val c = Offset(boxR, boxR)
                val capY = c.y + skirtDepthPx * 0.80f * pressAnim
                val capR = radius * (1f - 0.032f * pressAnim)

                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xCC030509), Color(0x88070B12), Color.Transparent),
                        Offset(c.x, c.y + skirtDepthPx * 0.45f),
                        radius + padPx * 0.85f,
                    ),
                    radius = radius + padPx * 0.85f,
                    center = Offset(c.x, c.y + skirtDepthPx * 0.45f),
                )
                drawCircle(
                    lerp(Color.White.copy(alpha = 0.14f), borderGlow.copy(alpha = 0.55f), pressAnim),
                    radius + 1.8f,
                    Offset(c.x, c.y + skirtDepthPx * 0.35f),
                    style = Stroke(width = 1.6f),
                )

                if (pressAnim > 0.01f) {
                    val glowR = radius * (1.16f + 0.14f * pressAnim)
                    drawCircle(
                        Brush.radialGradient(listOf(borderGlow.copy(alpha = 0.44f * pressAnim), Color.Transparent), Offset(c.x, capY), glowR),
                        glowR,
                        Offset(c.x, capY),
                    )
                }

                val baseSkirtY = c.y + skirtDepthPx * (1f - 0.12f * pressAnim)
                drawCircle(Color.Black.copy(alpha = 0.56f), capR * 1.01f, Offset(c.x, baseSkirtY + 2f))
                for (step in 3 downTo 1) {
                    val t = step / 3f
                    drawCircle(lerp(skirtMid, skirtDark, t), capR, Offset(c.x, capY + (baseSkirtY - capY) * t))
                }

                val capCenter = Offset(c.x, capY)
                drawCircle(Brush.verticalGradient(listOf(lerp(topColor, Color.White, 0.18f), bottomColor), capY - capR, capY + capR), capR, capCenter)
                val dishR = capR * 0.78f
                drawCircle(Brush.verticalGradient(listOf(lerp(bottomColor, Color.Black, 0.24f), lerp(bottomColor, topColor, 0.65f)), capY - dishR, capY + dishR), dishR, capCenter)
                drawArc(
                    color = lerp(Color.White.copy(alpha = 0.30f), borderGlow.copy(alpha = 0.75f), pressAnim),
                    startAngle = 205f, sweepAngle = 130f, useCenter = false,
                    topLeft = Offset(c.x - capR + 2.5f, capY - capR + 2.5f), size = Size((capR - 2.5f) * 2f, (capR - 2.5f) * 2f),
                    style = Stroke(width = 2.0f, cap = StrokeCap.Round),
                )
                drawCircle(lerp(borderGlow.copy(alpha = 0.70f), borderGlow, pressAnim), capR - 0.8f, capCenter, style = Stroke(width = normalStrokePx + (pressedStrokePx - normalStrokePx) * pressAnim))
                if (pressAnim > 0.01f) drawCircle(borderGlow.copy(alpha = 0.42f * pressAnim), dishR, capCenter, style = Stroke(width = 1.6f))
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                val s = 1f - 0.032f * pressAnim
                scaleX = s
                scaleY = s
                translationY = skirtDepthPx * 0.80f * pressAnim
            },
            contentAlignment = Alignment.Center,
        ) {
            if (overrideIcon != null) {
                Icon(
                    imageVector = overrideIcon,
                    contentDescription = label,
                    tint = textColor,
                    modifier = Modifier.size(with(density) { (radius * 0.92f).toDp() }),
                )
            } else {
                Text(
                    text = label,
                    color = textColor,
                    fontFamily = SpaceGrotesk,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun PillButton(
    label: String,
    center: Offset,
    widthPx: Float,
    heightPx: Float,
    bgColor: Color,
    borderColor: Color,
    glowColor: Color,
    textColor: Color,
    keyBit: Int,
    touchMaskProvider: () -> Int,
    overrideIcon: ImageVector? = null,
) {
    val density = LocalDensity.current
    val padPx = with(density) { 4.dp.toPx() }
    val boxW = widthPx + padPx * 2f
    val boxH = heightPx + padPx * 2f
    val wDp = with(density) { boxW.toDp() }
    val hDp = with(density) { boxH.toDp() }
    val skirtPx = with(density) { 2.6.dp.toPx() }.coerceAtMost(heightPx * 0.22f)
    val pressed by remember(keyBit) { derivedStateOf { (touchMaskProvider() and keyBit) != 0 } }
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = 780f, dampingRatio = 0.72f),
        label = "pillPress_$label",
    )
    val corner = remember(heightPx) { CornerRadius(heightPx / 2f, heightPx / 2f) }
    val normalStroke = with(density) { 1.2.dp.toPx() }
    val pressedStroke = with(density) { 2.1.dp.toPx() }
    val skirtDark = remember(bgColor) { lerp(bgColor, Color.Black, 0.58f) }
    val skirtMid = remember(bgColor) { lerp(bgColor, Color.Black, 0.34f) }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxW / 2f).roundToInt(), (center.y - boxH / 2f).roundToInt()) }
            .size(wDp, hDp)
            .drawBehind {
                val capLeft = padPx
                val capTop = padPx + skirtPx * 0.80f * pressAnim
                val baseTop = padPx + skirtPx * (1f - 0.12f * pressAnim)

                drawRoundRect(
                    color = Color(0xCC030509),
                    topLeft = Offset(capLeft - 1.5f, padPx + skirtPx * 0.40f),
                    size = Size(widthPx + 3f, heightPx + skirtPx * 0.55f),
                    cornerRadius = corner,
                )
                drawRoundRect(
                    color = lerp(Color.White.copy(alpha = 0.12f), glowColor.copy(alpha = 0.45f), pressAnim),
                    topLeft = Offset(capLeft - 1.5f, padPx + skirtPx * 0.35f),
                    size = Size(widthPx + 3f, heightPx + skirtPx * 0.55f),
                    cornerRadius = corner,
                    style = Stroke(width = 1.4f),
                )
                if (pressAnim > 0.01f) {
                    val glowR = widthPx * 0.62f
                    drawCircle(
                        Brush.radialGradient(listOf(glowColor.copy(alpha = 0.38f * pressAnim), Color.Transparent), Offset(boxW * 0.5f, capTop + heightPx * 0.5f), glowR),
                        glowR,
                        Offset(boxW * 0.5f, capTop + heightPx * 0.5f),
                    )
                }
                drawRoundRect(Color.Black.copy(alpha = 0.54f), Offset(capLeft, baseTop + 1.5f), Size(widthPx, heightPx), corner)
                for (step in 3 downTo 1) {
                    val t = step / 3f
                    drawRoundRect(lerp(skirtMid, skirtDark, t), Offset(capLeft, capTop + (baseTop - capTop) * t), Size(widthPx, heightPx), corner)
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(lerp(bgColor, Color.White, 0.14f * (1f - pressAnim)), lerp(bgColor, glowColor, 0.42f * pressAnim)),
                        startY = capTop,
                        endY = capTop + heightPx,
                    ),
                    topLeft = Offset(capLeft, capTop),
                    size = Size(widthPx, heightPx),
                    cornerRadius = corner,
                )
                drawLine(
                    color = lerp(Color.White.copy(alpha = 0.24f), glowColor.copy(alpha = 0.65f), pressAnim),
                    start = Offset(capLeft + heightPx * 0.38f, capTop + 1.8f),
                    end = Offset(capLeft + widthPx - heightPx * 0.38f, capTop + 1.8f),
                    strokeWidth = 1.5f,
                    cap = StrokeCap.Round,
                )
                drawRoundRect(
                    color = lerp(borderColor.copy(alpha = 0.85f), glowColor, pressAnim),
                    topLeft = Offset(capLeft, capTop),
                    size = Size(widthPx, heightPx),
                    cornerRadius = corner,
                    style = Stroke(width = normalStroke + (pressedStroke - normalStroke) * pressAnim),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                val s = 1f - 0.032f * pressAnim
                scaleX = s
                scaleY = s
                translationY = skirtPx * 0.80f * pressAnim
            },
            contentAlignment = Alignment.Center,
        ) {
            if (overrideIcon != null) {
                Icon(
                    imageVector = overrideIcon,
                    contentDescription = label,
                    tint = textColor,
                    modifier = Modifier.size(with(density) { (minOf(widthPx, heightPx) * 0.65f).toDp() }),
                )
            } else {
                Text(
                    text = label,
                    color = textColor,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun ShoulderButton(
    label: String,
    isLeft: Boolean,
    center: Offset,
    widthPx: Float,
    heightPx: Float,
    topColor: Color,
    bottomColor: Color,
    borderGlow: Color,
    textColor: Color,
    keyBit: Int,
    touchMaskProvider: () -> Int,
    overrideIcon: ImageVector? = null,
) {
    val density = LocalDensity.current
    val padPx = with(density) { 4.dp.toPx() }
    val boxW = widthPx + padPx * 2f
    val boxH = heightPx + padPx * 2f
    val wDp = with(density) { boxW.toDp() }
    val hDp = with(density) { boxH.toDp() }
    val skirtPx = with(density) { 3.4.dp.toPx() }.coerceAtMost(heightPx * 0.22f)
    val pressed by remember(keyBit) { derivedStateOf { (touchMaskProvider() and keyBit) != 0 } }
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = 780f, dampingRatio = 0.72f),
        label = "shoulderPress_$label",
    )
    val normalStrokePx = with(density) { 1.4.dp.toPx() }
    val pressedStrokePx = with(density) { 2.4.dp.toPx() }
    val skirtDark = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.58f) }
    val skirtMid = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.34f) }

    fun buildBumperAt(x: Float, y: Float, w: Float, h: Float): Path {
        val outerTopR = h * 0.72f
        val innerTopR = h * 0.28f
        val bottomR = h * 0.26f
        val tl = if (isLeft) outerTopR else innerTopR
        val tr = if (isLeft) innerTopR else outerTopR
        return Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(x, y, x + w, y + h),
                    topLeft = CornerRadius(tl, tl),
                    topRight = CornerRadius(tr, tr),
                    bottomRight = CornerRadius(bottomR, bottomR),
                    bottomLeft = CornerRadius(bottomR, bottomR),
                ),
            )
        }
    }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxW / 2f).roundToInt(), (center.y - boxH / 2f).roundToInt()) }
            .size(wDp, hDp)
            .drawBehind {
                val capLeft = padPx
                val capTop = padPx + skirtPx * 0.80f * pressAnim
                val baseTop = padPx + skirtPx * (1f - 0.12f * pressAnim)

                val sockPath = buildBumperAt(capLeft - 1.5f, padPx + skirtPx * 0.35f, widthPx + 3f, heightPx + skirtPx * 0.55f)
                drawPath(sockPath, Color(0xCC030509))
                drawPath(sockPath, lerp(Color.White.copy(alpha = 0.12f), borderGlow.copy(alpha = 0.45f), pressAnim), style = Stroke(width = 1.4f, join = StrokeJoin.Round))

                if (pressAnim > 0.01f) {
                    val glowR = widthPx * 0.60f
                    drawCircle(
                        Brush.radialGradient(listOf(borderGlow.copy(alpha = 0.38f * pressAnim), Color.Transparent), Offset(boxW * 0.5f, capTop + heightPx * 0.5f), glowR),
                        glowR,
                        Offset(boxW * 0.5f, capTop + heightPx * 0.5f),
                    )
                }

                drawPath(buildBumperAt(capLeft, baseTop + 1.5f, widthPx, heightPx), Color.Black.copy(alpha = 0.54f))
                for (step in 3 downTo 1) {
                    val t = step / 3f
                    drawPath(buildBumperAt(capLeft, capTop + (baseTop - capTop) * t, widthPx, heightPx), lerp(skirtMid, skirtDark, t))
                }

                val capPath = buildBumperAt(capLeft, capTop, widthPx, heightPx)
                val gradTop = lerp(lerp(topColor, Color.White, 0.14f), bottomColor, pressAnim * 0.65f)
                val gradBottom = lerp(bottomColor, borderGlow.copy(alpha = 0.45f), pressAnim * 0.40f)
                drawPath(
                    path = capPath,
                    brush = Brush.verticalGradient(listOf(gradTop, gradBottom), startY = capTop, endY = capTop + heightPx),
                )
                val lipLeft = capLeft + if (isLeft) heightPx * 0.48f else heightPx * 0.22f
                val lipRight = capLeft + widthPx - (if (isLeft) heightPx * 0.22f else heightPx * 0.48f)
                drawLine(
                    color = Color.White.copy(alpha = 0.28f * (1f - 0.4f * pressAnim)),
                    start = Offset(lipLeft, capTop + 2.2f),
                    end = Offset(lipRight, capTop + 2.2f),
                    strokeWidth = 2.0f,
                    cap = StrokeCap.Round,
                )
                drawPath(
                    path = capPath,
                    color = lerp(borderGlow.copy(alpha = 0.72f), borderGlow, pressAnim),
                    style = Stroke(width = normalStrokePx + (pressedStrokePx - normalStrokePx) * pressAnim, join = StrokeJoin.Round),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                val s = 1f - 0.032f * pressAnim
                scaleX = s
                scaleY = s
                translationY = skirtPx * 0.80f * pressAnim
            },
            contentAlignment = Alignment.Center,
        ) {
            if (overrideIcon != null) {
                Icon(
                    imageVector = overrideIcon,
                    contentDescription = label,
                    tint = textColor,
                    modifier = Modifier.size(with(density) { (minOf(widthPx, heightPx) * 0.65f).toDp() }),
                )
            } else {
                Text(
                    text = label,
                    color = textColor,
                    fontFamily = SpaceGrotesk,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
