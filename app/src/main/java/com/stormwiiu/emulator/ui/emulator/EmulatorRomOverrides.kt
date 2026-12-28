package com.stormwiiu.emulator.ui.emulator

import android.content.Context
import com.stormwiiu.emulator.data.RomRepository
import com.stormwiiu.emulator.model.LeftControlMode
import com.stormwiiu.emulator.model.RomEntry
import com.stormwiiu.emulator.model.SystemOverlayProfile
import com.stormwiiu.emulator.model.WiiUCoreConfig
import com.stormwiiu.emulator.ui.romdetails.PerGameOverridesState
import com.stormwiiu.emulator.ui.romdetails.StormPerGamePrefs
import ru.stormgames.wiiu.NativeCore

/**
 * Single Source of Truth for runtime consumption of all per-game `rom_override_*` keys.
 */
internal data class RuntimeRomOverrides(
    val overrides: PerGameOverridesState = PerGameOverridesState(),
    val filterOverride: Int = -1,
    val aspectOverride: Int = -1,
) {
    fun effectiveCoreId(global: Int = NativeCore.CORE_AUTO): Int =
        if (overrides.coreOverride >= 0) overrides.coreOverride else global

    fun effectiveCompilerMode(cfg: WiiUCoreConfig): Int =
        if (overrides.compilerOverride >= 0) {
            overrides.compilerOverride
        } else if (cfg.enableStormCompiler) {
            cfg.stormCompilerMode
        } else {
            NativeCore.COMPILER_ACCURACY
        }

    fun effectiveResolutionScale(global: Int, isThermalThrottled: Boolean): Int {
        if (isThermalThrottled) return 1
        return if (overrides.resolutionOverride in 1..4) overrides.resolutionOverride else global
    }

    fun effectiveFilter(global: Int): Int =
        if (filterOverride >= 0) filterOverride else global

    fun effectiveAspect(global: Int): Int =
        if (aspectOverride in 0..2) aspectOverride else global

    fun effectiveShaderPath(global: String): String = when {
        overrides.shaderOverride == "off" -> ""
        overrides.shaderOverride.isNotEmpty() -> overrides.shaderOverride
        else -> global
    }

    fun effectiveBezelStyle(global: String, autoOrient: Boolean, isLandscape: Boolean): String = when {
        overrides.bezelOverride.isNotEmpty() -> overrides.bezelOverride
        autoOrient && isLandscape -> if (global.isBlank() || global.equals("none", ignoreCase = true)) "hardware_art" else global
        else -> global
    }

    fun effectiveSkinKey(global: String): String =
        overrides.skinOverride.ifEmpty { global }

    fun effectiveSkinEnabled(global: Boolean, autoOrient: Boolean, isLandscape: Boolean): Boolean = when {
        overrides.skinOverride.equals("none", ignoreCase = true) -> false
        overrides.skinOverride.isNotEmpty() -> true
        autoOrient -> !isLandscape
        else -> global
    }

    fun effectiveAudioLatencyMs(global: Int): Int =
        if (overrides.audioLatencyOverride > 0) overrides.audioLatencyOverride else global

    fun effectiveStereoPanorama(global: Int): Int =
        if (overrides.stereoPanoramaOverride >= 0) overrides.stereoPanoramaOverride else global

    fun effectiveCheatsEnabled(): Boolean = overrides.cheatsEnabledOverride != 0

    fun applyToOverlayProfile(base: SystemOverlayProfile): SystemOverlayProfile {
        val leftModeKey = when (overrides.dpadStyleOverride) {
            StormPerGamePrefs.DPAD_CROSS -> LeftControlMode.DPAD.key
            StormPerGamePrefs.DPAD_STICK -> LeftControlMode.STICK.key
            StormPerGamePrefs.DPAD_FLOATING -> LeftControlMode.FLOATING_STICK.key
            else -> base.leftControlMode
        }
        val effAspect = if (aspectOverride in 0..2) aspectOverride else null
        return base.copy(
            shaderOverlay = effectiveFilter(base.shaderOverlay),
            retroArchShaderPath = effectiveShaderPath(base.retroArchShaderPath),
            bezelStyle = overrides.bezelOverride.ifEmpty { base.bezelStyle },
            layoutPreset = overrides.overlayLayoutOverride.ifEmpty { base.layoutPreset },
            leftControlMode = leftModeKey,
            portraitScreen = if (effAspect != null) base.portraitScreen.copy(aspectMode = effAspect) else base.portraitScreen,
            landscapeScreen = if (effAspect != null) base.landscapeScreen.copy(aspectMode = effAspect) else base.landscapeScreen,
        )
    }

    companion object {
        fun load(context: Context, rom: RomEntry?): RuntimeRomOverrides {
            if (rom == null) return RuntimeRomOverrides()
            val romKey = RomRepository.getRomStorageKey(rom)
            if (romKey.isBlank()) return RuntimeRomOverrides()
            val prefs = context.getSharedPreferences(StormPerGamePrefs.PREFS_NAME, Context.MODE_PRIVATE)
            return RuntimeRomOverrides(
                overrides = StormPerGamePrefs.load(prefs, romKey, rom.coreOverride),
                filterOverride = prefs.getInt("${StormPerGamePrefs.KEY_FILTER}$romKey", -1),
                aspectOverride = prefs.getInt("${StormPerGamePrefs.KEY_ASPECT}$romKey", -1),
            )
        }
    }
}
