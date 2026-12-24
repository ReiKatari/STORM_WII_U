// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Text.Json;
using System.Text.Json.Serialization;
using System.Text.RegularExpressions;
using StormWiiU.Core.Native;
using StormWiiU.Core.Paths;

namespace StormWiiU.Core.Configuration;

public enum WiiUConsoleSkin
{
    None = 0,
    BasicWhite = 1,
    DeluxeBlack = 2,
    ZeldaWindWaker = 3,
    XenobladeX = 4,
    MarioMakerYellow = 5,
    SplatoonNeon = 6,
    GoldEdition = 7,
    TransparentCrystal = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum WiiUeShopConsoleSkin
{
    None = 0,
    ClassicBlue = 1,
    DeluxeBlack = 2,
    GoldEdition = 3,
    TransparentCrystal = 4,
    StormAurora = 5,
    StormStyle = 6,
}

public enum WiiUHomebrewConsoleSkin
{
    None = 0,
    AromaCyan = 1,
    TiramisuAmber = 2,
    GoldEdition = 3,
    TransparentCrystal = 4,
    StormAurora = 5,
    StormStyle = 6,
}

public enum OverlayBezelStyle
{
    None = 0,
    MinimalFrame = 1,
    ClassicBezel = 2,
    GlassDeck = 3,
    RetroPlastic = 4,
    StormNeonDeck = 5,
    CyberGrid = 6,
    ArcadeMarquee = 7,
}

public enum SystemBezelTheme
{
    None = 0,
    HardwareArt = 1,
    ClassicCartridge = 2,
    SuperBorder = 3,
    CyberArcade = 4,
    MuseumDark = 5,
    RetroMagazine = 6,
    CustomPng = 7,
}

public enum OverlayButtonStyle
{
    WiiUGamePad = 0,
    WiiUProBlack = 1,
    WiiUWhite = 2,
    StormNeon = 6,
    MatteDark = 7,
    CrystalGlass = 8,
    Cyberpunk = 9,
    Sakura = 10,
    CrimsonGold = 11,
    EmeraldMint = 12,
    MinimalBlack = 13,
    SmokedGlass = 14,
    StudioCyan = 15,
}

public enum WiiUScaleMode
{
    AspectFit = 0,
    IntegerPixelPerfect = 1,
    StretchFill = 2,
}

public sealed class ScreenRectSettings
{
    public bool UseCustom { get; set; } = false;
    public int ScreenPreset { get; set; } = 0;
    public bool HideSkinInFullscreen { get; set; } = true;
    public float CenterX { get; set; } = 0.50f;
    public float CenterY { get; set; } = 0.46f;
    public float WidthFraction { get; set; } = 0.84f;
    public float HeightFraction { get; set; } = 0.80f;
    public int RotationDeg { get; set; } = 0;
}

public sealed class SystemOverlayProfile
{
    public OverlayBezelStyle OverlayLayout { get; set; } = OverlayBezelStyle.GlassDeck;
    public OverlayButtonStyle ButtonStyle { get; set; } = OverlayButtonStyle.WiiUGamePad;
    public StormVideoFilter LcdFilter { get; set; } = StormVideoFilter.Nearest;
    public string RetroArchShaderPath { get; set; } = string.Empty;
    public float Opacity { get; set; } = 0.88f;
    public float Scale { get; set; } = 1.0f;
    public bool ShowControlsDeck { get; set; } = true;
    public bool ShowPlatformActions { get; set; } = true;
    public bool SeparateABButtons { get; set; } = false;
    public int AbSpacingPercent { get; set; } = 128;
    public bool ShowTurboButtons { get; set; } = false;
    public SystemBezelTheme BezelTheme { get; set; } = SystemBezelTheme.None;
    public string CustomBezelPath { get; set; } = string.Empty;
    public int BezelDimmingPercent { get; set; } = 100;
    public ScreenRectSettings ScreenRect { get; set; } = new();
}

public sealed class WiiUAppSettings
{
    public string Language { get; set; } = "system";
    public string Theme { get; set; } = "MIDNIGHT";
    public string AuroraAccent { get; set; } = "Cyan";
    public string AccentName { get; set; } = "Cyan";
    public string AuroraTypography { get; set; } = "Inter";
    public string TypographyName { get; set; } = "Inter";
    public string UiDensity { get; set; } = "Balanced";
    public double UiScaleFactor { get; set; } = 1.0;
    public bool ShowConsoleLog { get; set; } = false;
    public bool UiTactileAudio { get; set; } = true;
    [JsonIgnore]
    public bool UiTactileAudioEnabled
    {
        get => UiTactileAudio;
        set => UiTactileAudio = value;
    }
    public bool ReduceMotion { get; set; } = false;
    public bool StartWithLibraryOpen { get; set; } = true;
    public bool RememberWindowBounds { get; set; } = true;
    public double WindowWidth { get; set; } = 1280;
    public double WindowHeight { get; set; } = 820;
    public bool WindowMaximized { get; set; } = false;
    public bool MinimizeToTrayOnClose { get; set; } = true;
    public bool AutoCheckUpdates { get; set; } = true;
    public string DefaultUpdateSource { get; set; } = "ask";
    [JsonIgnore]
    public int DefaultUpdateSourceSetting
    {
        get => string.Equals(DefaultUpdateSource, "github", StringComparison.OrdinalIgnoreCase)
            ? 2
            : (string.Equals(DefaultUpdateSource, "ask", StringComparison.OrdinalIgnoreCase) ? 0 : 1);
        set => DefaultUpdateSource = value switch
        {
            0 => "ask",
            2 => "github",
            _ => "storm",
        };
    }
    public bool AutoCheckGameUpdates { get; set; } = true;
    public string SkippedUpdateVersion { get; set; } = string.Empty;
    public bool Show3DBootSplash { get; set; } = false;
    public bool AutoFetchCovers { get; set; } = false;
    public bool ShowTranslateButton { get; set; } = false;

    // Badges & Covers
    public bool ShowLibretroCovers { get; set; } = true;
    public bool ShowRaCovers { get; set; } = false;
    public bool ShowPlatformBadge { get; set; } = false;
    public bool ShowRegionBadge { get; set; } = true;
    public bool ShowHardwareBadges { get; set; } = true;
    public bool ShowRaBadge { get; set; } = true;
    public int UiBadgeDefaultsVersion { get; set; } = 2;
    public bool SgwDirectPlayEnabled { get; set; } = false;

    // Hardware Optimization & 5-Profile STORM COMPILER
    public StormOptimizationProfile OptimizationProfile { get; set; } = StormOptimizationProfile.Balanced;
    public bool EnableStormCompiler { get; set; } = true;
    public int StormCompilerMode { get; set; } = (int)StormWiiU.Core.Native.StormCompilerMode.Auto; // 0..5

    // Nintendo Wii U Hardware, DRC Display & Peripherals
    public StormWiiURegion RegionMode { get; set; } = StormWiiURegion.Auto;
    public int TvResolutionMode { get; set; } = 0; // 0=Auto/720p, 1=1080p, 2=1440p
    public StormWiiUDisplayMode DisplayMode { get; set; } = StormWiiUDisplayMode.TvOnly;
    public bool AsyncShaderCompile { get; set; } = true;
    public bool EnableVsync { get; set; } = true;
    public bool RemoveSpriteLimit { get; set; } = false;
    public int OverclockMode { get; set; } = 0;
    public bool OverscanCrop { get; set; } = false;
    public string WiiUKeysPath { get; set; } = string.Empty;
    public bool EnableDrcCompanionRelay { get; set; } = true;

    public int RunAheadFrames { get; set; } = 0;
    public bool RewindEnabled { get; set; } = true;
    public int RewindBufferMb { get; set; } = 32;
    public int RewindInterval { get; set; } = 2;
    public float RewindSpeed { get; set; } = 1.0f;
    public float FastForwardMultiplier { get; set; } = 3.0f;
    public bool ShowTouchControls { get; set; } = true;
    public bool HideTouchOnGamepad { get; set; } = true;
    public string FastForwardMode { get; set; } = "toggle";
    public bool ScreenViewLocked { get; set; } = false;

    // Video & 6-Tier AMD FSR 3.1
    public int GraphicsBackend { get; set; } = 1; // 0=OpenGL, 1=Vulkan
    public StormColorCorrectionMode ColorCorrectionMode { get; set; } = StormColorCorrectionMode.Disabled;
    public StormVideoFilter VideoFilter { get; set; } = StormVideoFilter.Nearest;
    public int FsrSharpness { get; set; } = 65;
    public int FsrQualityMode { get; set; } = 1;
    public StormFsr31Tier Fsr31QualityTier { get; set; } = StormFsr31Tier.SuperQuality;
    public bool FrameGeneration { get; set; } = false;
    public int Depth3dMode { get; set; } = 0;
    public int Depth3dStrength { get; set; } = 50;
    public WiiUScaleMode ScaleMode { get; set; } = WiiUScaleMode.AspectFit;
    public int ResolutionScale { get; set; } = 1;
    public StormUpscaleMode UpscaleMode { get; set; } = StormUpscaleMode.None;
    public int CpuOverclockPct { get; set; } = 100;
    public int FrameSkip { get; set; } = 0;
    public bool ShowFpsOverlay { get; set; } = false;

    // Audio & Mixer
    public StormAudioHighpassMode AudioHighpassMode { get; set; } = StormAudioHighpassMode.Accurate;
    public StormAudioInterpMode AudioInterpMode { get; set; } = StormAudioInterpMode.Hermite;
    public float MasterVolume { get; set; } = 1.0f;
    public float[] ChannelVolumes { get; set; } = [1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f];
    public bool DynamicRateControl { get; set; } = true;
    public float DrcMaxSkew { get; set; } = 0.005f;
    public bool AudioMuted { get; set; } = false;
    public int AudioStereoPanorama { get; set; } = 0;
    public string TvCalibrationMode { get; set; } = "off";
    public bool TvCalibrationAsBackground { get; set; } = false;
    public bool MuteAudioOnFastForward { get; set; } = false;

    // Independent Per-System 3D Console Skins (OFF by default)
    public bool ConsoleSkinEnabled { get; set; } = false;
    public WiiUConsoleSkin WiiUConsoleSkin { get; set; } = WiiUConsoleSkin.DeluxeBlack;
    public WiiUeShopConsoleSkin WiiUeShopConsoleSkin { get; set; } = WiiUeShopConsoleSkin.ClassicBlue;
    public WiiUHomebrewConsoleSkin WiiUHomebrewConsoleSkin { get; set; } = WiiUHomebrewConsoleSkin.AromaCyan;
    public bool SkinNightDimming { get; set; } = false;

    // Independent Per-System Overlay Profiles across Wii U platforms
    public SystemOverlayProfile WiiUOverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.GlassDeck,
        ButtonStyle = OverlayButtonStyle.WiiUGamePad,
        LcdFilter = StormVideoFilter.Nearest,
    };

    public SystemOverlayProfile WiiUeShopOverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.ClassicBezel,
        ButtonStyle = OverlayButtonStyle.WiiUWhite,
        LcdFilter = StormVideoFilter.Nearest,
    };

    public SystemOverlayProfile WiiUHomebrewOverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.StormNeonDeck,
        ButtonStyle = OverlayButtonStyle.StormNeon,
        LcdFilter = StormVideoFilter.Nearest,
    };

    // Peripherals, Turbo & Right Stick
    public int TurboRateHz { get; set; } = 15;
    public bool XInputXYAsTurbo { get; set; } = false;
    public bool SwapP1P2Gamepad { get; set; } = false;
    public string RightStickLeftAction { get; set; } = "Rewind";
    public string RightStickRightAction { get; set; } = "FastForward";
    public string RightStickUpAction { get; set; } = "None";
    public string RightStickDownAction { get; set; } = "None";

    public Dictionary<string, string> XInputHotkeyBindings { get; set; } = new()
    {
        ["Pause"] = "Back+Start",
        ["FastForward"] = "",
        ["Rewind"] = "",
        ["SlowMotion"] = "",
        ["FrameAdvance"] = "",
        ["QuickSave"] = "",
        ["QuickLoad"] = "",
        ["SaveSlotPrev"] = "",
        ["SaveSlotNext"] = "",
        ["Screenshot"] = "",
        ["MuteAudio"] = "",
        ["DrcSwap"] = "",
    };

    public Dictionary<string, string> KeyBindingsP2 { get; set; } = new()
    {
        ["Up"] = "NumPad8",
        ["Down"] = "NumPad2",
        ["Left"] = "NumPad4",
        ["Right"] = "NumPad6",
        ["A"] = "K",
        ["B"] = "J",
        ["X"] = "I",
        ["Y"] = "U",
        ["L"] = "O",
        ["R"] = "P",
        ["ZL"] = "D7",
        ["ZR"] = "D8",
        ["Plus"] = "Add",
        ["Minus"] = "Subtract",
    };

    public Dictionary<string, string> KeyBindings { get; set; } = new()
    {
        ["Up"] = "Up",
        ["Down"] = "Down",
        ["Left"] = "Left",
        ["Right"] = "Right",
        ["A"] = "X",
        ["B"] = "Z",
        ["X"] = "S",
        ["Y"] = "A",
        ["L"] = "Q",
        ["R"] = "E",
        ["ZL"] = "D1",
        ["ZR"] = "D3",
        ["Plus"] = "Return",
        ["Minus"] = "Back",
        ["Start"] = "Return",
        ["Select"] = "Back",
        ["DrcSwap"] = "Tab",
        ["FastForward"] = "Space",
        ["HoldFastForward"] = "OemTilde",
        ["OpenMenu"] = "F1",
        ["ToggleTouchControls"] = "F2",
        ["LockScreenView"] = "F3",
        ["Rewind"] = "R",
        ["QuickSave"] = "F5",
        ["QuickLoad"] = "F8",
    };

    // RetroAchievements
    public string RetroAchievementsUsername { get; set; } = string.Empty;
    public string RetroAchievementsToken { get; set; } = string.Empty;
    public bool RetroAchievementsHardcoreMode { get; set; } = false;
    public bool RetroAchievementsEnabled { get; set; } = true;
    public bool RetroAchievementsRichPresence { get; set; } = true;
    public bool RetroAchievementsEncoreMode { get; set; } = false;
    public bool RetroAchievementsUnofficial { get; set; } = false;
    public bool RetroAchievementsNotifications { get; set; } = true;
    public bool RetroAchievementsLeaderboards { get; set; } = true;
    public bool RetroAchievementsShowLeaderboardPopups { get; set; } = true;
    public bool RetroAchievementsProgressIndicators { get; set; } = true;
    public bool RetroAchievementsChallengeIndicators { get; set; } = true;
    public int RetroAchievementsPoints { get; set; } = 0;
    public int RetroAchievementsSoftcorePoints { get; set; } = 0;
    public int RetroAchievementsRank { get; set; } = 0;

    // Library
    public List<string> RomDirectories { get; set; } = [];
    public List<string> FavoriteRoms { get; set; } = [];
    public List<string> RecentRoms { get; set; } = [];

    public SystemOverlayProfile GetOverlayProfileForPlatform(StormPlatform platform) => platform switch
    {
        StormPlatform.WiiUeShop => WiiUeShopOverlayProfile,
        StormPlatform.WiiUHomebrew => WiiUHomebrewOverlayProfile,
        _ => WiiUOverlayProfile,
    };

    public string GetActiveSkinName(StormPlatform platform) => platform switch
    {
        StormPlatform.WiiUeShop => WiiUeShopConsoleSkin.ToString(),
        StormPlatform.WiiUHomebrew => WiiUHomebrewConsoleSkin.ToString(),
        _ => WiiUConsoleSkin.ToString(),
    };
}

public sealed class WiiURomRecord
{
    public string FilePath { get; set; } = string.Empty;
    public string FileName { get; set; } = string.Empty;
    public StormPlatform Platform { get; set; } = StormPlatform.WiiU;
    public string Title { get; set; } = string.Empty;
    public string GameCode { get; set; } = string.Empty;
    public string Maker { get; set; } = string.Empty;
    public string Region { get; set; } = "WW";
    public uint Crc32 { get; set; }
    public string Md5 { get; set; } = string.Empty;
    public uint RomSize { get; set; }
    public StormHwFlags HardwareFlags { get; set; } = StormHwFlags.None;
    public int Mapper { get; set; }
    public int PrgKb { get; set; }
    public int ChrKb { get; set; }
    public string ActiveCoreHint { get; set; } = string.Empty;
    public string RaHash { get; set; } = string.Empty;
    public int RaGameId { get; set; }
    public string? CoverLocalPath { get; set; }
    public bool IsFavorite { get; set; }
    public int PlayCount { get; set; }
    public long PlayTimeSeconds { get; set; }
    public DateTime? LastPlayedUtc { get; set; }
    public bool IsCloudSgw { get; set; }
    public int SgwGameId { get; set; }
    public string SgwCoverUrl { get; set; } = string.Empty;
    public string SgwDownloadUrl { get; set; } = string.Empty;
    public StormVideoFilter? OverrideVideoFilter { get; set; }
    public WiiUScaleMode? OverrideScaleMode { get; set; }
    public float? OverrideFastForwardMultiplier { get; set; }
    public bool? OverrideRewindEnabled { get; set; }

    [JsonIgnore]
    public string Crc32Hex => $"{Crc32:X8}";

    [JsonIgnore]
    public string PlatformShortName => Platform.GetDisplayName();

    [JsonIgnore]
    public string RegionBadgeCode => (Region ?? string.Empty).Trim().ToUpperInvariant() switch
    {
        "USA" or "US" or "U" => "USA",
        "EUROPE" or "EUR" or "EU" or "E" => "EUR",
        "JAPAN" or "JPN" or "JP" or "J" => "JPN",
        "RUSSIA" or "RUS" or "RU" or "R" => "RUS",
        "KOREA" or "KOR" or "KR" => "KOR",
        "CHINA" or "CHN" or "CN" => "CHN",
        "GERMANY" or "GER" or "DE" => "GER",
        "FRANCE" or "FRA" or "FR" => "FRA",
        "ITALY" or "ITA" or "IT" => "ITA",
        "SPAIN" or "SPA" or "ES" => "SPA",
        "AUSTRALIA" or "AUS" or "AU" => "AUS",
        "TAIWAN" or "TWN" or "TW" => "TWN",
        _ => "WW",
    };

    private static readonly Regex s_yearTagRegex = new(@"\s*[\(\[]\s*(?:19|20)\d{2}\b.*", RegexOptions.Compiled);
    private static readonly Regex s_metaTagRegex = new(@"\s*[\(\[].*", RegexOptions.Compiled);

    public string GetDisplayTitle()
    {
        string fileTitle = Path.GetFileNameWithoutExtension(FileName);
        if (!string.IsNullOrWhiteSpace(fileTitle)) return fileTitle;
        return !string.IsNullOrWhiteSpace(Title) ? Title : GameCode;
    }

    public string GetCleanTitleBeforeYear()
    {
        string raw = GetDisplayTitle();
        if (string.IsNullOrWhiteSpace(raw)) return raw;
        string cleaned = s_yearTagRegex.IsMatch(raw)
            ? s_yearTagRegex.Replace(raw, string.Empty)
            : s_metaTagRegex.Replace(raw, string.Empty);
        cleaned = cleaned.Trim().TrimEnd('-', '_').Trim();
        return string.IsNullOrWhiteSpace(cleaned) ? raw : cleaned;
    }
}

public sealed class WiiUCheatEntry
{
    public string Name { get; set; } = string.Empty;
    public string Code { get; set; } = string.Empty;
    public bool Enabled { get; set; } = true;
}

public sealed class RetroAchievementsQueueItem
{
    public string ItemType { get; set; } = "achievement";
    public int AchievementId { get; set; }
    public int LeaderboardId { get; set; }
    public int Score { get; set; }
    public bool Hardcore { get; set; }
    public string GameHash { get; set; } = string.Empty;
    public string Username { get; set; } = string.Empty;
    public DateTime TimestampUtc { get; set; } = DateTime.UtcNow;
}

[JsonSourceGenerationOptions(WriteIndented = true)]
[JsonSerializable(typeof(WiiUAppSettings))]
[JsonSerializable(typeof(SystemOverlayProfile))]
[JsonSerializable(typeof(ScreenRectSettings))]
[JsonSerializable(typeof(WiiUConsoleSkin))]
[JsonSerializable(typeof(WiiUeShopConsoleSkin))]
[JsonSerializable(typeof(WiiUHomebrewConsoleSkin))]
[JsonSerializable(typeof(StormWiiUDisplayMode))]
[JsonSerializable(typeof(StormFsr31Tier))]
[JsonSerializable(typeof(OverlayButtonStyle))]
[JsonSerializable(typeof(Dictionary<string, string>))]
[JsonSerializable(typeof(List<WiiURomRecord>))]
[JsonSerializable(typeof(List<WiiUCheatEntry>))]
[JsonSerializable(typeof(List<RetroAchievementsQueueItem>))]
internal partial class WiiUJsonContext : JsonSerializerContext
{
}

public static class WiiUSettingsStore
{
    public static WiiUAppSettings Load()
    {
        StormWiiUPaths.EnsureDirectories();
        string path = StormWiiUPaths.SettingsFilePath;
        if (File.Exists(path))
        {
            try
            {
                string json = File.ReadAllText(path);
                var loaded = JsonSerializer.Deserialize(json, WiiUJsonContext.Default.WiiUAppSettings);
                if (loaded != null)
                {
                    using (var doc = JsonDocument.Parse(json))
                    {
                        if (doc.RootElement.TryGetProperty("UiTactileAudioEnabled", out var legacyTactile) &&
                            legacyTactile.ValueKind is JsonValueKind.True or JsonValueKind.False &&
                            (!doc.RootElement.TryGetProperty("UiTactileAudio", out _) || !legacyTactile.GetBoolean()))
                        {
                            loaded.UiTactileAudio = legacyTactile.GetBoolean();
                        }
                    }
                    Normalize(loaded);
                    MigrateBadgeDefaultsIfNeeded(loaded);
                    return loaded;
                }
            }
            catch (Exception ex)
            {
                Console.Error.WriteLine($"[WiiUSettingsStore] Notice: Failed reading settings.json: {ex.Message}");
            }
        }

        var fresh = new WiiUAppSettings();
        Normalize(fresh);
        MigrateBadgeDefaultsIfNeeded(fresh);
        return fresh;
    }

    private static void MigrateBadgeDefaultsIfNeeded(WiiUAppSettings settings)
    {
        if (settings.UiBadgeDefaultsVersion < 2)
        {
            settings.ShowPlatformBadge = false;
            settings.ShowRegionBadge = true;
            settings.ShowHardwareBadges = true;
            settings.ShowRaBadge = true;
            settings.UiBadgeDefaultsVersion = 2;
            Save(settings);
        }
    }

    public static void Save(WiiUAppSettings settings)
    {
        try
        {
            Normalize(settings);
            StormWiiUPaths.EnsureDirectories();
            string json = JsonSerializer.Serialize(settings, WiiUJsonContext.Default.WiiUAppSettings);
            File.WriteAllText(StormWiiUPaths.SettingsFilePath, json);
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"[WiiUSettingsStore] Warning: Failed saving settings.json: {ex.Message}");
        }
    }

    private static void Normalize(WiiUAppSettings s)
    {
        if (s.ChannelVolumes == null || s.ChannelVolumes.Length != 6)
        {
            s.ChannelVolumes = [1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f];
        }
        s.WiiUOverlayProfile ??= new SystemOverlayProfile { ButtonStyle = OverlayButtonStyle.WiiUGamePad };
        s.WiiUeShopOverlayProfile ??= new SystemOverlayProfile { ButtonStyle = OverlayButtonStyle.WiiUWhite };
        s.WiiUHomebrewOverlayProfile ??= new SystemOverlayProfile { ButtonStyle = OverlayButtonStyle.StormNeon };
        foreach (var plat in new[] { StormPlatform.WiiU, StormPlatform.WiiUeShop, StormPlatform.WiiUHomebrew })
        {
            s.GetOverlayProfileForPlatform(plat).ScreenRect ??= new ScreenRectSettings();
        }
        s.GraphicsBackend = Math.Clamp(s.GraphicsBackend, 0, 1);
        s.TvResolutionMode = Math.Clamp(s.TvResolutionMode, 0, 2);
        s.ResolutionScale = Math.Clamp(s.ResolutionScale, 1, 4);
        s.FsrSharpness = Math.Clamp(s.FsrSharpness, 0, 100);
        s.FsrQualityMode = Math.Clamp(s.FsrQualityMode, 0, 5);
        s.Fsr31QualityTier = (StormFsr31Tier)Math.Clamp((int)s.Fsr31QualityTier, 0, 5);
        s.Depth3dMode = Math.Clamp(s.Depth3dMode, 0, 3);
        s.Depth3dStrength = s.Depth3dStrength <= 37 ? 25 : s.Depth3dStrength <= 62 ? 50 : s.Depth3dStrength <= 87 ? 75 : 100;
        s.CpuOverclockPct = Math.Clamp(s.CpuOverclockPct, 50, 400);
        s.FrameSkip = Math.Clamp(s.FrameSkip, 0, 4);
        s.StormCompilerMode = s.EnableStormCompiler ? Math.Clamp(s.StormCompilerMode, 0, 5) : (int)StormCompilerMode.Accuracy;
        s.OverclockMode = Math.Clamp(s.OverclockMode, 0, 2);
        s.KeyBindings ??= new Dictionary<string, string>();
        s.KeyBindings.TryAdd("X", "S");
        s.KeyBindings.TryAdd("Y", "A");
        s.KeyBindings.TryAdd("L", "Q");
        s.KeyBindings.TryAdd("R", "E");
        s.KeyBindings.TryAdd("ZL", "D1");
        s.KeyBindings.TryAdd("ZR", "D3");
        s.KeyBindings.TryAdd("Plus", "Return");
        s.KeyBindings.TryAdd("Minus", "Back");
        s.KeyBindings.TryAdd("DrcSwap", "Tab");
        s.KeyBindingsP2 ??= new Dictionary<string, string>();
        s.KeyBindingsP2.TryAdd("Up", "NumPad8");
        s.KeyBindingsP2.TryAdd("Down", "NumPad2");
        s.KeyBindingsP2.TryAdd("Left", "NumPad4");
        s.KeyBindingsP2.TryAdd("Right", "NumPad6");
        s.KeyBindingsP2.TryAdd("A", "K");
        s.KeyBindingsP2.TryAdd("B", "J");
        s.KeyBindingsP2.TryAdd("X", "I");
        s.KeyBindingsP2.TryAdd("Y", "U");
        s.KeyBindingsP2.TryAdd("L", "O");
        s.KeyBindingsP2.TryAdd("R", "P");
        s.KeyBindingsP2.TryAdd("ZL", "D7");
        s.KeyBindingsP2.TryAdd("ZR", "D8");
        s.KeyBindingsP2.TryAdd("Plus", "Add");
        s.KeyBindingsP2.TryAdd("Minus", "Subtract");
        s.XInputHotkeyBindings ??= new Dictionary<string, string>();
        s.XInputHotkeyBindings.TryAdd("Pause", "Back+Start");
        s.XInputHotkeyBindings.TryAdd("FastForward", "");
        s.XInputHotkeyBindings.TryAdd("Rewind", "");
        s.XInputHotkeyBindings.TryAdd("SlowMotion", "");
        s.XInputHotkeyBindings.TryAdd("FrameAdvance", "");
        s.XInputHotkeyBindings.TryAdd("QuickSave", "");
        s.XInputHotkeyBindings.TryAdd("QuickLoad", "");
        s.XInputHotkeyBindings.TryAdd("SaveSlotPrev", "");
        s.XInputHotkeyBindings.TryAdd("SaveSlotNext", "");
        s.XInputHotkeyBindings.TryAdd("Screenshot", "");
        s.XInputHotkeyBindings.TryAdd("MuteAudio", "");
        s.XInputHotkeyBindings.TryAdd("DrcSwap", "");
        s.RewindSpeed = Math.Clamp(s.RewindSpeed, 0.5f, 4.0f);
        s.TurboRateHz = Math.Clamp(s.TurboRateHz, 5, 30);
        if (string.IsNullOrWhiteSpace(s.RightStickLeftAction)) s.RightStickLeftAction = "Rewind";
        if (string.IsNullOrWhiteSpace(s.RightStickRightAction)) s.RightStickRightAction = "FastForward";
        if (string.IsNullOrWhiteSpace(s.RightStickUpAction)) s.RightStickUpAction = "None";
        if (string.IsNullOrWhiteSpace(s.RightStickDownAction)) s.RightStickDownAction = "None";
        s.AudioStereoPanorama = Math.Clamp(s.AudioStereoPanorama, 0, 12);
        s.TvCalibrationMode = string.IsNullOrWhiteSpace(s.TvCalibrationMode) ? "off" : s.TvCalibrationMode.Trim().ToLowerInvariant();
        s.RomDirectories ??= [];
        s.FavoriteRoms ??= [];
        s.RecentRoms ??= [];
        s.DefaultUpdateSource = string.Equals(s.DefaultUpdateSource, "github", StringComparison.OrdinalIgnoreCase)
            ? "github"
            : (string.Equals(s.DefaultUpdateSource, "ask", StringComparison.OrdinalIgnoreCase) ? "ask" : "storm");
        if ((string.IsNullOrWhiteSpace(s.WiiUKeysPath) || !File.Exists(s.WiiUKeysPath)) &&
            File.Exists(StormWiiUPaths.DefaultKeysFilePath))
        {
            s.WiiUKeysPath = StormWiiUPaths.DefaultKeysFilePath;
        }
    }
}
