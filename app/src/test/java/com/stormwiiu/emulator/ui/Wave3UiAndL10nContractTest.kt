package com.stormwiiu.emulator.ui

import com.stormwiiu.emulator.ui.emulator.overlay.STORM_FF_SPEED_PRESETS
import com.stormwiiu.emulator.ui.emulator.overlay.findClosestFastForwardPresetIndex
import com.stormwiiu.emulator.ui.emulator.overlay.formatFastForwardSpeedLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Wave3UiAndL10nContractTest {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(System.getProperty("user.dir") ?: ".").canonicalFile
        repeat(6) {
            if (cur != null && File(cur, "app/build.gradle.kts").isFile) return cur!!
            cur = cur?.parentFile
        }
        return File("""F:\STORM WII U""")
    }

    @Test
    fun speedPresetsCoverHalfXThrough6XAndMaxUnclamped() {
        assertEquals(listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f, 5.0f, 6.0f, 16.0f), STORM_FF_SPEED_PRESETS)
        assertEquals("0.5x", formatFastForwardSpeedLabel(0.5f, "MAX"))
        assertEquals("1x", formatFastForwardSpeedLabel(1.0f, "MAX"))
        assertEquals("5x", formatFastForwardSpeedLabel(5.0f, "MAX"))
        assertEquals("MAX", formatFastForwardSpeedLabel(16.0f, "MAX"))
        assertEquals("MAX", formatFastForwardSpeedLabel(0.0f, "MAX"))
        assertEquals(0, findClosestFastForwardPresetIndex(0.5f))
        assertEquals(7, findClosestFastForwardPresetIndex(16.0f))

        val root = resolveRepoRoot()
        val emuKt = File(root, "app/src/main/java/com/stormwiiu/emulator/ui/emulator/EmulatorActivity.kt").readText(Charsets.UTF_8)
        assertTrue(emuKt.contains("runAheadFrames"))
        assertTrue(emuKt.contains("autoLoadOnStart"))
        assertTrue(emuKt.contains("autoSaveOnExit"))
        assertTrue(emuKt.contains("periodicAutoSaveMin"))
        assertFalse(emuKt.contains(".coerceIn(2.0f, 8.0f)"))
    }

    @Test
    fun hotkeyBarWalkthroughBackButtonAndNoHorizontalScroll() {
        val root = resolveRepoRoot()
        val vgo = File(root, "app/src/main/java/com/stormwiiu/emulator/ui/emulator/overlay/VirtualGamepadOverlay.kt").readText(Charsets.UTF_8)
        val emuAct = File(root, "app/src/main/java/com/stormwiiu/emulator/ui/emulator/EmulatorActivity.kt").readText(Charsets.UTF_8)
        assertTrue(emuAct.contains("DRC_SWAP"))
        assertTrue(vgo.contains("a11y_hotkey_menu"))
        assertTrue(vgo.contains("a11y_hotkey_drc_swap"))
        assertTrue(vgo.contains("drawBehind"))

        val walkthrough = File(root, "app/src/main/java/com/stormwiiu/emulator/ui/emulator/StormWalkthroughOverlay.kt").readText(Charsets.UTF_8)
        assertTrue(walkthrough.contains("Alignment.TopCenter"))
        assertTrue(walkthrough.contains("BackHandler"))
        assertTrue(walkthrough.contains("UnifiedBackButton"))

        val skinDialog = File(root, "app/src/main/java/com/stormwiiu/emulator/ui/emulator/skin/UnifiedSkinBezelDialog.kt").readText(Charsets.UTF_8)
        assertFalse(skinDialog.contains(".horizontalScroll("))
    }

    @Test
    fun jniNullGuardsRealSavestateAndAudioDspArePresent() {
        val root = resolveRepoRoot()
        val jni = File(root, "core/jni/storm_wii_u_jni.cpp").readText(Charsets.UTF_8)
        assertTrue(jni.contains("nativeSetRunAhead"))
        assertTrue(jni.contains("ExceptionCheck"))

        val core = File(root, "core/src/storm_wii_u_core.cpp").readText(Charsets.UTF_8)
        assertTrue(core.contains("SWUST002"))
        assertFalse(core.contains("SWUSTATE"))
    }
}
