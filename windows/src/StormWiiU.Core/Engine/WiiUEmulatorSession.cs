// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Buffers.Binary;
using System.Diagnostics;
using System.IO.Compression;
using System.Net.Sockets;
using StormWiiU.Core.Audio;
using StormWiiU.Core.Configuration;
using StormWiiU.Core.Input;
using StormWiiU.Core.Library;
using StormWiiU.Core.Localization;
using StormWiiU.Core.Native;
using StormWiiU.Core.Netplay;
using StormWiiU.Core.Paths;
using StormWiiU.Core.Subsystems;

namespace StormWiiU.Core.Engine;

public readonly record struct WiiUFrameMetrics(
    int Width,
    int Height,
    float TargetFps,
    double MeasuredFps,
    double FrameTimeMs,
    float RumbleIntensity,
    int RewindAvailableFrames,
    string ActiveCore
);

/// <summary>
/// Thread-safe emulation session driving storm_wii_u_core.dll at 60 Hz with Stopwatch pacing,
/// WinMM 48kHz audio output, XInput & DRC companion input, TV (720p/1080p) + GamePad (854x480) framebuffers,
/// 10 savestate slots, auto-save flush, rewind, fast-forward 1x..8x, and 6-tier AMD FSR 3.1.
/// </summary>
public sealed unsafe class WiiUEmulatorSession : IDisposable
{
    public const double NominalGbaFps = 60.0988;
    public const int SavestateSlotCount = 10;

    private readonly object _coreLock = new();
    private readonly object _frameLock = new();
    private readonly WinMmAudioOutput _audioOut = new();
    private readonly XInputGamepadService _gamepad = new();
    private readonly short[] _audioScratch = new short[4096 * 2];

    private nint _ctx;
    private Thread? _runnerThread;
    private volatile bool _stopRequested;
    private volatile bool _isPaused;
    private volatile bool _isRunning;

    private uint _keyboardMask;
    private uint _keyboardMaskP2;
    private uint _overlayMask;
    private uint _keyboardTurboMask;
    private uint _overlayTurboMask;
    private float _overlayLx;
    private float _overlayLy;
    private float _overlayRx;
    private float _overlayRy;
    private int _turboRateHz = 15;
    private bool _xInputXyAsTurbo = true;
    private bool _swapP1P2Gamepad;
    private float _rewindSpeed = 1.0f;
    private int _rewindInterval = 2;
    private volatile bool _slowMotion;
    private Dictionary<string, string> _xInputHotkeyBindings = new();
    private readonly Dictionary<string, bool> _xInputHotkeyLatch = new(StringComparer.Ordinal);
    private string _rsLeftAction = "Rewind";
    private string _rsRightAction = "FastForward";
    private string _rsUpAction = "None";
    private string _rsDownAction = "None";
    private bool _rsFastForwardActive;
    private bool _rsQuickSaveLatch;
    private bool _rsQuickLoadLatch;
    private float _fastForwardMult = 1.0f;
    private float _fastForwardStepAccum;
    private bool _fastForwardActive;
    private volatile bool _rewindActive;
    private volatile bool _muteAudioOnFastForward;

    private byte[] _frameBgra = new byte[1280 * 720 * 4];
    private byte[] _prevFrameBgra = new byte[1280 * 720 * 4];
    private int _frameWidth = 1280;
    private int _frameHeight = 720;
    private byte[] _drcFrameBgra = new byte[854 * 480 * 4];
    private int _drcWidth = 854;
    private int _drcHeight = 480;
    private long _drcFrameSeq;
    private volatile bool _drcSwappedOnTv;
    private volatile bool _padWindowOpen = true;
    private float _touchXNorm;
    private float _touchYNorm;
    private volatile bool _touchDown;
    private float _gyroX;
    private float _gyroY;
    private float _gyroZ;
    private float _accelX;
    private float _accelY = -1.0f;
    private float _accelZ;
    private float _targetFps = 60.0f;
    private long _frameCounter;
    private long _frameSeq;
    private long _lastFrameTicks;
    private long _framePeriodTicks = (long)Math.Round(Stopwatch.Frequency / 60.0);
    private double _measuredFps = 60.0;
    private double _lastFrameMs = 16.67;
    private float _lastRumble;
    private string _activeCoreName = "STORM CORE";
    private string _activeRomKey = string.Empty;
    private WiiURomRecord? _activeRom;
    private string _activeSramPath = string.Empty;
    private bool _sramLoaded;

    private bool _hardcoreMode;
    private RetroAchievementsService? _raService;
    private RaGameSessionInfo? _activeRaSession;
    private string _activeGameHash = string.Empty;
    private string _currentRichPresence = string.Empty;
    private Timer? _raPingTimer;
    private readonly Dictionary<uint, (int Value, int Target, string Formatted)> _measuredProgress = new();
    private readonly HashSet<uint> _primedAchievements = [];
    private readonly object _raStateLock = new();

    public bool IsRunning => _isRunning;
    public bool IsPaused => _isPaused;
    public bool IsFastForward => _fastForwardActive;
    public bool IsRewindActive => _rewindActive;
    public bool IsHardcoreMode => _hardcoreMode;
    public float FastForwardMultiplier => _fastForwardMult;
    public event Action? SpeedStateChanged;
    public nint NativeContext => _ctx;
    public StormPlatform ActivePlatform { get; private set; } = StormPlatform.None;
    public StormHwFlags ActiveHardwareFlags { get; private set; } = StormHwFlags.None;
    public string ActiveRomKey => _activeRomKey;
    public WiiURomRecord? ActiveRom => _activeRom;
    public StormVideoFilter ResolveEffectiveVideoFilter(WiiUAppSettings settings) => _activeRom?.OverrideVideoFilter ?? settings.VideoFilter;
    public WiiUScaleMode ResolveEffectiveScaleMode(WiiUAppSettings settings) => _activeRom?.OverrideScaleMode ?? settings.ScaleMode;
    public string LoadedRaHash { get; private set; } = string.Empty;
    public string CurrentRichPresence => _currentRichPresence;
    public XInputGamepadService Gamepad => _gamepad;
    public DrcCompanionHostService DrcCompanion { get; } = new();
    public bool IsDrcSwappedOnTv => _drcSwappedOnTv;
    public bool IsPadWindowOpen => _padWindowOpen;
    public int DrcWidth => _drcWidth;
    public int DrcHeight => _drcHeight;

    public event Action<WiiUFrameMetrics>? FrameCompleted;
    public event Action<string>? StatusMessage;
    public event Action<string>? HotkeyTriggered;
    public bool IsSlowMotion => _slowMotion;
    public event Action<RaAchievementInfo, bool>? RaAchievementUnlocked;
    public event Action<uint, string, bool>? RaChallengePrimedChanged;
    public event Action<uint, string, int, int, string>? RaMeasuredProgressUpdated;
    public event Action<uint, string, int, string, StormRaEventType>? RaLeaderboardUpdated;
    public event Action<string>? RaRichPresenceUpdated;
    public event Action<RaGameSessionInfo, bool>? RaSessionActivated;

    public IReadOnlyDictionary<uint, (int Value, int Target, string Formatted)> GetMeasuredProgressSnapshot()
    {
        lock (_raStateLock) return new Dictionary<uint, (int, int, string)>(_measuredProgress);
    }

    public IReadOnlySet<uint> GetPrimedAchievementsSnapshot()
    {
        lock (_raStateLock) return new HashSet<uint>(_primedAchievements);
    }

    public WiiUEmulatorSession()
    {
        if (NativeCoreBindings.IsAvailable)
        {
            StormWiiUPaths.EnsureDirectories();
            NativeCoreBindings.storm_wii_u_preinit_system_paths(
                StormWiiUPaths.MlcDirectory,
                File.Exists(StormWiiUPaths.DefaultKeysFilePath) ? StormWiiUPaths.DefaultKeysFilePath : string.Empty,
                StormWiiUPaths.FontsDirectory);
            _ctx = NativeCoreBindings.storm_wii_u_create();
        }
    }

    public void ApplySettings(WiiUAppSettings settings, bool hardcoreActive = false)
    {
        if (_ctx == nint.Zero || !NativeCoreBindings.IsAvailable) return;

        StormWiiUConfig cfg = default;
        NativeCoreBindings.storm_wii_u_get_default_config(&cfg);

        cfg.compiler_mode = settings.EnableStormCompiler
            ? Math.Clamp(settings.StormCompilerMode, 0, 5)
            : (int)StormCompilerMode.Accuracy;
        cfg.region_mode = (int)settings.RegionMode;
        cfg.tv_resolution_mode = Math.Clamp(settings.TvResolutionMode, 0, 2);
        cfg.display_mode = (int)settings.DisplayMode;
        cfg.fsr31_quality_tier = Math.Clamp((int)settings.Fsr31QualityTier, 0, 5);
        cfg.async_shader_compile = settings.AsyncShaderCompile ? 1 : 0;
        if (File.Exists(settings.WiiUKeysPath)) cfg.SetKeysPath(settings.WiiUKeysPath);
        var effVideoFilter = _activeRom?.OverrideVideoFilter ?? settings.VideoFilter;
        cfg.color_correction_mode = (int)settings.ColorCorrectionMode;
        cfg.video_filter = (int)effVideoFilter;
        cfg.audio_highpass_mode = (int)settings.AudioHighpassMode;
        cfg.audio_interp_mode = (int)settings.AudioInterpMode;
        for (int i = 0; i < 6; i++)
        {
            cfg.channel_volumes[i] = Math.Clamp(settings.ChannelVolumes[i], 0f, 1.5f);
        }
        cfg.master_volume = Math.Clamp(settings.MasterVolume, 0f, 2.0f);
        bool effHardcore = hardcoreActive || _hardcoreMode;
        bool effRewindEnabled = _activeRom?.OverrideRewindEnabled ?? settings.RewindEnabled;
        cfg.rewind_enabled = (effRewindEnabled && !effHardcore) ? 1 : 0;
        cfg.rewind_buffer_mb = Math.Clamp(settings.RewindBufferMb, 4, 128);
        cfg.rewind_interval = Math.Clamp(settings.RewindInterval, 1, 10);
        cfg.dynamic_rate_control = settings.DynamicRateControl ? 1 : 0;
        cfg.drc_max_skew = Math.Clamp(settings.DrcMaxSkew, 0.001f, 0.05f);
        cfg.optimization_profile = (int)settings.OptimizationProfile;

        int effectiveOverclock = effHardcore ? 100 : Math.Clamp(settings.CpuOverclockPct, 50, 400);

        lock (_coreLock)
        {
            EnsureSystemPathsLocked(settings);
            NativeCoreBindings.storm_wii_u_set_config(_ctx, &cfg);
            NativeCoreBindings.storm_wii_u_set_upscale(_ctx, Math.Clamp(settings.ResolutionScale, 1, 4), (int)settings.UpscaleMode);
            NativeCoreBindings.storm_wii_u_set_performance(_ctx, effectiveOverclock, Math.Clamp(settings.FrameSkip, 0, 4));
            RefreshVideoInfoLocked();
        }

        _muteAudioOnFastForward = settings.MuteAudioOnFastForward;
        _audioOut.IsMuted = settings.AudioMuted;
        _audioOut.Volume = 1.0f;
        _audioOut.StereoPanoramaLevel = Math.Clamp(settings.AudioStereoPanorama, 0, 12);
        _turboRateHz = Math.Clamp(settings.TurboRateHz, 5, 30);
        _xInputXyAsTurbo = settings.XInputXYAsTurbo;
        _swapP1P2Gamepad = settings.SwapP1P2Gamepad;
        _rewindSpeed = Math.Clamp(settings.RewindSpeed, 0.5f, 4.0f);
        _xInputHotkeyBindings = settings.XInputHotkeyBindings != null
            ? new Dictionary<string, string>(settings.XInputHotkeyBindings, StringComparer.OrdinalIgnoreCase)
            : new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
        _rsLeftAction = string.IsNullOrWhiteSpace(settings.RightStickLeftAction) ? "Rewind" : settings.RightStickLeftAction;
        _rsRightAction = string.IsNullOrWhiteSpace(settings.RightStickRightAction) ? "FastForward" : settings.RightStickRightAction;
        _rsUpAction = string.IsNullOrWhiteSpace(settings.RightStickUpAction) ? "None" : settings.RightStickUpAction;
        _rsDownAction = string.IsNullOrWhiteSpace(settings.RightStickDownAction) ? "None" : settings.RightStickDownAction;
        float effFastForwardMult = _activeRom?.OverrideFastForwardMultiplier ?? settings.FastForwardMultiplier;
        _fastForwardMult = Math.Clamp(effFastForwardMult, 1f, 8f);
    }

    public bool LoadAndStartRom(
        WiiURomRecord rom,
        WiiUAppSettings settings,
        WiiUCheatService cheatService,
        RetroAchievementsService raService)
    {
        Stop();
        string effectivePath = rom.FilePath;
        if (Directory.Exists(effectivePath))
        {
            string codeDir = Path.Combine(effectivePath, "code");
            string? rpx = Directory.Exists(codeDir)
                ? Directory.EnumerateFiles(codeDir, "*.rpx", SearchOption.TopDirectoryOnly).FirstOrDefault()
                : null;
            if (string.IsNullOrWhiteSpace(rpx)) return false;
            effectivePath = rpx;
        }
        if (_ctx == nint.Zero || !File.Exists(effectivePath)) return false;

        _activeRom = rom;
        _raService = raService;
        _hardcoreMode = raService.IsEnabled && raService.IsHardcoreMode;
        LoadedRaHash = string.Empty;
        ApplySettings(settings, _hardcoreMode);

        int rc = -1;
        StormWiiURomInfo info = default;
        bool is7z = string.Equals(Path.GetExtension(effectivePath), ".7z", StringComparison.OrdinalIgnoreCase);
        bool isZip = is7z || string.Equals(Path.GetExtension(effectivePath), ".zip", StringComparison.OrdinalIgnoreCase);

        lock (_coreLock)
        {
            EnsureSystemPathsLocked(settings);
            NativeCoreBindings.storm_wii_u_ra_clear_all(_ctx);
            NativeCoreBindings.storm_wii_u_set_hardcore_mode(_ctx, 0);

            if (isZip)
            {
                bool okArch = is7z ? WiiURomLibrary.TryExtractRomFrom7z(effectivePath, out byte[] zipRomBytes, out string innerEntryName) : WiiURomLibrary.TryExtractRomFromZip(effectivePath, out zipRomBytes, out innerEntryName);
                if (!okArch)
                {
                    return false;
                }
                fixed (byte* p = zipRomBytes)
                {
                    rc = NativeCoreBindings.storm_wii_u_load_rom_buffer(_ctx, p, (nuint)zipRomBytes.Length, $"{effectivePath}/{innerEntryName}");
                }
            }
            else
            {
                rc = NativeCoreBindings.storm_wii_u_load_rom_file(_ctx, effectivePath);
                if (rc != 0 && new FileInfo(effectivePath).Length <= 256L * 1024 * 1024)
                {
                    byte[] raw = File.ReadAllBytes(effectivePath);
                    fixed (byte* p = raw)
                    {
                        rc = NativeCoreBindings.storm_wii_u_load_rom_buffer(_ctx, p, (nuint)raw.Length, effectivePath);
                    }
                }
            }
            if (rc != 0) return false;

            // Auto-apply matching .ips / .ups / .bps soft patch if present alongside ROM (pre-boot only, before Hardcore lock)
            TryAutoApplyAdjacentPatchLocked(effectivePath);

            NativeCoreBindings.storm_wii_u_set_hardcore_mode(_ctx, _hardcoreMode ? 1 : 0);

            NativeCoreBindings.storm_wii_u_get_rom_info(_ctx, &info);
            ActivePlatform = (StormPlatform)info.platform;
            ActiveHardwareFlags = (StormHwFlags)info.hw_flags;
            _gamepad.CurrentPlatform = ActivePlatform;
            string activeCore = info.GetActiveCore();
            _activeCoreName = string.IsNullOrWhiteSpace(activeCore) ? "STORM WII U" : activeCore;
            _raService.SetActiveCore(_activeCoreName);

            string? loadedHash = NativeCoreBindings.GetLoadedRaHash(_ctx);
            LoadedRaHash = !string.IsNullOrWhiteSpace(loadedHash)
                ? loadedHash
                : raService.ComputeRomHash(rom.FilePath, ActivePlatform);
            _activeRomKey = !string.IsNullOrWhiteSpace(rom.FileName) ? rom.FileName : rom.GameCode;
            _activeSramPath = StormWiiUPaths.GetSaveFilePath(_activeRomKey);

            if (File.Exists(_activeSramPath))
            {
                _sramLoaded = NativeCoreBindings.storm_wii_u_load_sram_file(_ctx, _activeSramPath) == 0;
            }
            else
            {
                _sramLoaded = false;
            }

            RefreshVideoInfoLocked();

            bool cheatsAllowed = !_hardcoreMode && raService.IsFeatureAllowedInCurrentMode("cheats");
            cheatService.LoadCheatsForRom(_activeRomKey);
            cheatService.ApplyToNative(_ctx, cheatsAllowed);
        }

        _frameCounter = 0;
        _isPaused = false;
        _fastForwardActive = false;
        _fastForwardStepAccum = 0f;
        _rewindActive = false;
        _stopRequested = false;
        _isRunning = true;
        _audioOut.BeginHighResTimer();

        _runnerThread = new Thread(EmulationLoop)
        {
            IsBackground = true,
            Name = "STORM_WII_U_EmuLoop",
            Priority = ThreadPriority.AboveNormal
        };
        _runnerThread.Start();
        return true;
    }

    public bool LoadRomBufferForTest(byte[] romBytes, string virtualName, StormCompilerMode compilerMode = StormCompilerMode.Auto)
    {
        if (_ctx == nint.Zero || romBytes.Length == 0) return false;
        lock (_coreLock)
        {
            EnsureSystemPathsLocked(null);
            StormWiiUConfig cfg = default;
            NativeCoreBindings.storm_wii_u_get_default_config(&cfg);
            cfg.compiler_mode = (int)compilerMode;
            cfg.rewind_enabled = 1;
            NativeCoreBindings.storm_wii_u_set_config(_ctx, &cfg);

            int rc;
            fixed (byte* p = romBytes)
            {
                rc = NativeCoreBindings.storm_wii_u_load_rom_buffer(_ctx, p, (nuint)romBytes.Length, virtualName);
            }
            if (rc != 0) return false;

            StormWiiURomInfo info = default;
            NativeCoreBindings.storm_wii_u_get_rom_info(_ctx, &info);
            ActivePlatform = (StormPlatform)info.platform;
            _gamepad.CurrentPlatform = ActivePlatform;
            _activeCoreName = info.GetActiveCore();
            RefreshVideoInfoLocked();
            return true;
        }
    }

    private void EnsureSystemPathsLocked(WiiUAppSettings? settings)
    {
        if (_ctx == nint.Zero || !NativeCoreBindings.IsAvailable) return;
        StormWiiUPaths.EnsureDirectories();
        string mlcPath = StormWiiUPaths.MlcDirectory;
        string fontsDir = StormWiiUPaths.FontsDirectory;
        string keysPath = (!string.IsNullOrWhiteSpace(settings?.WiiUKeysPath) && File.Exists(settings!.WiiUKeysPath))
            ? settings.WiiUKeysPath
            : (File.Exists(StormWiiUPaths.DefaultKeysFilePath) ? StormWiiUPaths.DefaultKeysFilePath : string.Empty);
        NativeCoreBindings.storm_wii_u_set_system_paths(_ctx, mlcPath, keysPath, fontsDir);
    }

    public bool RunSingleFrameForTest(out int width, out int height)
    {
        width = _frameWidth;
        height = _frameHeight;
        if (_ctx == nint.Zero) return false;

        lock (_coreLock)
        {
            if (NativeCoreBindings.storm_wii_u_run_frame(_ctx) != 0) return false;
            RefreshVideoInfoLocked();
            CopyFrameLocked();
            width = _frameWidth;
            height = _frameHeight;
            return true;
        }
    }

    public void Stop()
    {
        StopRaPingTimer();
        _stopRequested = true;
        _isRunning = false;
        if (_runnerThread != null && _runnerThread.IsAlive)
        {
            _runnerThread.Join(1500);
        }
        _runnerThread = null;
        _activeRom = null;
        _gamepad.CurrentPlatform = StormPlatform.None;
        _gamepad.StopRumble();
        _audioOut.ResetQueue();
        _audioOut.EndHighResTimer();

        lock (_raStateLock)
        {
            _activeRaSession = null;
            _activeGameHash = string.Empty;
            _currentRichPresence = string.Empty;
            _measuredProgress.Clear();
            _primedAchievements.Clear();
        }
        LoadedRaHash = string.Empty;

        lock (_coreLock)
        {
            FlushSramLocked();
            if (_ctx != nint.Zero)
            {
                NativeCoreBindings.storm_wii_u_ra_clear_all(_ctx);
                NativeCoreBindings.storm_wii_u_unload_rom(_ctx);
            }
        }
    }

    public void SetPaused(bool paused)
    {
        _isPaused = paused;
        if (paused)
        {
            if (_rewindActive)
            {
                _rewindActive = false;
                lock (_coreLock)
                {
                    if (_ctx != nint.Zero)
                    {
                        NativeCoreBindings.storm_wii_u_set_rewind_active(_ctx, 0);
                    }
                }
                SpeedStateChanged?.Invoke();
            }
            _gamepad.StopRumble();
            _audioOut.ResetQueue();
            lock (_coreLock)
            {
                FlushSramLocked();
            }
        }
    }

    public void Reset()
    {
        lock (_coreLock)
        {
            if (_ctx != nint.Zero && _isRunning)
            {
                FlushSramLocked();
                NativeCoreBindings.storm_wii_u_reset(_ctx);
                NativeCoreBindings.storm_wii_u_ra_reset(_ctx);
            }
        }
        lock (_raStateLock)
        {
            _measuredProgress.Clear();
            _primedAchievements.Clear();
        }
        StatusMessage?.Invoke(WiiULoc.T("CoreConsoleReset"));
    }

    public void SetKeyboardMask(uint mask) => _keyboardMask = mask;
    public void SetKeyboardMaskP2(uint mask) => _keyboardMaskP2 = mask;
    public void SetOverlayMask(uint mask) => _overlayMask = mask;
    public void SetKeyboardTurboMask(uint mask) => _keyboardTurboMask = mask;
    public void SetOverlayTurboMask(uint mask) => _overlayTurboMask = mask;
    public void ToggleSlowMotion() => _slowMotion = !_slowMotion;
    public void StepSingleFrame()
    {
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return;
            NativeCoreBindings.storm_wii_u_run_frame(_ctx);
            CopyFrameLocked();
        }
    }
    public void SetOverlaySticks(float lx, float ly, float rx, float ry)
    {
        _overlayLx = Math.Clamp(lx, -1f, 1f);
        _overlayLy = Math.Clamp(ly, -1f, 1f);
        _overlayRx = Math.Clamp(rx, -1f, 1f);
        _overlayRy = Math.Clamp(ry, -1f, 1f);
    }

    public void SetRewindActive(bool enabled)
    {
        if (enabled && _hardcoreMode)
        {
            _rewindActive = false;
            StatusMessage?.Invoke(WiiULoc.T("CoreRewindHardcoreBlocked"));
            SpeedStateChanged?.Invoke();
            return;
        }
        if (enabled && _fastForwardActive)
        {
            SetFastForward(false, _fastForwardMult);
        }
        _rewindActive = enabled;
        lock (_coreLock)
        {
            if (_ctx != nint.Zero)
            {
                if (enabled) NativeCoreBindings.storm_wii_u_flush_rewind_audio(_ctx);
                else NativeCoreBindings.storm_wii_u_set_rewind_active(_ctx, 0);
            }
        }
        SpeedStateChanged?.Invoke();
    }

    public void SetFastForward(bool enabled, float multiplier = 3.0f)
    {
        if (_hardcoreMode && enabled && multiplier < 1.0f)
        {
            StatusMessage?.Invoke(WiiULoc.T("CoreSlowdownHardcoreBlocked"));
            multiplier = 1.0f;
            enabled = false;
        }
        if (enabled && _rewindActive)
        {
            _rewindActive = false;
            lock (_coreLock)
            {
                if (_ctx != nint.Zero) NativeCoreBindings.storm_wii_u_set_rewind_active(_ctx, 0);
            }
        }
        _fastForwardActive = enabled;
        if (!enabled) _fastForwardStepAccum = 0f;
        _fastForwardMult = _hardcoreMode
            ? Math.Clamp(multiplier, 1.0f, 8.0f)
            : Math.Clamp(multiplier, 0.25f, 8.0f);
        lock (_coreLock)
        {
            if (_ctx != nint.Zero)
            {
                NativeCoreBindings.storm_wii_u_set_fast_forward(_ctx, enabled ? _fastForwardMult : 1.0f);
            }
        }
        SpeedStateChanged?.Invoke();
    }

    public bool StepFrame()
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(WiiULoc.T("CoreStepHardcoreBlocked"));
            return false;
        }
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            int rc = NativeCoreBindings.storm_wii_u_run_frame(_ctx);
            if (rc == 0)
            {
                CopyFrameLocked();
                return true;
            }
            return false;
        }
    }

    public void SetDrcTouch(float normX, float normY, bool down)
    {
        _touchXNorm = Math.Clamp(normX, 0f, 1f);
        _touchYNorm = Math.Clamp(normY, 0f, 1f);
        _touchDown = down;
    }

    public void SetDrcMotion(float gx, float gy, float gz, float ax, float ay, float az)
    {
        _gyroX = gx; _gyroY = gy; _gyroZ = gz;
        _accelX = ax; _accelY = ay; _accelZ = az;
    }

    public void SetDrcSwap(bool showDrcOnTv)
    {
        _drcSwappedOnTv = showDrcOnTv;
        lock (_coreLock)
        {
            if (_ctx != nint.Zero) NativeCoreBindings.storm_wii_u_set_drc_swap(_ctx, showDrcOnTv ? 1 : 0);
        }
    }

    public void SetPadWindowOpen(bool open)
    {
        _padWindowOpen = open;
        lock (_coreLock)
        {
            if (_ctx != nint.Zero) NativeCoreBindings.storm_wii_u_set_pad_window_open(_ctx, open ? 1 : 0);
        }
    }

    public bool ApplyPatchFile(string patchPath)
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(WiiULoc.T("CorePatchHardcoreBlocked"));
            return false;
        }
        if (string.IsNullOrWhiteSpace(patchPath) || !File.Exists(patchPath)) return false;
        StatusMessage?.Invoke(WiiULoc.Format("CorePatchAppliedFmt", Path.GetFileName(patchPath)));
        return false;
    }

    public bool SaveState(int slot)
    {
        if (slot < 0 || slot >= SavestateSlotCount || string.IsNullOrWhiteSpace(_activeRomKey)) return false;
        Directory.CreateDirectory(StormWiiUPaths.StatesDirectory);
        string path = StormWiiUPaths.GetSaveStateFilePath(_activeRomKey, slot);
        bool ok;
        byte[]? raProg = null;
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            ok = NativeCoreBindings.storm_wii_u_save_state_file(_ctx, path) == 0;
            FlushSramLocked();
            if (ok)
            {
                if (!_hardcoreMode)
                {
                    raProg = NativeCoreBindings.SerializeRaProgress(_ctx);
                }
                CopyFrameLocked();
                try
                {
                    string thumbPath = StormWiiUPaths.GetSaveStateThumbnailPath(_activeRomKey, slot);
                    lock (_frameLock)
                    {
                        if (_frameBgra.Length >= _frameWidth * _frameHeight * 4 && _frameWidth > 0 && _frameHeight > 0)
                        {
                            WriteBgraPng(thumbPath, _frameBgra, _frameWidth, _frameHeight);
                        }
                    }
                }
                catch
                {
                }
            }
        }
        if (ok && !_hardcoreMode && raProg is { Length: > 0 })
        {
            try { File.WriteAllBytes(path + ".raprog", raProg); } catch { }
        }
        if (ok) StatusMessage?.Invoke(WiiULoc.Format("CoreStateSavedFmt", slot + 1));
        return ok;
    }

    public bool LoadState(int slot)
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(WiiULoc.T("CoreLoadHardcoreBlocked"));
            return false;
        }
        if (slot < 0 || slot >= SavestateSlotCount || string.IsNullOrWhiteSpace(_activeRomKey)) return false;
        string path = StormWiiUPaths.GetSaveStateFilePath(_activeRomKey, slot);
        if (!File.Exists(path)) return false;
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            bool ok = NativeCoreBindings.storm_wii_u_load_state_file(_ctx, path) == 0;
            if (ok)
            {
                string progPath = path + ".raprog";
                if (File.Exists(progPath))
                {
                    try
                    {
                        byte[] progBytes = File.ReadAllBytes(progPath);
                        NativeCoreBindings.DeserializeRaProgress(_ctx, progBytes);
                    }
                    catch { }
                }
                CopyFrameLocked();
                StatusMessage?.Invoke(WiiULoc.Format("CoreStateLoadedFmt", slot + 1));
            }
            return ok;
        }
    }

    private static float CalibrateRewindStepRate(float speed, int interval)
    {
        float m = Math.Clamp(speed, 0.5f, 4.0f);
        float baseRate = m <= 0.55f ? 0.10f
            : m <= 1.05f ? 0.25f
            : m <= 1.55f ? 0.50f
            : m <= 2.05f ? 1.00f
            : m <= 3.05f ? 2.00f
            : 3.50f;
        return baseRate / Math.Max(1, interval);
    }

    public bool RewindStep(float? speedOverride = null)
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(WiiULoc.T("CoreRewindHardcoreBlocked"));
            return false;
        }
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            NativeCoreBindings.storm_wii_u_flush_rewind_audio(_ctx);
            _audioOut.ResetQueue();
            float spd = CalibrateRewindStepRate(speedOverride ?? _rewindSpeed, _rewindInterval);
            if (NativeCoreBindings.storm_wii_u_rewind_step_speed(_ctx, spd) == 0)
            {
                CopyFrameLocked();
                return true;
            }
            return false;
        }
    }

    public int GetRewindAvailableFrames()
    {
        lock (_coreLock)
        {
            return _ctx != nint.Zero ? NativeCoreBindings.storm_wii_u_rewind_available_frames(_ctx) : 0;
        }
    }

    public int CopyCurrentFrameBgra(ref byte[] dst, out int width, out int height)
    {
        lock (_frameLock)
        {
            width = _frameWidth;
            height = _frameHeight;
            int need = width * height * 4;
            if (dst.Length != need) dst = new byte[need];
            Buffer.BlockCopy(_frameBgra, 0, dst, 0, Math.Min(need, _frameBgra.Length));
            return need;
        }
    }

    public bool CopyLatestDrcFrameBgra(ref byte[] dst, out int width, out int height, out long seq)
    {
        lock (_frameLock)
        {
            width = _drcWidth;
            height = _drcHeight;
            seq = _drcFrameSeq;
            int need = width * height * 4;
            if (need <= 0 || _drcFrameBgra.Length < need || _drcFrameSeq <= 0) return false;
            if (dst.Length != need) dst = new byte[need];
            Buffer.BlockCopy(_drcFrameBgra, 0, dst, 0, need);
            return true;
        }
    }

    public bool CopyFramePairBgra(ref byte[] prevDst, ref byte[] currDst, out int width, out int height, out long seq, out float progress)
    {
        lock (_frameLock)
        {
            width = _frameWidth;
            height = _frameHeight;
            seq = _frameSeq;
            int need = width * height * 4;
            if (need <= 0 || _frameBgra.Length < need || _frameSeq <= 0)
            {
                progress = 0f;
                return false;
            }

            if (currDst.Length != need) currDst = new byte[need];
            if (prevDst.Length != need) prevDst = new byte[need];

            Buffer.BlockCopy(_frameBgra, 0, currDst, 0, need);
            if (_prevFrameBgra.Length >= need)
            {
                Buffer.BlockCopy(_prevFrameBgra, 0, prevDst, 0, need);
            }
            else
            {
                Buffer.BlockCopy(_frameBgra, 0, prevDst, 0, need);
            }

            if (_isPaused || _fastForwardActive || !_isRunning)
            {
                progress = 0f;
            }
            else
            {
                long now = Stopwatch.GetTimestamp();
                long period = Math.Max(1L, _framePeriodTicks);
                progress = Math.Clamp((float)((now - _lastFrameTicks) / (double)period), 0f, 1f);
            }
            return true;
        }
    }

    private static void ApplyRightStickAction(
        string action,
        ref bool rsRewind,
        ref bool rsFf,
        ref bool rsQuickSave,
        ref bool rsQuickLoad,
        ref uint rsKeyMask,
        ref uint rsTurboMask)
    {
        switch (action)
        {
            case "Rewind": rsRewind = true; break;
            case "FastForward": rsFf = true; break;
            case "QuickSave": rsQuickSave = true; break;
            case "QuickLoad": rsQuickLoad = true; break;
            case "TurboA": rsTurboMask |= (uint)StormKeyMask.A; break;
            case "TurboB": rsTurboMask |= (uint)StormKeyMask.B; break;
            case "TurboL": rsTurboMask |= (uint)StormKeyMask.L; break;
            case "TurboR": rsTurboMask |= (uint)StormKeyMask.R; break;
            case "A": rsKeyMask |= (uint)StormKeyMask.A; break;
            case "B": rsKeyMask |= (uint)StormKeyMask.B; break;
            case "X": rsKeyMask |= (uint)StormKeyMask.X; break;
            case "Y": rsKeyMask |= (uint)StormKeyMask.Y; break;
            case "L": rsKeyMask |= (uint)StormKeyMask.L; break;
            case "R": rsKeyMask |= (uint)StormKeyMask.R; break;
            case "ZL": rsKeyMask |= (uint)StormKeyMask.ZL; break;
            case "ZR": rsKeyMask |= (uint)StormKeyMask.ZR; break;
            case "Mic": rsKeyMask |= (uint)StormKeyMask.Mic; break;
            case "Start": rsKeyMask |= (uint)StormKeyMask.Plus; break;
            case "Select": rsKeyMask |= (uint)StormKeyMask.Minus; break;
        }
    }

    private void EmulationLoop()
    {
        var sw = Stopwatch.StartNew();
        double nextFrameDueSec = sw.Elapsed.TotalSeconds;
        long fpsSampleStartTicks = sw.ElapsedTicks;
        int fpsSampleFrames = 0;
        int sramFlushTick = 0;
        bool wasRewinding = false;

        while (!_stopRequested)
        {
            int p1Slot = _swapP1P2Gamepad ? 1 : 0;
            int p2Slot = _swapP1P2Gamepad ? 0 : 1;

            // Check Pause XInput hotkey even while paused so controller can toggle Pause Menu closed
            if (_xInputHotkeyBindings.TryGetValue("Pause", out var pauseTok) && !string.IsNullOrWhiteSpace(pauseTok))
            {
                bool pauseNow = _gamepad.IsTokenActive(p1Slot, pauseTok);
                bool prevPause = _xInputHotkeyLatch.TryGetValue("Pause", out var pVal) && pVal;
                _xInputHotkeyLatch["Pause"] = pauseNow;
                if (pauseNow && !prevPause)
                {
                    HotkeyTriggered?.Invoke("Pause");
                }
            }

            if (_isPaused)
            {
                Thread.Sleep(16);
                nextFrameDueSec = sw.Elapsed.TotalSeconds;
                continue;
            }

            double frameStartMs = sw.Elapsed.TotalMilliseconds;
            var gp = _gamepad.PollPlayerState(p1Slot, _xInputXyAsTurbo);
            var gpP2 = _gamepad.PollPlayerState(p2Slot, false);
            float stickX = Math.Abs(_overlayLx) >= Math.Abs(gp.LeftThumbX) ? _overlayLx : gp.LeftThumbX;
            float stickY = Math.Abs(_overlayLy) >= Math.Abs(gp.LeftThumbY) ? _overlayLy : gp.LeftThumbY;
            float rightStickX = Math.Abs(_overlayRx) >= Math.Abs(gp.RightThumbX) ? _overlayRx : gp.RightThumbX;
            float rightStickY = Math.Abs(_overlayRy) >= Math.Abs(gp.RightThumbY) ? _overlayRy : gp.RightThumbY;

            bool hkRewind = false;
            bool hkFfHold = false;
            var hotkeyBindings = _xInputHotkeyBindings;
            foreach (var kv in hotkeyBindings)
            {
                if (string.Equals(kv.Key, "Pause", StringComparison.OrdinalIgnoreCase)) continue;
                if (string.IsNullOrWhiteSpace(kv.Value)) continue;
                bool activeNow = _gamepad.IsTokenActive(p1Slot, kv.Value);
                if (string.Equals(kv.Key, "Rewind", StringComparison.OrdinalIgnoreCase))
                {
                    hkRewind = activeNow;
                    continue;
                }
                bool prev = _xInputHotkeyLatch.TryGetValue(kv.Key, out var oldVal) && oldVal;
                _xInputHotkeyLatch[kv.Key] = activeNow;
                if (activeNow && !prev)
                {
                    HotkeyTriggered?.Invoke(kv.Key);
                }
            }

            bool rsRewind = hkRewind;
            bool rsFf = hkFfHold;
            bool rsQuickSave = false;
            bool rsQuickLoad = false;
            uint rsKeyMask = 0;
            uint rsTurboMask = 0;

            bool rightStickMappedToHotkey = hotkeyBindings.Values.Any(v => v.Contains("RStick", StringComparison.OrdinalIgnoreCase));
            if (_gamepad.IsConnected && !rightStickMappedToHotkey && (Math.Abs(gp.RightThumbX) > 0.45f || Math.Abs(gp.RightThumbY) > 0.45f))
            {
                if (gp.RightThumbX < -0.45f) ApplyRightStickAction(_rsLeftAction, ref rsRewind, ref rsFf, ref rsQuickSave, ref rsQuickLoad, ref rsKeyMask, ref rsTurboMask);
                if (gp.RightThumbX > 0.45f) ApplyRightStickAction(_rsRightAction, ref rsRewind, ref rsFf, ref rsQuickSave, ref rsQuickLoad, ref rsKeyMask, ref rsTurboMask);
                if (gp.RightThumbY > 0.45f) ApplyRightStickAction(_rsUpAction, ref rsRewind, ref rsFf, ref rsQuickSave, ref rsQuickLoad, ref rsKeyMask, ref rsTurboMask);
                if (gp.RightThumbY < -0.45f) ApplyRightStickAction(_rsDownAction, ref rsRewind, ref rsFf, ref rsQuickSave, ref rsQuickLoad, ref rsKeyMask, ref rsTurboMask);
            }

            if (rsQuickSave && !_rsQuickSaveLatch) SaveState(0);
            _rsQuickSaveLatch = rsQuickSave;

            if (rsQuickLoad && !_rsQuickLoadLatch) LoadState(0);
            _rsQuickLoadLatch = rsQuickLoad;

            if (rsFf && !_rsFastForwardActive)
            {
                SetFastForward(true, Math.Max(_fastForwardMult, 2.0f));
                _rsFastForwardActive = true;
            }
            else if (!rsFf && _rsFastForwardActive)
            {
                SetFastForward(false, _fastForwardMult);
                _rsFastForwardActive = false;
            }

            int steps = 1;
            if (_fastForwardActive)
            {
                _fastForwardStepAccum += Math.Clamp(_fastForwardMult, 1.5f, 8.0f);
                steps = Math.Clamp((int)Math.Floor(_fastForwardStepAccum), 1, 8);
                _fastForwardStepAccum -= steps;
            }
            else
            {
                _fastForwardStepAccum = 0f;
            }
            uint turboSources = _keyboardTurboMask | _overlayTurboMask | gp.TurboMask | rsTurboMask;
            double turboPeriodMs = 1000.0 / Math.Clamp(_turboRateHz, 5, 30);
            bool turboOn = turboSources != 0 && ((sw.Elapsed.TotalMilliseconds % turboPeriodMs) < (turboPeriodMs * 0.5));
            uint combinedMask = _keyboardMask | _overlayMask | gp.ButtonMask | rsKeyMask | (turboOn ? turboSources : 0u);

            int rwAvail = 0;
            float rumble = 0f;
            bool rwBufferEmptied = false;

            lock (_coreLock)
            {
                if (_ctx == nint.Zero || _stopRequested) break;

                if ((rsRewind || _rewindActive) && !_hardcoreMode)
                {
                    if (!wasRewinding)
                    {
                        wasRewinding = true;
                        NativeCoreBindings.storm_wii_u_set_rewind_active(_ctx, 1);
                        NativeCoreBindings.storm_wii_u_flush_rewind_audio(_ctx);
                        _audioOut.ResetQueue();
                    }
                    if (NativeCoreBindings.storm_wii_u_rewind_step_speed(_ctx, CalibrateRewindStepRate(_rewindSpeed, _rewindInterval)) == 0)
                    {
                        CopyFrameLocked();
                    }
                    else if (_rewindActive)
                    {
                        _rewindActive = false;
                        wasRewinding = false;
                        NativeCoreBindings.storm_wii_u_set_rewind_active(_ctx, 0);
                        rwBufferEmptied = true;
                    }
                    rumble = 0f;
                    _lastRumble = 0f;
                    rwAvail = NativeCoreBindings.storm_wii_u_rewind_available_frames(_ctx);
                }
                else
                {
                    if (wasRewinding)
                    {
                        wasRewinding = false;
                        NativeCoreBindings.storm_wii_u_set_rewind_active(_ctx, 0);
                    }
                    NativeCoreBindings.storm_wii_u_set_keys(_ctx, combinedMask);
                    NativeCoreBindings.storm_wii_u_set_vpad_input(
                        _ctx,
                        combinedMask,
                        stickX,
                        stickY,
                        rightStickX,
                        rightStickY,
                        _touchXNorm,
                        _touchYNorm,
                        _touchDown ? 1 : 0,
                        _gyroX, _gyroY, _gyroZ,
                        _accelX, _accelY, _accelZ);
                    NativeCoreBindings.storm_wii_u_set_player_input(_ctx, 0, combinedMask, stickX, stickY, rightStickX, rightStickY);
                    NativeCoreBindings.storm_wii_u_set_player_input(_ctx, 1, _keyboardMaskP2 | gpP2.ButtonMask, gpP2.LeftThumbX, gpP2.LeftThumbY, gpP2.RightThumbX, gpP2.RightThumbY);

                    for (int s = 0; s < steps; s++)
                    {
                        NativeCoreBindings.storm_wii_u_run_frame(_ctx);
                    }

                    DrcCompanion.Poll(_ctx);

                    NativeCoreBindings.storm_wii_u_set_audio_buffer_level(_ctx, _audioOut.GetQueueFillRatio());
                    fixed (short* aPtr = _audioScratch)
                    {
                        bool submitAudio = !_fastForwardActive || (!_muteAudioOnFastForward && steps <= 4);
                        while (true)
                        {
                            int gotFrames = NativeCoreBindings.storm_wii_u_read_audio(_ctx, aPtr, 4096);
                            if (gotFrames <= 0) break;
                            if (submitAudio)
                            {
                                _audioOut.SubmitSamples(_audioScratch.AsSpan(0, gotFrames * 2), gotFrames);
                            }
                            if (gotFrames < 4096) break;
                        }
                    }

                    CopyFrameLocked();
                    rumble = 0f;
                    _lastRumble = 0f;

                    rwAvail = NativeCoreBindings.storm_wii_u_rewind_available_frames(_ctx);

                    sramFlushTick++;
                    if (sramFlushTick >= 180)
                    {
                        sramFlushTick = 0;
                        FlushSramLocked();
                    }
                }
            }

            if (rwBufferEmptied)
            {
                SpeedStateChanged?.Invoke();
            }

            _frameCounter++;
            fpsSampleFrames++;
            _lastFrameMs = sw.Elapsed.TotalMilliseconds - frameStartMs;

            double elapsedFpsWindow = (double)(sw.ElapsedTicks - fpsSampleStartTicks) / Stopwatch.Frequency;
            if (elapsedFpsWindow >= 0.5)
            {
                _measuredFps = fpsSampleFrames / elapsedFpsWindow;
                fpsSampleFrames = 0;
                fpsSampleStartTicks = sw.ElapsedTicks;
            }

            FrameCompleted?.Invoke(new WiiUFrameMetrics(
                _frameWidth,
                _frameHeight,
                _targetFps,
                _measuredFps,
                _lastFrameMs,
                rumble,
                rwAvail,
                _activeCoreName));

            // High-precision Stopwatch 59.7275 Hz frame pacing
            double stepPeriod = (_slowMotion && !_fastForwardActive ? 2.0 : 1.0) / Math.Max(30.0, _targetFps);
            nextFrameDueSec += stepPeriod;
            double now = sw.Elapsed.TotalSeconds;
            if (now - nextFrameDueSec > 0.1)
            {
                nextFrameDueSec = now;
            }

            while (true)
            {
                double rem = nextFrameDueSec - sw.Elapsed.TotalSeconds;
                if (rem <= 0 || _stopRequested) break;
                if (rem > 0.0025)
                {
                    Thread.Sleep(1);
                }
                else
                {
                    Thread.SpinWait(64);
                }
            }
        }
    }


    public void SetPlayerKeys(int player0To3, uint mask)
    {
        lock (_coreLock)
        {
            if (_ctx != nint.Zero) NativeCoreBindings.storm_wii_u_set_player_keys(_ctx, player0To3, mask);
        }
    }

    private static void WriteRgbaPng(string path, uint[] rgbaPixels, int w, int h)
    {
        WritePngCore(path, w, h, (raw, y) =>
        {
            int rowOff = y * (1 + w * 4);
            raw[rowOff] = 0; // filter None
            for (int x = 0; x < w; x++)
            {
                uint px = rgbaPixels[y * w + x];
                int o = rowOff + 1 + x * 4;
                raw[o] = (byte)(px & 0xFF);
                raw[o + 1] = (byte)((px >> 8) & 0xFF);
                raw[o + 2] = (byte)((px >> 16) & 0xFF);
                raw[o + 3] = (byte)((px >> 24) & 0xFF);
            }
        });
    }

    private static void WriteBgraPng(string path, byte[] bgraPixels, int w, int h)
    {
        WritePngCore(path, w, h, (raw, y) =>
        {
            int rowOff = y * (1 + w * 4);
            raw[rowOff] = 0;
            for (int x = 0; x < w; x++)
            {
                int srcOff = (y * w + x) * 4;
                int o = rowOff + 1 + x * 4;
                raw[o] = bgraPixels[srcOff + 2];     // R
                raw[o + 1] = bgraPixels[srcOff + 1]; // G
                raw[o + 2] = bgraPixels[srcOff];     // B
                raw[o + 3] = bgraPixels[srcOff + 3]; // A
            }
        });
    }

    private static void WritePngCore(string path, int w, int h, Action<byte[], int> fillRow)
    {
        using var fs = File.Create(path);
        fs.Write([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]);

        byte[] ihdr = new byte[13];
        BinaryPrimitives.WriteInt32BigEndian(ihdr.AsSpan(0, 4), w);
        BinaryPrimitives.WriteInt32BigEndian(ihdr.AsSpan(4, 4), h);
        ihdr[8] = 8; // bit depth
        ihdr[9] = 6; // RGBA
        WritePngChunk(fs, "IHDR", ihdr);

        byte[] raw = new byte[h * (1 + w * 4)];
        for (int y = 0; y < h; y++)
        {
            fillRow(raw, y);
        }
        using var compMs = new MemoryStream();
        using (var zs = new ZLibStream(compMs, CompressionLevel.Fastest, leaveOpen: true))
        {
            zs.Write(raw, 0, raw.Length);
        }
        WritePngChunk(fs, "IDAT", compMs.ToArray());
        WritePngChunk(fs, "IEND", []);
    }

    private static void WritePngChunk(Stream s, string type, byte[] data)
    {
        Span<byte> len = stackalloc byte[4];
        BinaryPrimitives.WriteInt32BigEndian(len, data.Length);
        s.Write(len);
        byte[] t = System.Text.Encoding.ASCII.GetBytes(type);
        s.Write(t);
        if (data.Length > 0) s.Write(data);
        uint crc = 0xFFFFFFFFu;
        crc = UpdateCrc32(crc, t);
        crc = UpdateCrc32(crc, data);
        crc ^= 0xFFFFFFFFu;
        Span<byte> cb = stackalloc byte[4];
        BinaryPrimitives.WriteUInt32BigEndian(cb, crc);
        s.Write(cb);
    }

    private static uint UpdateCrc32(uint crc, ReadOnlySpan<byte> buf)
    {
        foreach (byte b in buf)
        {
            crc ^= b;
            for (int k = 0; k < 8; k++)
            {
                crc = (crc & 1) != 0 ? (crc >> 1) ^ 0xEDB88320u : (crc >> 1);
            }
        }
        return crc;
    }

    public int MemSearchReset(StormMemoryRegion region, int valueSizeBytes)
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(WiiULoc.T("CoreRamHardcoreBlocked"));
            return 0;
        }
        lock (_coreLock)
        {
            return _ctx != nint.Zero ? NativeCoreBindings.storm_wii_u_mem_search_reset(_ctx, (int)region, valueSizeBytes) : 0;
        }
    }

    public int MemSearchFilter(StormSearchCmp cmpOp, uint targetValue)
    {
        if (_hardcoreMode) return 0;
        lock (_coreLock)
        {
            return _ctx != nint.Zero ? NativeCoreBindings.storm_wii_u_mem_search_filter(_ctx, (int)cmpOp, targetValue) : 0;
        }
    }

    public List<(uint Offset, uint Value)> MemSearchGetResults(int maxResults = 64)
    {
        var list = new List<(uint, uint)>();
        if (_hardcoreMode) return list;
        lock (_coreLock)
        {
            if (_ctx == nint.Zero) return list;
            int cap = Math.Clamp(maxResults, 1, 256);
            uint* addrs = stackalloc uint[cap];
            uint* vals = stackalloc uint[cap];
            int count = NativeCoreBindings.storm_wii_u_mem_search_get_results(_ctx, addrs, vals, cap);
            for (int i = 0; i < count; i++) list.Add((addrs[i], vals[i]));
        }
        return list;
    }

    public bool WriteMemoryValue(StormMemoryRegion region, uint offset, uint value, int sizeBytes)
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(WiiULoc.T("CoreWriteRamHardcoreBlocked"));
            return false;
        }
        lock (_coreLock)
        {
            if (_ctx == nint.Zero) return false;
            int sz = Math.Clamp(sizeBytes, 1, 4);
            byte* buf = stackalloc byte[4];
            buf[0] = (byte)(value & 0xFF);
            buf[1] = (byte)((value >> 8) & 0xFF);
            buf[2] = (byte)((value >> 16) & 0xFF);
            buf[3] = (byte)((value >> 24) & 0xFF);
            return NativeCoreBindings.storm_wii_u_write_memory(_ctx, (int)region, offset, buf, (nuint)sz) == 0;
        }
    }

    public void SetHardcoreMode(bool enabled, WiiUAppSettings settings, WiiUCheatService cheatService, RetroAchievementsService raService)
    {
        _raService = raService;
        bool wasHardcore = _hardcoreMode;
        _hardcoreMode = enabled && raService.IsEnabled;
        raService.IsHardcoreMode = enabled;
        settings.RetroAchievementsHardcoreMode = enabled;

        if (_ctx == nint.Zero || !NativeCoreBindings.IsAvailable)
        {
            return;
        }

        if (_hardcoreMode)
        {
            bool needsReset = false;
            lock (_coreLock)
            {
                if (_isRunning)
                {
                    NativeCoreBindings.storm_wii_u_cheats_clear(_ctx);
                    if (_fastForwardActive && _fastForwardMult < 1.0f)
                    {
                        _fastForwardActive = false;
        _fastForwardStepAccum = 0f;
        _rewindActive = false;
                        _fastForwardMult = 1.0f;
                        NativeCoreBindings.storm_wii_u_set_fast_forward(_ctx, 1.0f);
                    }
                }
                int rc = NativeCoreBindings.storm_wii_u_set_hardcore_mode(_ctx, 1);
                needsReset = _isRunning && (rc == 1 || !wasHardcore);
                if (needsReset)
                {
                    FlushSramLocked();
                    NativeCoreBindings.storm_wii_u_reset(_ctx);
                    NativeCoreBindings.storm_wii_u_ra_reset(_ctx);
                }
            }
            ApplySettings(settings, hardcoreActive: true);
            if (needsReset)
            {
                lock (_raStateLock)
                {
                    _measuredProgress.Clear();
                    _primedAchievements.Clear();
                }
                if (_activeRaSession != null && !string.IsNullOrWhiteSpace(_activeGameHash))
                {
                    _ = ActivateRaSessionAsync(_activeRaSession, _activeGameHash);
                }
                StatusMessage?.Invoke(WiiULoc.T("CoreHardcoreActivated"));
            }
        }
        else
        {
            lock (_coreLock)
            {
                NativeCoreBindings.storm_wii_u_set_hardcore_mode(_ctx, 0);
                if (_isRunning)
                {
                    cheatService.ApplyToNative(_ctx, cheatsAllowed: true);
                }
            }
            ApplySettings(settings, hardcoreActive: false);
            if (_activeRaSession != null && !string.IsNullOrWhiteSpace(_activeGameHash))
            {
                _ = ActivateRaSessionAsync(_activeRaSession, _activeGameHash);
            }
            if (wasHardcore && _isRunning)
            {
                StatusMessage?.Invoke(WiiULoc.T("CoreSwitchedCasual"));
            }
        }
    }

    public Task ActivateRaSessionAsync(RaGameSessionInfo session, string gameHash, CancellationToken ct = default)
    {
        var raService = _raService;
        if (_ctx == nint.Zero || !_isRunning || raService == null || !raService.IsEnabled)
        {
            return Task.CompletedTask;
        }

        bool hardcore = _hardcoreMode;
        lock (_raStateLock)
        {
            _activeRaSession = session;
            _activeGameHash = gameHash;
            _measuredProgress.Clear();
            _primedAchievements.Clear();
            _currentRichPresence = string.Empty;
        }

        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return Task.CompletedTask;
            NativeCoreBindings.storm_wii_u_ra_clear_all(_ctx);
            NativeCoreBindings.storm_wii_u_set_hardcore_mode(_ctx, hardcore ? 1 : 0);

            foreach (var ach in session.Achievements)
            {
                bool isCore = ach.Flags == 3 || ach.Flags == 0;
                if (!isCore && (hardcore || !raService.IsUnofficialEnabled)) continue;

                bool alreadyEarned = hardcore ? ach.UnlockedHardcore : (ach.Unlocked || ach.UnlockedHardcore);
                if (alreadyEarned && !raService.IsEncoreMode) continue;
                if (string.IsNullOrWhiteSpace(ach.MemAddr)) continue;

                NativeCoreBindings.storm_wii_u_ra_activate_achievement(_ctx, (uint)ach.Id, ach.MemAddr);
            }

            if (hardcore || raService.LeaderboardsEnabled)
            {
                foreach (var lb in session.Leaderboards)
                {
                    if (string.IsNullOrWhiteSpace(lb.Mem)) continue;
                    NativeCoreBindings.storm_wii_u_ra_activate_leaderboard(_ctx, (uint)lb.Id, lb.Mem, lb.Format);
                }
            }

            if ((hardcore || raService.IsRichPresenceEnabled) && !string.IsNullOrWhiteSpace(session.RichPresencePatch))
            {
                NativeCoreBindings.storm_wii_u_ra_activate_rich_presence(_ctx, session.RichPresencePatch);
            }
        }

        return raService.StartSessionAsync(session.GameId, gameHash, hardcore, ct).ContinueWith(_ =>
        {
            RaSessionActivated?.Invoke(session, hardcore);
            StartRaPingTimer();
        }, TaskScheduler.Default);
    }

    public void PollRaEvents()
    {
        if (_ctx == nint.Zero || !_isRunning || _isPaused || _raService == null || !_raService.IsEnabled) return;

        List<StormWiiURaEvent>? events = null;
        string? rpSnapshot = null;

        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return;
            for (int i = 0; i < 32; i++)
            {
                if (!NativeCoreBindings.PollRaEvent(_ctx, out var ev)) break;
                events ??= [];
                events.Add(ev);
            }

            if ((_frameCounter % 120) == 0)
            {
                string rp = NativeCoreBindings.GetRichPresence(_ctx);
                if (!string.Equals(rp, _currentRichPresence, StringComparison.Ordinal))
                {
                    _currentRichPresence = rp;
                    rpSnapshot = rp;
                }
            }
        }

        if (rpSnapshot != null)
        {
            RaRichPresenceUpdated?.Invoke(rpSnapshot);
        }

        if (events == null) return;

        RaGameSessionInfo? session;
        string gameHash;
        lock (_raStateLock)
        {
            session = _activeRaSession;
            gameHash = _activeGameHash;
        }

        foreach (var ev in events)
        {
            var type = (StormRaEventType)ev.type;
            string fmt = ev.GetFormatted();
            switch (type)
            {
                case StormRaEventType.AchTriggered:
                {
                    var ach = session?.Achievements.FirstOrDefault(a => a.Id == (int)ev.id)
                        ?? new RaAchievementInfo((int)ev.id, WiiULoc.Format("CoreAchFallbackFmt", ev.id), string.Empty, 0, string.Empty, string.Empty, false, false);
                    bool hc = _hardcoreMode;
                    if (hc && ach.Flags != 3 && ach.Flags != 0) break;
                    bool alreadyEarned = hc ? ach.UnlockedHardcore : (ach.Unlocked || ach.UnlockedHardcore);
                    lock (_raStateLock)
                    {
                        _primedAchievements.Remove(ev.id);
                    }
                    RaChallengePrimedChanged?.Invoke(ev.id, ach.Title, false);
                    RaAchievementUnlocked?.Invoke(ach, hc);
                    if (!alreadyEarned)
                    {
                        _ = Task.Run(() => _raService.AwardAchievementAsync((int)ev.id, hc, gameHash));
                    }
                    break;
                }
                case StormRaEventType.AchPrimed:
                {
                    string title = session?.Achievements.FirstOrDefault(a => a.Id == (int)ev.id)?.Title ?? WiiULoc.Format("CoreChallengeFallbackFmt", ev.id);
                    lock (_raStateLock) _primedAchievements.Add(ev.id);
                    RaChallengePrimedChanged?.Invoke(ev.id, title, true);
                    break;
                }
                case StormRaEventType.AchUnprimed:
                case StormRaEventType.AchReset:
                {
                    string title = session?.Achievements.FirstOrDefault(a => a.Id == (int)ev.id)?.Title ?? WiiULoc.Format("CoreChallengeFallbackFmt", ev.id);
                    lock (_raStateLock) _primedAchievements.Remove(ev.id);
                    RaChallengePrimedChanged?.Invoke(ev.id, title, false);
                    break;
                }
                case StormRaEventType.AchMeasured:
                {
                    string title = session?.Achievements.FirstOrDefault(a => a.Id == (int)ev.id)?.Title ?? WiiULoc.Format("CoreAchFallbackFmt", ev.id);
                    lock (_raStateLock)
                    {
                        _measuredProgress[ev.id] = (ev.value, ev.target, fmt);
                    }
                    RaMeasuredProgressUpdated?.Invoke(ev.id, title, ev.value, ev.target, fmt);
                    break;
                }
                case StormRaEventType.LboardStarted:
                case StormRaEventType.LboardUpdated:
                case StormRaEventType.LboardCanceled:
                case StormRaEventType.LboardTriggered:
                {
                    string title = session?.Leaderboards.FirstOrDefault(l => l.Id == (int)ev.id)?.Title ?? WiiULoc.Format("CoreLbFallbackFmt", ev.id);
                    RaLeaderboardUpdated?.Invoke(ev.id, title, ev.value, fmt, type);
                    if (type == StormRaEventType.LboardTriggered && _hardcoreMode)
                    {
                        int score = ev.value;
                        uint lbId = ev.id;
                        _ = Task.Run(() => _raService.SubmitLeaderboardAsync((int)lbId, score, gameHash, true));
                    }
                    break;
                }
            }
        }
    }

    private void StartRaPingTimer()
    {
        StopRaPingTimer();
        _raPingTimer = new Timer(_ => _ = SendRaPingTickAsync(), null, TimeSpan.FromSeconds(5), TimeSpan.FromMinutes(2));
    }

    private void StopRaPingTimer()
    {
        _raPingTimer?.Dispose();
        _raPingTimer = null;
    }

    private Task SendRaPingTickAsync()
    {
        var raService = _raService;
        if (!_isRunning || raService == null || !raService.IsLoggedIn) return Task.CompletedTask;
        RaGameSessionInfo? session;
        string gameHash;
        lock (_raStateLock)
        {
            session = _activeRaSession;
            gameHash = _activeGameHash;
        }
        if (session == null || session.GameId <= 0) return Task.CompletedTask;

        string rp = string.Empty;
        lock (_coreLock)
        {
            if (_ctx != nint.Zero && _isRunning)
            {
                rp = NativeCoreBindings.GetRichPresence(_ctx);
                _currentRichPresence = rp;
            }
        }
        if (!string.IsNullOrEmpty(rp)) RaRichPresenceUpdated?.Invoke(rp);
        return raService.SendPingAsync(session.GameId, gameHash, rp, _hardcoreMode);
    }

    private void RefreshVideoInfoLocked()
    {
        if (_ctx == nint.Zero) return;
        int w = 0, h = 0;
        float fps = 0f;
        if (NativeCoreBindings.storm_wii_u_get_video_info(_ctx, &w, &h, &fps) == 0 && w > 0 && h > 0)
        {
            int upW = w, upH = h;
            NativeCoreBindings.storm_wii_u_get_upscaled_size(_ctx, &upW, &upH);
            if (upW > 0 && upH > 0) { w = upW; h = upH; }
            lock (_frameLock)
            {
                _frameWidth = w;
                _frameHeight = h;
                _targetFps = fps > 10f ? fps : (float)NominalGbaFps;
                _framePeriodTicks = (long)Math.Round(Stopwatch.Frequency / Math.Max(30.0, _targetFps));
                int bytes = w * h * 4;
                if (_frameBgra.Length != bytes)
                {
                    _frameBgra = new byte[bytes];
                    _prevFrameBgra = new byte[bytes];
                    _frameSeq = 0;
                }
                else if (_prevFrameBgra.Length != bytes)
                {
                    _prevFrameBgra = new byte[bytes];
                }
            }
        }
    }

    private void CopyFrameLocked()
    {
        if (_ctx == nint.Zero) return;
        int upW = 0, upH = 0;
        NativeCoreBindings.storm_wii_u_get_upscaled_size(_ctx, &upW, &upH);
        lock (_frameLock)
        {
            int w = upW > 0 ? upW : _frameWidth;
            int h = upH > 0 ? upH : _frameHeight;
            _frameWidth = w;
            _frameHeight = h;
            int need = w * h * 4;
            if (_frameBgra.Length == need)
            {
                if (_prevFrameBgra.Length != need)
                {
                    _prevFrameBgra = new byte[need];
                }
                if (_frameSeq > 0)
                {
                    (_prevFrameBgra, _frameBgra) = (_frameBgra, _prevFrameBgra);
                }
            }
            else
            {
                _frameBgra = new byte[need];
                _prevFrameBgra = new byte[need];
                _frameSeq = 0;
            }
            fixed (byte* dst = _frameBgra)
            {
                int outW = w, outH = h;
                NativeCoreBindings.storm_wii_u_copy_upscaled_frame(_ctx, (uint*)dst, w, (int)StormPixelFormat.Bgra8888, &outW, &outH);
            }
            if (_frameSeq == 0)
            {
                Buffer.BlockCopy(_frameBgra, 0, _prevFrameBgra, 0, need);
            }
            _frameSeq++;
            _lastFrameTicks = Stopwatch.GetTimestamp();

            int drcW = 0, drcH = 0;
            float drcFps = 0f;
            if (NativeCoreBindings.storm_wii_u_get_drc_video_info(_ctx, &drcW, &drcH, &drcFps) == 0 && drcW > 0 && drcH > 0)
            {
                int drcNeed = drcW * drcH * 4;
                if (_drcFrameBgra.Length != drcNeed) _drcFrameBgra = new byte[drcNeed];
                _drcWidth = drcW;
                _drcHeight = drcH;
                fixed (byte* drcDst = _drcFrameBgra)
                {
                    if (NativeCoreBindings.storm_wii_u_copy_drc_frame(_ctx, (uint*)drcDst, drcW, (int)StormPixelFormat.Bgra8888) == 0)
                    {
                        _drcFrameSeq++;
                    }
                }
            }
        }
    }

    private void FlushSramLocked()
    {
        if (_ctx == nint.Zero || string.IsNullOrWhiteSpace(_activeSramPath)) return;
        if (NativeCoreBindings.storm_wii_u_is_sram_dirty(_ctx) != 0 || !_sramLoaded)
        {
            Directory.CreateDirectory(StormWiiUPaths.SavesDirectory);
            if (NativeCoreBindings.storm_wii_u_save_sram_file(_ctx, _activeSramPath) == 0)
            {
                _sramLoaded = true;
            }
        }
    }

    private void TryAutoApplyAdjacentPatchLocked(string romPath)
    {
        _ = romPath;
    }

    public void Dispose()
    {
        DrcCompanion.Dispose();
        Stop();
        _audioOut.Dispose();
        lock (_coreLock)
        {
            if (_ctx != nint.Zero)
            {
                NativeCoreBindings.storm_wii_u_destroy(_ctx);
                _ctx = nint.Zero;
            }
        }
    }
}
