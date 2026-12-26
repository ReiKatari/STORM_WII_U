package com.stormwiiu.emulator

import com.stormwiiu.emulator.data.RomRepository
import com.stormwiiu.emulator.model.ConsoleSystem
import com.stormwiiu.emulator.model.WiiUCoreConfig
import com.stormwiiu.emulator.model.LeftControlMode
import com.stormwiiu.emulator.model.RomEntry
import com.stormwiiu.emulator.model.SystemOverlayProfile
import com.stormwiiu.emulator.sgw.SgwPlatform
import com.stormwiiu.emulator.update.StormUpdateMirrorClient
import com.stormwiiu.emulator.vulkandriver.VulkanDriverRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.wiiu.NativeCore
import java.io.File

/**
 * Verifies STORM WII U 1.3.0 overhaul invariants across Rules 1-24 and Bugs 1-5:
 * - Authentic Wii U GamePad ZL/ZR wiring & defaults
 * - keys.txt native pre-init before nativeCreate()
 * - Nintendo Wii U / Shop / Homebrew naming & linkedGroup matching
 * - Rule 15-24 defaults (hideTouchOnGamepad=true, rewindSpeed=1.0f, sgwDirectPlayEnabled=false,
 *   showPlatformBadge=false, 3 left-control modes, compact Pause Menu with NO virtual 1P/2P port toggle)
 * - Vulkan drivers (STORM DRIVER 13.0.0 & malisx2)
 * - Stable-only updater channel
 */
class StormWiiUOverhaulVerificationTest {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/build.gradle.kts").isFile) return cur
            cur = cur.parentFile
        }
        error("Could not resolve repo root")
    }

    @Test
    fun version130HarmonizedAcrossCoreAndroidAndWindows() {
        val root = resolveRepoRoot()
        val gradle = File(root, "app/build.gradle.kts").readText(Charsets.UTF_8)
        assertTrue(gradle.contains("versionCode = 144"))
        assertTrue(gradle.contains("versionName = \"1.3.14\""))

        val cargo = File(root, "windows/Cargo.toml").readText(Charsets.UTF_8)
        assertTrue(cargo.contains("version = \"1.3.14\""))

        val installer = File(root, "windows/installer/Program.cs").readText(Charsets.UTF_8)
        assertTrue(installer.contains("private const string AppVersion = \"1.3.14\";"))

        val header = File(root, "core/include/storm_wii_u_core.h").readText(Charsets.UTF_8)
        assertTrue(header.contains("\"1.3.14\""))
        assertTrue(header.contains("storm_wii_u_preinit_system_paths"))
        assertTrue(header.contains("storm_wii_u_set_player_input"))
        assertTrue(header.contains("storm_wii_u_rewind_step_speed"))
    }

    @Test
    fun coreDefaultsEnforceRules10To24() {
        val cfg = WiiUCoreConfig()
        assertFalse("Platform badges on game covers must be OFF by default", cfg.showPlatformBadge)
        assertFalse("FPS overlay must be OFF by default", cfg.showFpsCounter)
        assertFalse("SGW Direct Play must be opt-in (default false)", cfg.sgwDirectPlayEnabled)
        assertTrue("Rule 24: auto-hide touch on gamepad must default true", cfg.hideTouchOnGamepad)
        assertEquals(1.0f, cfg.rewindSpeed, 0.001f)
        assertEquals("stable", cfg.updateChannel)

        val ov = SystemOverlayProfile()
        assertTrue("Rule 1/19: ZL/ZR must be enabled by default on Wii U", ov.showZTriggers)
        assertTrue("Rule 1/19: X/Y must be enabled by default on Wii U", ov.showXYButtons)
        assertEquals(LeftControlMode.DPAD, LeftControlMode.fromKey(ov.leftControlMode, false))
        assertEquals(3, LeftControlMode.entries.size)
        assertTrue(ov.portraitControls.zlPos.xFraction in 0.01f..0.99f)
        assertTrue(ov.portraitControls.zrPos.xFraction in 0.01f..0.99f)
    }

    @Test
    fun exactPlatformNamingAndSgwLinkedGroupsHold() {
        assertEquals("Nintendo Wii U", SgwPlatform.WII_U.label)
        assertEquals("Nintendo Wii U (Shop)", SgwPlatform.WII_U_ESHOP.label)
        assertEquals("Nintendo Wii U (Homebrew)", SgwPlatform.WII_U_HOMEBREW.label)
        assertEquals("wiiu_family", SgwPlatform.WII_U.linkedGroup)
        assertEquals("wiiu_family", SgwPlatform.WII_U_ESHOP.linkedGroup)
        assertEquals("wiiu_homebrew", SgwPlatform.WII_U_HOMEBREW.linkedGroup)
        assertEquals("Nintendo Wii U", ConsoleSystem.WII_U.fullName)
        assertEquals("Nintendo Wii U (Shop)", ConsoleSystem.WII_U_ESHOP.fullName)
        assertEquals("Nintendo Wii U (Homebrew)", ConsoleSystem.WII_U_HOMEBREW.fullName)
    }

    @Test
    fun keyMaskContainsAllRequiredWiiUGamePadBitsIncludingZlZr() {
        assertTrue(NativeCore.KEY_ZL != 0)
        assertTrue(NativeCore.KEY_ZR != 0)
        assertTrue(NativeCore.KEY_X != 0)
        assertTrue(NativeCore.KEY_Y != 0)
        assertTrue(NativeCore.KEY_L != 0)
        assertTrue(NativeCore.KEY_R != 0)
        assertTrue(NativeCore.KEY_L3 != 0)
        assertTrue(NativeCore.KEY_R3 != 0)
        assertTrue(NativeCore.KEY_TV != 0)
        assertTrue(NativeCore.KEY_HOME != 0)
    }

    @Test
    fun emulatorActivityInitializesKeysBeforeNativeCreateAndEnforcesBackCallbackAndRule23() {
        val root = resolveRepoRoot()
        val emuKt = File(root, "app/src/main/java/com/stormwiiu/emulator/ui/emulator/EmulatorActivity.kt")
            .readText(Charsets.UTF_8)
        val preinitIdx = emuKt.indexOf("nativePreinitSystemPaths(")
        val createIdx = emuKt.indexOf("NativeCore.nativeCreate()")
        assertTrue("nativePreinitSystemPaths must be called", preinitIdx >= 0)
        assertTrue("nativeCreate must be called", createIdx >= 0)
        assertTrue("BUG 2: nativePreinitSystemPaths must run BEFORE nativeCreate()", preinitIdx < createIdx)
        assertTrue("Rule 6: OnBackPressedCallback must be registered", emuKt.contains("OnBackPressedCallback(true)"))
        assertTrue("BUG 4: GL continuous render mode must be set", emuKt.contains("RENDERMODE_CONTINUOUSLY"))

        val pauseKt = File(root, "app/src/main/java/com/stormwiiu/emulator/ui/emulator/PauseMenuOverlay.kt")
            .readText(Charsets.UTF_8)
        assertFalse("Rule 23: PauseMenu must NOT have virtual 1P/2P port switcher", pauseKt.contains("setActiveVirtualPort"))
    }

    @Test
    fun romEntryCloudSgwGuardWorksCleanly() {
        val cloud = RomEntry(
            uriString = "sgw://game/42",
            fileName = "Mario Kart 8.wua",
            internalTitle = "Mario Kart 8",
            platform = NativeCore.PLATFORM_WII_U,
            gameCode = "AMKE",
            region = "USA",
            crc32 = 1234L,
            md5 = "abc",
            romSize = 1024L,
            hwFlags = 0,
            isCloudSgw = true,
            sgwGameId = 42,
        )
        assertTrue(cloud.isCloudSgw)
        assertEquals("Mario Kart 8", cloud.displayTitle)
    }

    @Test
    fun vulkanDriversAndStableUpdaterMatchRequirements() {
        val repos = VulkanDriverRepository.ALL_REPOSITORIES
        val storm = repos.first { it.id == "storm_driver" }
        assertTrue(storm.repoPath.contains("ReiKatari"))
        assertTrue(repos.any { it.id == "malisx2" && it.repoPath == "bmdhacks/malisx2" })

        val root = resolveRepoRoot()
        val updaterKt = File(root, "app/src/main/java/com/stormwiiu/emulator/update/StormUpdateMirrorClient.kt")
            .readText(Charsets.UTF_8)
        assertFalse("Beta update toggle must not exist", updaterKt.contains("includePrerelease: Boolean = true"))
        assertTrue(updaterKt.contains("ReiKatari/STORM_WII_U"))
    }

    @Test
    fun allThreePlatformBezelSetsAndDropdownIconsAreDeployedOnAndroidAndWindows() {
        val root = resolveRepoRoot()
        val bezelStyles = listOf(
            "classic_cartridge", "cyber_arcade", "hardware_art",
            "museum_dark", "retro_magazine", "super_border"
        )
        val plats = listOf("wiiu", "wiiu_shop", "wiiu_homebrew")
        for (p in plats) {
            for (b in bezelStyles) {
                assertTrue("Android bezel missing $p/$b.webp", File(root, "app/src/main/assets/bezels/$p/$b.webp").isFile)
                assertTrue("Android portrait bezel missing $p/${b}_portrait.webp", File(root, "app/src/main/assets/bezels/$p/${b}_portrait.webp").isFile)
                assertTrue("Windows bezel missing $p/$b.webp", File(root, "windows/assets/bezels/$p/$b.webp").isFile)
                assertTrue("Windows portrait bezel missing $p/${b}_portrait.webp", File(root, "windows/assets/bezels/$p/${b}_portrait.webp").isFile)
            }
        }
        for (icon in listOf("ic_plat_all.png", "ic_plat_wiiu.png", "ic_plat_wiiu_shop.png", "ic_plat_wiiu_homebrew.png")) {
            assertTrue("Android icon missing $icon", File(root, "app/src/main/res/drawable-nodpi/$icon").isFile)
        }
        assertTrue("Windows bezel manifest missing", File(root, "windows/assets/bezels/bezel_manifest.json").isFile)
        assertTrue("Windows skins3d manifest missing", File(root, "windows/assets/skins3d/skins3d_manifest.json").isFile)
        assertTrue("Windows TV card missing", File(root, "windows/assets/tv_card_indian_head.png").isFile)
        assertTrue("Windows guide missing", File(root, "windows/assets/guide/01_library.png").isFile)
        val winSpec = File(root, "windows/src/spec.rs").readText(Charsets.UTF_8)
        assertTrue(winSpec.contains("SGW_SLUG: &str = \"STORM_WII_U\""))
        assertTrue(winSpec.contains("Wii U"))
    }
}
