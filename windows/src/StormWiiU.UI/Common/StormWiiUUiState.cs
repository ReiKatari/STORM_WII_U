// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia.Media;
using StormWiiU.Core.Configuration;
using StormWiiU.Core.Engine;
using StormWiiU.Core.Library;
using StormWiiU.Core.Localization;
using StormWiiU.Core.Native;
using StormWiiU.Core.Subsystems;

namespace StormWiiU.UI.Common;

public enum NavSectionKind
{
    Library = 0,
    Favorites = 1,
    Recent = 2,
    SkinsAndOverlays = 3,
    Achievements = 4,
    Settings = 5,
    Catalog = 6,
    Netplay = 7,
    Stats = 8,
}

public enum WiiUViewMode
{
    BentoCards = 0,
    CollectorTable = 1,
}

public sealed class StormWiiUUiState
{
    private static readonly Lazy<StormWiiUUiState> s_instance = new(() => new StormWiiUUiState());
    public static StormWiiUUiState Instance => s_instance.Value;

    public WiiUAppSettings Settings { get; }
    public WiiURomLibrary Library { get; }
    public WiiUEmulatorSession Emulator { get; }
    public WiiUCheatService Cheats { get; }
    public RetroAchievementsService RetroAchievements { get; }
    public SgwCatalogService CatalogService { get; }

    public IReadOnlyList<SgwCatalogGame> CatalogGames { get; private set; } = [];
    public IReadOnlyDictionary<string, SgwGameUpdateInfo> AvailableRomUpdates { get; private set; } =
        new Dictionary<string, SgwGameUpdateInfo>(StringComparer.OrdinalIgnoreCase);

    public NavSectionKind ActiveNavSection { get; private set; } = NavSectionKind.Library;
    public WiiUPlatformFilter ActiveFilter { get; private set; } = WiiUPlatformFilter.All;
    public string? ActiveModFilter { get; private set; }
    public WiiUSortMode ActiveSort { get; private set; } = WiiUSortMode.Title;
    public WiiUViewMode ActiveViewMode { get; private set; } = WiiUViewMode.BentoCards;
    public string SearchQuery { get; private set; } = string.Empty;

    private readonly object _metricsLock = new();
    private WiiUFrameMetrics _lastMetrics;

    public WiiURomRecord? SelectedRom { get; private set; }
    public bool IsEmulationActive { get; private set; }
    public bool IsPaused { get; private set; }
    public bool IsHiddenToTray { get; private set; }
    public bool IsFullscreen { get; private set; }
    public WiiUFrameMetrics LastMetrics
    {
        get { lock (_metricsLock) return _lastMetrics; }
        set { lock (_metricsLock) _lastMetrics = value; }
    }

    public event Action? StateChanged;
    public event Action<WiiURomRecord?>? RomSelected;
    public event Action<WiiURomRecord>? EmulationStarted;
    public event Action? EmulationStopped;
    public event Action<NavSectionKind>? NavSectionChanged;
    public event Action? FilterChanged;
    public event Action? SkinOrOverlayChanged;
    public event Action? TvCalibrationChanged;
    public event Action? TvCalibrationPreviewRequested;
    public void NotifyTvCalibrationChanged() => TvCalibrationChanged?.Invoke();
    public void RequestTvCalibrationPreview() => TvCalibrationPreviewRequested?.Invoke();
    public event Action? UiScaleChanged;
    public event Action? FullscreenToggled;
    public event Action<bool>? FullscreenChanged;
    public event Action<bool>? UpdateCheckRequested;
    public event Action<WiiURomRecord, int>? RomModalRequested;
    public event Action<WiiURomRecord>? CoverViewerRequested;
    public event Action<WiiURomRecord>? DeleteRomRequested;
    public event Action<bool>? HiddenToTrayChanged;
    public event Action? SettingsSaved;
    public event Action<string>? StatusNotification;
    public event Action? RomUpdatesChanged;
    public event Action<int>? SettingsTabRequested;
    public event Action? CatalogUpdatesRequested;

    private StormWiiUUiState()
    {
        Settings = WiiUSettingsStore.Load();
        Library = new WiiURomLibrary();
        Emulator = new WiiUEmulatorSession();
        Cheats = new WiiUCheatService();
        RetroAchievements = new RetroAchievementsService();
        CatalogService = new SgwCatalogService();

        Library.SyncFavoritesAndRecents(Settings);
        SyncServicesFromSettings();

        Library.LibraryChanged += () =>
        {
            Library.SyncFavoritesAndRecents(Settings);
            if (Settings.ShowLibretroCovers)
            {
                _ = Library.PreloadAllMissingCoversAsync();
            }
            void NotifyOnUi()
            {
                if (SelectedRom == null && Library.AllRoms.Count > 0)
                {
                    SelectRom(Library.AllRoms[0]);
                }
                RecomputeLibraryUpdates();
                StateChanged?.Invoke();
            }
            if (Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
            {
                NotifyOnUi();
            }
            else
            {
                Avalonia.Threading.Dispatcher.UIThread.Post(NotifyOnUi);
            }
        };

        Emulator.FrameCompleted += metrics => LastMetrics = metrics;
        Emulator.StatusMessage += msg => NotifyStatus(msg);
    }

    public void SyncServicesFromSettings()
    {
        RetroAchievements.Username = Settings.RetroAchievementsUsername;
        RetroAchievements.Token = Settings.RetroAchievementsToken;
        RetroAchievements.IsHardcoreMode = Settings.RetroAchievementsHardcoreMode;
        RetroAchievements.IsRichPresenceEnabled = Settings.RetroAchievementsRichPresence;
        RetroAchievements.Points = Settings.RetroAchievementsPoints;
        RetroAchievements.SoftcorePoints = Settings.RetroAchievementsSoftcorePoints;
        RetroAchievements.Rank = Settings.RetroAchievementsRank;
        RetroAchievements.IsEnabled = Settings.RetroAchievementsEnabled;
        RetroAchievements.IsEncoreMode = Settings.RetroAchievementsEncoreMode;
        RetroAchievements.IsUnofficialEnabled = Settings.RetroAchievementsUnofficial;
        RetroAchievements.NotificationsEnabled = Settings.RetroAchievementsNotifications;
        RetroAchievements.LeaderboardsEnabled = Settings.RetroAchievementsLeaderboards;
        RetroAchievements.ShowLeaderboardPopups = Settings.RetroAchievementsShowLeaderboardPopups;
    }

    public void SetHardcoreModeFromUi(bool enabled)
    {
        Settings.RetroAchievementsHardcoreMode = enabled;
        if (enabled)
        {
            Settings.RetroAchievementsRichPresence = true;
            Settings.RetroAchievementsLeaderboards = true;
            Settings.RetroAchievementsUnofficial = false;
        }
        SyncServicesFromSettings();
        WiiUSettingsStore.Save(Settings);
        if (IsEmulationActive)
        {
            Emulator.SetHardcoreMode(enabled, Settings, Cheats, RetroAchievements);
        }
        SettingsSaved?.Invoke();
        StateChanged?.Invoke();
    }

    public void SaveSettings(bool notify = false)
    {
        WiiUSettingsStore.Save(Settings);
        SyncServicesFromSettings();
        if (IsEmulationActive)
        {
            Emulator.ApplySettings(Settings, RetroAchievements.IsHardcoreMode);
        }
        SettingsSaved?.Invoke();
        SkinOrOverlayChanged?.Invoke();
        if (notify) NotifyStatus(WiiULoc.T("UiConfigSaved"));
    }

    public void NotifyStatus(string message) => StatusNotification?.Invoke(message ?? string.Empty);

    public void SelectRom(WiiURomRecord? rom)
    {
        SelectedRom = rom;
        if (Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
        {
            RomSelected?.Invoke(rom);
        }
        else
        {
            Avalonia.Threading.Dispatcher.UIThread.Post(() => RomSelected?.Invoke(rom));
        }
        if (rom != null && Settings.ShowLibretroCovers && string.IsNullOrWhiteSpace(rom.CoverLocalPath))
        {
            _ = Library.EnsureCoverArtAsync(rom);
        }
    }

    public void RequestSettingsTab(int tabIndex)
    {
        if (Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
        {
            SettingsTabRequested?.Invoke(tabIndex);
        }
        else
        {
            Avalonia.Threading.Dispatcher.UIThread.Post(() => SettingsTabRequested?.Invoke(tabIndex));
        }
    }

    public void SetNavSection(NavSectionKind section)
    {
        ActiveNavSection = section;
        if (section == NavSectionKind.Favorites)
        {
            ActiveFilter = WiiUPlatformFilter.Favorites;
            FilterChanged?.Invoke();
        }
        else if (section is NavSectionKind.Library or NavSectionKind.Recent && ActiveFilter == WiiUPlatformFilter.Favorites)
        {
            ActiveFilter = WiiUPlatformFilter.All;
            FilterChanged?.Invoke();
        }
        NavSectionChanged?.Invoke(section);
        StateChanged?.Invoke();
    }

    public void SetFilter(WiiUPlatformFilter filter)
    {
        ActiveFilter = filter;
        if (filter == WiiUPlatformFilter.All)
        {
            ActiveModFilter = null;
        }
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void SetModFilter(string? modFilter)
    {
        ActiveModFilter = string.Equals(ActiveModFilter, modFilter, StringComparison.OrdinalIgnoreCase)
            ? null
            : (string.IsNullOrWhiteSpace(modFilter) ? null : modFilter);
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void SetSort(WiiUSortMode sort)
    {
        ActiveSort = sort;
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void SetViewMode(WiiUViewMode mode)
    {
        ActiveViewMode = mode;
        StateChanged?.Invoke();
    }

    public void SetSearchQuery(string query)
    {
        SearchQuery = query ?? string.Empty;
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void ToggleFavorite(WiiURomRecord rom)
    {
        Library.ToggleFavorite(rom, Settings);
        WiiUSettingsStore.Save(Settings);
        StateChanged?.Invoke();
    }

    public bool StartEmulation(WiiURomRecord? rom = null)
    {
        var target = rom ?? SelectedRom;
        if (target == null)
        {
            NotifyStatus(WiiULoc.T("UiSelectOrDropRom"));
            return false;
        }
        if (target.IsCloudSgw)
        {
            _ = StartCloudRomAsync(target);
            return true;
        }

        SelectRom(target);
        bool ok = Emulator.LoadAndStartRom(target, Settings, Cheats, RetroAchievements);
        if (!ok)
        {
            NotifyStatus(WiiULoc.Format("UiLaunchFailedFmt", target.FileName));
            return false;
        }

        Library.RecordPlay(target, Settings);
        string raHash = !string.IsNullOrWhiteSpace(Emulator.LoadedRaHash)
            ? Emulator.LoadedRaHash
            : target.RaHash;
        if (string.IsNullOrWhiteSpace(raHash))
        {
            raHash = RetroAchievements.ComputeRomHash(target.FilePath, target.Platform);
        }
        if (!string.IsNullOrWhiteSpace(raHash))
        {
            target.RaHash = raHash;
        }
        if (RetroAchievements.IsEnabled && RetroAchievements.IsLoggedIn && !string.IsNullOrWhiteSpace(raHash))
        {
            _ = Task.Run(async () =>
            {
                var session = await RetroAchievements.FetchGameSessionAsync(raHash).ConfigureAwait(false);
                if (session != null && IsEmulationActive)
                {
                    await Emulator.ActivateRaSessionAsync(session, raHash).ConfigureAwait(false);
                    NotifyStatus(WiiULoc.Format("UiRaSummaryFmt", session.GameTitle, session.UnlockedCount, session.TotalCount, session.EarnedPoints));
                }
            });
        }

        WiiUSettingsStore.Save(Settings);
        IsEmulationActive = true;
        IsPaused = false;
        EmulationStarted?.Invoke(target);
        StateChanged?.Invoke();
        return true;
    }

    public void StartRomFromPath(string romPath)
    {
        var rec = Library.ImportSingleFile(romPath);
        if (rec != null)
        {
            StartEmulation(rec);
        }
        else
        {
            NotifyStatus(WiiULoc.Format("UiUnsupportedFileFmt", Path.GetFileName(romPath)));
        }
    }

    public void StopEmulation()
    {
        Emulator.Stop();
        IsEmulationActive = false;
        IsPaused = false;
        EmulationStopped?.Invoke();
        StateChanged?.Invoke();
    }

    public void TogglePause()
    {
        if (!IsEmulationActive) return;
        IsPaused = !IsPaused;
        Emulator.SetPaused(IsPaused);
        StateChanged?.Invoke();
    }

    public void SetPaused(bool paused)
    {
        if (!IsEmulationActive) return;
        IsPaused = paused;
        Emulator.SetPaused(paused);
        StateChanged?.Invoke();
    }

    public void SetHiddenToTray(bool hidden)
    {
        if (IsHiddenToTray == hidden) return;
        IsHiddenToTray = hidden;
        if (IsEmulationActive)
        {
            Emulator.SetPaused(hidden || IsPaused);
        }
        HiddenToTrayChanged?.Invoke(hidden);
        StateChanged?.Invoke();
    }

    public void ApplyLiveCheats()
    {
        if (!IsEmulationActive || Emulator.NativeContext == nint.Zero) return;
        bool allowed = !Emulator.IsHardcoreMode && RetroAchievements.IsFeatureAllowedInCurrentMode("cheats");
        Cheats.ApplyToNative(Emulator.NativeContext, allowed);
    }

    public void NotifySkinOrOverlayChanged()
    {
        WiiUSettingsStore.Save(Settings);
        if (IsEmulationActive)
        {
            Emulator.ApplySettings(Settings, RetroAchievements.IsHardcoreMode);
        }
        SkinOrOverlayChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void NotifyUiScaleChanged() => UiScaleChanged?.Invoke();
    public void RequestToggleFullscreen() => FullscreenToggled?.Invoke();

    public void SetFullscreen(bool active)
    {
        IsFullscreen = active;
        FullscreenChanged?.Invoke(active);
    }

    public void RequestUpdateCheck(bool manual = true) => UpdateCheckRequested?.Invoke(manual);
    public void RequestCatalogUpdates()
    {
        SetNavSection(NavSectionKind.Catalog);
        CatalogUpdatesRequested?.Invoke();
    }
    public void RequestRomModal(WiiURomRecord rom, int tabIndex = 0) => RomModalRequested?.Invoke(rom, tabIndex);
    public void RequestCoverViewer(WiiURomRecord rom) => CoverViewerRequested?.Invoke(rom);
    public void RequestDeleteRom(WiiURomRecord rom)
    {
        if (rom.IsCloudSgw) return;
        DeleteRomRequested?.Invoke(rom);
    }

    public bool DeleteLocalRom(WiiURomRecord rom)
    {
        if (rom.IsCloudSgw) return false;
        if (IsEmulationActive && string.Equals(SelectedRom?.FilePath, rom.FilePath, StringComparison.OrdinalIgnoreCase))
        {
            StopEmulation();
        }
        bool ok = Library.DeleteLocalRom(rom, Settings);
        if (ok)
        {
            if (string.Equals(SelectedRom?.FilePath, rom.FilePath, StringComparison.OrdinalIgnoreCase))
            {
                SelectRom(Library.AllRoms.FirstOrDefault());
            }
            WiiUSettingsStore.Save(Settings);
            RecomputeLibraryUpdates();
            NotifyStatus(WiiULoc.Format("GameDeletedMsgFmt", rom.GetDisplayTitle()));
            StateChanged?.Invoke();
        }
        return ok;
    }

    public async Task StartCatalogDirectPlayAsync(SgwCatalogGame game)
    {
        var temp = new WiiURomRecord
        {
            FilePath = $"sgw://game/{game.GameId}",
            FileName = game.Title,
            Platform = game.Platform,
            Title = game.Title,
            GameCode = !string.IsNullOrWhiteSpace(game.SerialId) ? game.SerialId : game.CodeName,
            Region = game.Regions.FirstOrDefault() ?? "WW",
            Md5 = game.Md5,
            RomSize = (uint)Math.Clamp(game.FileSizeBytes, 0, uint.MaxValue),
            IsCloudSgw = true,
            SgwGameId = game.GameId,
            SgwCoverUrl = game.CoverUrl,
            SgwDownloadUrl = game.DownloadUrl,
        };
        await StartCloudRomAsync(temp);
    }

    private async Task StartCloudRomAsync(WiiURomRecord cloudRom)
    {
        var game = CatalogGames.FirstOrDefault(g => g.GameId == cloudRom.SgwGameId && cloudRom.SgwGameId > 0)
                   ?? CatalogGames.FirstOrDefault(g => string.Equals(g.Title, cloudRom.Title, StringComparison.OrdinalIgnoreCase));
        if (game == null)
        {
            NotifyStatus(WiiULoc.T("CatalogEmptyMsg"));
            return;
        }
        try
        {
            NotifyStatus(string.Format(System.Globalization.CultureInfo.InvariantCulture, WiiULoc.T("CatalogDownloadingFmt"), game.Title));
            Directory.CreateDirectory(StormWiiU.Core.Paths.StormWiiUPaths.SgwStreamCacheDirectory);
            TrimSgwStreamCache(4L * 1024 * 1024 * 1024);

            var tempSettings = new WiiUAppSettings();
            tempSettings.RomDirectories.Clear();
            tempSettings.RomDirectories.Add(StormWiiU.Core.Paths.StormWiiUPaths.SgwStreamCacheDirectory);

            var res = await CatalogService.DownloadOrUpdateRomAsync(game, tempSettings, Library, null).ConfigureAwait(false);
            await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(() =>
            {
                if (res.Success && res.NewRecord != null)
                {
                    StartEmulation(res.NewRecord);
                }
                else
                {
                    NotifyStatus(res.ErrorMessage ?? WiiULoc.T("CatalogHttp404Error"));
                }
            });
        }
        catch (Exception ex)
        {
            await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(() => NotifyStatus(ex.Message));
        }
    }

    private static void TrimSgwStreamCache(long maxBytes)
    {
        try
        {
            string dir = StormWiiU.Core.Paths.StormWiiUPaths.SgwStreamCacheDirectory;
            if (!Directory.Exists(dir)) return;
            var files = new DirectoryInfo(dir).GetFiles("*", SearchOption.AllDirectories)
                .OrderBy(f => f.LastAccessTimeUtc)
                .ToList();
            long total = files.Sum(f => f.Length);
            foreach (var f in files)
            {
                if (total <= maxBytes) break;
                try { long len = f.Length; f.Delete(); total -= len; } catch { }
            }
        }
        catch { }
    }

    public SgwGameUpdateInfo? GetUpdateForRom(WiiURomRecord? rom)
    {
        if (rom == null || string.IsNullOrWhiteSpace(rom.FilePath)) return null;
        return AvailableRomUpdates.TryGetValue(rom.FilePath, out var info) ? info : null;
    }

    public void RecomputeLibraryUpdates()
    {
        if (CatalogGames.Count == 0)
        {
            AvailableRomUpdates = new Dictionary<string, SgwGameUpdateInfo>(StringComparer.OrdinalIgnoreCase);
            RomUpdatesChanged?.Invoke();
            return;
        }
        AvailableRomUpdates = CatalogService.FindUpdatesForLibrary(Library.AllRoms, CatalogGames);
        RomUpdatesChanged?.Invoke();
    }

    public async Task RefreshCatalogAndUpdatesAsync(bool forceRefresh = false, CancellationToken ct = default)
    {
        var games = await CatalogService.GetCatalogAsync(forceRefresh, ct).ConfigureAwait(false);
        CatalogGames = games;
        var updates = CatalogService.FindUpdatesForLibrary(Library.AllRoms, games);
        AvailableRomUpdates = updates;
        await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(() =>
        {
            RomUpdatesChanged?.Invoke();
            StateChanged?.Invoke();
        });
    }

    public async Task<SgwDownloadResult> DownloadCatalogGameAsync(
        SgwCatalogGame game,
        WiiURomRecord? replacingRom = null,
        IProgress<SgwDownloadProgress>? progress = null,
        CancellationToken ct = default)
    {
        if (replacingRom != null && IsEmulationActive &&
            string.Equals(Emulator.ActiveRomKey, replacingRom.FileName, StringComparison.OrdinalIgnoreCase))
        {
            await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(StopEmulation);
        }

        bool wasSelected = replacingRom != null && SelectedRom != null &&
                           string.Equals(SelectedRom.FilePath, replacingRom.FilePath, StringComparison.OrdinalIgnoreCase);

        var res = await CatalogService.DownloadOrUpdateRomAsync(game, Settings, Library, replacingRom, progress, ct).ConfigureAwait(false);
        if (res.Success)
        {
            var refreshedUpdates = CatalogGames.Count > 0
                ? CatalogService.FindUpdatesForLibrary(Library.AllRoms, CatalogGames)
                : new Dictionary<string, SgwGameUpdateInfo>(StringComparer.OrdinalIgnoreCase);
            AvailableRomUpdates = refreshedUpdates;

            await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(() =>
            {
                if (wasSelected && res.NewRecord != null)
                {
                    SelectRom(res.NewRecord);
                }
                RomUpdatesChanged?.Invoke();
                StateChanged?.Invoke();
                NotifyStatus(string.Format(System.Globalization.CultureInfo.InvariantCulture,
                    StormWiiU.Core.Localization.WiiULoc.T("CatalogDoneMsgFmt"),
                    res.NewRecord?.GetDisplayTitle() ?? game.Title));
            });
        }
        return res;
    }

    public (int TotalModCount, List<(string Tag, int Count)> Options) GetAvailableModOptions()
        => RomModTagExtractor.CollectAvailableModOptions(Library.AllRoms);

    public IReadOnlyList<WiiURomRecord> GetFilteredRoms()
    {
        var list = Library.Query(SearchQuery, ActiveFilter, ActiveSort).ToList();
        if (Settings.SgwDirectPlayEnabled && CatalogGames.Count > 0 &&
            ActiveNavSection == NavSectionKind.Library &&
            ActiveFilter != WiiUPlatformFilter.Favorites)
        {
            var localNames = new HashSet<string>(
                Library.AllRoms.Select(r => r.GetCleanTitleBeforeYear().ToLowerInvariant()),
                StringComparer.OrdinalIgnoreCase);
            foreach (var g in CatalogGames)
            {
                if (ActiveFilter == WiiUPlatformFilter.WiiU && g.Platform != StormPlatform.WiiU) continue;
                if (ActiveFilter == WiiUPlatformFilter.WiiUeShop && g.Platform != StormPlatform.WiiUeShop) continue;
                if (ActiveFilter == WiiUPlatformFilter.WiiUHomebrew && g.Platform != StormPlatform.WiiUHomebrew) continue;
                if (!string.IsNullOrWhiteSpace(SearchQuery) &&
                    !g.Title.Contains(SearchQuery.Trim(), StringComparison.OrdinalIgnoreCase) &&
                    !g.CodeName.Contains(SearchQuery.Trim(), StringComparison.OrdinalIgnoreCase)) continue;
                string key = g.Title.Trim().ToLowerInvariant();
                if (localNames.Contains(key)) continue;
                localNames.Add(key);
                list.Add(new WiiURomRecord
                {
                    FilePath = $"sgw://game/{g.GameId}",
                    FileName = g.Title,
                    Platform = g.Platform,
                    Title = g.Title,
                    GameCode = !string.IsNullOrWhiteSpace(g.SerialId) ? g.SerialId : g.CodeName,
                    Region = g.Regions.FirstOrDefault() ?? "WW",
                    Md5 = g.Md5,
                    RomSize = (uint)Math.Clamp(g.FileSizeBytes, 0, uint.MaxValue),
                    IsCloudSgw = true,
                    SgwGameId = g.GameId,
                    SgwCoverUrl = g.CoverUrl,
                    SgwDownloadUrl = g.DownloadUrl,
                });
            }
        }
        if (!string.IsNullOrWhiteSpace(ActiveModFilter))
        {
            list = list.Where(r => RomModTagExtractor.MatchesFilter(r.FileName, r.Title, ActiveModFilter)).ToList();
        }
        if (ActiveNavSection == NavSectionKind.Favorites)
        {
            return list.Where(r => r.IsFavorite).ToList();
        }
        if (ActiveNavSection == NavSectionKind.Recent)
        {
            return list.Where(r => r.PlayCount > 0).OrderByDescending(r => r.LastPlayedUtc).ToList();
        }
        return list;
    }

    public static Color GetPlatformBadgeColor(StormPlatform platform) => platform switch
    {
        StormPlatform.WiiU => Color.Parse("#009AC7"),
        StormPlatform.WiiUeShop => Color.Parse("#2563EB"),
        StormPlatform.WiiUHomebrew => Color.Parse("#059669"),
        _ => Color.Parse("#64748B"),
    };
}
