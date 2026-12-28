package com.stormwiiu.emulator.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.stormwiiu.emulator.model.ConsoleSystem
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import android.view.ViewTreeObserver
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.AlertDialog
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormwiiu.emulator.R
import com.stormwiiu.emulator.ui.theme.AppThemeManager
import com.stormwiiu.emulator.ui.theme.Manrope
import com.stormwiiu.emulator.ui.theme.SpaceGrotesk
import com.stormwiiu.emulator.ui.theme.WatermelonMono
import com.stormwiiu.emulator.ui.theme.findComponentActivity
import com.stormwiiu.emulator.ui.theme.watermelon
import androidx.compose.foundation.layout.navigationBars

@Composable
fun WatermelonSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = watermelon
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.green else colors.switchOff,
        animationSpec = tween(180),
        label = "switch_track",
    )
    val knobOffset by animateDpAsState(
        targetValue = if (checked) 19.dp else 0.dp,
        animationSpec = tween(180),
        label = "switch_knob",
    )
    Box(
        modifier = modifier
            .size(width = 44.dp, height = 25.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(trackColor)
            .let {
                if (onCheckedChange != null && enabled) {
                    it.clickable { onCheckedChange(!checked) }
                } else {
                    it
                }
            }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = knobOffset)
                .size(19.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
fun WatermelonSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Text(
        text = text.uppercase(),
        color = colors.text3,
        fontFamily = WatermelonMono,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = modifier.padding(start = 2.dp, top = 20.dp, bottom = 9.dp),
    )
}

@Composable
fun StormSettingsSectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Text(
        text = text,
        color = colors.accent,
        fontFamily = SpaceGrotesk,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.4.sp,
        modifier = modifier.padding(start = 2.dp, top = 20.dp, bottom = 9.dp),
    )
}

@Composable
fun WatermelonCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = watermelon
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(15.dp)),
        content = content,
    )
}

@Composable
fun WatermelonRowSeparator() {
    val colors = watermelon
    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
}

data class GamepadHint(val button: String?, val label: String)

@Composable
fun GamepadHintsFooter(
    hints: List<GamepadHint>,
    modifier: Modifier = Modifier,
    showTopBorder: Boolean = true,
) {
    val colors = watermelon
    Column(modifier = modifier.fillMaxWidth()) {
        if (showTopBorder) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            hints.forEach { hint ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hint.button == null) {
                        Icon(
                            imageVector = Icons.Filled.SportsEsports,
                            contentDescription = null,
                            tint = colors.text3,
                            modifier = Modifier.size(15.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(17.dp)
                                .border(1.5.dp, colors.text3, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = hint.button,
                                color = colors.text3,
                                fontSize = 9.sp,
                                lineHeight = 9.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                            )
                        }
                    }
                    Text(
                        text = hint.label,
                        color = colors.text3,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun stormTopSystemBarInsets(): WindowInsets =
    WindowInsets.statusBarsIgnoringVisibility
        .union(WindowInsets.statusBars)
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Top))

@Composable
fun stormBottomSystemBarInsets(): WindowInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout.only(WindowInsetsSides.Bottom))

@Composable
fun stormHorizontalSafeInsets(): WindowInsets =
    WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)

@Composable
fun stormAllSystemBarsInsets(): WindowInsets =
    stormTopSystemBarInsets()
        .union(stormBottomSystemBarInsets())
        .union(stormHorizontalSafeInsets())

fun Modifier.stormTopSystemBarPadding(): Modifier = composed {
    this.windowInsetsPadding(stormTopSystemBarInsets())
}

fun Modifier.stormBottomSystemBarPadding(): Modifier = composed {
    this.windowInsetsPadding(stormBottomSystemBarInsets())
}

fun Modifier.stormHorizontalSafePadding(): Modifier = composed {
    this.windowInsetsPadding(stormHorizontalSafeInsets())
}

fun Modifier.stormAllSystemBarsPadding(): Modifier = composed {
    this.windowInsetsPadding(stormAllSystemBarsInsets())
}

val StormBackButtonSize: Dp = 42.dp
val StormBackButtonLandscapeSize: Dp = 38.dp
val StormBackButtonIconSize: Dp = 19.dp
val StormBackButtonTopPadding: Dp = 6.dp
val StormBackButtonBottomPadding: Dp = 6.dp
val StormModalBackBarReservedHeight: Dp = StormBackButtonSize + StormBackButtonBottomPadding + 8.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StormDialogImmersiveEffect(onBack: (() -> Unit)? = null) {
    StormDialogGamepadInputEffect(onBack = onBack)
    val view = LocalView.current
    val context = LocalContext.current
    val dialogWindow = (view.parent as? DialogWindowProvider)?.window
    val hostActivity = remember(context) { context.findComponentActivity() }
    val applyNow = {
        if (dialogWindow != null) {
            AppThemeManager.applyDialogImmersiveFullscreen(dialogWindow)
        } else {
            AppThemeManager.applyViewImmersiveFullscreen(view)
        }
    }

    SideEffect { applyNow() }

    val imeVisible = WindowInsets.isImeVisible
    LaunchedEffect(imeVisible, dialogWindow, view) {
        if (!imeVisible) {
            applyNow()
            (dialogWindow?.decorView ?: view).post { applyNow() }
        }
    }

    DisposableEffect(view, dialogWindow, hostActivity) {
        val decor = dialogWindow?.decorView ?: view
        val runnable = Runnable { applyNow() }
        val focusListener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
            if (hasFocus) {
                runnable.run()
                decor.post(runnable)
            }
        }
        runnable.run()
        decor.post(runnable)
        decor.postDelayed(runnable, 50L)
        decor.postDelayed(runnable, 180L)
        decor.viewTreeObserver.addOnWindowFocusChangeListener(focusListener)
        onDispose {
            decor.removeCallbacks(runnable)
            if (decor.viewTreeObserver.isAlive) {
                decor.viewTreeObserver.removeOnWindowFocusChangeListener(focusListener)
            }
            hostActivity?.let { activity ->
                AppThemeManager.applyImmersiveFullscreen(activity)
                activity.window?.decorView?.post {
                    AppThemeManager.applyImmersiveFullscreen(activity)
                }
            }
        }
    }
}

@Composable
fun StormPopupImmersiveEffect() {
    val view = LocalView.current
    val context = LocalContext.current
    val hostActivity = remember(context) { context.findComponentActivity() }

    SideEffect { AppThemeManager.applyViewImmersiveFullscreen(view) }

    DisposableEffect(view, hostActivity) {
        val runnable = Runnable { AppThemeManager.applyViewImmersiveFullscreen(view) }
        runnable.run()
        view.post(runnable)
        onDispose {
            view.removeCallbacks(runnable)
            hostActivity?.let { activity ->
                AppThemeManager.applyImmersiveFullscreen(activity)
                activity.window?.decorView?.post {
                    AppThemeManager.applyImmersiveFullscreen(activity)
                }
            }
        }
    }
}

@Composable
fun UnifiedBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp? = null,
    iconSize: Dp = StormBackButtonIconSize,
) {
    val colors = watermelon
    val cfg = LocalConfiguration.current
    val resolvedSize = size ?: if (cfg.screenWidthDp > cfg.screenHeightDp) StormBackButtonLandscapeSize else StormBackButtonSize
    val resolvedIconSize = if (cfg.screenWidthDp > cfg.screenHeightDp) 18.dp else iconSize
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(resolvedSize)
            .clip(CircleShape)
            .background(colors.surface2)
            .border(1.5.dp, colors.green, CircleShape)
            .stormTvFocusRing(interactionSource, shape = CircleShape)
            .bouncingClickable(interactionSource = interactionSource, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.back),
            tint = colors.text,
            modifier = Modifier.size(resolvedIconSize),
        )
    }
}

@Composable
fun StormBottomBackBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = watermelon.bg,
    showDivider: Boolean = false,
    applyNavigationBarPadding: Boolean = true,
    size: Dp? = null,
    iconSize: Dp = StormBackButtonIconSize,
) {
    Column(modifier = modifier.fillMaxWidth().background(backgroundColor)) {
        if (showDivider) {
            WatermelonRowSeparator()
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .stormHorizontalSafePadding()
                .let { if (applyNavigationBarPadding) it.stormBottomSystemBarPadding() else it }
                .padding(top = StormBackButtonTopPadding, bottom = StormBackButtonBottomPadding),
            contentAlignment = Alignment.Center,
        ) {
            UnifiedBackButton(onClick = onBack, size = size, iconSize = iconSize)
        }
    }
}

@Composable
fun StormModalDialog(
    onDismissRequest: () -> Unit,
    showBottomBackButton: Boolean = true,
    maxWidth: Dp = 560.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = watermelon
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        StormDialogImmersiveEffect()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (colors.isDark) 0.72f else 0.54f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest,
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .stormTopSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = if (showBottomBackButton) StormModalBackBarReservedHeight else StormBackButtonBottomPadding,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = maxWidth)
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    contentAlignment = Alignment.Center,
                    content = content,
                )
            }
            if (showBottomBackButton) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .stormHorizontalSafePadding()
                        .padding(bottom = StormBackButtonBottomPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    UnifiedBackButton(onClick = onDismissRequest)
                }
            }
        }
    }
}

fun Modifier.bouncingClickable(
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    hapticType: HapticFeedbackType = HapticFeedbackType.TextHandleMove,
    onClick: () -> Unit,
): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val currentInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val isPressed by currentInteractionSource.collectIsPressedAsState()
    val isFocused by currentInteractionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else if (isFocused) 1.02f else 1f,
        animationSpec = spring(
            stiffness = Spring.StiffnessMedium,
            dampingRatio = Spring.DampingRatioMediumBouncy,
        ),
        label = "bouncing_scale",
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = currentInteractionSource,
            indication = null,
            enabled = enabled,
            onClick = {
                haptic.performHapticFeedback(hapticType)
                onClick()
            },
        )
}

data class StormChoiceOption(
    val title: String,
    val subtitle: String? = null,
    val enabled: Boolean = true,
    val swatchColor: Color? = null,
)

@Composable
fun StormPreferenceCardRow(
    title: String,
    summary: String? = null,
    valuePill: String? = null,
    leadingIcon: ImageVector? = null,
    accentBorder: Color? = null,
    enabled: Boolean = true,
    showChevron: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = watermelon
    val borderCol = accentBorder ?: colors.line
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .alpha(if (enabled) 1f else 0.48f)
            .clip(RoundedCornerShape(13.dp))
            .background(colors.surface2)
            .border(1.dp, borderCol, RoundedCornerShape(13.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        if (leadingIcon != null) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.surface3)
                    .border(1.dp, colors.line, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (!summary.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary,
                    color = colors.text2,
                    fontSize = 12.5.sp,
                )
            }
        }
        if (!valuePill.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = valuePill,
                    color = colors.green,
                    fontFamily = WatermelonMono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (showChevron) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = colors.text2,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun StormSettingsChoiceDialog(
    title: String,
    subtitle: String? = null,
    icon: ImageVector = Icons.Filled.Tune,
    options: List<StormChoiceOption>,
    selectedIndex: Int,
    dismissOnSelect: Boolean = true,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = title,
        subtitle = subtitle,
        icon = icon,
        maxWidth = 760.dp,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEachIndexed { idx, opt ->
                val selected = idx == selectedIndex
                val shape = RoundedCornerShape(12.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .alpha(if (opt.enabled) 1f else 0.45f)
                        .clip(shape)
                        .background(if (selected) colors.greenDim else colors.surface2)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) colors.green.copy(alpha = 0.75f) else colors.line,
                            shape = shape,
                        )
                        .clickable(enabled = opt.enabled) {
                            onSelect(idx)
                            if (dismissOnSelect) onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    if (opt.swatchColor != null) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(opt.swatchColor)
                                .border(1.dp, colors.line, CircleShape),
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = opt.title,
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            softWrap = true,
                        )
                        if (!opt.subtitle.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = opt.subtitle,
                                color = colors.text2,
                                fontSize = 11.5.sp,
                            )
                        }
                    }
                    if (selected) {
                        Spacer(Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StormDsSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.green.copy(alpha = 0.45f) else colors.switchOff,
        animationSpec = tween(180),
        label = "ds_switch_track",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) colors.green else colors.text3,
        animationSpec = tween(180),
        label = "ds_switch_thumb",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 0.dp,
        animationSpec = tween(180),
        label = "ds_switch_offset",
    )
    Box(
        modifier = modifier
            .size(width = 44.dp, height = 22.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .let { base ->
                if (onCheckedChange != null && enabled) {
                    base.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onCheckedChange(!checked) }
                } else {
                    base
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(trackColor),
        )
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}

@Composable
fun StormDsPreferenceCategory(
    title: String,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Text(
        text = title.uppercase(),
        color = colors.green,
        fontFamily = SpaceGrotesk,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.0.sp,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Suppress("DEPRECATION")
@Composable
fun settingsCategoryAccent(icon: ImageVector): Color = when (icon) {
    Icons.Filled.Memory -> Color(0xFF3B82F6)
    Icons.Filled.Videocam, Icons.Filled.AspectRatio, Icons.Filled.Tv -> Color(0xFF06B6D4)
    Icons.Filled.GraphicEq, Icons.AutoMirrored.Filled.VolumeUp, Icons.Filled.VolumeUp -> Color(0xFFA855F7)
    Icons.Filled.Gamepad, Icons.Filled.SportsEsports -> Color(0xFF10B981)
    Icons.Filled.EmojiEvents -> Color(0xFFF59E0B)
    Icons.Filled.Cable, Icons.Filled.Wifi, Icons.Filled.Public, Icons.Filled.Groups, Icons.Rounded.Groups -> Color(0xFF6366F1)
    Icons.Filled.Folder -> Color(0xFFF97316)
    Icons.Filled.Description, Icons.Filled.Save -> Color(0xFF14B8A6)
    Icons.Filled.Settings, Icons.Filled.Palette -> Color(0xFFEC4899)
    Icons.Filled.Info -> Color(0xFF38BDF8)
    else -> watermelon.green
}

@Composable
fun StormSettingsIconBadge(
    icon: ImageVector,
    accent: Color = settingsCategoryAccent(icon),
    size: Dp = 38.dp,
    iconSize: Dp = 20.dp,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        accent.copy(alpha = 0.28f),
                        accent.copy(alpha = 0.14f),
                    ),
                ),
            )
            .border(1.dp, accent.copy(alpha = 0.55f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = lerp(accent, Color.White, 0.22f),
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun StormDsPreferenceCard(
    title: String,
    summary: String? = null,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    enabled: Boolean = true,
    horizontalPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    hintText: String? = null,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(13.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val bgColor = if (isFocused || isPressed) colors.surface3 else colors.surface2
    val borderWidth = if (isFocused) 2.dp else 1.dp
    val borderColor = if (isFocused) colors.green else colors.line
    val contentAlpha = if (enabled) 1f else 0.38f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .clip(shape)
                .background(bgColor)
                .border(borderWidth, borderColor, shape)
                .let { base ->
                    if (onClick != null) {
                        base.clickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            enabled = enabled,
                            onClick = onClick,
                        )
                    } else {
                        base
                    }
                }
                .padding(start = 15.dp, end = 12.dp, top = 11.dp, bottom = 11.dp)
                .alpha(contentAlpha),
        ) {
            if (icon != null) {
                StormSettingsIconBadge(
                    icon = icon,
                    accent = iconTint ?: settingsCategoryAccent(icon),
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!summary.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = summary,
                        color = colors.text2,
                        fontFamily = Manrope,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            if (!hintText.isNullOrBlank()) {
                Spacer(Modifier.width(8.dp))
                StormHintTrigger(title = title, hint = hintText)
            }
            if (trailing != null) {
                Spacer(Modifier.width(10.dp))
                trailing()
            }
        }
    }
}

@Composable
fun StormDsSwitchPreferenceCard(
    title: String,
    summary: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    horizontalPadding: Dp = 16.dp,
    hintText: String? = null,
) {
    StormDsPreferenceCard(
        title = title,
        summary = summary,
        icon = icon,
        enabled = enabled,
        horizontalPadding = horizontalPadding,
        onClick = { onCheckedChange(!checked) },
        hintText = hintText,
        trailing = {
            StormDsSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
            )
        },
    )
}

@Composable
fun StormDsSeekBarPreferenceCard(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChangeFinished: (Float) -> Unit,
    formatValue: (Float) -> String = { it.toInt().toString() },
    steps: Int = 0,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    horizontalPadding: Dp = 16.dp,
    summary: String? = null,
    hintText: String? = null,
) {
    val colors = watermelon
    var showDialog by remember { mutableStateOf(false) }
    var inlineSliderValue by remember(value) {
        mutableFloatStateOf(value.coerceIn(valueRange.start, valueRange.endInclusive))
    }
    val shape = RoundedCornerShape(13.dp)
    val contentAlpha = if (enabled) 1f else 0.38f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 4.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface2)
                .border(1.dp, colors.line, shape)
                .padding(start = 15.dp, end = 12.dp, top = 11.dp, bottom = 9.dp)
                .alpha(contentAlpha),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = enabled) { showDialog = true },
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.green,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = colors.text,
                        fontFamily = Manrope,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (!summary.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = summary,
                            color = colors.text2,
                            fontFamily = Manrope,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                if (!hintText.isNullOrBlank()) {
                    Spacer(Modifier.width(8.dp))
                    StormHintTrigger(title = title, hint = hintText)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
            ) {
                Slider(
                    value = inlineSliderValue,
                    onValueChange = { inlineSliderValue = it },
                    onValueChangeFinished = {
                        if (enabled) onValueChangeFinished(inlineSliderValue)
                    },
                    valueRange = valueRange,
                    steps = steps,
                    enabled = enabled,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.green,
                        activeTrackColor = colors.green,
                        inactiveTrackColor = colors.switchOff,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = formatValue(inlineSliderValue),
                    color = colors.text2,
                    fontFamily = WatermelonMono,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        }
    }

    if (showDialog) {
        var sliderValue by remember(value) {
            mutableFloatStateOf(value.coerceIn(valueRange.start, valueRange.endInclusive))
        }
        val onAccentColor = if (colors.green.luminance() > 0.5f) Color(0xFF0A0A0F) else Color.White
        StormDsDialogScaffold(
            onDismiss = { showDialog = false },
            title = title,
            subtitle = valueText,
            icon = icon ?: Icons.Filled.Tune,
            maxWidth = 400.dp,
            fillHeight = false,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1f)
                val stepDelta = if (steps > 0) span / (steps + 1).toFloat() else (span / 20f).coerceAtLeast(1f)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                            .clickable {
                                sliderValue = (sliderValue - stepDelta).coerceIn(valueRange.start, valueRange.endInclusive)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "-",
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = formatValue(sliderValue),
                        color = colors.green,
                        fontFamily = SpaceGrotesk,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(min = 84.dp),
                    )
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                            .clickable {
                                sliderValue = (sliderValue + stepDelta).coerceIn(valueRange.start, valueRange.endInclusive)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "+",
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Slider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    valueRange = valueRange,
                    steps = steps,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.green,
                        activeTrackColor = colors.green,
                        inactiveTrackColor = colors.line,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.green)
                        .clickable {
                            inlineSliderValue = sliderValue
                            onValueChangeFinished(sliderValue)
                            showDialog = false
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.ok),
                        color = onAccentColor,
                        fontFamily = SpaceGrotesk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
fun StormDsDialogScaffold(
    onDismiss: () -> Unit,
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    maxWidth: Dp = 760.dp,
    maxHeightFraction: Float = 0.85f,
    fillHeight: Boolean = true,
    showBottomBackButton: Boolean = true,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = watermelon
    val cfg = LocalConfiguration.current
    val screenHeightDp = cfg.screenHeightDp
    val isLandscape = cfg.screenWidthDp > cfg.screenHeightDp
    val effectiveFillHeight = fillHeight || isLandscape
    val effectiveMaxHeightFrac = if (isLandscape) 1.0f else maxHeightFraction
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        StormDialogImmersiveEffect()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (colors.isDark) 0.82f else 0.65f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = if (effectiveFillHeight) Alignment.BottomCenter else Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = if (isLandscape) 980.dp else maxWidth)
                    .fillMaxWidth()
                    .let { if (isLandscape) it.fillMaxHeight() else it }
                    .navigationBarsPadding()
                    .stormTopSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(bottom = 6.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                val cardHeightModifier = if (effectiveFillHeight) {
                    Modifier.fillMaxHeight(effectiveMaxHeightFrac)
                } else {
                    Modifier.heightIn(max = (screenHeightDp * effectiveMaxHeightFrac).dp)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = effectiveFillHeight)
                        .then(cardHeightModifier)
                        .padding(
                            start = if (isLandscape) 8.dp else 14.dp,
                            end = if (isLandscape) 8.dp else 14.dp,
                            top = if (isLandscape) 4.dp else 14.dp,
                            bottom = 6.dp,
                        )
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.surface)
                        .border(1.2.dp, colors.line, RoundedCornerShape(20.dp)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surface2)
                                    .border(1.dp, colors.line, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = icon ?: Icons.Filled.Tune,
                                    contentDescription = null,
                                    tint = iconTint ?: colors.green,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    color = colors.text,
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 16.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    softWrap = true,
                                )
                                if (!subtitle.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = subtitle,
                                        color = colors.text2,
                                        fontFamily = SpaceGrotesk,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        softWrap = true,
                                    )
                                }
                            }
                            if (headerAction != null) {
                                Spacer(Modifier.width(8.dp))
                                headerAction()
                            }
                        }

                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(colors.line),
                        )

                        content()
                    }
                }

                if (showBottomBackButton) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        UnifiedBackButton(onClick = onDismiss)
                    }
                }
            }
        }
    }
}

@Composable
fun StormDsCompactConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    title: String,
    message: String,
    subtitle: String? = null,
    icon: ImageVector = Icons.Filled.Tune,
    iconTint: Color? = null,
    cancelLabel: String = stringResource(R.string.cancel),
    confirmLabel: String = stringResource(R.string.confirm),
    confirmColor: Color? = null,
    confirmTextColor: Color = Color.White,
    maxWidth: Dp = 350.dp,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val colors = watermelon
    val accentTint = iconTint ?: colors.red
    val confirmBg = confirmColor ?: colors.red
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        StormDialogImmersiveEffect()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (colors.isDark) 0.68f else 0.55f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(max = maxWidth)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.line, RoundedCornerShape(20.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 16.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentTint,
                    modifier = Modifier.size(34.dp),
                )
                Text(
                    text = title,
                    color = colors.text,
                    fontFamily = Manrope,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 10.dp),
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = colors.text2,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Text(
                    text = message,
                    color = colors.text3,
                    fontFamily = Manrope,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp),
                )
                if (extraContent != null) {
                    Spacer(Modifier.height(10.dp))
                    extraContent()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = cancelLabel,
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(confirmBg)
                            .clickable(onClick = onConfirm),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = confirmLabel,
                            color = confirmTextColor,
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StormHintTrigger(
    title: String,
    hint: String,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    var showHint by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .stormTvFocusRing(interactionSource, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
            ) { showHint = true },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Info,
            contentDescription = title,
            tint = colors.text2,
            modifier = Modifier.size(18.dp),
        )
    }
    if (showHint) {
        StormModalDialog(
            onDismissRequest = { showHint = false },
            showBottomBackButton = true,
            maxWidth = 420.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface2, RoundedCornerShape(16.dp))
                    .border(1.dp, colors.line, RoundedCornerShape(16.dp))
                    .padding(20.dp),
            ) {
                Text(
                    text = title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = hint,
                    color = colors.text2,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = { showHint = false }) {
                        Text(
                            text = stringResource(R.string.ok),
                            color = colors.green,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

fun platformIconRes(system: ConsoleSystem?): Int = when (system) {
    null -> R.drawable.ic_plat_all
    ConsoleSystem.WII_U -> R.drawable.ic_plat_wiiu
    ConsoleSystem.WII_U_ESHOP -> R.drawable.ic_plat_wiiu_shop
    ConsoleSystem.WII_U_HOMEBREW -> R.drawable.ic_plat_wiiu_homebrew
}

data class StormDropdownItem<T>(
    val value: T,
    val label: String,
    val iconRes: Int = 0,
    val badge: String? = null,
    val iconVector: ImageVector? = null,
)

@Composable
fun <T> StormIconDropdown(
    items: List<StormDropdownItem<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    iconOnlyTrigger: Boolean = false,
) {
    val colors = watermelon
    var expanded by remember { mutableStateOf(false) }
    val selectedItem = items.firstOrNull { it.value == selectedValue } ?: items.firstOrNull() ?: return

    Box(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (iconOnlyTrigger) Arrangement.Center else Arrangement.Start,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 36.dp else 42.dp)
                .clip(RoundedCornerShape(if (compact) 10.dp else 12.dp))
                .background(colors.surface2)
                .border(1.dp, if (expanded) colors.green else colors.line, RoundedCornerShape(if (compact) 10.dp else 12.dp))
                .clickable { expanded = true }
                .padding(horizontal = if (iconOnlyTrigger) 8.dp else 10.dp),
        ) {
            if (selectedItem.iconVector != null) {
                Icon(
                    imageVector = selectedItem.iconVector,
                    contentDescription = if (iconOnlyTrigger) selectedItem.label else null,
                    tint = colors.green,
                    modifier = Modifier.size(if (iconOnlyTrigger) 20.dp else if (compact) 18.dp else 22.dp),
                )
            } else {
                Image(
                    painter = painterResource(id = selectedItem.iconRes),
                    contentDescription = if (iconOnlyTrigger) selectedItem.label else null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(if (iconOnlyTrigger) 24.dp else if (compact) 20.dp else 24.dp),
                )
            }
            if (iconOnlyTrigger) {
                Spacer(Modifier.width(4.dp))
            } else {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = selectedItem.label,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = if (compact) 11.5.sp else 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (!selectedItem.badge.isNullOrBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.greenDim)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = selectedItem.badge,
                            color = colors.green,
                            fontFamily = WatermelonMono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
            }
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = colors.green,
                modifier = Modifier.size(if (iconOnlyTrigger) 16.dp else 20.dp),
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(colors.surface)
                .widthIn(min = 220.dp, max = 360.dp),
        ) {
            StormPopupImmersiveEffect()
            items.forEach { item ->
                val isSel = item.value == selectedValue
                DropdownMenuItem(
                    onClick = {
                        expanded = false
                        onSelect(item.value)
                    },
                    modifier = Modifier.background(if (isSel) colors.greenDim else colors.surface),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (item.iconVector != null) {
                            Icon(
                                imageVector = item.iconVector,
                                contentDescription = null,
                                tint = if (isSel) colors.green else colors.text2,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Image(
                                painter = painterResource(id = item.iconRes),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = item.label,
                            color = if (isSel) colors.green else colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.5.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (!item.badge.isNullOrBlank()) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = item.badge,
                                color = colors.text2,
                                fontFamily = WatermelonMono,
                                fontSize = 10.5.sp,
                            )
                        }
                        if (isSel) {
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StormPlatformDropdown(
    selectedSystem: ConsoleSystem,
    onSelectSystem: (ConsoleSystem) -> Unit,
    modifier: Modifier = Modifier,
    systems: List<ConsoleSystem> = ConsoleSystem.entries,
    compact: Boolean = false,
) {
    val items = remember(systems) {
        systems.map { sys ->
            StormDropdownItem(
                value = sys,
                label = sys.label,
                iconRes = platformIconRes(sys),
            )
        }
    }
    StormIconDropdown(
        items = items,
        selectedValue = selectedSystem,
        onSelect = onSelectSystem,
        modifier = modifier,
        compact = compact,
    )
}

val STORM_REWIND_SPEED_OPTIONS = listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f)

fun formatRewindSpeedLabel(speed: Float): String = when {
    speed <= 0.75f -> "0.5x"
    speed <= 1.5f -> "1x"
    speed <= 2.5f -> "2x"
    speed <= 3.5f -> "3x"
    else -> "4x"
}
