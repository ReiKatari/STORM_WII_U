package com.stormwiiu.emulator.ui.settings

import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import android.view.KeyEvent
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.ui.platform.LocalContext
import com.stormwiiu.emulator.ui.theme.WatermelonMono
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Eject
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormwiiu.emulator.R
import com.stormwiiu.emulator.data.WiiUPrefs
import com.stormwiiu.emulator.model.ConsoleSystem
import com.stormwiiu.emulator.model.GamepadAxisBinding
import com.stormwiiu.emulator.model.PhysicalAction
import com.stormwiiu.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormwiiu.emulator.ui.emulator.overlay.ButtonThemeManager
import com.stormwiiu.emulator.ui.emulator.overlay.WiiUButtonStyle
import com.stormwiiu.emulator.ui.theme.SpaceGrotesk
import com.stormwiiu.emulator.ui.theme.watermelon

private val CONSOLE_ACTIONS = listOf(
    PhysicalAction.UP,
    PhysicalAction.DOWN,
    PhysicalAction.LEFT,
    PhysicalAction.RIGHT,
    PhysicalAction.A,
    PhysicalAction.B,
    PhysicalAction.START,
    PhysicalAction.SELECT,
)

private val TURBO_ACTIONS = listOf(
    PhysicalAction.TURBO_A,
    PhysicalAction.TURBO_B,
)

private val WIIU_EXTRA_ACTIONS = listOf(
    PhysicalAction.X,
    PhysicalAction.Y,
    PhysicalAction.L,
    PhysicalAction.R,
    PhysicalAction.ZL,
    PhysicalAction.ZR,
    PhysicalAction.DRC_SWAP,
    PhysicalAction.MIC,
    PhysicalAction.POWER,
)

private val HOTKEY_ACTIONS = listOf(
    PhysicalAction.OPEN_MENU,
    PhysicalAction.FAST_FORWARD,
    PhysicalAction.HOLD_FAST_FORWARD,
    PhysicalAction.REWIND,
    PhysicalAction.SLOW_MOTION,
    PhysicalAction.FRAME_ADVANCE,
    PhysicalAction.QUICK_SAVE,
    PhysicalAction.QUICK_LOAD,
    PhysicalAction.SAVE_SLOT_PREV,
    PhysicalAction.SAVE_SLOT_NEXT,
    PhysicalAction.TAKE_SCREENSHOT,
    PhysicalAction.TOGGLE_SOFT_INPUT,
    PhysicalAction.SCREEN_VIEW_LOCK,
    PhysicalAction.LOCK_ROTATION,
    PhysicalAction.CYCLE_LAYOUT,
    PhysicalAction.RESET_ROM,
)

@Composable
fun PhysicalInputSetupContent(
    awaitingAction: PhysicalAction?,
    activePlayer: Int = 1,
    onSelectPlayer: (Int) -> Unit = {},
    onStartBind: (PhysicalAction) -> Unit,
    onCancelBind: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }
    val activeStyle = remember(WiiUPrefs.overlayStateFor(ConsoleSystem.WII_U).value.buttonStyle) {
        ButtonThemeManager.resolve(WiiUPrefs.overlayStateFor(ConsoleSystem.WII_U).value.buttonStyle)
    }
    val p1Accent = Color(0xFF00E5FF)
    val p2Accent = Color(0xFF10B981)
    val playerAccent = if (activePlayer == 2) p2Accent else p1Accent

    val connectedPads = remember(refreshTick, WiiUPrefs.gamepadPortMapState.value) {
        val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
        val list = mutableListOf<Triple<String, String, Int>>()
        if (im != null) {
            var idx = 0
            for (id in im.inputDeviceIds) {
                val dev = im.getInputDevice(id) ?: continue
                if (dev.isVirtual) continue
                val src = dev.sources
                val isPad = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                    (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
                if (isPad) {
                    val key = "${dev.vendorId}:${dev.productId}:${dev.descriptor}"
                    val port = WiiUPrefs.resolveGamepadPort(key, dev.controllerNumber, idx)
                    list.add(Triple(key, dev.name ?: "Gamepad #${idx + 1}", port))
                    idx++
                }
            }
        }
        list
    }

    val mappedCount = remember(refreshTick, awaitingAction, activePlayer) {
        PhysicalAction.entries.count { WiiUPrefs.getKeyCodeForAction(it, activePlayer) != 0 }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Player 1 (Wii U GamePad) / Player 2 (Wii U Pro Controller) selector + 1P <-> 2P swap
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(1 to p1Accent, 2 to p2Accent).forEach { (port, accent) ->
                val sel = activePlayer == port
                val label = if (port == 1) stringResource(R.string.input_player1_gamepad) else stringResource(R.string.input_player2_pro)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (sel) accent.copy(alpha = 0.20f) else colors.surface2)
                        .border(if (sel) 1.5.dp else 1.dp, if (sel) accent else colors.line, RoundedCornerShape(12.dp))
                        .clickable { onSelectPlayer(port) }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (sel) accent else colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.green.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .clickable {
                        WiiUPrefs.swapPlayerGamepadAssignments(connectedPads.map { it.first })
                        refreshTick++
                    }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = stringResource(R.string.input_swap_1p_2p), tint = colors.green, modifier = Modifier.size(16.dp))
                    Text(
                        text = "1P<->2P",
                        color = colors.green,
                        fontFamily = WatermelonMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Connected Physical BT / USB Gamepads Port Router
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.input_connected_controllers_title),
                color = playerAccent,
                fontFamily = WatermelonMono,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
            if (connectedPads.isEmpty()) {
                Text(
                    text = stringResource(R.string.input_no_controllers_connected),
                    color = colors.text2,
                    fontSize = 11.5.sp,
                )
            } else {
                connectedPads.forEach { (devKey, devName, assignedPort) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Gamepad,
                            contentDescription = null,
                            tint = if (assignedPort == 2) p2Accent else p1Accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = devName,
                            color = colors.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(1 to p1Accent, 2 to p2Accent).forEach { (pOpt, pCol) ->
                                val sel = assignedPort == pOpt
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (sel) pCol.copy(alpha = 0.22f) else colors.surface2)
                                        .border(1.dp, if (sel) pCol else colors.line, RoundedCornerShape(7.dp))
                                        .clickable {
                                            WiiUPrefs.setGamepadPortAssignment(devKey, pOpt)
                                            refreshTick++
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = "${pOpt}P",
                                        color = if (sel) pCol else colors.text2,
                                        fontFamily = WatermelonMono,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pulsing listening banner when binding a key
        if (awaitingAction != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.greenDim)
                    .border(1.5.dp, colors.green, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                ConsoleButtonCap3D(
                    action = awaitingAction,
                    style = activeStyle,
                    size = 38.dp,
                    isHighlighted = true,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${actionLabel(awaitingAction)}: ${stringResource(R.string.input_press_any)}",
                        color = colors.green,
                        fontFamily = SpaceGrotesk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.input_waiting_sub),
                        color = colors.text2,
                        fontSize = 11.sp,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                        .clickable(onClick = onCancelBind)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(stringResource(R.string.cancel), color = colors.text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // STORM DS-Style 3D Summary Card (A, B, L, R Mini 3D Caps + Mapped Count + Auto-Map / Clear All)
        InputSummaryCard3D(
            mappedCount = mappedCount,
            totalCount = PhysicalAction.entries.size,
            style = activeStyle,
            onAutoMap = {
                WiiUPrefs.resetKeyMappings(activePlayer)
                refreshTick++
            },
            onClearAll = {
                WiiUPrefs.clearAllKeyMappings(activePlayer)
                refreshTick++
            },
        )

        // Section 1: Console Buttons (D-Pad, A, B, L, R, Start, Select)
        InputSectionHeader(
            title = stringResource(R.string.input_group_console),
            icon = Icons.Filled.SportsEsports,
            accent = activeStyle.glow,
        )
        CONSOLE_ACTIONS.forEach { action ->
            val keyCode = remember(refreshTick, awaitingAction, activePlayer) { WiiUPrefs.getKeyCodeForAction(action, activePlayer) }
            InputRow3D(
                action = action,
                keyCode = keyCode,
                style = activeStyle,
                isBeingConfigured = awaitingAction == action,
                onClick = { onStartBind(action) },
                onClearClick = {
                    WiiUPrefs.clearKeyCodeForAction(action, activePlayer)
                    refreshTick++
                },
            )
        }

        Spacer(Modifier.height(4.dp))

        // Section 2: Turbo Buttons & Configurable Rate
        InputSectionHeader(
            title = stringResource(R.string.ctrl_turbo_section),
            icon = Icons.Filled.Bolt,
            accent = Color(0xFFF59E0B),
        )
        val coreCfg = WiiUPrefs.coreConfigState.value
        StormDsSeekBarPreferenceCard(
            title = stringResource(R.string.ctrl_turbo_rate),
            valueText = "${coreCfg.turboRateHz} Hz",
            value = coreCfg.turboRateHz.toFloat(),
            valueRange = 5f..30f,
            steps = 24,
            formatValue = { "${kotlin.math.round(it).toInt().coerceIn(5, 30)} Hz" },
            horizontalPadding = 0.dp,
            onValueChangeFinished = { v ->
                val hz = kotlin.math.round(v).toInt().coerceIn(5, 30)
                WiiUPrefs.updateCoreConfig { it.copy(turboRateHz = hz) }
            },
        )
        TURBO_ACTIONS.forEach { action ->
            val keyCode = remember(refreshTick, awaitingAction, activePlayer) { WiiUPrefs.getKeyCodeForAction(action, activePlayer) }
            InputRow3D(
                action = action,
                keyCode = keyCode,
                style = activeStyle,
                isBeingConfigured = awaitingAction == action,
                onClick = { onStartBind(action) },
                onClearClick = {
                    WiiUPrefs.clearKeyCodeForAction(action, activePlayer)
                    refreshTick++
                },
            )
        }

        Spacer(Modifier.height(4.dp))

        // Wii U GamePad Extras (X/Y/L/R/ZL/ZR, TV/DRC Swap, Mic, Power)
        InputSectionHeader(
            title = stringResource(R.string.input_group_nes_extras),
            icon = Icons.Filled.SportsEsports,
            accent = activeStyle.glow,
        )
        WIIU_EXTRA_ACTIONS.forEach { action ->
            val keyCode = remember(refreshTick, awaitingAction, activePlayer) { WiiUPrefs.getKeyCodeForAction(action, activePlayer) }
            InputRow3D(
                action = action,
                keyCode = keyCode,
                style = activeStyle,
                isBeingConfigured = awaitingAction == action,
                onClick = { onStartBind(action) },
                onClearClick = {
                    WiiUPrefs.clearKeyCodeForAction(action, activePlayer)
                    refreshTick++
                },
            )
        }

        Spacer(Modifier.height(4.dp))

        // Section 2: Hotkeys & Sensors
        InputSectionHeader(
            title = stringResource(R.string.input_group_hotkeys),
            icon = Icons.Filled.Bolt,
            accent = colors.green,
        )
        HOTKEY_ACTIONS.forEach { action ->
            val keyCode = remember(refreshTick, awaitingAction, activePlayer) { WiiUPrefs.getKeyCodeForAction(action, activePlayer) }
            InputRow3D(
                action = action,
                keyCode = keyCode,
                style = activeStyle,
                isBeingConfigured = awaitingAction == action,
                onClick = { onStartBind(action) },
                onClearClick = {
                    WiiUPrefs.clearKeyCodeForAction(action, activePlayer)
                    refreshTick++
                },
            )
        }
    }
}

@Composable
private fun InputSummaryCard3D(
    mappedCount: Int,
    totalCount: Int,
    style: WiiUButtonStyle,
    onAutoMap: () -> Unit,
    onClearAll: () -> Unit,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.14f))
            .padding(bottom = 3.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(colors.surface2, colors.surface)))
                .border(1.2.dp, style.glow.copy(alpha = 0.45f), shape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Mini3DCap("A", style.btnATop to style.btnABottom, style.glow)
                    Mini3DCap("B", style.btnBTop to style.btnBBottom, style.glow)
                    Mini3DCap("L", style.shoulderTop to style.shoulderBottom, style.glow)
                    Mini3DCap("R", style.shoulderTop to style.shoulderBottom, style.glow)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ctrl_gamepad),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.greenDim)
                            .border(1.dp, colors.green.copy(alpha = 0.40f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.input_mapped_count_fmt, mappedCount, totalCount),
                            color = colors.green,
                            fontFamily = SpaceGrotesk,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Elevated3DActionButton(
                    label = stringResource(R.string.input_auto_map),
                    icon = Icons.Filled.AutoFixHigh,
                    accent = colors.green,
                    onClick = onAutoMap,
                    modifier = Modifier.weight(1f),
                )
                Elevated3DActionButton(
                    label = stringResource(R.string.input_clear_all),
                    icon = Icons.Filled.DeleteOutline,
                    accent = colors.red,
                    onClick = onClearAll,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun Elevated3DActionButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(accent.copy(alpha = if (colors.isDark) 0.25f else 0.16f))
            .padding(bottom = 2.5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.18f), colors.surface2)))
                .border(1.1.dp, accent.copy(alpha = 0.55f), shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Mini3DCap(
    letter: String,
    capColors: Pair<Color, Color>,
    borderGlow: Color,
) {
    val labelColor = if (capColors.first.luminance() > 0.62f) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    Box(
        modifier = Modifier
            .size(25.dp)
            .clip(CircleShape)
            .background(capColors.second.copy(alpha = 0.78f))
            .padding(bottom = 1.5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(capColors.first, capColors.second)))
                .border(1.2.dp, borderGlow.copy(alpha = 0.85f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.75f)
                    .fillMaxHeight(0.42f)
                    .padding(top = 1.5.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.Transparent))),
            )
            Text(
                text = letter,
                color = labelColor,
                fontFamily = SpaceGrotesk,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun InputSectionHeader(
    title: String,
    icon: ImageVector,
    accent: Color,
) {
    val colors = watermelon
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(accent.copy(alpha = 0.18f))
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(7.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
        }
        Text(
            text = title,
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.45f), Color.Transparent))),
        )
    }
}

private data class CapSpec(
    val colors: Pair<Color, Color>,
    val shape: Shape,
    val textLabel: String?,
    val icon: ImageVector?,
    val isFace: Boolean = false,
)

@Composable
private fun ConsoleButtonCap3D(
    action: PhysicalAction,
    style: WiiUButtonStyle,
    size: Dp,
    isHighlighted: Boolean = false,
) {
    val colors = watermelon
    val neutralTop = if (colors.isDark) Color(0xFF334155) else Color(0xFFE2E8F0)
    val neutralBot = if (colors.isDark) Color(0xFF1E293B) else Color(0xFFCBD5E1)
    val shoulderTop = style.shoulderTop
    val shoulderBot = style.shoulderBottom

    val spec = when (action) {
        PhysicalAction.A -> CapSpec(style.btnATop to style.btnABottom, CircleShape, "A", null, isFace = true)
        PhysicalAction.B -> CapSpec(style.btnBTop to style.btnBBottom, CircleShape, "B", null, isFace = true)
        PhysicalAction.X -> CapSpec(style.btnATop to style.btnABottom, CircleShape, "X", null, isFace = true)
        PhysicalAction.Y -> CapSpec(style.btnBTop to style.btnBBottom, CircleShape, "Y", null, isFace = true)
        PhysicalAction.TURBO_A -> CapSpec(style.btnATop to style.btnABottom, CircleShape, "TA", null, isFace = true)
        PhysicalAction.TURBO_B -> CapSpec(style.btnBTop to style.btnBBottom, CircleShape, "TB", null, isFace = true)
        PhysicalAction.UP -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), null, Icons.Filled.KeyboardArrowUp)
        PhysicalAction.DOWN -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), null, Icons.Filled.KeyboardArrowDown)
        PhysicalAction.LEFT -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), null, Icons.Filled.KeyboardArrowLeft)
        PhysicalAction.RIGHT -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), null, Icons.Filled.KeyboardArrowRight)
        PhysicalAction.START -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), "+", null)
        PhysicalAction.SELECT -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), "-", null)
        PhysicalAction.L -> CapSpec(shoulderTop to shoulderBot, RoundedCornerShape(10.dp), "L", null)
        PhysicalAction.R -> CapSpec(shoulderTop to shoulderBot, RoundedCornerShape(10.dp), "R", null)
        PhysicalAction.ZL -> CapSpec(shoulderTop to shoulderBot, RoundedCornerShape(10.dp), "ZL", null)
        PhysicalAction.ZR -> CapSpec(shoulderTop to shoulderBot, RoundedCornerShape(10.dp), "ZR", null)
        PhysicalAction.DRC_SWAP -> CapSpec(shoulderTop to shoulderBot, RoundedCornerShape(10.dp), null, Icons.Filled.Cached)
        PhysicalAction.MIC -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), null, Icons.Filled.Mic)
        PhysicalAction.POWER -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), null, Icons.Filled.PowerSettingsNew)
        PhysicalAction.FAST_FORWARD, PhysicalAction.HOLD_FAST_FORWARD -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), null, Icons.Filled.FastForward)
        PhysicalAction.OPEN_MENU, PhysicalAction.PAUSE_TOGGLE -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), null, Icons.Filled.Gamepad)
        PhysicalAction.SCREEN_VIEW_LOCK, PhysicalAction.LOCK_ROTATION, PhysicalAction.TOGGLE_SOFT_INPUT -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), null, Icons.Filled.Gamepad)
        PhysicalAction.SLOW_MOTION, PhysicalAction.FRAME_ADVANCE, PhysicalAction.SAVE_SLOT_PREV, PhysicalAction.SAVE_SLOT_NEXT, PhysicalAction.TAKE_SCREENSHOT, PhysicalAction.CYCLE_LAYOUT, PhysicalAction.RESET_ROM -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), null, Icons.Filled.Gamepad)
        PhysicalAction.REWIND -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), null, Icons.Filled.FastRewind)
        PhysicalAction.QUICK_SAVE -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), null, Icons.Filled.Save)
        PhysicalAction.QUICK_LOAD -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), null, Icons.Filled.FolderOpen)
    }

    val isConsole = action in CONSOLE_ACTIONS || action in WIIU_EXTRA_ACTIONS
    val rimColor = when {
        isHighlighted -> colors.green
        spec.isFace -> style.glow.copy(alpha = 0.88f)
        isConsole -> style.glow.copy(alpha = 0.50f)
        else -> colors.green.copy(alpha = 0.45f)
    }
    val fgColor = when {
        spec.isFace || isConsole -> if (spec.colors.first.luminance() > 0.62f) Color(0xFF0F172A) else Color(0xFFF8FAFC)
        else -> colors.green
    }

    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        if (spec.isFace || isHighlighted) {
            val glowColor = if (isHighlighted) colors.green else style.glow
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.radialGradient(listOf(glowColor.copy(alpha = 0.34f), Color.Transparent)), spec.shape),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
                .clip(spec.shape)
                .background(spec.colors.second.copy(alpha = 0.85f))
                .padding(bottom = 2.5.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(spec.shape)
                    .background(Brush.verticalGradient(listOf(spec.colors.first, spec.colors.second)))
                    .border(if (isHighlighted) 1.8.dp else 1.2.dp, rimColor, spec.shape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(0.78f)
                        .fillMaxHeight(0.45f)
                        .padding(top = 2.dp)
                        .clip(spec.shape)
                        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.36f), Color.Transparent))),
                )
                if (spec.textLabel != null) {
                    Text(
                        text = spec.textLabel,
                        color = fgColor,
                        fontFamily = SpaceGrotesk,
                        fontSize = if (spec.textLabel.length > 1) 11.5.sp else 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                } else if (spec.icon != null) {
                    Icon(spec.icon, contentDescription = null, tint = fgColor, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun InputRow3D(
    action: PhysicalAction,
    keyCode: Int,
    style: WiiUButtonStyle,
    isBeingConfigured: Boolean,
    onClick: () -> Unit,
    onClearClick: () -> Unit,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.38f else 0.10f))
            .padding(bottom = 2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        if (isBeingConfigured) listOf(colors.surface3, colors.surface2) else listOf(colors.surface2, colors.surface)
                    )
                )
                .border(
                    width = if (isBeingConfigured) 2.dp else 1.dp,
                    color = if (isBeingConfigured) colors.green else colors.line,
                    shape = shape,
                )
                .clickable(onClick = onClick)
                .padding(start = 12.dp, top = 10.dp, end = 10.dp, bottom = 10.dp),
        ) {
            ConsoleButtonCap3D(
                action = action,
                style = style,
                size = 42.dp,
                isHighlighted = isBeingConfigured,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = actionLabel(action),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (isBeingConfigured) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.greenDim)
                            .border(1.dp, colors.green, RoundedCornerShape(7.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.input_press_any),
                            color = colors.green,
                            fontFamily = SpaceGrotesk,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                } else if (keyCode == 0) {
                    UnmappedDashedChip(stringResource(R.string.input_not_set))
                } else {
                    PhysicalKeycapChip3D(keyCode = keyCode)
                }
            }

            if (keyCode != 0 && !isBeingConfigured) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.surface3.copy(alpha = 0.72f))
                        .border(1.dp, colors.line, CircleShape)
                        .clickable(onClick = onClearClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = null,
                        tint = colors.text,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun UnmappedDashedChip(text: String) {
    val colors = watermelon
    val dashColor = colors.text2.copy(alpha = 0.55f)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(colors.surface.copy(alpha = 0.45f))
            .drawBehind {
                drawRoundRect(
                    color = dashColor,
                    cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                    ),
                )
            }
            .padding(horizontal = 9.dp, vertical = 3.5.dp),
    ) {
        Text(text = text, color = colors.text2, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun PhysicalKeycapChip3D(keyCode: Int) {
    val colors = watermelon
    val chipShape = RoundedCornerShape(7.dp)
    val (icon, label) = remember(keyCode) { formatKeyCodeChip(keyCode) }

    Box(
        modifier = Modifier
            .clip(chipShape)
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.55f else 0.16f))
            .padding(bottom = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .clip(chipShape)
                .background(Brush.verticalGradient(listOf(colors.surface3, colors.surface2)))
                .border(1.dp, colors.green.copy(alpha = 0.42f), chipShape)
                .padding(horizontal = 8.dp, vertical = 3.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(icon, contentDescription = null, tint = colors.green, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun formatKeyCodeChip(keyCode: Int): Pair<ImageVector, String> {
    if (GamepadAxisBinding.isAxis(keyCode)) {
        return Icons.Filled.SportsEsports to GamepadAxisBinding.formatAxisChip(keyCode)
    }
    if (keyCode == KeyEvent.KEYCODE_BUTTON_THUMBL) return Icons.Filled.Gamepad to "L3"
    if (keyCode == KeyEvent.KEYCODE_BUTTON_THUMBR) return Icons.Filled.Gamepad to "R3"
    val raw = KeyEvent.keyCodeToString(keyCode)
    val isGamepad = raw.contains("BUTTON_") || raw.contains("DPAD_")
    val clean = raw
        .replace("KEYCODE_", "")
        .replace("BUTTON_", "")
        .replace("_", " ")
        .trim()
        .ifBlank { "#$keyCode" }
    val icon = if (isGamepad) Icons.Filled.Gamepad else Icons.Filled.Keyboard
    return icon to clean
}

@Composable
private fun actionLabel(action: PhysicalAction): String = when (action) {
    PhysicalAction.UP -> stringResource(R.string.key_up)
    PhysicalAction.DOWN -> stringResource(R.string.key_down)
    PhysicalAction.LEFT -> stringResource(R.string.key_left)
    PhysicalAction.RIGHT -> stringResource(R.string.key_right)
    PhysicalAction.A -> stringResource(R.string.key_a)
    PhysicalAction.B -> stringResource(R.string.key_b)
    PhysicalAction.X -> "X"
    PhysicalAction.Y -> "Y"
    PhysicalAction.L -> "L"
    PhysicalAction.R -> "R"
    PhysicalAction.ZL -> "ZL"
    PhysicalAction.ZR -> "ZR"
    PhysicalAction.START -> stringResource(R.string.key_plus)
    PhysicalAction.SELECT -> stringResource(R.string.key_minus)
    PhysicalAction.DRC_SWAP -> stringResource(R.string.wiiu_swap_tv_drc)
    PhysicalAction.MIC -> stringResource(R.string.action_mic)
    PhysicalAction.POWER -> stringResource(R.string.key_power)
    PhysicalAction.TURBO_A -> stringResource(R.string.action_turbo_a)
    PhysicalAction.TURBO_B -> stringResource(R.string.action_turbo_b)
    PhysicalAction.FAST_FORWARD -> stringResource(R.string.key_ff)
    PhysicalAction.REWIND -> stringResource(R.string.key_rewind)
    PhysicalAction.QUICK_SAVE -> stringResource(R.string.key_qsave)
    PhysicalAction.QUICK_LOAD -> stringResource(R.string.key_qload)
    PhysicalAction.HOLD_FAST_FORWARD -> stringResource(R.string.hotkey_hold_fast_forward)
    PhysicalAction.OPEN_MENU, PhysicalAction.PAUSE_TOGGLE -> stringResource(R.string.hotkey_open_menu)
    PhysicalAction.TOGGLE_SOFT_INPUT -> stringResource(R.string.hotkey_toggle_touch)
    PhysicalAction.SCREEN_VIEW_LOCK -> stringResource(R.string.input_lock_screen_view)
    PhysicalAction.LOCK_ROTATION -> stringResource(R.string.hotkey_lock_rotation)
    PhysicalAction.CYCLE_LAYOUT -> stringResource(R.string.hotkey_cycle_layout)
    PhysicalAction.SLOW_MOTION -> stringResource(R.string.hotkey_slow_motion)
    PhysicalAction.FRAME_ADVANCE -> stringResource(R.string.hotkey_frame_advance)
    PhysicalAction.SAVE_SLOT_PREV -> stringResource(R.string.hotkey_slot_prev)
    PhysicalAction.SAVE_SLOT_NEXT -> stringResource(R.string.hotkey_slot_next)
    PhysicalAction.TAKE_SCREENSHOT -> stringResource(R.string.hotkey_screenshot)
    PhysicalAction.RESET_ROM -> stringResource(R.string.hotkey_reset_rom)
}
