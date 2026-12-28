package com.stormwiiu.emulator.ui.emulator.skin

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import com.stormwiiu.emulator.R
import com.stormwiiu.emulator.StormWiiUApplication
import com.stormwiiu.emulator.model.ConsoleSystem
import com.stormwiiu.emulator.model.ScreenRectConfig
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

enum class WiiUSkinId(
    val key: String,
    val system: ConsoleSystem?,
    @StringRes val labelRes: Int,
) {
    NONE("none", null, R.string.skin_none),

    // ==================== 1. NINTENDO WII U (10 models) ====================
    WIIU_DELUXE_BLACK("wiiu_deluxe_black", ConsoleSystem.WII_U, R.string.skin_wiiu_deluxe_black),
    WIIU_BASIC_WHITE("wiiu_basic_white", ConsoleSystem.WII_U, R.string.skin_wiiu_basic_white),
    WIIU_WIND_WAKER("wiiu_wind_waker", ConsoleSystem.WII_U, R.string.skin_wiiu_wind_waker),
    WIIU_XENOBLADE_X("wiiu_xenoblade_x", ConsoleSystem.WII_U, R.string.skin_wiiu_xenoblade_x),
    WIIU_MARIO_MAKER("wiiu_mario_maker", ConsoleSystem.WII_U, R.string.skin_wiiu_mario_maker),
    WIIU_SPLATOON_NEON("wiiu_splatoon_neon", ConsoleSystem.WII_U, R.string.skin_wiiu_splatoon_neon),
    WIIU_GOLD_EDITION("wiiu_gold_edition", ConsoleSystem.WII_U, R.string.skin_wiiu_gold_edition),
    WIIU_TRANSPARENT_CRYSTAL("wiiu_transparent_crystal", ConsoleSystem.WII_U, R.string.skin_wiiu_transparent_crystal),
    WIIU_STORM_AURORA("wiiu_storm_aurora", ConsoleSystem.WII_U, R.string.skin_wiiu_storm_aurora),
    WIIU_STORM_STYLE("wiiu_storm_style", ConsoleSystem.WII_U, R.string.skin_wiiu_storm_style),

    // ==================== 2. NINTENDO WII U ESHOP (10 models) ====================
    ESHOP_CLASSIC_BLUE("wiiu_eshop_blue", ConsoleSystem.WII_U_ESHOP, R.string.skin_eshop_classic_blue),
    ESHOP_DELUXE_BLACK("wiiu_eshop_black", ConsoleSystem.WII_U_ESHOP, R.string.skin_eshop_deluxe_black),
    ESHOP_PURE_WHITE("wiiu_eshop_white", ConsoleSystem.WII_U_ESHOP, R.string.skin_eshop_pure_white),
    ESHOP_MINT_CYAN("wiiu_eshop_mint", ConsoleSystem.WII_U_ESHOP, R.string.skin_eshop_mint_cyan),
    ESHOP_INDIGO_ARCADE("wiiu_eshop_indigo", ConsoleSystem.WII_U_ESHOP, R.string.skin_eshop_indigo_arcade),
    ESHOP_EMERALD_GLASS("wiiu_eshop_emerald", ConsoleSystem.WII_U_ESHOP, R.string.skin_eshop_emerald_glass),
    ESHOP_GOLD_EDITION("wiiu_eshop_gold", ConsoleSystem.WII_U_ESHOP, R.string.skin_eshop_gold_edition),
    ESHOP_TRANSPARENT_CRYSTAL("wiiu_eshop_crystal", ConsoleSystem.WII_U_ESHOP, R.string.skin_eshop_transparent_crystal),
    ESHOP_STORM_AURORA("wiiu_eshop_aurora", ConsoleSystem.WII_U_ESHOP, R.string.skin_eshop_storm_aurora),
    ESHOP_STORM_STYLE("wiiu_eshop_style", ConsoleSystem.WII_U_ESHOP, R.string.skin_eshop_storm_style),

    // ==================== 3. NINTENDO WII U HOMEBREW (10 models) ====================
    HOMEBREW_AROMA_CYAN("wiiu_aroma_cyan", ConsoleSystem.WII_U_HOMEBREW, R.string.skin_hb_aroma_cyan),
    HOMEBREW_TIRAMISU_AMBER("wiiu_tiramisu_amber", ConsoleSystem.WII_U_HOMEBREW, R.string.skin_hb_tiramisu_amber),
    HOMEBREW_CAFFIINE_BLUE("wiiu_caffiine_blue", ConsoleSystem.WII_U_HOMEBREW, R.string.skin_hb_caffiine_blue),
    HOMEBREW_SYNTH_PURPLE("wiiu_synth_purple", ConsoleSystem.WII_U_HOMEBREW, R.string.skin_hb_synth_purple),
    HOMEBREW_INDIE_GREEN("wiiu_indie_green", ConsoleSystem.WII_U_HOMEBREW, R.string.skin_hb_indie_green),
    HOMEBREW_CARBON_PRO("wiiu_carbon_pro", ConsoleSystem.WII_U_HOMEBREW, R.string.skin_hb_carbon_pro),
    HOMEBREW_GOLD_EDITION("wiiu_hb_gold", ConsoleSystem.WII_U_HOMEBREW, R.string.skin_hb_gold_edition),
    HOMEBREW_TRANSPARENT_CRYSTAL("wiiu_hb_crystal", ConsoleSystem.WII_U_HOMEBREW, R.string.skin_hb_transparent_crystal),
    HOMEBREW_STORM_AURORA("wiiu_hb_aurora", ConsoleSystem.WII_U_HOMEBREW, R.string.skin_hb_storm_aurora),
    HOMEBREW_STORM_STYLE("wiiu_hb_style", ConsoleSystem.WII_U_HOMEBREW, R.string.skin_hb_storm_style);

    fun localizedLabel(@Suppress("UNUSED_PARAMETER") context: Context): String =
        StormWiiUApplication.appString(labelRes)

    @Composable
    fun localizedLabel(): String = stringResource(labelRes)

    companion object {
        fun forSystem(system: ConsoleSystem): List<WiiUSkinId> =
            entries.filter { it.system == system } + listOf(NONE)

        fun fromKey(key: String?, system: ConsoleSystem): WiiUSkinId {
            val found = entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
            if (found == NONE) return NONE
            if (found != null && found.system == system) return found
            return entries.first { it.system == system }
        }
    }
}

private enum class HardwareShellForm {
    WIIU_DELUXE,
    ESHOP_DECK,
    HOMEBREW_DEVKIT,
    AURORA,
}

private data class SkinColors(
    val bodyTop: Color,
    val bodyBottom: Color,
    val bezelOuter: Color,
    val bezelInner: Color,
    val accent: Color,
    val secondaryTrim: Color,
    val brandText: Color,
    val powerLed: Color,
    val form: HardwareShellForm,
    val translucent: Boolean = false,
    val metallic: Boolean = false,
    val title: String,
)

private fun resolvePalette(id: WiiUSkinId): SkinColors = when (id) {
    // 1. NINTENDO WII U
    WiiUSkinId.WIIU_DELUXE_BLACK -> SkinColors(Color(0xFF1A1E28), Color(0xFF0B0E14), Color(0xFF009AC7), Color(0xFF0D1118), Color(0xFF009AC7), Color(0xFF38BDF8), Color(0xFFF1F5F9), Color(0xFF009AC7), HardwareShellForm.WIIU_DELUXE, false, false, "NINTENDO WII U DELUXE")
    WiiUSkinId.WIIU_BASIC_WHITE -> SkinColors(Color(0xFFF1F5F9), Color(0xFFCBD5E1), Color(0xFF94A3B8), Color(0xFF1E293B), Color(0xFF009AC7), Color(0xFF0284C7), Color(0xFF0F172A), Color(0xFF009AC7), HardwareShellForm.WIIU_DELUXE, false, false, "NINTENDO WII U BASIC")
    WiiUSkinId.WIIU_WIND_WAKER -> SkinColors(Color(0xFF141822), Color(0xFF090C12), Color(0xFFD4AF37), Color(0xFF12141B), Color(0xFFFACC15), Color(0xFFB45309), Color(0xFFFEF3C7), Color(0xFF22C55E), HardwareShellForm.WIIU_DELUXE, false, true, "WII U WIND WAKER EDITION")
    WiiUSkinId.WIIU_XENOBLADE_X -> SkinColors(Color(0xFF1E2430), Color(0xFF0C1018), Color(0xFF38BDF8), Color(0xFF0E131D), Color(0xFF38BDF8), Color(0xFFEF4444), Color(0xFFE0F2FE), Color(0xFF38BDF8), HardwareShellForm.WIIU_DELUXE, false, true, "WII U XENOBLADE CHRONICLES X")
    WiiUSkinId.WIIU_MARIO_MAKER -> SkinColors(Color(0xFFFACC15), Color(0xFFCA8A04), Color(0xFFDC2626), Color(0xFF1E1B18), Color(0xFFEF4444), Color(0xFF2563EB), Color(0xFFFEF9C3), Color(0xFFEF4444), HardwareShellForm.WIIU_DELUXE, false, false, "WII U SUPER MARIO MAKER")
    WiiUSkinId.WIIU_SPLATOON_NEON -> SkinColors(Color(0xFF18181B), Color(0xFF09090B), Color(0xFFEC4899), Color(0xFF0D0B14), Color(0xFF22C55E), Color(0xFFEC4899), Color(0xFFFDF2F8), Color(0xFF22C55E), HardwareShellForm.WIIU_DELUXE, false, false, "WII U SPLATOON EDITION")
    WiiUSkinId.WIIU_GOLD_EDITION -> SkinColors(Color(0xFFF6D365), Color(0xFFB48119), Color(0xFFD97706), Color(0xFF231D0F), Color(0xFFFEF08A), Color(0xFFB45309), Color(0xFFFEF9C3), Color(0xFF22C55E), HardwareShellForm.WIIU_DELUXE, false, true, "WII U GOLD EDITION")
    WiiUSkinId.WIIU_TRANSPARENT_CRYSTAL -> SkinColors(Color(0xFF67E8F9), Color(0xFF0891B2), Color(0xFF38BDF8), Color(0xFF082026), Color(0xFFA5F3FC), Color(0xFF0284C7), Color(0xFFE0F2FE), Color(0xFF38BDF8), HardwareShellForm.WIIU_DELUXE, true, false, "WII U CRYSTAL EDITION")
    WiiUSkinId.WIIU_STORM_AURORA -> SkinColors(Color(0xFF0E1526), Color(0xFF050810), Color(0xFF00E5FF), Color(0xFF070A12), Color(0xFF00E5FF), Color(0xFF22C55E), Color(0xFFE0F2FE), Color(0xFF00E5FF), HardwareShellForm.AURORA, false, false, "STORM WII U AURORA")
    WiiUSkinId.WIIU_STORM_STYLE -> SkinColors(Color(0xFF18102C), Color(0xFF090612), Color(0xFFA855F7), Color(0xFF0B0714), Color(0xFFEC4899), Color(0xFF009AC7), Color(0xFFFDF4FF), Color(0xFFEC4899), HardwareShellForm.AURORA, false, false, "STORM STYLE WII U")

    // 2. WII U ESHOP
    WiiUSkinId.ESHOP_CLASSIC_BLUE -> SkinColors(Color(0xFF0C4A6E), Color(0xFF082F49), Color(0xFF38BDF8), Color(0xFF091826), Color(0xFF38BDF8), Color(0xFF0EA5E9), Color(0xFFF0F9FF), Color(0xFF38BDF8), HardwareShellForm.ESHOP_DECK, false, false, "WII U ESHOP CLASSIC BLUE")
    WiiUSkinId.ESHOP_DELUXE_BLACK -> SkinColors(Color(0xFF1E293B), Color(0xFF0F172A), Color(0xFF38BDF8), Color(0xFF090D16), Color(0xFF0EA5E9), Color(0xFF334155), Color(0xFFF8FAFC), Color(0xFF38BDF8), HardwareShellForm.ESHOP_DECK, false, false, "WII U ESHOP BLACK")
    WiiUSkinId.ESHOP_PURE_WHITE -> SkinColors(Color(0xFFF8FAFC), Color(0xFFCBD5E1), Color(0xFF38BDF8), Color(0xFF1E293B), Color(0xFF0284C7), Color(0xFF94A3B8), Color(0xFF0F172A), Color(0xFF0EA5E9), HardwareShellForm.ESHOP_DECK, false, false, "WII U ESHOP PURE WHITE")
    WiiUSkinId.ESHOP_MINT_CYAN -> SkinColors(Color(0xFF0F766E), Color(0xFF042F2E), Color(0xFF2DD4BF), Color(0xFF071E1C), Color(0xFF5EEAD4), Color(0xFF14B8A6), Color(0xFFF0FDFA), Color(0xFF2DD4BF), HardwareShellForm.ESHOP_DECK, false, false, "WII U ESHOP MINT")
    WiiUSkinId.ESHOP_INDIGO_ARCADE -> SkinColors(Color(0xFF312E81), Color(0xFF1E1B4B), Color(0xFF818CF8), Color(0xFF0E0D24), Color(0xFFA5B4FC), Color(0xFF4F46E5), Color(0xFFEEF2FF), Color(0xFF818CF8), HardwareShellForm.ESHOP_DECK, false, false, "WII U ESHOP INDIGO")
    WiiUSkinId.ESHOP_EMERALD_GLASS -> SkinColors(Color(0xFF065F46), Color(0xFF022C22), Color(0xFF34D399), Color(0xFF062018), Color(0xFF6EE7B7), Color(0xFF10B981), Color(0xFFECFDF5), Color(0xFF34D399), HardwareShellForm.ESHOP_DECK, false, true, "WII U ESHOP EMERALD")
    WiiUSkinId.ESHOP_GOLD_EDITION -> SkinColors(Color(0xFFFACC15), Color(0xFFB45309), Color(0xFF78350F), Color(0xFF1F1607), Color(0xFFFEF08A), Color(0xFFD97706), Color(0xFFFEF9C3), Color(0xFF22C55E), HardwareShellForm.ESHOP_DECK, false, true, "WII U ESHOP GOLD")
    WiiUSkinId.ESHOP_TRANSPARENT_CRYSTAL -> SkinColors(Color(0xFF7DD3FC), Color(0xFF0284C7), Color(0xFF38BDF8), Color(0xFF0B1F2E), Color(0xFFBAE6FD), Color(0xFF0369A1), Color(0xFFF0F9FF), Color(0xFF38BDF8), HardwareShellForm.ESHOP_DECK, true, false, "WII U ESHOP CRYSTAL")
    WiiUSkinId.ESHOP_STORM_AURORA -> SkinColors(Color(0xFF0A1628), Color(0xFF040912), Color(0xFF00E5FF), Color(0xFF060E1A), Color(0xFF00E5FF), Color(0xFF38BDF8), Color(0xFFE0F2FE), Color(0xFF00E5FF), HardwareShellForm.AURORA, false, false, "STORM ESHOP AURORA")
    WiiUSkinId.ESHOP_STORM_STYLE -> SkinColors(Color(0xFF0D1422), Color(0xFF05080F), Color(0xFF38BDF8), Color(0xFF070B14), Color(0xFF38BDF8), Color(0xFFF59E0B), Color(0xFFF0F9FF), Color(0xFF38BDF8), HardwareShellForm.AURORA, false, false, "STORM STYLE ESHOP")

    // 3. WII U HOMEBREW
    WiiUSkinId.HOMEBREW_AROMA_CYAN -> SkinColors(Color(0xFF083344), Color(0xFF041C24), Color(0xFF22D3EE), Color(0xFF06161C), Color(0xFF67E8F9), Color(0xFF06B6D4), Color(0xFFECFEFF), Color(0xFF22D3EE), HardwareShellForm.HOMEBREW_DEVKIT, false, false, "WII U AROMA CYAN")
    WiiUSkinId.HOMEBREW_TIRAMISU_AMBER -> SkinColors(Color(0xFF451A03), Color(0xFF1C0A00), Color(0xFFF59E0B), Color(0xFF180D04), Color(0xFFFBBF24), Color(0xFFD97706), Color(0xFFFFFBEB), Color(0xFFF59E0B), HardwareShellForm.HOMEBREW_DEVKIT, false, false, "WII U TIRAMISU AMBER")
    WiiUSkinId.HOMEBREW_CAFFIINE_BLUE -> SkinColors(Color(0xFF1E3A8A), Color(0xFF0F172A), Color(0xFF38BDF8), Color(0xFF09101E), Color(0xFF7DD3FC), Color(0xFF0284C7), Color(0xFFF0F9FF), Color(0xFF38BDF8), HardwareShellForm.HOMEBREW_DEVKIT, false, false, "WII U DEV BLUE")
    WiiUSkinId.HOMEBREW_SYNTH_PURPLE -> SkinColors(Color(0xFF4C1D95), Color(0xFF2E1065), Color(0xFFA855F7), Color(0xFF16082E), Color(0xFFD8B4FE), Color(0xFF7E22CE), Color(0xFFFAF5FF), Color(0xFFA855F7), HardwareShellForm.HOMEBREW_DEVKIT, false, false, "WII U SYNTH PURPLE")
    WiiUSkinId.HOMEBREW_INDIE_GREEN -> SkinColors(Color(0xFF14532D), Color(0xFF052E16), Color(0xFF22C55E), Color(0xFF071A0E), Color(0xFF86EFAC), Color(0xFF16A34A), Color(0xFFF0FDF4), Color(0xFF22C55E), HardwareShellForm.HOMEBREW_DEVKIT, false, false, "WII U INDIE GREEN")
    WiiUSkinId.HOMEBREW_CARBON_PRO -> SkinColors(Color(0xFF27272A), Color(0xFF18181B), Color(0xFF52525B), Color(0xFF09090B), Color(0xFFA1A1AA), Color(0xFF3F3F46), Color(0xFFFAFAFA), Color(0xFF22C55E), HardwareShellForm.HOMEBREW_DEVKIT, false, true, "WII U CARBON DEV")
    WiiUSkinId.HOMEBREW_GOLD_EDITION -> SkinColors(Color(0xFFFACC15), Color(0xFFB45309), Color(0xFF78350F), Color(0xFF1D1305), Color(0xFFFEF08A), Color(0xFFD97706), Color(0xFFFEF9C3), Color(0xFF22C55E), HardwareShellForm.HOMEBREW_DEVKIT, false, true, "WII U HOMEBREW GOLD")
    WiiUSkinId.HOMEBREW_TRANSPARENT_CRYSTAL -> SkinColors(Color(0xFF6EE7B7), Color(0xFF059669), Color(0xFF34D399), Color(0xFF062018), Color(0xFFA7F3D0), Color(0xFF047857), Color(0xFFECFDF5), Color(0xFF34D399), HardwareShellForm.HOMEBREW_DEVKIT, true, false, "WII U HOMEBREW CRYSTAL")
    WiiUSkinId.HOMEBREW_STORM_AURORA -> SkinColors(Color(0xFF0A1D18), Color(0xFF040B09), Color(0xFF00E5FF), Color(0xFF06100E), Color(0xFF10B981), Color(0xFF00E5FF), Color(0xFFECFDF5), Color(0xFF00E5FF), HardwareShellForm.AURORA, false, false, "STORM HOMEBREW AURORA")
    WiiUSkinId.HOMEBREW_STORM_STYLE -> SkinColors(Color(0xFF121526), Color(0xFF060810), Color(0xFF22C55E), Color(0xFF090B14), Color(0xFF22C55E), Color(0xFFA855F7), Color(0xFFF0FDF4), Color(0xFF22C55E), HardwareShellForm.AURORA, false, false, "STORM STYLE HOMEBREW")

    WiiUSkinId.NONE -> SkinColors(Color.Black, Color.Black, Color.Black, Color.Black, Color.Black, Color.Black, Color.White, Color.Green, HardwareShellForm.WIIU_DELUXE, false, false, "")
}

data class DualGameViewportRects(
    val tvRect: Rect,
    val drcRect: Rect? = null,
)

fun computeDualGameViewportRects(
    containerW: Int,
    containerH: Int,
    nativeW: Int,
    nativeH: Int,
    skinId: WiiUSkinId,
    aspectMode: Int,
    displayMode: Int,
    drcSwapped: Boolean,
    customScreen: ScreenRectConfig? = null,
    safeLeftPx: Float = 0f,
    safeTopPx: Float = 0f,
    safeRightPx: Float = 0f,
    safeBottomPx: Float = 0f,
): DualGameViewportRects {
    if (displayMode != 2 && displayMode != 3) {
        val single = computeGameViewportRect(
            containerW = containerW,
            containerH = containerH,
            nativeW = nativeW,
            nativeH = nativeH,
            skinId = skinId,
            aspectMode = aspectMode,
            customScreen = customScreen,
            safeLeftPx = safeLeftPx,
            safeTopPx = safeTopPx,
            safeRightPx = safeRightPx,
            safeBottomPx = safeBottomPx,
        )
        return DualGameViewportRects(tvRect = single, drcRect = null)
    }

    val cw = (containerW.toFloat() - safeLeftPx - safeRightPx).coerceAtLeast(64f)
    val ch = (containerH.toFloat() - safeTopPx - safeBottomPx).coerceAtLeast(64f)
    val isLandscape = containerW > containerH
    val scrAspect = 16f / 9f

    if (displayMode == 2) {
        val primary = computeGameViewportRect(
            containerW = containerW,
            containerH = containerH,
            nativeW = nativeW,
            nativeH = nativeH,
            skinId = skinId,
            aspectMode = aspectMode,
            customScreen = customScreen,
            safeLeftPx = safeLeftPx,
            safeTopPx = safeTopPx,
            safeRightPx = safeRightPx,
            safeBottomPx = safeBottomPx,
        )
        val pipW = (primary.width * 0.28f).coerceIn(96f, cw * 0.42f)
        val pipH = pipW / scrAspect
        val inset = 10f
        val pipRect = Rect(
            left = (primary.right - pipW - inset).coerceAtLeast(safeLeftPx),
            top = (primary.bottom - pipH - inset).coerceAtLeast(safeTopPx),
            right = (primary.right - inset).coerceAtMost(containerW.toFloat() - safeRightPx),
            bottom = (primary.bottom - inset).coerceAtMost(containerH.toFloat() - safeBottomPx),
        )
        return if (drcSwapped) {
            DualGameViewportRects(tvRect = pipRect, drcRect = primary)
        } else {
            DualGameViewportRects(tvRect = primary, drcRect = pipRect)
        }
    }

    // DISPLAY_SPLIT (displayMode == 3): 2 side-by-side (Landscape) or stacked (Portrait) 16:9 screens
    val gap = 10f
    val (firstRect, secondRect) = if (isLandscape) {
        val availW = (cw * (if (skinId != WiiUSkinId.NONE) 0.72f else 0.84f) - gap).coerceAtLeast(64f)
        val cellW = availW / 2f
        val availH = ch * (if (skinId != WiiUSkinId.NONE) 0.74f else 0.82f)
        val w: Float
        val h: Float
        if (cellW / availH > scrAspect) {
            h = availH
            w = h * scrAspect
        } else {
            w = cellW
            h = w / scrAspect
        }
        val totalW = w * 2f + gap
        val startX = safeLeftPx + (cw - totalW) / 2f
        val topY = safeTopPx + (ch - h) / 2f
        Rect(startX, topY, startX + w, topY + h) to
            Rect(startX + w + gap, topY, startX + w + gap + w, topY + h)
    } else {
        val availW = cw * (if (skinId != WiiUSkinId.NONE) 0.82f else 0.92f)
        val totalAvailH = (ch * 0.44f - gap).coerceAtLeast(64f)
        val cellH = totalAvailH / 2f
        val w: Float
        val h: Float
        if (availW / cellH > scrAspect) {
            h = cellH
            w = h * scrAspect
        } else {
            w = availW
            h = w / scrAspect
        }
        val leftX = safeLeftPx + (cw - w) / 2f
        val topY = safeTopPx + (ch * 0.08f).coerceAtLeast(16f)
        Rect(leftX, topY, leftX + w, topY + h) to
            Rect(leftX, topY + h + gap, leftX + w, topY + h + gap + h)
    }
    return if (drcSwapped) {
        DualGameViewportRects(tvRect = secondRect, drcRect = firstRect)
    } else {
        DualGameViewportRects(tvRect = firstRect, drcRect = secondRect)
    }
}

fun computeGameViewportRect(
    containerW: Int,
    containerH: Int,
    nativeW: Int,
    nativeH: Int,
    skinId: WiiUSkinId,
    aspectMode: Int,
    customScreen: ScreenRectConfig? = null,
    safeLeftPx: Float = 0f,
    safeTopPx: Float = 0f,
    safeRightPx: Float = 0f,
    safeBottomPx: Float = 0f,
): Rect {
    val rotated = customScreen != null && (customScreen.rotationDeg == 90 || customScreen.rotationDeg == 270)
    val srcW = (if (rotated) nativeH else nativeW).coerceAtLeast(64).toFloat()
    val srcH = (if (rotated) nativeW else nativeH).coerceAtLeast(64).toFloat()
    // Authentic Wii U 16:9 DAR when aspectMode == 0
    val srcAspect = if ((customScreen?.aspectMode ?: aspectMode) == 0) (16f / 9f) else (srcW / srcH)
    val cw = (containerW.toFloat() - safeLeftPx - safeRightPx).coerceAtLeast(64f)
    val ch = (containerH.toFloat() - safeTopPx - safeBottomPx).coerceAtLeast(64f)
    val originX = safeLeftPx
    val originY = safeTopPx
    val isLandscape = containerW > containerH

    if (customScreen != null && (customScreen.useCustom || customScreen.screenPreset == 4)) {
        val boxW = cw * customScreen.widthFraction.coerceIn(0.20f, 1.0f)
        val boxH = ch * customScreen.heightFraction.coerceIn(0.20f, 1.0f)
        var targetW: Float
        var targetH: Float
        when (customScreen.aspectMode) {
            2, 3 -> {
                targetW = boxW
                targetH = boxH
            }
            1 -> {
                val intScale = minOf((boxW / srcW).toInt(), (boxH / srcH).toInt()).coerceAtLeast(1)
                targetW = srcW * intScale
                targetH = srcH * intScale
            }
            else -> {
                if (boxW / boxH > srcAspect) {
                    targetH = boxH
                    targetW = targetH * srcAspect
                } else {
                    targetW = boxW
                    targetH = targetW / srcAspect
                }
            }
        }
        val cx = cw * customScreen.centerX.coerceIn(0.05f, 0.95f)
        val cy = ch * customScreen.centerY.coerceIn(0.05f, 0.95f)
        val left = originX + (cx - targetW / 2f).coerceIn(0f, (cw - targetW).coerceAtLeast(0f))
        val top = originY + (cy - targetH / 2f).coerceIn(0f, (ch - targetH).coerceAtLeast(0f))
        return Rect(left, top, left + targetW, top + targetH)
    }

    val preset = customScreen?.screenPreset ?: 0
    val effAspect = customScreen?.aspectMode ?: aspectMode

    if (preset == 2 || (skinId == WiiUSkinId.NONE && effAspect == 2)) {
        return Rect(0f, 0f, containerW.toFloat().coerceAtLeast(1f), containerH.toFloat().coerceAtLeast(1f))
    }

    if (preset == 1) {
        val maxFitW = if (isLandscape) containerW.toFloat().coerceAtLeast(64f) else cw * 0.96f
        val maxFitH = if (isLandscape) containerH.toFloat().coerceAtLeast(64f) else ch * 0.44f
        var targetW: Float
        var targetH: Float
        if (maxFitW / maxFitH > srcAspect) {
            targetH = maxFitH
            targetW = targetH * srcAspect
        } else {
            targetW = maxFitW
            targetH = targetW / srcAspect
        }
        if (effAspect == 1) {
            val intScale = minOf((targetW / srcW).toInt(), (targetH / srcH).toInt()).coerceAtLeast(1)
            targetW = srcW * intScale
            targetH = srcH * intScale
        }
        val left = if (isLandscape) (containerW.toFloat() - targetW) / 2f else originX + (cw - targetW) / 2f
        val top = if (isLandscape) (containerH.toFloat() - targetH) / 2f else originY + (ch * 0.105f).coerceAtMost((ch - targetH) / 2f)
        return Rect(left, top, left + targetW, top + targetH)
    }

    if (skinId == WiiUSkinId.NONE) {
        val wideLandscape = isLandscape && srcAspect > 1.55f
        val availW = if (wideLandscape) cw * 0.64f else if (isLandscape) containerW.toFloat().coerceAtLeast(64f) else cw * 0.94f
        val availH = if (isLandscape) containerH.toFloat().coerceAtLeast(64f) else ch * 0.43f
        var targetW: Float
        var targetH: Float
        if (availW / availH > srcAspect) {
            targetH = availH
            targetW = targetH * srcAspect
        } else {
            targetW = availW
            targetH = targetW / srcAspect
        }
        if (effAspect == 1) {
            val intScale = minOf((targetW / srcW).toInt(), (targetH / srcH).toInt()).coerceAtLeast(1)
            targetW = srcW * intScale
            targetH = srcH * intScale
        }
        val left = if (wideLandscape) originX + (cw - targetW) / 2f else if (isLandscape) (containerW.toFloat() - targetW) / 2f else originX + (cw - targetW) / 2f
        val top = if (wideLandscape) originY + (ch - targetH) / 2f else if (isLandscape) (containerH.toFloat() - targetH) / 2f else originY + (ch * 0.095f).coerceAtLeast(24f)
        return Rect(left, top, left + targetW, top + targetH)
    }

    if (preset == 3) {
        val maxIntW = cw * (if (isLandscape) 0.64f else 0.94f)
        val maxIntH = ch * (if (isLandscape) 0.88f else 0.45f)
        val intScale = minOf((maxIntW / srcW).toInt(), (maxIntH / srcH).toInt()).coerceAtLeast(1)
        val targetW = srcW * intScale
        val targetH = srcH * intScale
        val left = originX + (cw - targetW) / 2f
        val top = originY + if (isLandscape) (ch - targetH) / 2f else (ch * 0.115f).coerceAtLeast(24f)
        return Rect(left, top, left + targetW, top + targetH)
    }

    val availW = cw * (if (isLandscape) 0.58f else 0.78f)
    val availH = ch * (if (isLandscape) 0.74f else 0.41f)
    var targetW: Float
    var targetH: Float
    if (availW / availH > srcAspect) {
        targetH = availH
        targetW = targetH * srcAspect
    } else {
        targetW = availW
        targetH = targetW / srcAspect
    }
    if (effAspect == 1) {
        val intScale = minOf((targetW / srcW).toInt(), (targetH / srcH).toInt()).coerceAtLeast(1)
        targetW = srcW * intScale
        targetH = srcH * intScale
    }
    val left = originX + (cw - targetW) / 2f
    val top = originY + if (isLandscape) (ch - targetH) / 2f else (ch * 0.125f).coerceAtLeast(28f)
    return Rect(left, top, left + targetW, top + targetH)
}


data class Skin3DCutout(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

internal data class Skin3DManifestEntry(
    val id: String,
    val platform: String,
    val style: String,
    val assetFile: String,
    val portraitAssetFile: String,
    val landscapeAssetFile: String,
    val dual: Boolean,
    val portraitCutout: Skin3DCutout,
    val landscapeCutout: Skin3DCutout,
    val portraitDualCutout: Skin3DCutout? = null,
    val landscapeDualCutout: Skin3DCutout? = null,
)

object Skin3DRepository {
    val STYLES: List<String> = listOf(
        "classic_3d",
        "pearl_white_3d",
        "cobalt_matte_3d",
        "obsidian_3d",
        "atomic_smoke_3d",
    )

    internal class RefCountedBitmap(val bitmap: android.graphics.Bitmap) {
        private val refs = AtomicInteger(1)

        fun tryAcquire(): Boolean {
            while (true) {
                val cur = refs.get()
                if (cur <= 0 || bitmap.isRecycled) return false
                if (refs.compareAndSet(cur, cur + 1)) return true
            }
        }

        fun release() {
            if (refs.decrementAndGet() == 0 && !bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    internal class BitmapLease(
        val imageBitmap: ImageBitmap,
        private val entry: RefCountedBitmap,
    ) : AutoCloseable {
        @Volatile private var closed = false
        override fun close() {
            if (!closed) {
                closed = true
                entry.release()
            }
        }
    }

    private val bitmapCache = object : android.util.LruCache<String, RefCountedBitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: RefCountedBitmap): Int =
            value.bitmap.allocationByteCount.coerceAtLeast(1)

        override fun entryRemoved(
            evicted: Boolean,
            key: String,
            oldValue: RefCountedBitmap,
            newValue: RefCountedBitmap?,
        ) {
            oldValue.release()
        }
    }

    @Volatile private var manifestCache: Map<String, Skin3DManifestEntry>? = null

    fun is3DStyleKey(key: String?): Boolean {
        if (key.isNullOrBlank()) return false
        val low = key.trim().lowercase()
        return low in STYLES || STYLES.any { low.endsWith("__$it") }
    }

    fun styleTitleRes(style: String): Int = when (style.lowercase()) {
        "pearl_white_3d" -> R.string.skin_3d_pearl_white
        "cobalt_matte_3d" -> R.string.skin_3d_cobalt_matte
        "obsidian_3d" -> R.string.skin_3d_obsidian
        "atomic_smoke_3d" -> R.string.skin_3d_atomic_smoke
        else -> R.string.skin_3d_classic
    }

    fun extractStyle(skinKey: String?): String {
        val low = skinKey?.trim()?.lowercase().orEmpty()
        for (st in STYLES) {
            if (low == st || low.endsWith("__$st")) return st
        }
        return when {
            listOf("white", "pearl", "silver", "light", "beige").any { it in low } -> "pearl_white_3d"
            listOf("blue", "cobalt", "indigo", "cyan", "glacier", "ice", "teal", "sky", "aqua", "mint").any { it in low } -> "cobalt_matte_3d"
            listOf("black", "matte", "obsidian", "carbon", "graphite", "dark", "deluxe", "midnight").any { it in low } -> "obsidian_3d"
            listOf("clear", "transparent", "crystal", "atomic", "smoke", "aurora", "neon", "style").any { it in low } -> "atomic_smoke_3d"
            else -> "classic_3d"
        }
    }

    fun resolvePlatformDir(system: ConsoleSystem?, skinKey: String? = null): String {
        return when (system) {
            ConsoleSystem.WII_U_ESHOP -> "wiiu_shop"
            ConsoleSystem.WII_U_HOMEBREW -> "wiiu_homebrew"
            else -> "wiiu"
        }
    }

    fun displayLabel(context: Context, system: ConsoleSystem, skinKey: String?): String {
        if (is3DStyleKey(skinKey)) {
            return context.getString(styleTitleRes(extractStyle(skinKey)))
        }
        return WiiUSkinId.fromKey(skinKey, system).localizedLabel(context)
    }

    private fun parseCutoutArray(
        arr: org.json.JSONArray?,
        obj: org.json.JSONObject,
        prefix: String,
        defL: Double,
        defT: Double,
        defR: Double,
        defB: Double,
    ): Skin3DCutout {
        val c0 = arr?.optJSONObject(0)
        val l = c0?.optDouble("left", defL) ?: obj.optDouble("${prefix}Left", defL)
        val t = c0?.optDouble("top", defT) ?: obj.optDouble("${prefix}Top", defT)
        val r = c0?.optDouble("right", defR) ?: obj.optDouble("${prefix}Right", defR)
        val b = c0?.optDouble("bottom", defB) ?: obj.optDouble("${prefix}Bottom", defB)
        return Skin3DCutout(
            left = l.toFloat().coerceIn(0.01f, 0.45f),
            top = t.toFloat().coerceIn(0.01f, 0.45f),
            right = r.toFloat().coerceIn(0.55f, 0.99f),
            bottom = b.toFloat().coerceIn(0.25f, 0.98f),
        )
    }

    private fun ensureManifest(context: Context): Map<String, Skin3DManifestEntry> {
        manifestCache?.let { return it }
        synchronized(this) {
            manifestCache?.let { return it }
            val parsed = runCatching {
                val raw = context.assets.open("skins3d/skins3d_manifest.json").bufferedReader().use { it.readText() }
                val root = org.json.JSONObject(raw)
                val arr = root.optJSONArray("skins") ?: org.json.JSONArray()
                val map = LinkedHashMap<String, Skin3DManifestEntry>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val plat = obj.optString("platform").trim().lowercase()
                    val style = obj.optString("style").trim().lowercase()
                    val asset = obj.optString("assetFile").trim()
                    if (plat.isEmpty() || style.isEmpty() || asset.isEmpty()) continue
                    val portraitAsset = obj.optString("portraitAssetFile", obj.optString("portraitFile", asset)).trim()
                    val landscapeAsset = obj.optString("landscapeAssetFile", obj.optString("file", asset)).trim()
                    val pDualArr = obj.optJSONArray("dualCutouts")
                    val lDualArr = obj.optJSONArray("landscapeDualCutouts")
                    val entry = Skin3DManifestEntry(
                        id = obj.optString("id", "${plat}__${style}"),
                        platform = plat,
                        style = style,
                        assetFile = asset,
                        portraitAssetFile = portraitAsset.ifEmpty { asset },
                        landscapeAssetFile = landscapeAsset.ifEmpty { asset },
                        dual = obj.optBoolean("dual", false),
                        portraitCutout = parseCutoutArray(obj.optJSONArray("cutouts"), obj, "portraitCutout", 0.05, 0.125, 0.95, 0.3531),
                        landscapeCutout = parseCutoutArray(obj.optJSONArray("landscapeCutouts"), obj, "cutout", 0.175, 0.1756, 0.825, 0.8244),
                        portraitDualCutout = if (pDualArr != null && pDualArr.length() > 1) parseCutoutArray(org.json.JSONArray().apply { put(pDualArr.optJSONObject(1)) }, obj, "portraitDualCutout", 0.05, 0.38, 0.95, 0.61) else null,
                        landscapeDualCutout = if (lDualArr != null && lDualArr.length() > 1) parseCutoutArray(org.json.JSONArray().apply { put(lDualArr.optJSONObject(1)) }, obj, "landscapeDualCutout", 0.52, 0.22, 0.92, 0.78) else null,
                    )
                    map["$plat/$style"] = entry
                }
                map
            }.getOrElse { emptyMap() }
            if (parsed.isNotEmpty()) {
                manifestCache = parsed
            }
            return parsed
        }
    }

    internal fun getCutout(context: Context, platformDir: String, style: String, isLandscape: Boolean): Skin3DCutout {
        val entry = ensureManifest(context)["${platformDir.lowercase()}/${style.lowercase()}"]
        return if (isLandscape) {
            entry?.landscapeCutout ?: Skin3DCutout(0.175f, 0.1756f, 0.825f, 0.8244f)
        } else {
            entry?.portraitCutout ?: Skin3DCutout(0.05f, 0.125f, 0.95f, 0.3531f)
        }
    }

    internal fun acquireSkinLease(
        context: Context,
        platformDir: String,
        style: String,
        isLandscape: Boolean = false,
        maxW: Int = 1600,
        maxH: Int = 1600,
    ): BitmapLease? {
        val pLow = platformDir.lowercase()
        val sLow = style.lowercase()
        val orient = if (isLandscape) "L" else "P"
        val bucket = maxOf(maxW, maxH).coerceIn(256, 2400)
        val cacheKey = "$pLow/$sLow|$orient|$bucket"
        bitmapCache.get(cacheKey)?.let { existing ->
            if (existing.tryAcquire()) return BitmapLease(existing.bitmap.asImageBitmap(), existing)
        }
        val entry = ensureManifest(context)["$pLow/$sLow"]
        val candidates = if (isLandscape) {
            listOfNotNull(
                entry?.landscapeAssetFile?.takeIf { it.isNotBlank() },
                "$pLow/${sLow}_landscape.webp",
                entry?.assetFile?.takeIf { it.isNotBlank() },
                "$pLow/$sLow.webp",
            ).distinct()
        } else {
            listOfNotNull(
                entry?.portraitAssetFile?.takeIf { it.isNotBlank() },
                entry?.assetFile?.takeIf { it.isNotBlank() },
                "$pLow/$sLow.webp",
            ).distinct()
        }
        for (rel in candidates) {
            val rawBmp = runCatching {
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.assets.open("skins3d/$rel").use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                var sample = 1
                while ((bounds.outWidth / sample) > bucket || (bounds.outHeight / sample) > bucket) {
                    sample *= 2
                }
                val opts = android.graphics.BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                }
                context.assets.open("skins3d/$rel").use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
            }.getOrNull()
            if (rawBmp != null) {
                val rc = RefCountedBitmap(rawBmp)
                if (rc.tryAcquire()) {
                    bitmapCache.put(cacheKey, rc)
                    return BitmapLease(rawBmp.asImageBitmap(), rc)
                }
                rc.release()
            }
        }
        return null
    }

    fun loadSkinBitmap(context: Context, platformDir: String, style: String): ImageBitmap? =
        acquireSkinLease(context, platformDir, style, isLandscape = false, maxW = 1600, maxH = 1600)?.imageBitmap
}

private fun DrawScope.drawSkin3DWebpFrame(
    bmp: ImageBitmap,
    cw: Int,
    ch: Int,
    screenRect: Rect,
    cutout: Skin3DCutout,
    dimFactor: Float,
    maskPlaceholderControls: Boolean = true,
) {
    val bw = bmp.width.coerceAtLeast(4)
    val bh = bmp.height.coerceAtLeast(4)
    val cutL = cutout.left.coerceIn(0.01f, 0.45f)
    val cutR = cutout.right.coerceIn(0.55f, 0.99f)
    val cutT = cutout.top.coerceIn(0.01f, 0.45f)
    val cutB = cutout.bottom.coerceIn(0.25f, 0.98f)

    val srcCutL = (bw * cutL).roundToInt().coerceIn(4, bw / 2 - 4)
    val srcCutR = (bw * cutR).roundToInt().coerceIn(bw / 2 + 4, bw - 4)
    val srcCutT = (bh * cutT).roundToInt().coerceIn(4, bh / 2)
    val srcCutB = (bh * cutB).roundToInt().coerceIn(srcCutT + 4, bh - 4)

    val dstL = screenRect.left.roundToInt().coerceIn(0, cw)
    val dstR = screenRect.right.roundToInt().coerceIn(dstL, cw)
    val dstT = screenRect.top.roundToInt().coerceIn(0, ch)
    val dstB = screenRect.bottom.roundToInt().coerceIn(dstT, ch)
    val dstRightW = (cw - dstR).coerceAtLeast(0)
    val dstBotH = (ch - dstB).coerceAtLeast(0)
    val midDstW = (dstR - dstL).coerceAtLeast(0)
    val midSrcW = (srcCutR - srcCutL).coerceAtLeast(1)
    val midDstH = (dstB - dstT).coerceAtLeast(0)
    val midSrcH = (srcCutB - srcCutT).coerceAtLeast(1)

    val dimFilter = if (dimFactor < 0.999f) {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(dimFactor, dimFactor, dimFactor, 1f) })
    } else null

    drawRect(color = Color(0xFF06080E), size = Size(cw.toFloat(), ch.toFloat()))
    if (dstL > 0 && dstT > 0) drawImage(bmp, IntOffset.Zero, IntSize(srcCutL, srcCutT), IntOffset.Zero, IntSize(dstL, dstT), colorFilter = dimFilter)
    if (midDstW > 0 && dstT > 0) drawImage(bmp, IntOffset(srcCutL, 0), IntSize(midSrcW, srcCutT), IntOffset(dstL, 0), IntSize(midDstW, dstT), colorFilter = dimFilter)
    if (dstRightW > 0 && dstT > 0) drawImage(bmp, IntOffset(srcCutR, 0), IntSize((bw - srcCutR).coerceAtLeast(1), srcCutT), IntOffset(dstR, 0), IntSize(dstRightW, dstT), colorFilter = dimFilter)
    if (dstL > 0 && midDstH > 0) drawImage(bmp, IntOffset(0, srcCutT), IntSize(srcCutL, midSrcH), IntOffset(0, dstT), IntSize(dstL, midDstH), colorFilter = dimFilter)
    if (dstRightW > 0 && midDstH > 0) drawImage(bmp, IntOffset(srcCutR, srcCutT), IntSize((bw - srcCutR).coerceAtLeast(1), midSrcH), IntOffset(dstR, dstT), IntSize(dstRightW, midDstH), colorFilter = dimFilter)
    if (dstL > 0 && dstBotH > 0) drawImage(bmp, IntOffset(0, srcCutB), IntSize(srcCutL, (bh - srcCutB).coerceAtLeast(1)), IntOffset(0, dstB), IntSize(dstL, dstBotH), colorFilter = dimFilter)
    if (midDstW > 0 && dstBotH > 0) drawImage(bmp, IntOffset(srcCutL, srcCutB), IntSize(midSrcW, (bh - srcCutB).coerceAtLeast(1)), IntOffset(dstL, dstB), IntSize(midDstW, dstBotH), colorFilter = dimFilter)
    if (dstRightW > 0 && dstBotH > 0) drawImage(bmp, IntOffset(srcCutR, srcCutB), IntSize((bw - srcCutR).coerceAtLeast(1), (bh - srcCutB).coerceAtLeast(1)), IntOffset(dstR, dstB), IntSize(dstRightW, dstBotH), colorFilter = dimFilter)
    if (maskPlaceholderControls && cw > ch && bw > bh * 1.3f && dstL > 16 && dstRightW > 16) {
        // Landscape 3D studio frames bake placeholder controls inside the rounded wing rails.
        // Mask only the interior with the clean brushed strip from the same wing (keeping outer borders, title plate, and bevel intact).
        val inOuter = (18f / 1600f)
        val inInner = (248f / 1600f)
        val srcStripT = (bh * 0.216f).roundToInt().coerceIn(0, bh - 2)
        val srcStripB = (bh * 0.283f).roundToInt().coerceIn(srcStripT + 2, bh)
        val srcStripH = (srcStripB - srcStripT).coerceAtLeast(1)
        val dstInT = ch * (22f / 900f)
        val dstInB = ch * (878f / 900f)
        val dstInH = dstInB - dstInT
        val dstInHInt = dstInH.roundToInt().coerceAtLeast(1)
        val dstInTInt = dstInT.roundToInt()
        val ry = ch * (36f / 900f)

        val lSrc0 = (bw * inOuter).roundToInt().coerceIn(0, srcCutL - 2)
        val lSrc1 = (bw * inInner).roundToInt().coerceIn(lSrc0 + 2, srcCutL)
        val lDst0 = dstL * (lSrc0.toFloat() / srcCutL.toFloat())
        val lDst1 = dstL * (lSrc1.toFloat() / srcCutL.toFloat())
        val lDstW = lDst1 - lDst0
        val lRx = dstL * ((36f / 1600f) * bw / srcCutL.toFloat())
        if (lDstW > 4f && dstInH > 4f && lSrc1 > lSrc0) {
            val lPath = Path().apply {
                addRoundRect(RoundRect(left = lDst0, top = dstInT, right = lDst1, bottom = dstInB, cornerRadius = CornerRadius(lRx, ry)))
            }
            clipPath(lPath) {
                drawImage(
                    bmp,
                    IntOffset(lSrc0, srcStripT),
                    IntSize(lSrc1 - lSrc0, srcStripH),
                    IntOffset(lDst0.roundToInt(), dstInTInt),
                    IntSize(lDstW.roundToInt().coerceAtLeast(1), dstInHInt),
                    colorFilter = dimFilter,
                )
            }
        }

        val srcRw = (bw - srcCutR).coerceAtLeast(1)
        val rSrc0 = (bw * (1f - inInner)).roundToInt().coerceIn(srcCutR, bw - 2)
        val rSrc1 = (bw * (1f - inOuter)).roundToInt().coerceIn(rSrc0 + 2, bw)
        val rDst0 = dstR + dstRightW * ((rSrc0 - srcCutR).toFloat() / srcRw.toFloat())
        val rDst1 = dstR + dstRightW * ((rSrc1 - srcCutR).toFloat() / srcRw.toFloat())
        val rDstW = rDst1 - rDst0
        val rRx = dstRightW * ((36f / 1600f) * bw / srcRw.toFloat())
        if (rDstW > 4f && dstInH > 4f && rSrc1 > rSrc0) {
            val rPath = Path().apply {
                addRoundRect(RoundRect(left = rDst0, top = dstInT, right = rDst1, bottom = dstInB, cornerRadius = CornerRadius(rRx, ry)))
            }
            clipPath(rPath) {
                drawImage(
                    bmp,
                    IntOffset(rSrc0, srcStripT),
                    IntSize(rSrc1 - rSrc0, srcStripH),
                    IntOffset(rDst0.roundToInt(), dstInTInt),
                    IntSize(rDstW.roundToInt().coerceAtLeast(1), dstInHInt),
                    colorFilter = dimFilter,
                )
            }
        }
    }
}

@Composable
fun ConsoleSkinOverlayView(
    skinId: WiiUSkinId,
    screenRect: Rect,
    dimmingPercent: Int = 100,
    modifier: Modifier = Modifier,
    skinKeyOverride: String? = null,
    secondaryScreenRect: Rect? = null,
) {
    if (skinId == WiiUSkinId.NONE && !Skin3DRepository.is3DStyleKey(skinKeyOverride)) return
    val context = LocalContext.current
    val effectiveKey = skinKeyOverride?.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) } ?: skinId.key
    val platformDir = remember(skinId.system, effectiveKey) {
        Skin3DRepository.resolvePlatformDir(skinId.system, effectiveKey)
    }
    val style3D = remember(effectiveKey) { Skin3DRepository.extractStyle(effectiveKey) }
    val palette = remember(skinId) { resolvePalette(skinId) }
    val dimFactor = (dimmingPercent.coerceIn(30, 100) / 100f)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wInt = constraints.maxWidth
        val hInt = constraints.maxHeight
        if (wInt <= 1 || hInt <= 1) return@BoxWithConstraints
        val isLandscape = wInt >= hInt

        val loadResult by produceState<Triple<Skin3DRepository.BitmapLease?, Skin3DCutout?, Boolean>>(
            initialValue = Triple(null, null, false),
            platformDir,
            style3D,
            isLandscape,
            wInt,
            hInt,
        ) {
            value = withContext(Dispatchers.IO) {
                val lease = Skin3DRepository.acquireSkinLease(context, platformDir, style3D, isLandscape, wInt, hInt)
                val cut = Skin3DRepository.getCutout(context, platformDir, style3D, isLandscape)
                Triple(lease, cut, true)
            }
        }
        val skinLease = loadResult.first
        val webpSkinBitmap = skinLease?.imageBitmap
        val skinCutout = loadResult.second ?: Skin3DCutout(0.05f, 0.125f, 0.95f, 0.3531f)
        val loadReady = loadResult.third

        DisposableEffect(skinLease) {
            onDispose { skinLease?.close() }
        }

        var cachedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
        var renderedW by remember { mutableIntStateOf(0) }
        var renderedH by remember { mutableIntStateOf(0) }

        LaunchedEffect(wInt, hInt, skinId, screenRect, secondaryScreenRect, dimmingPercent, loadReady, webpSkinBitmap, skinCutout) {
            if (!loadReady) return@LaunchedEffect
            if (renderedW != 0 && (renderedW != wInt || renderedH != hInt)) {
                kotlinx.coroutines.delay(45L)
            }
            val built = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val imageBitmap = ImageBitmap(wInt, hInt, ImageBitmapConfig.Argb8888)
                val offscreenCanvas = ComposeCanvas(imageBitmap)
                val drawScope = CanvasDrawScope()
                drawScope.draw(
                    density = density,
                    layoutDirection = layoutDirection,
                    canvas = offscreenCanvas,
                    size = Size(wInt.toFloat(), hInt.toFloat()),
                ) {
                    val w = size.width
                    val h = size.height
                    val holePath = Path().apply {
                        addRoundRect(RoundRect(rect = screenRect, cornerRadius = CornerRadius(6f, 6f)))
                        if (secondaryScreenRect != null && secondaryScreenRect.width > 1f && secondaryScreenRect.height > 1f) {
                            addRoundRect(RoundRect(rect = secondaryScreenRect, cornerRadius = CornerRadius(6f, 6f)))
                        }
                    }
                    val photoBmp = webpSkinBitmap
                    clipPath(holePath, clipOp = ClipOp.Difference) {
                        if (photoBmp != null) {
                            drawSkin3DWebpFrame(
                                bmp = photoBmp,
                                cw = wInt,
                                ch = hInt,
                                screenRect = screenRect,
                                cutout = skinCutout,
                                dimFactor = dimFactor,
                                maskPlaceholderControls = (skinId.system == ConsoleSystem.WII_U),
                            )
                        } else {
                            drawNesHardwareChassis(w, h, screenRect, palette, dimFactor)
                        }
                        if (secondaryScreenRect != null && secondaryScreenRect.width > 1f && secondaryScreenRect.height > 1f) {
                            drawSecondaryHardwareBezelFrame(w, h, secondaryScreenRect, palette, dimFactor)
                        }
                    }
                    val trimmedRects = listOfNotNull(
                        screenRect,
                        secondaryScreenRect?.takeIf { it.width > 1f && it.height > 1f },
                    )
                    for (r in trimmedRects) {
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.85f),
                            topLeft = Offset(r.left - 2.5f, r.top - 2.5f),
                            size = Size(r.width + 5f, r.height + 5f),
                            cornerRadius = CornerRadius(8f, 8f),
                            style = Stroke(width = 3.5f),
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.14f * dimFactor),
                            topLeft = Offset(r.left - 4f, r.top - 4f),
                            size = Size(r.width + 8f, r.height + 8f),
                            cornerRadius = CornerRadius(10f, 10f),
                            style = Stroke(width = 1.2f),
                        )
                    }
                }
                imageBitmap.prepareToDraw()
                imageBitmap
            }
            cachedBitmap = built
            renderedW = wInt
            renderedH = hInt
        }

        val activeBmp = cachedBitmap
        if (activeBmp != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dw = size.width.roundToInt().coerceAtLeast(1)
                val dh = size.height.roundToInt().coerceAtLeast(1)
                if (activeBmp.width == dw && activeBmp.height == dh) {
                    drawImage(activeBmp)
                } else {
                    drawImage(activeBmp, dstSize = IntSize(dw, dh))
                }
            }
        }
    }
}

private fun DrawScope.drawNesHardwareChassis(
    w: Float,
    h: Float,
    screenRect: Rect,
    p: SkinColors,
    dim: Float,
) {
    drawRect(
        brush = Brush.verticalGradient(listOf(p.bodyTop.scaleRgb(dim), p.bodyBottom.scaleRgb(dim))),
        size = Size(w, h),
    )
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (if (p.metallic) 0.28f else 0.14f) * dim),
                Color.Transparent,
                Color.Black.copy(alpha = 0.26f),
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h),
        ),
        size = Size(w, h),
    )
    if (p.metallic) {
        for (i in 0 until 24) {
            val y = (h / 24f) * i
            drawLine(
                color = Color.White.copy(alpha = (if (i % 3 == 0) 0.055f else 0.025f) * dim),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.4f,
            )
        }
    }
    if (p.translucent) {
        val traceCol = Color(0xFFD4AF37).copy(alpha = 0.16f * dim)
        drawRoundRect(
            color = Color(0xFF0A241A).copy(alpha = 0.20f * dim),
            topLeft = Offset(w * 0.07f, h * 0.06f),
            size = Size(w * 0.86f, h * 0.88f),
            cornerRadius = CornerRadius(16f, 16f),
        )
        for (i in 1..6) {
            val y = h * (0.12f * i)
            drawLine(traceCol, Offset(w * 0.10f, y), Offset(w * 0.90f, y), 1.4f)
        }
    }

    // Outer 3D molded bevel
    val edgeInset = (minOf(w, h) * 0.018f).coerceIn(4f, 12f)
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f * dim), Color.Black.copy(alpha = 0.38f))),
        topLeft = Offset(edgeInset, edgeInset),
        size = Size(w - edgeInset * 2f, h - edgeInset * 2f),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.4f),
    )

    // Form-specific 3D hardware sculpting
    when (p.form) {
        HardwareShellForm.WIIU_DELUXE -> {
            // Signature Wii U cyan accent stripe & disc slot glow
            val stripeW = (w * 0.14f).coerceIn(28f, 68f)
            drawRect(
                color = Color(0xFF0C121D).copy(alpha = 0.65f * dim),
                topLeft = Offset(w * 0.10f, 0f),
                size = Size(stripeW, h),
            )
            for (i in 0..5) {
                val vy = h * 0.03f + i * 7f
                drawLine(p.accent.copy(alpha = 0.55f * dim), Offset(w * 0.115f, vy), Offset(w * 0.10f + stripeW - 6f, vy), 2.5f)
            }
        }
        HardwareShellForm.ESHOP_DECK -> {
            // Nintendo Wii U (Shop) marquee glow bar
            val marqueeH = (h * 0.055f).coerceIn(16f, 36f)
            drawRect(
                brush = Brush.horizontalGradient(listOf(p.accent.copy(alpha = 0.25f * dim), p.accent.copy(alpha = 0.65f * dim), p.accent.copy(alpha = 0.25f * dim))),
                topLeft = Offset(w * 0.08f, 6f),
                size = Size(w * 0.84f, marqueeH),
            )
        }
        HardwareShellForm.HOMEBREW_DEVKIT -> {
            // Nintendo Wii U (Homebrew) Dev Kit diagnostic LED rail
            for (i in 0..3) {
                drawCircle(p.accent.copy(alpha = 0.75f * dim), 4f, Offset(w * 0.08f + i * 14f, h * 0.045f))
            }
        }
        HardwareShellForm.AURORA -> {
            drawLine(
                brush = Brush.verticalGradient(listOf(Color.Transparent, p.accent.copy(alpha = 0.82f * dim), Color.Transparent)),
                start = Offset(3f, h * 0.10f),
                end = Offset(3f, h * 0.90f),
                strokeWidth = 3.5f,
            )
            drawLine(
                brush = Brush.verticalGradient(listOf(Color.Transparent, p.secondaryTrim.copy(alpha = 0.82f * dim), Color.Transparent)),
                start = Offset(w - 3f, h * 0.10f),
                end = Offset(w - 3f, h * 0.90f),
                strokeWidth = 3.5f,
            )
        }
    }

    // Recessed CRT / Monitor Bezel Frame
    val padX = (screenRect.width * 0.095f).coerceIn(14f, 44f)
    val padTop = (screenRect.height * 0.11f).coerceIn(14f, 36f)
    val padBot = (screenRect.height * 0.16f).coerceIn(18f, 50f)
    val bezelRect = Rect(
        left = (screenRect.left - padX).coerceAtLeast(6f),
        top = (screenRect.top - padTop).coerceAtLeast(6f),
        right = (screenRect.right + padX).coerceAtMost(w - 6f),
        bottom = (screenRect.bottom + padBot).coerceAtMost(h - 6f),
    )

    drawRoundRect(
        color = Color.Black.copy(alpha = 0.48f),
        topLeft = Offset(bezelRect.left - 2f, bezelRect.top - 1f),
        size = Size(bezelRect.width + 4f, bezelRect.height + 5f),
        cornerRadius = CornerRadius(18f, 18f),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(p.bezelInner.scaleRgb(dim * 1.15f), p.bezelInner.scaleRgb(dim * 0.85f)),
            startY = bezelRect.top,
            endY = bezelRect.bottom,
        ),
        topLeft = Offset(bezelRect.left, bezelRect.top),
        size = Size(bezelRect.width, bezelRect.height),
        cornerRadius = CornerRadius(16f, 16f),
    )
    drawRoundRect(
        color = (if (p.form == HardwareShellForm.AURORA) p.accent else p.bezelOuter).copy(alpha = 0.72f * dim),
        topLeft = Offset(bezelRect.left, bezelRect.top),
        size = Size(bezelRect.width, bezelRect.height),
        cornerRadius = CornerRadius(16f, 16f),
        style = Stroke(width = if (p.form == HardwareShellForm.AURORA) 2.8f else 2.0f),
    )

    // Power LED
    val ledCenter = Offset(bezelRect.left + padX * 0.45f, screenRect.top + screenRect.height * 0.34f)
    drawCircle(p.powerLed.copy(alpha = 0.34f), 9.5f, ledCenter)
    drawCircle(p.powerLed, 4.2f, ledCenter)
    drawCircle(Color.White.copy(alpha = 0.65f), 1.4f, Offset(ledCenter.x - 1f, ledCenter.y - 1f))

    // Bottom bezel title
    drawIntoCanvas { canvas ->
        val fontSize = (padBot * 0.40f).coerceIn(9f, 20f)
        val baseY = screenRect.bottom + padBot * 0.68f
        val paint = Paint().apply {
            isAntiAlias = true
            color = p.brandText.copy(alpha = 0.90f * dim).toArgb()
            textAlign = Paint.Align.CENTER
            textSize = fontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
            letterSpacing = 0.08f
        }
        canvas.nativeCanvas.drawText(p.title, bezelRect.center.x, baseY, paint)
    }
}

private fun DrawScope.drawSecondaryHardwareBezelFrame(
    w: Float,
    h: Float,
    screenRect: Rect,
    p: SkinColors,
    dim: Float,
) {
    val padX = (screenRect.width * 0.065f).coerceIn(10f, 30f)
    val padTop = (screenRect.height * 0.075f).coerceIn(10f, 24f)
    val padBot = (screenRect.height * 0.105f).coerceIn(12f, 32f)
    val bezelRect = Rect(
        left = (screenRect.left - padX).coerceAtLeast(4f),
        top = (screenRect.top - padTop).coerceAtLeast(4f),
        right = (screenRect.right + padX).coerceAtMost(w - 4f),
        bottom = (screenRect.bottom + padBot).coerceAtMost(h - 4f),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.56f),
        topLeft = Offset(bezelRect.left - 2f, bezelRect.top - 1f),
        size = Size(bezelRect.width + 4f, bezelRect.height + 5f),
        cornerRadius = CornerRadius(16f, 16f),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(p.bezelInner.scaleRgb(dim * 1.12f), p.bezelInner.scaleRgb(dim * 0.84f)),
            startY = bezelRect.top,
            endY = bezelRect.bottom,
        ),
        topLeft = Offset(bezelRect.left, bezelRect.top),
        size = Size(bezelRect.width, bezelRect.height),
        cornerRadius = CornerRadius(14f, 14f),
    )
    drawRoundRect(
        color = (if (p.form == HardwareShellForm.AURORA) p.accent else p.bezelOuter).copy(alpha = 0.72f * dim),
        topLeft = Offset(bezelRect.left, bezelRect.top),
        size = Size(bezelRect.width, bezelRect.height),
        cornerRadius = CornerRadius(14f, 14f),
        style = Stroke(width = if (p.form == HardwareShellForm.AURORA) 2.4f else 1.8f),
    )
    val ledCenter = Offset(bezelRect.left + padX * 0.45f, screenRect.top + screenRect.height * 0.34f)
    drawCircle(p.powerLed.copy(alpha = 0.34f), 6.5f, ledCenter)
    drawCircle(p.powerLed, 3.0f, ledCenter)
}

private fun Color.scaleRgb(factor: Float): Color {
    val f = factor.coerceIn(0f, 1.5f)
    return Color(
        red = (red * f).coerceIn(0f, 1f),
        green = (green * f).coerceIn(0f, 1f),
        blue = (blue * f).coerceIn(0f, 1f),
        alpha = alpha,
    )
}
