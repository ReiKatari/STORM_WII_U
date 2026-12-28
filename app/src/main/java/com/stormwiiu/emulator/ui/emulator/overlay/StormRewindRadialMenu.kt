package com.stormwiiu.emulator.ui.emulator.overlay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormwiiu.emulator.R
import com.stormwiiu.emulator.ui.theme.SpaceGrotesk
import com.stormwiiu.emulator.ui.theme.WatermelonMono
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

val STORM_FF_WHEEL_RADIUS_DP = 104.dp
const val STORM_FF_HUB_RATIO = 0.36f
const val STORM_FF_LONG_PRESS_MS = 320L

fun computeClampedRadialCenter(
    anchor: Offset,
    viewportW: Float,
    viewportH: Float,
    wheelRadiusPx: Float,
    safeLeftPx: Float,
    safeTopPx: Float,
    safeRightPx: Float,
    safeBottomPx: Float,
    marginPx: Float,
): Offset {
    val margin = wheelRadiusPx + marginPx
    val minX = (safeLeftPx + margin).coerceAtMost(viewportW * 0.5f)
    val maxX = (viewportW - safeRightPx - margin).coerceAtLeast(minX)
    val minY = (safeTopPx + margin).coerceAtMost(viewportH * 0.5f)
    val maxY = (viewportH - safeBottomPx - margin).coerceAtLeast(minY)
    return Offset(anchor.x.coerceIn(minX, maxX), anchor.y.coerceIn(minY, maxY))
}

val STORM_REWIND_SPEED_PRESETS: List<Float> = listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f)
val STORM_FF_SPEED_PRESETS: List<Float> = listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f, 5.0f, 6.0f, 16.0f)

fun formatRewindSpeedWheelLabel(speed: Float): String = when {
    speed < 0.75f -> "0.5x"
    else -> "${speed.roundToInt().coerceIn(1, 4)}x"
}

fun formatFastForwardSpeedWheelLabel(speed: Float): String = when {
    speed <= 0.01f || speed >= 10.0f -> "MAX"
    speed < 0.75f -> "0.5x"
    else -> "${speed.roundToInt().coerceIn(1, 6)}x"
}

fun formatFastForwardSpeedLabel(speed: Float, unlimitedLabel: String = "MAX"): String = when {
    speed <= 0.01f || speed >= 10.0f -> unlimitedLabel
    speed < 0.75f -> "0.5x"
    else -> "${speed.roundToInt().coerceIn(1, 6)}x"
}

fun findClosestPresetIndex(presets: List<Float>, speed: Float, defaultIdx: Int = 1): Int {
    if (presets.isEmpty()) return 0
    var bestIdx = defaultIdx.coerceIn(0, presets.lastIndex)
    var bestDiff = Float.MAX_VALUE
    presets.forEachIndexed { idx, preset ->
        val d = abs(preset - speed)
        if (d < bestDiff) {
            bestDiff = d
            bestIdx = idx
        }
    }
    return bestIdx
}

fun findClosestRewindPresetIndex(speed: Float): Int =
    findClosestPresetIndex(STORM_REWIND_SPEED_PRESETS, speed, defaultIdx = 1)

fun findClosestFastForwardPresetIndex(speed: Float): Int =
    findClosestPresetIndex(STORM_FF_SPEED_PRESETS, speed, defaultIdx = 1)

fun resolveRadialSectorIndex(
    pointerInRoot: Offset,
    wheelCenterInRoot: Offset,
    wheelRadiusPx: Float,
    sectorCount: Int,
): Int? {
    if (sectorCount <= 0) return null
    val dx = pointerInRoot.x - wheelCenterInRoot.x
    val dy = pointerInRoot.y - wheelCenterInRoot.y
    val dist = hypot(dx, dy)
    if (dist < wheelRadiusPx * STORM_FF_HUB_RATIO || dist > wheelRadiusPx * 1.45f) return null
    val deg = ((atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat() + 360f) % 360f
    val sectorSpan = 360f / sectorCount.toFloat()
    val startOffset = 270f - sectorSpan * 0.5f
    val shifted = (deg - startOffset + 360f) % 360f
    return ((shifted / sectorSpan).toInt()).coerceIn(0, sectorCount - 1)
}

fun resolveRewindRadialSectorIndex(
    pointerInRoot: Offset,
    wheelCenterInRoot: Offset,
    wheelRadiusPx: Float,
): Int? = resolveRadialSectorIndex(
    pointerInRoot = pointerInRoot,
    wheelCenterInRoot = wheelCenterInRoot,
    wheelRadiusPx = wheelRadiusPx,
    sectorCount = STORM_REWIND_SPEED_PRESETS.size,
)

fun resolveFastForwardRadialSectorIndex(
    pointerInRoot: Offset,
    wheelCenterInRoot: Offset,
    wheelRadiusPx: Float,
): Int? = resolveRadialSectorIndex(
    pointerInRoot = pointerInRoot,
    wheelCenterInRoot = wheelCenterInRoot,
    wheelRadiusPx = wheelRadiusPx,
    sectorCount = STORM_FF_SPEED_PRESETS.size,
)

@Stable
open class StormSpeedRadialState(private val presets: List<Float>) {
    var visible by mutableStateOf(false)
        protected set
    var anchorCenter by mutableStateOf(Offset.Zero)
        protected set
    var clampedCenter by mutableStateOf(Offset.Zero)
    var hoveredSector by mutableStateOf<Int?>(null)
        protected set
    var dragModeActive by mutableStateOf(false)
        protected set

    fun openFromDoubleTap(anchor: Offset) {
        anchorCenter = anchor
        clampedCenter = anchor
        hoveredSector = null
        dragModeActive = false
        visible = true
    }

    fun openFromLongPress(anchor: Offset) {
        anchorCenter = anchor
        clampedCenter = anchor
        hoveredSector = null
        dragModeActive = true
        visible = true
    }

    fun updateDragPointer(pointerInRoot: Offset, wheelRadiusPx: Float, onTickHaptic: () -> Unit) {
        if (!visible) return
        val next = resolveRadialSectorIndex(pointerInRoot, clampedCenter, wheelRadiusPx, presets.size)
        if (next != hoveredSector) {
            hoveredSector = next
            if (next != null) onTickHaptic()
        }
    }

    fun finishDragRelease(onSelectSpeed: (Float) -> Unit) {
        if (!visible) return
        val chosen = hoveredSector
        if (chosen != null && chosen in presets.indices) {
            onSelectSpeed(presets[chosen])
            dismiss()
        } else {
            dragModeActive = false
        }
    }

    fun dismiss() {
        visible = false
        hoveredSector = null
        dragModeActive = false
    }
}

@Stable
class StormRewindRadialState : StormSpeedRadialState(STORM_REWIND_SPEED_PRESETS)

@Stable
class StormFastForwardRadialState : StormSpeedRadialState(STORM_FF_SPEED_PRESETS)

@Composable
fun StormRewindRadialMenu(
    state: StormRewindRadialState,
    currentSpeed: Float,
    accentColor: Color,
    viewportW: Float,
    viewportH: Float,
    safeLeftPx: Float,
    safeTopPx: Float,
    safeRightPx: Float,
    safeBottomPx: Float,
    onSelectSpeed: (Float) -> Unit,
) {
    StormSpeedRadialMenuCore(
        state = state,
        presets = STORM_REWIND_SPEED_PRESETS,
        currentSpeed = currentSpeed,
        menuTitle = stringResource(R.string.rewind_speed_menu_title),
        formatLabel = ::formatRewindSpeedWheelLabel,
        accentColor = accentColor,
        viewportW = viewportW,
        viewportH = viewportH,
        safeLeftPx = safeLeftPx,
        safeTopPx = safeTopPx,
        safeRightPx = safeRightPx,
        safeBottomPx = safeBottomPx,
        onSelectSpeed = onSelectSpeed,
    )
}

@Composable
fun StormFastForwardRadialMenu(
    state: StormFastForwardRadialState,
    currentSpeed: Float,
    accentColor: Color,
    viewportW: Float,
    viewportH: Float,
    safeLeftPx: Float,
    safeTopPx: Float,
    safeRightPx: Float,
    safeBottomPx: Float,
    onSelectSpeed: (Float) -> Unit,
) {
    StormSpeedRadialMenuCore(
        state = state,
        presets = STORM_FF_SPEED_PRESETS,
        currentSpeed = currentSpeed,
        menuTitle = stringResource(R.string.ff_speed_menu_title),
        formatLabel = ::formatFastForwardSpeedWheelLabel,
        accentColor = accentColor,
        viewportW = viewportW,
        viewportH = viewportH,
        safeLeftPx = safeLeftPx,
        safeTopPx = safeTopPx,
        safeRightPx = safeRightPx,
        safeBottomPx = safeBottomPx,
        onSelectSpeed = onSelectSpeed,
    )
}

@Composable
private fun StormSpeedRadialMenuCore(
    state: StormSpeedRadialState,
    presets: List<Float>,
    currentSpeed: Float,
    menuTitle: String,
    formatLabel: (Float) -> String,
    accentColor: Color,
    viewportW: Float,
    viewportH: Float,
    safeLeftPx: Float,
    safeTopPx: Float,
    safeRightPx: Float,
    safeBottomPx: Float,
    onSelectSpeed: (Float) -> Unit,
) {
    if (!state.visible || presets.isEmpty()) return
    val density = LocalDensity.current
    val wheelRadiusPx = with(density) { STORM_FF_WHEEL_RADIUS_DP.toPx() }
    val marginPx = with(density) { 16.dp.toPx() }
    val wheelCenter = computeClampedRadialCenter(
        anchor = state.anchorCenter,
        viewportW = viewportW,
        viewportH = viewportH,
        wheelRadiusPx = wheelRadiusPx,
        safeLeftPx = safeLeftPx,
        safeTopPx = safeTopPx,
        safeRightPx = safeRightPx,
        safeBottomPx = safeBottomPx,
        marginPx = marginPx,
    )
    state.clampedCenter = wheelCenter

    val activePresetIdx = findClosestPresetIndex(presets, currentSpeed)

    val scaleAnim = remember { Animatable(0.55f) }
    val alphaAnim = remember { Animatable(0f) }
    LaunchedEffect(state.visible) {
        scaleAnim.snapTo(0.55f)
        alphaAnim.snapTo(0f)
        launch {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
            )
        }
        launch {
            alphaAnim.animateTo(1f, animationSpec = tween(160))
        }
    }

    val wheelDiameterDp = with(density) { (wheelRadiusPx * 2.16f).toDp() }
    val wheelHalfPx = wheelRadiusPx * 1.08f
    val sectorSpan = 360f / presets.size.toFloat()
    val startOffset = 270f - sectorSpan * 0.5f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(wheelCenter, wheelRadiusPx, presets) {
                detectTapGestures { tapOffset ->
                    val hit = resolveRadialSectorIndex(tapOffset, wheelCenter, wheelRadiusPx, presets.size)
                    if (hit != null && hit in presets.indices) {
                        onSelectSpeed(presets[hit])
                    }
                    state.dismiss()
                }
            },
    ) {
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (wheelCenter.x - wheelHalfPx).roundToInt(),
                        (wheelCenter.y - wheelHalfPx).roundToInt(),
                    )
                }
                .size(wheelDiameterDp)
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    alpha = alphaAnim.value
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width * 0.5f, size.height * 0.5f)
                val ringOuterR = wheelRadiusPx
                val ringInnerR = wheelRadiusPx * STORM_FF_HUB_RATIO
                val ringMidR = (ringOuterR + ringInnerR) * 0.5f
                val strokeW = ringOuterR - ringInnerR

                drawCircle(
                    color = Color(0xEC080E18),
                    radius = ringOuterR + 4f,
                    center = c,
                )

                val arcRectTopLeft = Offset(c.x - ringMidR, c.y - ringMidR)
                val arcSize = Size(ringMidR * 2f, ringMidR * 2f)

                presets.forEachIndexed { idx, _ ->
                    val startAngle = startOffset + idx * sectorSpan
                    val isHovered = state.hoveredSector == idx
                    val isSelected = idx == activePresetIdx
                    val fillColor = when {
                        isHovered -> accentColor.copy(alpha = 0.62f)
                        isSelected -> accentColor.copy(alpha = 0.34f)
                        else -> Color(0xAA162234)
                    }
                    drawArc(
                        color = fillColor,
                        startAngle = startAngle + 1.5f,
                        sweepAngle = sectorSpan - 3.0f,
                        useCenter = false,
                        topLeft = arcRectTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW - 4f, cap = StrokeCap.Butt),
                    )
                }

                drawCircle(
                    color = accentColor.copy(alpha = 0.65f),
                    radius = ringOuterR,
                    center = c,
                    style = Stroke(width = 2.4f),
                )
                drawCircle(
                    color = Color(0xFF0A111D),
                    radius = ringInnerR,
                    center = c,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.30f), Color.Transparent),
                        center = c,
                        radius = ringInnerR,
                    ),
                    radius = ringInnerR,
                    center = c,
                )
                drawCircle(
                    color = accentColor.copy(alpha = 0.80f),
                    radius = ringInnerR,
                    center = c,
                    style = Stroke(width = 2.0f),
                )
            }

            val labelOrbitR = wheelRadiusPx * ((STORM_FF_HUB_RATIO + 1f) * 0.5f)
            presets.forEachIndexed { idx, preset ->
                val midAngleDeg = startOffset + (idx + 0.5f) * sectorSpan
                val rad = midAngleDeg * PI / 180.0
                val lx = (cos(rad) * labelOrbitR).toFloat()
                val ly = (sin(rad) * labelOrbitR).toFloat()
                val isHovered = state.hoveredSector == idx
                val isSelected = idx == activePresetIdx
                val labelColor = when {
                    isHovered -> Color.White
                    isSelected -> accentColor
                    else -> Color(0xFFE2E8F0)
                }
                Text(
                    text = formatLabel(preset),
                    color = labelColor,
                    fontFamily = WatermelonMono,
                    fontSize = if (isHovered) 13.sp else 11.5.sp,
                    fontWeight = if (isHovered || isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                    modifier = Modifier.offset { IntOffset(lx.roundToInt(), ly.roundToInt()) },
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatLabel(currentSpeed),
                    color = accentColor,
                    fontFamily = SpaceGrotesk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = menuTitle,
                    color = Color(0xFF94A3B8),
                    fontFamily = WatermelonMono,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
