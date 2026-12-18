package com.stormwiiu.emulator

import com.stormwiiu.emulator.data.RetroArchShaderPreset
import com.stormwiiu.emulator.data.ShaderRepository
import com.stormwiiu.emulator.sgw.SgwVersionMatcher
import com.stormwiiu.emulator.ui.emulator.overlay.SPEED_HOTKEY_DOUBLE_TAP_MS
import com.stormwiiu.emulator.ui.emulator.overlay.SPEED_HOTKEY_HOLD_MS
import com.stormwiiu.emulator.ui.emulator.overlay.STORM_FF_SPEED_PRESETS
import com.stormwiiu.emulator.ui.emulator.overlay.STORM_REWIND_SPEED_PRESETS
import com.stormwiiu.emulator.ui.emulator.overlay.SpeedHotkeyGestureController
import com.stormwiiu.emulator.ui.emulator.overlay.findClosestFastForwardPresetIndex
import com.stormwiiu.emulator.ui.emulator.overlay.findClosestRewindPresetIndex
import com.stormwiiu.emulator.ui.emulator.overlay.formatFastForwardSpeedWheelLabel
import com.stormwiiu.emulator.ui.emulator.overlay.formatRewindSpeedWheelLabel
import com.stormwiiu.emulator.ui.sgw.sgwRegionIconRes
import com.stormwiiu.emulator.ui.sgw.sgwSourceIconRes
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Rules25To27Test {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/build.gradle.kts").isFile) return cur
            cur = cur.parentFile
        }
        error("Could not resolve repo root")
    }

    @Test
    fun rule25_all11SgwDropdownIconsDeployedAndMappedOnAndroidAndWindows() {
        val root = resolveRepoRoot()
        val requiredIcons = listOf(
            "ic_reg_all.png",
            "ic_reg_usa.png",
            "ic_reg_eur.png",
            "ic_reg_jpn.png",
            "ic_reg_ww.png",
            "ic_reg_bra.png",
            "ic_reg_kor.png",
            "ic_src_all.png",
            "ic_src_storm_team.png",
            "ic_src_installed.png",
            "ic_src_other_team.png",
            "ic_cat_translations.png",
        )
        for (icon in requiredIcons) {
            assertTrue("Android icon missing: $icon", File(root, "app/src/main/res/drawable-nodpi/$icon").isFile)
            assertTrue("Windows icon missing: $icon", File(root, "windows/src/StormWiiU.UI/Assets/Icons/Dropdowns/$icon").isFile)
        }

        // Region icon mapping + fallback -> ic_reg_ww
        assertEquals(R.drawable.ic_reg_all, sgwRegionIconRes("ALL"))
        assertEquals(R.drawable.ic_reg_all, sgwRegionIconRes(null))
        assertEquals(R.drawable.ic_reg_usa, sgwRegionIconRes("USA"))
        assertEquals(R.drawable.ic_reg_eur, sgwRegionIconRes("EUR"))
        assertEquals(R.drawable.ic_reg_jpn, sgwRegionIconRes("JPN"))
        assertEquals(R.drawable.ic_reg_ww, sgwRegionIconRes("WW"))
        assertEquals(R.drawable.ic_reg_bra, sgwRegionIconRes("BRA"))
        assertEquals(R.drawable.ic_reg_kor, sgwRegionIconRes("KOR"))
        assertEquals(R.drawable.ic_reg_ww, sgwRegionIconRes("UNKNOWN_REG"))

        // Source/Team icon mapping + any other team -> ic_src_other_team
        assertEquals(R.drawable.ic_src_all, sgwSourceIconRes("ALL"))
        assertEquals(R.drawable.ic_src_storm_team, sgwSourceIconRes("STORM_TEAM"))
        assertEquals(R.drawable.ic_src_storm_team, sgwSourceIconRes("STORM TEAM"))
        assertEquals(R.drawable.ic_cat_translations, sgwSourceIconRes("TRANSLATIONS"))
        assertEquals(R.drawable.ic_src_installed, sgwSourceIconRes("INSTALLED"))
        assertEquals(R.drawable.ic_src_other_team, sgwSourceIconRes("Chief-NET"))
        assertEquals(R.drawable.ic_src_other_team, sgwSourceIconRes("Shedevr"))
        assertEquals(R.drawable.ic_src_other_team, sgwSourceIconRes("OTHER_TEAMS"))

        // Region normalization supports BRA/BR and KOR/KR
        assertEquals(listOf("BR", "KR", "US"), SgwVersionMatcher.normalizeRegions(listOf("BRA", "KOR", "USA")))

        // Windows helper & CatalogView wiring
        val helperCs = File(root, "windows/src/StormWiiU.UI/Common/StormPlatformDropdownHelper.cs").readText(Charsets.UTF_8)
        assertTrue(helperCs.contains("GetRegionIconFile"))
        assertTrue(helperCs.contains("GetSourceIconFile"))
        assertTrue(helperCs.contains("ic_reg_bra.png"))
        assertTrue(helperCs.contains("ic_reg_kor.png"))
        assertTrue(helperCs.contains("ic_src_other_team.png"))

        val catalogCs = File(root, "windows/src/StormWiiU.UI/Views/Sections/CatalogView.cs").readText(Charsets.UTF_8)
        assertTrue(catalogCs.contains("_sourceDropdown"))
        assertTrue(catalogCs.contains("_regionDropdown"))
        assertTrue(catalogCs.contains("GetSourceIconFile"))
        assertTrue(catalogCs.contains("GetRegionIconFile"))
    }

    @Test
    fun rule26_shaderCatalogHasZeroDuplicatesAndStrictSingleSelection() {
        val root = resolveRepoRoot()
        val catalogFile = File(root, "app/src/main/assets/shaders/shaders_catalog.json")
        val arr = Json.parseToJsonElement(catalogFile.readText(Charsets.UTF_8)).jsonArray

        val seenIds = HashSet<String>()
        val seenPaths = HashSet<String>()
        for (el in arr) {
            val obj = el.jsonObject
            val id = obj["id"]?.jsonPrimitive?.content ?: ""
            val fb = obj["slangpFallback"]?.jsonPrimitive?.content ?: ""
            val pp = obj["presetPath"]?.jsonPrimitive?.content ?: ""
            val rel = fb.ifBlank { pp }
            assertTrue("Duplicate shader id in catalog: $id", seenIds.add(id.lowercase()))
            assertTrue("Duplicate shader path in catalog: $rel", seenPaths.add(rel.lowercase()))
        }
        assertFalse("dot_glsl alias must be removed", "dot_glsl" in seenIds)
        assertFalse("ds_builtin_lcd alias must be removed", "ds_builtin_lcd" in seenIds)
        assertFalse("ds_builtin_scanlines alias must be removed", "ds_builtin_scanlines" in seenIds)
        assertFalse("ds_builtin_hq4x alias must be removed", "ds_builtin_hq4x" in seenIds)
        assertFalse("ds_builtin_ai_upscale alias must be removed", "ds_builtin_ai_upscale" in seenIds)

        val deduped = ShaderRepository.deduplicatePresets(
            listOf(
                RetroArchShaderPreset("dot_matrix_slang", "Dot Matrix", "", "/shaders/handheld/dot.slangp", isBuiltIn = true),
                RetroArchShaderPreset("dot_glsl", "Dot Matrix (dot.glsl)", "", "/shaders/dot.slangp", isBuiltIn = true),
                RetroArchShaderPreset("ra_lcd3x", "LCD3x", "", "/shaders/handheld/lcd3x.slangp", isBuiltIn = true),
                RetroArchShaderPreset("storm_lcd3x_sharp", "LCD3x Sharp", "", "/shaders/lcd3x-sharp.slangp", isBuiltIn = true),
                RetroArchShaderPreset("ra_hq2x", "hq2x", "", "/shaders/edge-smoothing/hqx/hq2x.slangp", isBuiltIn = true),
                RetroArchShaderPreset("ds_builtin_hq4x", "hq4x", "", "/shaders/edge-smoothing/hqx/hq2x.slangp", isBuiltIn = true),
                RetroArchShaderPreset("custom_1", "My Custom", "", "/shaders/custom/my.slangp", isBuiltIn = false),
                RetroArchShaderPreset("custom_dup", "My Custom Dup", "", "/shaders/custom/my.slangp", isBuiltIn = false),
            ),
        )
        assertEquals(4, deduped.size)
        assertEquals(listOf("dot_matrix_slang", "ra_lcd3x", "ra_hq2x", "custom_1"), deduped.map { it.id })

        val galleryKt = File(root, "app/src/main/java/com/stormwiiu/emulator/ui/common/StormShaderGalleryDialog.kt").readText(Charsets.UTF_8)
        assertTrue(galleryKt.contains("selectedStableKey"))
        assertTrue(galleryKt.contains("entry.stableKey == selectedStableKey"))

        val engineCs = File(root, "windows/src/StormWiiU.UI/Views/Emulation/RetroArchSkslShaderEngine.cs").readText(Charsets.UTF_8)
        assertTrue(engineCs.contains("CanonicalBuiltinAliasKey"))
        assertTrue(engineCs.contains("NormalizeShaderPath"))

        val settingsCs = File(root, "windows/src/StormWiiU.UI/Views/Settings/SettingsView.cs").readText(Charsets.UTF_8)
        assertTrue(settingsCs.contains("selectedEntryId"))
        assertTrue(settingsCs.contains("string.Equals(entry.Id, selectedEntryId, StringComparison.Ordinal)"))
    }

    @Test
    fun rule27_speedHotkeyGestureControllerTapHoldDoubleTapAndWheels() {
        assertEquals(260L, SPEED_HOTKEY_HOLD_MS)
        assertEquals(450L, SPEED_HOTKEY_DOUBLE_TAP_MS)

        val states = mutableListOf<Boolean>()
        var wheelOpens = 0
        val ctrl = SpeedHotkeyGestureController(
            onActiveChanged = { states += it },
            onOpenRadialWheel = { wheelOpens++ },
        )

        // 1) Single short tap (< 260ms) -> Toggle ON; second slow tap (> 280ms) -> Toggle OFF
        ctrl.onPointerDown(1000L, false)
        ctrl.onPointerUp(1120L)
        assertTrue(ctrl.isLatched)
        assertTrue(ctrl.isActive)
        assertEquals(0, wheelOpens)

        ctrl.onPointerDown(1700L, ctrl.isLatched)
        ctrl.onPointerUp(1780L)
        assertFalse(ctrl.isLatched)
        assertFalse(ctrl.isActive)
        assertEquals(0, wheelOpens)

        // 2) Hold (>= 260ms) -> Momentary active while held, OFF on release, NO radial wheel
        ctrl.onPointerDown(2350L, false)
        ctrl.onHoldTimeout(2610L)
        assertTrue(ctrl.isMomentary)
        assertTrue(ctrl.isActive)
        ctrl.onPointerUp(2900L)
        assertFalse(ctrl.isMomentary)
        assertFalse(ctrl.isLatched)
        assertFalse(ctrl.isActive)
        assertEquals(0, wheelOpens)

        // 3) Fast double-tap (<= 280ms) when initially OFF -> restores OFF cleanly & opens wheel
        ctrl.onPointerDown(3000L, false)
        ctrl.onPointerUp(3080L)
        assertTrue(ctrl.isLatched)
        ctrl.onPointerDown(3220L, ctrl.isLatched)
        ctrl.onPointerUp(3300L)
        assertFalse("Double-tap must restore pre-tap OFF state", ctrl.isLatched)
        assertEquals(1, wheelOpens)

        // 4) Fast double-tap (<= 280ms) when initially ON -> restores ON cleanly & opens wheel
        ctrl.syncExternalActive(true)
        ctrl.onPointerDown(4000L, true)
        ctrl.onPointerUp(4090L)
        assertFalse(ctrl.isLatched)
        ctrl.onPointerDown(4200L, ctrl.isLatched)
        ctrl.onPointerUp(4290L)
        assertTrue("Double-tap must restore pre-tap ON state", ctrl.isLatched)
        assertEquals(2, wheelOpens)

        // 5) Hold when already latched ON -> turns OFF on release
        ctrl.onPointerDown(5000L, true)
        ctrl.onHoldTimeout(5260L)
        assertTrue(ctrl.isActive)
        ctrl.onPointerUp(5500L)
        assertFalse(ctrl.isActive)
        assertFalse(ctrl.isLatched)
        assertEquals(2, wheelOpens)

        // Radial wheel ranges
        assertEquals(listOf(1.5f, 2.0f, 3.0f, 4.0f, 6.0f, 8.0f), STORM_FF_SPEED_PRESETS)
        assertEquals(listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f), STORM_REWIND_SPEED_PRESETS)
        assertEquals("1.5x", formatFastForwardSpeedWheelLabel(1.5f))
        assertEquals("8x", formatFastForwardSpeedWheelLabel(8.0f))
        assertEquals("0.5x", formatRewindSpeedWheelLabel(0.5f))
        assertEquals("4x", formatRewindSpeedWheelLabel(4.0f))
        assertEquals(0, findClosestFastForwardPresetIndex(1.5f))
        assertEquals(0, findClosestRewindPresetIndex(0.5f))

        // Mutual exclusivity, buffer-empty, and pause auto-disable present on Android & Windows
        val root = resolveRepoRoot()
        val emuKt = File(root, "app/src/main/java/com/stormwiiu/emulator/ui/emulator/EmulatorActivity.kt").readText(Charsets.UTF_8)
        assertTrue(emuKt.contains("applyRewindActiveState"))
        assertTrue(emuKt.contains("emptyBuffer && rewindActive.get()"))
        assertTrue(emuKt.contains("if (paused && rewindActive.get())"))

        val winSessionCs = File(root, "windows/src/StormWiiU.Core/Engine/WiiUEmulatorSession.cs").readText(Charsets.UTF_8)
        assertTrue(winSessionCs.contains("SetRewindActive"))
        assertTrue(winSessionCs.contains("rwBufferEmptied"))
        assertTrue(winSessionCs.contains("SpeedStateChanged"))

        val winViewCs = File(root, "windows/src/StormWiiU.UI/Views/Emulation/SingleScreenSessionView.cs").readText(Charsets.UTF_8)
        assertTrue(winViewCs.contains("StormSpeedRadialWheelOverlay"))
        assertTrue(winViewCs.contains("SpeedHotkeyGestureHandler"))
        assertTrue(winViewCs.contains("AttachSpeedHotkeyGestures"))
    }
}
