package com.stormwiiu.emulator.ui.emulator.overlay

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val SPEED_HOTKEY_HOLD_MS = 260L
const val SPEED_HOTKEY_DOUBLE_TAP_MS = 450L

/**
 * Deterministic 3-gesture state machine shared by Fast-Forward and Rewind hotkeys:
 * - Single short tap (< 260ms): Toggle ON / OFF (latched)
 * - Press-and-hold (>= 260ms): Momentary active while held, turns OFF on release (no radial wheel)
 * - Fast Double-Tap (<= 280ms gap): Restores pre-tap latched state and opens Speed Radial Wheel
 */
class SpeedHotkeyGestureController(
    val holdThresholdMs: Long = SPEED_HOTKEY_HOLD_MS,
    val doubleTapWindowMs: Long = SPEED_HOTKEY_DOUBLE_TAP_MS,
    private val onActiveChanged: (Boolean) -> Unit,
    private val onOpenRadialWheel: () -> Unit,
    private val onHapticTick: () -> Unit = {},
) {
    var isLatched: Boolean = false
        private set

    var isMomentary: Boolean = false
        private set

    val isActive: Boolean
        get() = isLatched || isMomentary

    private var isPressed: Boolean = false
    private var downTimeMs: Long = 0L
    private var holdTriggered: Boolean = false
    private var preTapLatched: Boolean = false
    private var lastTapUpMs: Long = 0L

    fun syncExternalActive(active: Boolean) {
        if (!isPressed) {
            isLatched = active
            if (!active) {
                isMomentary = false
            }
        }
    }

    fun onPointerDown(nowMs: Long, currentLatchedState: Boolean = isLatched) {
        isLatched = currentLatchedState
        isPressed = true
        downTimeMs = nowMs
        holdTriggered = false
        if (lastTapUpMs > 0L && (nowMs - lastTapUpMs) > doubleTapWindowMs) {
            lastTapUpMs = 0L
        }
        if (lastTapUpMs == 0L) {
            preTapLatched = isLatched
        }
    }

    fun onHoldTimeout(nowMs: Long) {
        if (!isPressed || holdTriggered) return
        if ((nowMs - downTimeMs) < holdThresholdMs) return
        holdTriggered = true
        lastTapUpMs = 0L
        isLatched = false
        isMomentary = true
        onHapticTick()
        onActiveChanged(true)
    }

    fun onPointerUp(nowMs: Long) {
        if (!isPressed) return
        isPressed = false
        val heldDuration = nowMs - downTimeMs
        if (holdTriggered || heldDuration >= holdThresholdMs) {
            holdTriggered = false
            isMomentary = false
            isLatched = false
            lastTapUpMs = 0L
            onActiveChanged(false)
            return
        }

        val isDoubleTap = lastTapUpMs > 0L && (downTimeMs - lastTapUpMs) <= doubleTapWindowMs
        if (isDoubleTap) {
            lastTapUpMs = 0L
            isMomentary = false
            isLatched = preTapLatched
            onHapticTick()
            onActiveChanged(preTapLatched)
            onOpenRadialWheel()
        } else {
            lastTapUpMs = nowMs
            isMomentary = false
            isLatched = !isLatched
            onHapticTick()
            onActiveChanged(isLatched)
        }
    }

    fun onPointerCancel() {
        if (!isPressed) return
        isPressed = false
        holdTriggered = false
        isMomentary = false
        onActiveChanged(isLatched)
    }

    fun reset() {
        isPressed = false
        holdTriggered = false
        isMomentary = false
        isLatched = false
        preTapLatched = false
        lastTapUpMs = 0L
    }
}

@Composable
fun rememberSpeedHotkeyGestureController(
    active: Boolean,
    onActiveChanged: (Boolean) -> Unit,
    onOpenRadialWheel: () -> Unit,
    onHapticTick: () -> Unit = {},
): SpeedHotkeyGestureController {
    val activeChangedState = rememberUpdatedState(onActiveChanged)
    val openWheelState = rememberUpdatedState(onOpenRadialWheel)
    val hapticState = rememberUpdatedState(onHapticTick)
    val controller = remember {
        SpeedHotkeyGestureController(
            onActiveChanged = { activeChangedState.value(it) },
            onOpenRadialWheel = { openWheelState.value() },
            onHapticTick = { hapticState.value() },
        )
    }
    controller.syncExternalActive(active)
    return controller
}

fun Modifier.speedHotkeyGestures(
    controller: SpeedHotkeyGestureController,
    clockMs: () -> Long = { System.currentTimeMillis() },
    onPressedChanged: (Boolean) -> Unit = {},
): Modifier = pointerInput(controller) {
    coroutineScope {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            onPressedChanged(true)
            controller.onPointerDown(clockMs(), controller.isLatched)
            val holdJob = launch {
                delay(controller.holdThresholdMs)
                controller.onHoldTimeout(clockMs())
            }
            var releasedNormally = false
            try {
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id }
                    if (ch == null) {
                        break
                    }
                    if (!ch.pressed) {
                        holdJob.cancel()
                        controller.onPointerUp(clockMs())
                        releasedNormally = true
                        break
                    }
                }
            } finally {
                onPressedChanged(false)
                holdJob.cancel()
                if (!releasedNormally) {
                    controller.onPointerCancel()
                }
            }
        }
    }
}
