// Copyright (c) 2026 STORM TEAM. All rights reserved.

// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Diagnostics;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Input;
using Avalonia.Input.Platform;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform.Storage;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using Storm.AuroraFluid.Kit.Themes;
using StormWiiU.Core.Configuration;
using StormWiiU.Core.Engine;
using StormWiiU.Core.Localization;
using StormWiiU.Core.Native;
using StormWiiU.Core.Paths;
using StormWiiU.UI.Common;
using StormWiiU.UI.Views.Emulation;

namespace StormWiiU.UI.Views.Settings;

/// <summary>
/// Full Settings View covering Unified Core (Keys + ROM Folders + Run-Ahead + Rewind),
/// Video (Shaders + AMD FSR 3.1 + 3D Depth + Frame Generation),
/// Audio (48kHz + High-Pass + Hermite + DRC + Mixer),
/// Per-System 3D Skins & Overlays, Input (P1 + P2 Keyboard + XInput + Hotkeys),
/// RetroAchievements, and 9 STORM Themes / 13 Accents / 10 Fonts / 12 Languages / Dual-Mirror Updater.
/// </summary>
public class SettingsView : Grid
{
    private readonly AuroraSearchBox _searchBox;
    private readonly ScrollViewer _tabsScroll;
    private readonly StackPanel _tabsRail;
    private readonly AuroraGlassCard _glassCard;
    private readonly ContentControl _contentPresenter;
    private readonly TextBlock _savedFeedbackText;
    private readonly TextBlock _savePillLabel;
    private readonly DispatcherTimer _saveDebounceTimer;
    private readonly List<(int Index, AuroraIconKind Icon, string Title, Border Button)> _tabButtons = [];

    private int _activeTabIndex;
    private string _filterQuery = string.Empty;
    private string? _listeningActionKey;
    private int _listeningPlayer = 1;
    private bool _pendingDebouncedBanner;
    private bool _isCompactLayout;
    private bool _isWideInputCols = true;
    private string _lastRefreshSignature = string.Empty;
    private UniformGrid? _inputBindingsGrid;

    private string _mpFeedback = string.Empty;
    private bool _pendingHardcoreConfirm;
    private bool _fsr3BlockedNotice;
    private TextBlock? _videoRendererTitle;
    private ScrollViewer? _activeTabScroll;

    public void FocusSearchBox() => _searchBox.Focus();

    public SettingsView()
    {
        Focusable = true;
        Margin = new Thickness(16, 8, 16, 12);
        RowDefinitions = new RowDefinitions("Auto,*");
        ColumnDefinitions = new ColumnDefinitions("268,*");

        _saveDebounceTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(250) };
        _saveDebounceTimer.Tick += (_, _) =>
        {
            _saveDebounceTimer.Stop();
            CommitSave(_pendingDebouncedBanner);
            _pendingDebouncedBanner = false;
        };

        var topHeader = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,Auto"),
            ColumnSpacing = 14,
            Margin = new Thickness(0, 0, 0, 10)
        };

        _searchBox = new AuroraSearchBox
        {
            PlaceholderText = WiiULoc.T("SearchSettingsPlaceholder"),
            HotkeyHint = "Ctrl+F",
            Height = 36,
            HorizontalAlignment = HorizontalAlignment.Stretch
        };
        _searchBox.TextChanged += (_, _) =>
        {
            _filterQuery = _searchBox.Text ?? string.Empty;
            LoadTab(_activeTabIndex);
        };
        topHeader.Children.Add(_searchBox);

        var topRight = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 12,
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Center
        };
        _savedFeedbackText = new TextBlock
        {
            Text = string.Empty,
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = GetSuccessTextBrush(),
            VerticalAlignment = VerticalAlignment.Center,
            IsVisible = false
        };
        topRight.Children.Add(_savedFeedbackText);

        var savePill = new Border
        {
            Height = 36,
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(40, 16, 185, 129)),
            BorderBrush = new SolidColorBrush(Color.Parse("#10B981")),
            BorderThickness = new Thickness(1),
            Padding = new Thickness(14, 0),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var spStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        spStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.CheckSuccess, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        _savePillLabel = new TextBlock
        {
            Text = WiiULoc.T("SaveSettingsBtn"),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = GetSuccessTextBrush(),
            VerticalAlignment = VerticalAlignment.Center
        };
        spStack.Children.Add(_savePillLabel);
        savePill.Child = spStack;
        savePill.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayAchievementChime();
            CommitSave(showBanner: true);
        };
        topRight.Children.Add(savePill);
        topHeader.Children.Add(topRight);
        Grid.SetColumn(topRight, 1);

        Children.Add(topHeader);

        Grid.SetColumnSpan(topHeader, 2);

        _tabsScroll = new ScrollViewer
        {
            Padding = new Thickness(0, 0, 10, 0),
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto
        };
        _tabsRail = new StackPanel { Spacing = 4, Orientation = Orientation.Vertical };
        AddTabHeader(0, AuroraIconKind.VulkanFlame, "TabVideo");
        AddTabHeader(1, AuroraIconKind.AudioWaveDsp, "TabAudio");
        AddTabHeader(2, AuroraIconKind.GamepadController, "TabInput");
        AddTabHeader(3, AuroraIconKind.DualScreenLayout, "TabSkins");
        AddTabHeader(4, AuroraIconKind.SettingsCore, "TabCoreOpt");
        AddTabHeader(5, AuroraIconKind.LanMesh, "TabMultiplayer");
        AddTabHeader(6, AuroraIconKind.TrophyCrown, "TabRA");
        AddTabHeader(7, AuroraIconKind.ThemePalette, "TabThemes");
        _tabsScroll.Content = _tabsRail;
        Children.Add(_tabsScroll);
        Grid.SetRow(_tabsScroll, 1);

        _glassCard = new AuroraGlassCard { SpotlightEnabled = true, Margin = new Thickness(6, 0, 0, 0) };
        _contentPresenter = new ContentControl();
        _glassCard.Content = _contentPresenter;
        Children.Add(_glassCard);
        Grid.SetRow(_glassCard, 1);
        Grid.SetColumn(_glassCard, 1);

        KeyDown += OnKeyCaptureKeyDown;
        SizeChanged += (_, e) => UpdateResponsiveLayout(e.NewSize.Width);
        WiiULoc.LanguageChanged += _ => Dispatcher.UIThread.Post(() => RefreshTabLabelsAndContent(force: false));
        StormThemeBrushes.BindTheme(this, () => RefreshTabLabelsAndContent(force: false));
        SkiaLcdViewportControl.RendererInfoDetected += info =>
        {
            if (_videoRendererTitle != null)
            {
                _videoRendererTitle.Text = $"{WiiULoc.T("GpuRendererLabel")} {info}";
            }
        };
    }

    private static IBrush GetSuccessTextBrush()

        => new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#34D399") : Color.Parse("#047857"));

    private static IBrush GetDangerTextBrush()

        => new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#F87171") : Color.Parse("#DC2626"));

    private static IBrush GetWarningTextBrush()

        => new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#FBBF24") : Color.Parse("#B45309"));

    private void UpdateResponsiveLayout(double width)
    {
        if (width <= 0) return;

        bool compact = width < 640;
        string railCols = width < 780 ? "230,*" : "268,*";
        if (compact != _isCompactLayout)
        {
            _isCompactLayout = compact;
            if (compact)
            {
                RowDefinitions = new RowDefinitions("Auto,Auto,*");
                ColumnDefinitions = new ColumnDefinitions("*,Auto");
                _tabsRail.Orientation = Orientation.Vertical;
                _tabsRail.Spacing = 4;
                _tabsScroll.MaxHeight = 200;
                _tabsScroll.Padding = new Thickness(0, 0, 0, 8);
                _tabsScroll.HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled;
                _tabsScroll.VerticalScrollBarVisibility = ScrollBarVisibility.Auto;
                Grid.SetRow(_tabsScroll, 1);
                Grid.SetColumn(_tabsScroll, 0);
                Grid.SetColumnSpan(_tabsScroll, 2);

                _glassCard.Margin = new Thickness(0, 4, 0, 0);
                Grid.SetRow(_glassCard, 2);
                Grid.SetColumn(_glassCard, 0);
                Grid.SetColumnSpan(_glassCard, 2);
            }
            else
            {
                RowDefinitions = new RowDefinitions("Auto,*");
                ColumnDefinitions = new ColumnDefinitions(railCols);
                _tabsRail.Orientation = Orientation.Vertical;
                _tabsRail.Spacing = 4;
                _tabsScroll.MaxHeight = double.PositiveInfinity;
                _tabsScroll.Padding = new Thickness(0, 0, 10, 0);
                _tabsScroll.HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled;
                _tabsScroll.VerticalScrollBarVisibility = ScrollBarVisibility.Auto;
                Grid.SetRow(_tabsScroll, 1);
                Grid.SetColumn(_tabsScroll, 0);
                Grid.SetColumnSpan(_tabsScroll, 1);

                _glassCard.Margin = new Thickness(6, 0, 0, 0);
                Grid.SetRow(_glassCard, 1);
                Grid.SetColumn(_glassCard, 1);
                Grid.SetColumnSpan(_glassCard, 1);
            }
        }
        else if (!compact)
        {
            ColumnDefinitions = new ColumnDefinitions(railCols);
        }

        bool wideInput = width >= 900;
        if (wideInput != _isWideInputCols)
        {
            _isWideInputCols = wideInput;
            if (_inputBindingsGrid != null)
            {
                _inputBindingsGrid.Columns = wideInput ? 2 : 1;
            }
        }
    }

    private void CommitSave(bool showBanner = false)
    {
        _saveDebounceTimer.Stop();
        _pendingDebouncedBanner = false;
        StormWiiUUiState.Instance.SaveSettings(showBanner);
        _savedFeedbackText.Foreground = GetSuccessTextBrush();
        _savedFeedbackText.Text = WiiULoc.T("SettingsSavedMsg");
        _savedFeedbackText.IsVisible = true;
        DispatcherTimer.RunOnce(() => _savedFeedbackText.IsVisible = false, TimeSpan.FromSeconds(2));
    }

    private void ScheduleDebouncedSave(bool showBanner = false)
    {
        _pendingDebouncedBanner = _pendingDebouncedBanner || showBanner;
        _saveDebounceTimer.Stop();
        _saveDebounceTimer.Start();
    }

    private void RefreshTabLabelsAndContent(bool force)
    {
        var theme = AuroraThemeManager.Instance.CurrentTheme;
        string signature = $"{theme.Id}|{AuroraThemeManager.Instance.CurrentAccentOverride}|{AuroraThemeManager.Instance.CurrentTypography}|{WiiULoc.CurrentLanguage}";
        if (!force && string.Equals(_lastRefreshSignature, signature, StringComparison.Ordinal))
        {
            return;
        }
        _lastRefreshSignature = signature;

        _searchBox.PlaceholderText = WiiULoc.T("SearchSettingsPlaceholder");
        _savePillLabel.Text = WiiULoc.T("SaveSettingsBtn");
        _savePillLabel.Foreground = GetSuccessTextBrush();
        _savedFeedbackText.Foreground = GetSuccessTextBrush();

        foreach (var item in _tabButtons)
        {
            if (item.Button.Child is Grid g && g.Children.Count > 1 && g.Children[1] is TextBlock tb)
            {
                tb.Text = WiiULoc.T(item.Title);
            }
        }
        LoadTab(_activeTabIndex, preserveScroll: true);
    }

    public void OpenTab(int index)
    {
        if (index is < 0 or > 7) return;
        _fsr3BlockedNotice = false;
        LoadTab(index, preserveScroll: false);
    }

    private void ReloadActiveTabPreservingScroll()
    {
        LoadTab(_activeTabIndex, preserveScroll: true);
    }

    private void AddTabHeader(int idx, AuroraIconKind icon, string title)
    {
        var btn = new Border
        {
            Height = 44,
            CornerRadius = new CornerRadius(10),
            Padding = new Thickness(10, 0),
            Background = Brushes.Transparent,
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var row = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*") };
        row.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 18, VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(0, 0, 10, 0) });
        var tb = new TextBlock { Text = WiiULoc.T(title), FontSize = 12, FontWeight = FontWeight.Medium, VerticalAlignment = VerticalAlignment.Center };
        row.Children.Add(tb);
        Grid.SetColumn(tb, 1);
        btn.Child = row;
        btn.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            if (_saveDebounceTimer.IsEnabled)
            {
                CommitSave(false);
            }
            LoadTab(idx);
        };
        _tabsRail.Children.Add(btn);
        _tabButtons.Add((idx, icon, title, btn));
    }

    private void LoadTab(int index, bool preserveScroll = false)
    {
        Vector savedOffset = preserveScroll && _activeTabScroll != null ? _activeTabScroll.Offset : default;
        _activeTabIndex = index;
        _inputBindingsGrid = null;
        var primary = StormThemeBrushes.AccentPrimaryColor;

        foreach (var item in _tabButtons)
        {
            bool sel = item.Index == index;
            item.Button.Background = sel ? new SolidColorBrush(Color.FromArgb(50, primary.R, primary.G, primary.B)) : Brushes.Transparent;
            item.Button.BorderBrush = sel ? new SolidColorBrush(primary) : Brushes.Transparent;
            item.Button.BorderThickness = new Thickness(sel ? 1 : 0);
            if (item.Button.Child is Grid g && g.Children.Count > 1 && g.Children[1] is TextBlock tb)
            {
                tb.Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.SecondaryText;
            }
        }

        var scroll = new ScrollViewer { Padding = new Thickness(18, 16, 22, 16), HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled };
        _activeTabScroll = scroll;
        var container = new StackPanel { Spacing = 12 };
        string q = _filterQuery.Trim();

        if (q.Length >= 2)
        {
            var all = new StackPanel { Spacing = 12 };
            BuildVideoTab(all);
            BuildAudioTab(all);
            BuildInputTab(all);
            BuildSkinsSummaryTab(all);
            BuildCoreTab(all);
            BuildCoversBadgesTab(all);
            BuildMultiplayerTab(all);
            BuildRaTab(all);
            BuildThemesTab(all);
            foreach (var c in all.Children.ToList())
            {
                if (ControlContainsText(c, q))
                {
                    all.Children.Remove(c);
                    container.Children.Add(c);
                }
            }
            if (container.Children.Count == 0)
            {
                container.Children.Add(new TextBlock { Text = WiiULoc.Format("SetSearchNotFoundFmt", q), FontSize = 12, Foreground = StormThemeBrushes.SecondaryText });
            }
        }
        else
        {
            switch (index)
            {
                case 0: BuildVideoTab(container); break;
                case 1: BuildAudioTab(container); break;
                case 2: BuildInputTab(container); break;
                case 3: BuildSkinsSummaryTab(container); break;
                case 4:
                    BuildCoreTab(container);
                    BuildCoversBadgesTab(container);
                    break;
                case 5: BuildMultiplayerTab(container); break;
                case 6: BuildRaTab(container); break;
                case 7: BuildThemesTab(container); break;
            }
        }

        scroll.Content = container;
        _contentPresenter.Content = scroll;
        if (preserveScroll && savedOffset != default)
        {
            Dispatcher.UIThread.Post(() =>
            {
                if (_activeTabScroll == scroll)
                {
                    scroll.Offset = savedOffset;
                }
            }, DispatcherPriority.Loaded);
        }
    }

    private static bool ControlContainsText(Control control, string query)
    {
        if (control is TextBlock tb && tb.Text?.Contains(query, StringComparison.OrdinalIgnoreCase) == true) return true;
        if (control is AuroraNeonCheckBox cb && cb.Label?.Contains(query, StringComparison.OrdinalIgnoreCase) == true) return true;
        if (control is Panel p) return p.Children.Any(c => ControlContainsText(c, query));
        if (control is Border b && b.Child is Control bc) return ControlContainsText(bc, query);
        if (control is ContentControl cc && cc.Content is Control c2) return ControlContainsText(c2, query);
        return false;
    }

    private void BuildCoreTab(StackPanel p)
    {
        var s = StormWiiUUiState.Instance.Settings;
        var caps = NativeCoreBindings.GetCompilerStats(StormWiiUUiState.Instance.Emulator.NativeContext);
        string coreBrand = string.IsNullOrWhiteSpace(caps.GetCoreName()) ? "STORM CORE" : caps.GetCoreName();
        string compBrand = string.IsNullOrWhiteSpace(caps.GetCompilerName()) ? "STORM COMPILER" : caps.GetCompilerName();
        string simdBackend = string.IsNullOrWhiteSpace(caps.GetSimdBackend()) ? "SSE2" : caps.GetSimdBackend();

        p.Children.Add(CreateSectionTitle(WiiULoc.T("SetSecStormCoreCompiler")));
        var coreStatusCard = new Border
        {
            Padding = new Thickness(12, 9),
            Margin = new Thickness(0, 0, 0, 8),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var coreStatusStack = new StackPanel { Spacing = 3 };
        coreStatusStack.Children.Add(new TextBlock
        {
            Text = $"{coreBrand} | {compBrand} ({simdBackend})",
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap
        });
        coreStatusStack.Children.Add(new TextBlock
        {
            Text = caps.fastmem_hits > 0
                ? $"FastMem: {caps.fastmem_hits} | Zero-Copy: {caps.zero_copy_frames} | Frame: {caps.avg_frame_time_us:0.1} us"
                : WiiULoc.Format("SetCpuCoresInfoFmt", Environment.ProcessorCount, Environment.Is64BitOperatingSystem, Environment.ProcessorCount <= 4 ? WiiULoc.T("OptLite") : WiiULoc.T("OptBalanced")),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        coreStatusCard.Child = coreStatusStack;
        p.Children.Add(coreStatusCard);

        Grid? compilerCombo = null;
        p.Children.Add(CreateCheck(WiiULoc.T("SetEnableStormCompiler"), s.EnableStormCompiler, v =>
        {
            s.EnableStormCompiler = v;
            if (v && s.StormCompilerMode == 0) s.StormCompilerMode = 5;
            if (compilerCombo != null)
            {
                compilerCombo.IsEnabled = v;
                compilerCombo.Opacity = v ? 1.0 : 0.5;
            }
        }));
        int[] compilerProfileValues = [5, 4, 1, 2, 3, 0];
        int initialCompilerIdx = !s.EnableStormCompiler
            ? 1
            : Array.IndexOf(compilerProfileValues, Math.Clamp(s.StormCompilerMode, 0, 5));
        if (initialCompilerIdx < 0) initialCompilerIdx = 0;
        compilerCombo = CreateComboWithDesc(
            WiiULoc.T("SetStormCompilerModeLabel"),
            [
                WiiULoc.T("StormCompilerModeAuto"),
                WiiULoc.T("StormCompilerModeCompatibility"),
                WiiULoc.T("StormCompilerModeBalanced"),
                WiiULoc.T("StormCompilerModePerformance"),
                WiiULoc.T("StormCompilerModeUltra"),
                WiiULoc.T("StormCompilerModeLowLatency")
            ],
            [
                WiiULoc.T("StormCompilerModeAutoDesc"),
                WiiULoc.T("StormCompilerModeCompatibilityDesc"),
                WiiULoc.T("StormCompilerModeBalancedDesc"),
                WiiULoc.T("StormCompilerModePerformanceDesc"),
                WiiULoc.T("StormCompilerModeUltraDesc"),
                WiiULoc.T("StormCompilerModeLowLatencyDesc")
            ],
            initialCompilerIdx,
            i =>
            {
                int chosen = compilerProfileValues[Math.Clamp(i, 0, compilerProfileValues.Length - 1)];
                s.EnableStormCompiler = chosen != 4 || s.EnableStormCompiler;
                s.StormCompilerMode = chosen;
            });
        compilerCombo.IsEnabled = s.EnableStormCompiler;
        compilerCombo.Opacity = s.EnableStormCompiler ? 1.0 : 0.5;
        p.Children.Add(compilerCombo);

        p.Children.Add(CreateSectionTitle(WiiULoc.T("OptProfileTitle")));
        p.Children.Add(CreateComboWithDesc(WiiULoc.T("OptProfileTitle") + ":",
        [
            WiiULoc.T("OptLite"),
            WiiULoc.T("OptBalanced"),
            WiiULoc.T("OptPerformance"),
            WiiULoc.T("OptAccuracy")
        ],
        [
            WiiULoc.T("OptLiteDesc"),
            WiiULoc.T("OptBalancedDesc"),
            WiiULoc.T("OptPerformanceDesc"),
            WiiULoc.T("OptAccuracyDesc")
        ],
        (int)s.OptimizationProfile, i =>
        {
            s.OptimizationProfile = (StormOptimizationProfile)i;
            if (s.OptimizationProfile != StormOptimizationProfile.Lite) _fsr3BlockedNotice = false;
            if (s.OptimizationProfile == StormOptimizationProfile.Lite)
            {
                s.ResolutionScale = 1;
                s.UpscaleMode = StormUpscaleMode.None;
                s.RewindEnabled = false;
                s.RunAheadFrames = 0;
                s.FrameGeneration = false;
                if (s.VideoFilter == StormVideoFilter.Fsr3) s.VideoFilter = StormVideoFilter.Bilinear;
                foreach (var ov in new[] { s.WiiUOverlayProfile, s.WiiUeShopOverlayProfile, s.WiiUHomebrewOverlayProfile })
                    if (ov.LcdFilter == StormVideoFilter.Fsr3) ov.LcdFilter = StormVideoFilter.Bilinear;
            }
            else if (s.OptimizationProfile == StormOptimizationProfile.Balanced)
            {
                s.RewindEnabled = true;
            }
            else if (s.OptimizationProfile == StormOptimizationProfile.Performance)
            {
                s.RewindEnabled = true;
                s.RunAheadFrames = Math.Max(s.RunAheadFrames, 1);
            }
            else if (s.OptimizationProfile == StormOptimizationProfile.HighAccuracy)
            {
                s.AudioInterpMode = StormAudioInterpMode.Hermite;
                s.AudioHighpassMode = StormAudioHighpassMode.Accurate;
                s.RewindBufferMb = Math.Max(s.RewindBufferMb, 24);
            }
        }, reloadAfter: true));

        p.Children.Add(CreateSectionTitle(WiiULoc.T("SetSecPerformanceTiming")));
        bool hcCore = StormWiiUUiState.Instance.IsEmulationActive && StormWiiUUiState.Instance.Emulator.IsHardcoreMode;
        var ocSlider = CreateSlider(hcCore ? WiiULoc.T("SetCpuOverclockHardcore") : WiiULoc.T("SetCpuOverclockLabel"), 50, 400, hcCore ? 100 : s.CpuOverclockPct, "%", v =>
        {
            if (!hcCore) s.CpuOverclockPct = Math.Clamp((int)v, 50, 400);
        }, v => Math.Clamp(Math.Round(v / 25.0) * 25.0, 50, 400));
        if (hcCore)
        {
            ocSlider.IsEnabled = false;
            ocSlider.Opacity = 0.5;
        }
        p.Children.Add(ocSlider);
        p.Children.Add(CreateCombo(WiiULoc.T("SetFrameSkipLabel"), [WiiULoc.T("SetFrameSkip0"), WiiULoc.T("SetFrameSkip1"), WiiULoc.T("SetFrameSkip2"), WiiULoc.T("SetFrameSkip3"), WiiULoc.T("SetFrameSkip4")], Math.Clamp(s.FrameSkip, 0, 4), i => s.FrameSkip = i));
        p.Children.Add(CreateSlider(WiiULoc.T("SetRunAheadLabel"), 0, 2, s.RunAheadFrames, WiiULoc.T("UnitFrames"), v => s.RunAheadFrames = (int)v));
        var rwCheck = CreateCheck(hcCore ? WiiULoc.T("SetRewindBlocked") : WiiULoc.T("SetRewindEnable"), hcCore ? false : s.RewindEnabled, v => { if (!hcCore) s.RewindEnabled = v; });
        if (hcCore)
        {
            rwCheck.IsEnabled = false;
            rwCheck.Opacity = 0.5;
        }
        p.Children.Add(rwCheck);
        p.Children.Add(CreateSlider(WiiULoc.T("SetRewindBufLabel"), 8, 64, s.RewindBufferMb, WiiULoc.T("UnitMb"), v => s.RewindBufferMb = (int)v));
        p.Children.Add(CreateCheck(WiiULoc.T("SetShowTouchTitle"), s.ShowTouchControls, v => { s.ShowTouchControls = v; StormWiiUUiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateCheck(WiiULoc.T("SetHideTouchGamepadTitle"), s.HideTouchOnGamepad, v => { s.HideTouchOnGamepad = v; StormWiiUUiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateCheck(WiiULoc.T("KeyLockScreenView"), s.ScreenViewLocked, v => { s.ScreenViewLocked = v; StormWiiUUiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateSectionTitle("Nintendo Wii U System & DRC"));
        p.Children.Add(CreateCombo(WiiULoc.T("SetNesRegionLabel"), [WiiULoc.T("RegionAuto"), "USA", "EUR", "JPN"], Math.Clamp((int)s.RegionMode, 0, 3), i => s.RegionMode = (StormWiiURegion)i));
        p.Children.Add(CreateCombo(WiiULoc.T("TvResolutionLabel"), ["720p (Native)", "1080p (HD)", "1440p (QHD)"], Math.Clamp(s.TvResolutionMode, 0, 2), i => s.TvResolutionMode = i));
        p.Children.Add(CreateCombo(WiiULoc.T("DisplayModeLabel"),
        [
            WiiULoc.T("DisplayModeToggle"),
            "GamePad (DRC) Only",
            WiiULoc.T("DisplayModePip"),
            WiiULoc.T("DisplayModeSplit"),
            WiiULoc.T("DisplayModeTwoWindow")
        ], Math.Clamp((int)s.DisplayMode, 0, 4), i => s.DisplayMode = (StormWiiUDisplayMode)i));
        p.Children.Add(CreateCheck(WiiULoc.T("AsyncShaderCompileLabel"), s.AsyncShaderCompile, v => s.AsyncShaderCompile = v));
        p.Children.Add(CreateCheck(WiiULoc.T("DrcBridgeToggle"), s.EnableDrcCompanionRelay, v => s.EnableDrcCompanionRelay = v));
        p.Children.Add(CreatePathRow("Wii U Keys (keys.txt):", s.WiiUKeysPath, ["*.txt"], t => { s.WiiUKeysPath = t; ScheduleDebouncedSave(); }, tImmediate => { s.WiiUKeysPath = tImmediate; CommitSave(); }));
    }

    private Border BuildRomFoldersCard(WiiUAppSettings s)
    {
        var card = new Border
        {
            Padding = new Thickness(12, 10),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.CardSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var col = new StackPanel { Spacing = 8 };
        col.Children.Add(new TextBlock
        {
            Text = $"{WiiULoc.T("RomFoldersDesc")} ({StormWiiUPaths.RomsDirectory})",
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });

        if (s.RomDirectories.Count == 0)
        {
            col.Children.Add(new TextBlock
            {
                Text = WiiULoc.T("RomFoldersEmpty"),
                FontSize = 11.5,
                Foreground = StormThemeBrushes.SecondaryText
            });
        }
        else
        {
            foreach (string dir in s.RomDirectories.ToList())
            {
                string captured = dir;
                var row = new Border
                {
                    Padding = new Thickness(10, 6),
                    CornerRadius = new CornerRadius(8),
                    Background = StormThemeBrushes.RowSurface,
                    BorderBrush = StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1)
                };
                var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
                rg.Children.Add(new TextBlock
                {
                    Text = captured,
                    FontSize = 11.5,
                    Foreground = StormThemeBrushes.PrimaryText,
                    VerticalAlignment = VerticalAlignment.Center,
                    TextTrimming = TextTrimming.CharacterEllipsis,
                    Margin = new Thickness(0, 0, 10, 0)
                });
                var removeBtn = new AuroraVolumetricButton
                {
                    Height = 28,
                    Padding = new Thickness(10, 0)
                };
                removeBtn.Content = new TextBlock
                {
                    Text = WiiULoc.T("BtnRemoveFolder"),
                    FontSize = 11,
                    FontWeight = FontWeight.SemiBold,
                    Foreground = StormThemeBrushes.PrimaryText,
                    VerticalAlignment = VerticalAlignment.Center
                };
                removeBtn.Click += (_, _) =>
                {
                    s.RomDirectories.RemoveAll(d => string.Equals(d, captured, StringComparison.OrdinalIgnoreCase));
                    CommitSave();
                    _ = StormWiiUUiState.Instance.Library.RescanAsync(s.RomDirectories);
                    LoadTab(_activeTabIndex);
                };
                rg.Children.Add(removeBtn);
                Grid.SetColumn(removeBtn, 1);
                row.Child = rg;
                col.Children.Add(row);
            }
        }

        var actions = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 2, 0, 0) };
        var addBtn = new AuroraVolumetricButton
        {
            Height = 32,
            Padding = new Thickness(12, 0),
            Margin = new Thickness(0, 0, 8, 4)
        };
        addBtn.Content = new TextBlock
        {
            Text = WiiULoc.T("BtnAddFolder"),
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        addBtn.Click += async (_, _) =>
        {
            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider == null) return;
            var folders = await top.StorageProvider.OpenFolderPickerAsync(new FolderPickerOpenOptions
            {
                Title = WiiULoc.T("MenuScanFolder"),
                AllowMultiple = false
            });
            string? folder = folders.Count > 0 ? folders[0].TryGetLocalPath() : null;
            if (!string.IsNullOrWhiteSpace(folder) && Directory.Exists(folder))
            {
                if (!s.RomDirectories.Contains(folder, StringComparer.OrdinalIgnoreCase))
                {
                    s.RomDirectories.Add(folder);
                    CommitSave();
                    _ = StormWiiUUiState.Instance.Library.RescanAsync(s.RomDirectories);
                    LoadTab(_activeTabIndex);
                }
            }
        };
        actions.Children.Add(addBtn);

        var rescanBtn = new AuroraVolumetricButton
        {
            Height = 32,
            Padding = new Thickness(12, 0),
            Margin = new Thickness(0, 0, 0, 4)
        };
        rescanBtn.Content = new TextBlock
        {
            Text = WiiULoc.T("MenuRescanLibrary"),
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        rescanBtn.Click += (_, _) =>
        {
            _ = StormWiiUUiState.Instance.Library.RescanAsync(s.RomDirectories);
            StormWiiUUiState.Instance.NotifyStatus(WiiULoc.T("MenuRescanLibrary"));
        };
        actions.Children.Add(rescanBtn);
        col.Children.Add(actions);

        card.Child = col;
        return card;
    }

    private void BuildVideoTab(StackPanel p)
    {
        var s = StormWiiUUiState.Instance.Settings;

        var gpuCard = new Border
        {
            Padding = new Thickness(12, 9),
            Margin = new Thickness(0, 0, 0, 8),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var gpuRow = new StackPanel { Spacing = 3 };
        var rendererTitle = new TextBlock
        {
            Text = $"{WiiULoc.T("GpuRendererLabel")} {SkiaLcdViewportControl.ActiveRendererInfo}",
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap
        };
        _videoRendererTitle = rendererTitle;
        var (vkVer, glVer) = SkiaLcdViewportControl.ProbeGraphicsApiVersions();
        var probe = new SkiaRendererProbeControl();
        gpuRow.Children.Add(rendererTitle);
        gpuRow.Children.Add(new TextBlock
        {
            Text = string.Format(WiiULoc.T("RendererApiInfoFormat"), vkVer, glVer),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        gpuRow.Children.Add(probe);
        gpuCard.Child = gpuRow;
        p.Children.Add(gpuCard);

        p.Children.Add(CreateComboWithDesc(
            WiiULoc.T("GpuRendererLabel"),
            ["OpenGL", "Vulkan"],
            [WiiULoc.T("RendererOpenGlDesc"), WiiULoc.T("RendererVulkanDesc")],
            Math.Clamp(s.GraphicsBackend, 0, 1),
            i => s.GraphicsBackend = Math.Clamp(i, 0, 1)));

        p.Children.Add(CreateSectionTitle(WiiULoc.T("SetSecVidScale")));
        p.Children.Add(CreateCombo(WiiULoc.T("SetVidInternalScale"),
        [
            WiiULoc.T("SetScale1xLong"),
            WiiULoc.T("SetScale2xLong"),
            WiiULoc.T("SetScale3xLong"),
            WiiULoc.T("SetScale4xLong")
        ], Math.Clamp(s.ResolutionScale - 1, 0, 3), i =>
        {
            s.ResolutionScale = i + 1;
            if (s.ResolutionScale > 1 && s.UpscaleMode == StormUpscaleMode.None)
            {
                s.UpscaleMode = StormUpscaleMode.Xbrz;
            }
        }, reloadAfter: true));

        p.Children.Add(CreateCombo(WiiULoc.T("UpscalingAlgorithmLabel"),
        [
            WiiULoc.T("SetUpscalerNearestDesc"),
            WiiULoc.T("SetUpscalerXbrzDesc"),
            WiiULoc.T("SetUpscalerScale2xDesc"),
            WiiULoc.T("SetUpscalerMmpxDesc"),
            WiiULoc.T("SetUpscalerLcdDesc"),
            WiiULoc.T("SetUpscalerCrtDesc")
        ], (int)s.UpscaleMode, i =>
        {
            s.UpscaleMode = (StormUpscaleMode)i;
            if (s.UpscaleMode == StormUpscaleMode.None)
            {
                s.ResolutionScale = 1;
            }
            else if (s.ResolutionScale < 2)
            {
                s.ResolutionScale = 2;
            }
        }, reloadAfter: true));
        p.Children.Add(CreateSectionTitle(WiiULoc.T("SetSecVidColor")));
        p.Children.Add(CreateCombo(WiiULoc.T("SetColorModesLabel"),
        [
            WiiULoc.T("SetColorOff"),
            WiiULoc.T("SetColorCurves"),
            WiiULoc.T("SetColorModBal"),
            WiiULoc.T("SetColorModBoost"),
            WiiULoc.T("SetColorReduce"),
            WiiULoc.T("SetColorLow"),
            WiiULoc.T("SetColorModAcc")
        ], Math.Clamp((int)s.ColorCorrectionMode, 0, 6), i => s.ColorCorrectionMode = (StormColorCorrectionMode)i));

        p.Children.Add(CreateCombo(WiiULoc.T("Fsr31TierLabel"),
        [
            "Off",
            WiiULoc.T("Fsr31UltraPerformance"),
            WiiULoc.T("Fsr31Performance"),
            WiiULoc.T("Fsr31Balanced"),
            WiiULoc.T("Fsr31Quality"),
            WiiULoc.T("Fsr31SuperQuality")
        ], Math.Clamp((int)s.Fsr31QualityTier, 0, 5), i => s.Fsr31QualityTier = (StormFsr31Tier)i));
        p.Children.Add(CreateCheck(WiiULoc.T("AsyncShaderCompileLabel"), s.AsyncShaderCompile, v => s.AsyncShaderCompile = v));

        bool isLiteProfile = s.OptimizationProfile == StormOptimizationProfile.Lite;
        if (isLiteProfile)
        {
            s.FrameGeneration = false;
            if (s.VideoFilter == StormVideoFilter.Fsr3)
            {
                s.VideoFilter = StormVideoFilter.Bilinear;
                foreach (var ov in new[] { s.WiiUOverlayProfile, s.WiiUeShopOverlayProfile, s.WiiUHomebrewOverlayProfile })
                    ov.LcdFilter = StormVideoFilter.Bilinear;
            }
        }
        string activeShaderPath = GetActiveRetroArchShaderPath(s);
        bool hasCustomShader = !string.IsNullOrWhiteSpace(activeShaderPath);
        bool isFsrFilter = s.VideoFilter is StormVideoFilter.Fsr1 or StormVideoFilter.Fsr3;
        bool canTuneFsr = isFsrFilter && !hasCustomShader;

        p.Children.Add(BuildVideoInterlockBanner(s, isLiteProfile, activeShaderPath, canTuneFsr, out var interlockBannerText));

        string fsr3OptionLabel = isLiteProfile
            ? $"{WiiULoc.T("FilterFsr3")} [{WiiULoc.T("FsrInterlockLockedTag")}]"
            : WiiULoc.T("FilterFsr3");

        p.Children.Add(CreateComboWithDesc(WiiULoc.T("SetVideoFilterLabel"),
        [
            WiiULoc.T("FilterNearest"),
            WiiULoc.T("FilterBilinear"),
            WiiULoc.T("FilterLcdGrid"),
            WiiULoc.T("FilterRgbSubpixel"),
            WiiULoc.T("FilterXbrzLite"),
            WiiULoc.T("FilterCrtScanlines"),
            WiiULoc.T("FilterSharpBilinear"),
            WiiULoc.T("FilterFsr1"),
            fsr3OptionLabel
        ],
        [
            WiiULoc.T("FilterNearestDesc"),
            WiiULoc.T("FilterBilinearDesc"),
            WiiULoc.T("FilterLcdGridDesc"),
            WiiULoc.T("FilterRgbSubpixelDesc"),
            WiiULoc.T("FilterXbrzLiteDesc"),
            WiiULoc.T("FilterCrtScanlinesDesc"),
            WiiULoc.T("FilterSharpBilinearDesc"),
            WiiULoc.T("FilterFsr1Desc"),
            WiiULoc.T("FilterFsr3Desc")
        ],
        (int)s.VideoFilter, i =>
        {
            var filter = (StormVideoFilter)i;
            if (s.OptimizationProfile == StormOptimizationProfile.Lite && filter == StormVideoFilter.Fsr3)
            {
                filter = StormVideoFilter.Bilinear;
                _fsr3BlockedNotice = true;
            }
            else
            {
                _fsr3BlockedNotice = false;
            }
            s.VideoFilter = filter;
            foreach (var ov in new[] { s.WiiUOverlayProfile, s.WiiUeShopOverlayProfile, s.WiiUHomebrewOverlayProfile })
                ov.LcdFilter = filter;
            StormWiiUUiState.Instance.NotifySkinOrOverlayChanged();
        }, reloadAfter: true));

        if (isLiteProfile)
        {
            p.Children.Add(new TextBlock
            {
                Text = _fsr3BlockedNotice ? WiiULoc.T("FsrInterlockFsr3RejectedMsg") : WiiULoc.T("FsrInterlockFsr3LockHint"),
                FontSize = 10.5,
                FontWeight = _fsr3BlockedNotice ? FontWeight.SemiBold : FontWeight.Normal,
                Foreground = GetWarningTextBrush(),
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(4, 0, 0, 4)
            });
        }

        var fsrQualityRow = CreateComboWithDesc(WiiULoc.T("FsrQualityLabel"),
        [
            WiiULoc.T("FsrQuality0"),
            WiiULoc.T("FsrQuality1"),
            WiiULoc.T("FsrQuality2"),
            WiiULoc.T("FsrQuality3"),
            WiiULoc.T("FsrQuality4"),
            WiiULoc.T("FsrQuality5")
        ],
        [
            WiiULoc.T("FsrQuality0Desc"),
            WiiULoc.T("FsrQuality1Desc"),
            WiiULoc.T("FsrQuality2Desc"),
            WiiULoc.T("FsrQuality3Desc"),
            WiiULoc.T("FsrQuality4Desc"),
            WiiULoc.T("FsrQuality5Desc")
        ],
        Math.Clamp(s.FsrQualityMode, 0, 5), i =>
        {
            s.FsrQualityMode = i;
            if (canTuneFsr && interlockBannerText != null)
            {
                interlockBannerText.Text = FormatActiveFsrBanner(s);
            }
        });
        fsrQualityRow.IsEnabled = canTuneFsr;
        fsrQualityRow.Opacity = canTuneFsr ? 1.0 : 0.48;
        p.Children.Add(fsrQualityRow);

        var fsrSharpnessRow = CreateSlider(WiiULoc.T("FsrSharpnessLabel"), 0, 100, s.FsrSharpness, "%", v =>
        {
            s.FsrSharpness = Math.Clamp((int)Math.Round(v), 0, 100);
            if (canTuneFsr && interlockBannerText != null)
            {
                interlockBannerText.Text = FormatActiveFsrBanner(s);
            }
        });
        fsrSharpnessRow.IsEnabled = canTuneFsr;
        fsrSharpnessRow.Opacity = canTuneFsr ? 1.0 : 0.48;
        p.Children.Add(fsrSharpnessRow);

        if (!canTuneFsr)
        {
            p.Children.Add(new TextBlock
            {
                Text = hasCustomShader ? WiiULoc.T("FsrInterlockControlsShaderDisabled") : WiiULoc.T("FsrInterlockRequiresFsrHint"),
                FontSize = 10.5,
                Foreground = hasCustomShader ? GetWarningTextBrush() : StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(4, 0, 0, 4)
            });
        }

        var fgCheck = CreateCheck(WiiULoc.T("FrameGenToggle"), !isLiteProfile && s.FrameGeneration, v =>
        {
            if (s.OptimizationProfile == StormOptimizationProfile.Lite)
            {
                s.FrameGeneration = false;
                return;
            }
            s.FrameGeneration = v;
            StormWiiUUiState.Instance.NotifySkinOrOverlayChanged();
            Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
        });
        fgCheck.IsEnabled = !isLiteProfile;
        fgCheck.Opacity = isLiteProfile ? 0.5 : 1.0;
        p.Children.Add(fgCheck);
        if (isLiteProfile)
        {
            p.Children.Add(new TextBlock
            {
                Text = WiiULoc.T("FsrInterlockFrameGenLockReason"),
                FontSize = 10.5,
                FontWeight = FontWeight.SemiBold,
                Foreground = GetWarningTextBrush(),
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(24, 0, 0, 2)
            });
        }
        p.Children.Add(new TextBlock
        {
            Text = WiiULoc.T("FrameGenNote"),
            FontSize = 10.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(24, 0, 0, 6)
        });
        p.Children.Add(CreateSectionTitle(WiiULoc.T("Depth3dSection")));
        p.Children.Add(CreateComboWithDesc(
            WiiULoc.T("Depth3dModeLabel"),
            [
                WiiULoc.T("Depth3dMode0"),
                WiiULoc.T("Depth3dMode1"),
                WiiULoc.T("Depth3dMode2"),
                WiiULoc.T("Depth3dMode3")
            ],
            [
                WiiULoc.T("Depth3dMode0Desc"),
                WiiULoc.T("Depth3dMode1Desc"),
                WiiULoc.T("Depth3dMode2Desc"),
                WiiULoc.T("Depth3dMode3Desc")
            ],
            Math.Clamp(s.Depth3dMode, 0, 3),
            i =>
            {
                s.Depth3dMode = Math.Clamp(i, 0, 3);
                StormWiiUUiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
            },
            reloadAfter: true));

        var depthStrengthValues = new[] { 25, 50, 75, 100 };
        int curDepthStrengthIdx = Array.IndexOf(depthStrengthValues, s.Depth3dStrength);
        if (curDepthStrengthIdx < 0) curDepthStrengthIdx = 1;
        var depthStrengthRow = CreateCombo(
            WiiULoc.T("Depth3dStrengthLabel"),
            ["25%", "50%", "75%", "100%"],
            curDepthStrengthIdx,
            i =>
            {
                s.Depth3dStrength = depthStrengthValues[Math.Clamp(i, 0, 3)];
                StormWiiUUiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
            });
        depthStrengthRow.IsEnabled = s.Depth3dMode != 0;
        depthStrengthRow.Opacity = s.Depth3dMode != 0 ? 1.0 : 0.48;
        p.Children.Add(depthStrengthRow);

        p.Children.Add(CreateComboWithDesc(
            WiiULoc.T("SetAspectModeLabel"),
            [WiiULoc.T("SetAspectKeep"), WiiULoc.T("SetAspectInt"), WiiULoc.T("SetAspectStretch")],
            [WiiULoc.T("SetAspectKeepDesc"), WiiULoc.T("SetAspectIntDesc"), WiiULoc.T("SetAspectStretchDesc")],
            (int)s.ScaleMode,
            i =>
            {
                s.ScaleMode = (WiiUScaleMode)i;
                StormWiiUUiState.Instance.NotifySkinOrOverlayChanged();
            }));

        p.Children.Add(CreateCheck(WiiULoc.T("SetBoot3dCheck"), s.Show3DBootSplash, v => s.Show3DBootSplash = v));
        p.Children.Add(CreateCheck(WiiULoc.T("SetShowFpsOverlayChk"), s.ShowFpsOverlay, v =>
        {
            s.ShowFpsOverlay = v;
            StormWiiUUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        // Interactive Shader Gallery + Categories + Search + Before/After Live Skia Preview + Apply/Cancel
        p.Children.Add(CreateSectionTitle(WiiULoc.T("ShaderGalleryTitle")));
        var shaderPanel = new StackPanel { Spacing = 8 };
        var shaderAccent = StormThemeBrushes.AccentPrimaryColor;
        StormVideoFilter stagedFilter = s.VideoFilter;
        string stagedCustomShader = activeShaderPath;
        string activeCategory = "all";
        string shaderQuery = string.Empty;

        var previewControl = new StormShaderPreviewControl
        {
            Height = 165,
            HorizontalAlignment = HorizontalAlignment.Stretch
        };
        var previewOverlayGrid = new Grid { Height = 165, HorizontalAlignment = HorizontalAlignment.Stretch };
        previewOverlayGrid.Children.Add(previewControl);
        static Border BuildPreviewTag(string text, HorizontalAlignment align) => new()
        {
            HorizontalAlignment = align,
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(8),
            Padding = new Thickness(7, 3),
            CornerRadius = new CornerRadius(6),
            IsHitTestVisible = false,
            Background = new SolidColorBrush(Color.FromArgb(195, 7, 10, 18)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(90, 255, 255, 255)),
            BorderThickness = new Thickness(1),
            Child = new TextBlock { Text = text, FontSize = 10, FontWeight = FontWeight.Bold, Foreground = Brushes.White }
        };
        previewOverlayGrid.Children.Add(BuildPreviewTag(WiiULoc.T("ShaderPreviewBefore"), HorizontalAlignment.Left));
        previewOverlayGrid.Children.Add(BuildPreviewTag(WiiULoc.T("ShaderPreviewAfter"), HorizontalAlignment.Right));
        var previewBox = new Border
        {
            CornerRadius = new CornerRadius(12),
            ClipToBounds = true,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Background = Brushes.Black,
            Child = previewOverlayGrid
        };

        var activeShaderLabel = new TextBlock { FontSize = 11, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap };
        var applyShaderBtn = new AuroraVolumetricButton { IsHero = true, Height = 32, Padding = new Thickness(14, 0) };
        applyShaderBtn.Content = new TextBlock { Text = WiiULoc.T("ShaderApplyBtn"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        var cancelShaderBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(14, 0) };
        cancelShaderBtn.Content = new TextBlock { Text = WiiULoc.T("ActionCancel"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };

        var catRow = new WrapPanel { Orientation = Orientation.Horizontal };
        var shaderSearchBox = new AuroraSearchBox { PlaceholderText = WiiULoc.T("ShaderSearchHint"), HorizontalAlignment = HorizontalAlignment.Stretch };
        var shaderCardsHost = new StackPanel { Spacing = 4 };
        var shaderScroll = new ScrollViewer { MaxHeight = 160, Content = shaderCardsHost };

        var catalogEntries = new List<(string Id, string Category, string Title, string Desc, StormVideoFilter Filter, string CustomPath)>
        {
            ("nearest", "pixel", WiiULoc.T("FilterNearest"), WiiULoc.T("FilterNearestDesc"), StormVideoFilter.Nearest, string.Empty),
            ("bilinear", "upscale", WiiULoc.T("FilterBilinear"), WiiULoc.T("FilterBilinearDesc"), StormVideoFilter.Bilinear, string.Empty),
            ("lcd_grid", "handheld", WiiULoc.T("FilterLcdGrid"), WiiULoc.T("FilterLcdGridDesc"), StormVideoFilter.LcdGrid, string.Empty),
            ("rgb_subpixel", "handheld", WiiULoc.T("FilterRgbSubpixel"), WiiULoc.T("FilterRgbSubpixelDesc"), StormVideoFilter.RgbSubpixel, string.Empty),
            ("xbrz_lite", "upscale", WiiULoc.T("FilterXbrzLite"), WiiULoc.T("FilterXbrzLiteDesc"), StormVideoFilter.XbrzLite, string.Empty),
            ("crt_scanlines", "crt", WiiULoc.T("FilterCrtScanlines"), WiiULoc.T("FilterCrtScanlinesDesc"), StormVideoFilter.CrtScanlines, string.Empty),
            ("sharp_bilinear", "pixel", WiiULoc.T("FilterSharpBilinear"), WiiULoc.T("FilterSharpBilinearDesc"), StormVideoFilter.SharpBilinear, string.Empty),
            ("fsr1", "upscale", WiiULoc.T("FilterFsr1"), WiiULoc.T("FilterFsr1Desc"), StormVideoFilter.Fsr1, string.Empty),
            ("fsr3", "upscale", WiiULoc.T("FilterFsr3"), WiiULoc.T("FilterFsr3Desc"), StormVideoFilter.Fsr3, string.Empty),
        };
        var seenCatalogIds = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        var seenShaderPaths = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        foreach (var entry in catalogEntries)
        {
            seenCatalogIds.Add(entry.Id);
        }
        foreach (var shPath in RetroArchSkslShaderEngine.DiscoverAllShaders())
        {
            string normPath = RetroArchSkslShaderEngine.NormalizeShaderPath(shPath);
            if (string.IsNullOrEmpty(normPath) || !seenShaderPaths.Add(normPath)) continue;
            string entryId = "custom:" + normPath;
            if (!seenCatalogIds.Add(entryId)) continue;
            catalogEntries.Add((
                entryId,
                "custom",
                Path.GetFileNameWithoutExtension(shPath),
                Path.GetFileName(shPath),
                StormVideoFilter.Nearest,
                shPath));
        }

        void RefreshShaderGalleryUi()
        {
            string modeKey = StormShaderPreviewControl.ResolveModeFromPath(stagedCustomShader, stagedFilter.ToString());
            previewControl.SetPreviewState(modeKey, stagedCustomShader, shaderAccent);
            string normStaged = RetroArchSkslShaderEngine.NormalizeShaderPath(stagedCustomShader);
            string normActive = RetroArchSkslShaderEngine.NormalizeShaderPath(activeShaderPath);
            bool hasPending = stagedFilter != s.VideoFilter || !string.Equals(normStaged, normActive, StringComparison.OrdinalIgnoreCase);
            applyShaderBtn.IsEnabled = hasPending;
            applyShaderBtn.Opacity = hasPending ? 1.0 : 0.48;
            cancelShaderBtn.IsEnabled = hasPending;
            cancelShaderBtn.Opacity = hasPending ? 1.0 : 0.48;

            string stagedName = !string.IsNullOrWhiteSpace(stagedCustomShader)
                ? Path.GetFileName(stagedCustomShader)
                : (catalogEntries.FirstOrDefault(e => string.IsNullOrEmpty(e.CustomPath) && e.Filter == stagedFilter).Title ?? stagedFilter.ToString());
            activeShaderLabel.Text = $"{WiiULoc.T("SetVideoFilterLabel")} {stagedName}";

            catRow.Children.Clear();
            (string Key, string Label)[] cats =
            [
                ("all", WiiULoc.T("ShaderCatAll")),
                ("handheld", WiiULoc.T("ShaderCatHandheld")),
                ("crt", WiiULoc.T("ShaderCatCrt")),
                ("pixel", WiiULoc.T("ShaderCatPixel")),
                ("upscale", WiiULoc.T("ShaderCatUpscale")),
                ("custom", WiiULoc.T("ShaderCatCustom")),
            ];
            foreach (var (catKey, catLabel) in cats)
            {
                bool sel = string.Equals(activeCategory, catKey, StringComparison.Ordinal);
                var pill = new Border
                {
                    Margin = new Thickness(0, 0, 6, 6),
                    Padding = new Thickness(10, 4),
                    CornerRadius = new CornerRadius(14),
                    Cursor = new Cursor(StandardCursorType.Hand),
                    Background = sel ? new SolidColorBrush(Color.FromArgb(48, shaderAccent.R, shaderAccent.G, shaderAccent.B)) : StormThemeBrushes.RowSurface,
                    BorderBrush = sel ? new SolidColorBrush(shaderAccent) : StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1),
                    Child = new TextBlock { Text = catLabel, FontSize = 11, FontWeight = sel ? FontWeight.Bold : FontWeight.Medium, Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.SecondaryText }
                };
                pill.PointerPressed += (_, _) => { activeCategory = catKey; RefreshShaderGalleryUi(); };
                catRow.Children.Add(pill);
            }

            shaderCardsHost.Children.Clear();
            string q = shaderQuery.Trim();
            var filteredCatalog = catalogEntries.Where(entry =>
                (activeCategory == "all" || string.Equals(entry.Category, activeCategory, StringComparison.Ordinal)) &&
                (string.IsNullOrEmpty(q) || entry.Title.Contains(q, StringComparison.OrdinalIgnoreCase) || entry.Desc.Contains(q, StringComparison.OrdinalIgnoreCase)))
                .ToList();
            string? selectedEntryId = !string.IsNullOrEmpty(normStaged)
                ? filteredCatalog.FirstOrDefault(e =>
                    !string.IsNullOrWhiteSpace(e.CustomPath) &&
                    string.Equals(RetroArchSkslShaderEngine.NormalizeShaderPath(e.CustomPath), normStaged, StringComparison.OrdinalIgnoreCase)).Id
                : filteredCatalog.FirstOrDefault(e =>
                    string.IsNullOrWhiteSpace(e.CustomPath) && e.Filter == stagedFilter).Id;

            foreach (var entry in filteredCatalog)
            {
                bool selected = string.Equals(entry.Id, selectedEntryId, StringComparison.Ordinal);
                var card = new Border
                {
                    Padding = new Thickness(10, 6),
                    CornerRadius = new CornerRadius(8),
                    Cursor = new Cursor(StandardCursorType.Hand),
                    Background = selected ? new SolidColorBrush(Color.FromArgb(36, shaderAccent.R, shaderAccent.G, shaderAccent.B)) : StormThemeBrushes.RowSurface,
                    BorderBrush = selected ? new SolidColorBrush(shaderAccent) : StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1),
                    Child = new StackPanel
                    {
                        Spacing = 2,
                        Children =
                        {
                            new TextBlock { Text = entry.Title, FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = selected ? new SolidColorBrush(shaderAccent) : StormThemeBrushes.PrimaryText },
                            new TextBlock { Text = entry.Desc, FontSize = 10.5, Foreground = StormThemeBrushes.SecondaryText, TextTrimming = TextTrimming.CharacterEllipsis }
                        }
                    }
                };
                card.PointerPressed += (_, _) =>
                {
                    stagedCustomShader = entry.CustomPath;
                    stagedFilter = entry.Filter;
                    RefreshShaderGalleryUi();
                };
                shaderCardsHost.Children.Add(card);
            }
        }

        applyShaderBtn.Click += (_, _) =>
        {
            if (!applyShaderBtn.IsEnabled) return;
            var filterToApply = stagedFilter;
            if (s.OptimizationProfile == StormOptimizationProfile.Lite && filterToApply == StormVideoFilter.Fsr3)
            {
                filterToApply = StormVideoFilter.Bilinear;
                _fsr3BlockedNotice = true;
            }
            else
            {
                _fsr3BlockedNotice = false;
            }
            s.VideoFilter = filterToApply;
            foreach (var ov in new[] { s.WiiUOverlayProfile, s.WiiUeShopOverlayProfile, s.WiiUHomebrewOverlayProfile })
            {
                ov.LcdFilter = filterToApply;
                ov.RetroArchShaderPath = stagedCustomShader;
            }
            StormWiiUUiState.Instance.NotifySkinOrOverlayChanged();
            CommitSave();
            Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
        };
        cancelShaderBtn.Click += (_, _) =>
        {
            if (!cancelShaderBtn.IsEnabled) return;
            stagedFilter = s.VideoFilter;
            stagedCustomShader = activeShaderPath;
            RefreshShaderGalleryUi();
        };
        shaderSearchBox.TextChanged += (_, _) =>
        {
            shaderQuery = shaderSearchBox.Text ?? string.Empty;
            RefreshShaderGalleryUi();
        };

        var applyRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8 };
        applyRow.Children.Add(applyShaderBtn);
        applyRow.Children.Add(cancelShaderBtn);
        shaderPanel.Children.Add(catRow);
        shaderPanel.Children.Add(shaderSearchBox);
        shaderPanel.Children.Add(shaderScroll);
        shaderPanel.Children.Add(previewBox);
        shaderPanel.Children.Add(activeShaderLabel);
        shaderPanel.Children.Add(applyRow);
        RefreshShaderGalleryUi();
        p.Children.Add(shaderPanel);
    }

    private static string GetActiveRetroArchShaderPath(WiiUAppSettings s)
    {
        if (StormWiiUUiState.Instance.IsEmulationActive)
        {
            return s.GetOverlayProfileForPlatform(StormWiiUUiState.Instance.Emulator.ActivePlatform).RetroArchShaderPath ?? string.Empty;
        }
        foreach (var ov in new[] { s.WiiUOverlayProfile, s.WiiUeShopOverlayProfile, s.WiiUHomebrewOverlayProfile })
        {
            if (!string.IsNullOrWhiteSpace(ov.RetroArchShaderPath)) return ov.RetroArchShaderPath;
        }
        return string.Empty;
    }

    private static string FormatActiveFsrBanner(WiiUAppSettings s)
    {
        string baseText = s.VideoFilter == StormVideoFilter.Fsr3
            ? WiiULoc.T("FsrInterlockActiveFsr3")
            : WiiULoc.T("FsrInterlockActiveFsr1");
        string qualityLabel = WiiULoc.T($"FsrQuality{Math.Clamp(s.FsrQualityMode, 0, 5)}");
        string summary = $"{baseText} | {qualityLabel} | {s.FsrSharpness}%";
        return s.FrameGeneration
            ? $"{summary} + {WiiULoc.T("FsrInterlockFrameGenActive")}"
            : summary;
    }

    private Border BuildVideoInterlockBanner(WiiUAppSettings s, bool isLiteProfile, string activeShaderPath, bool canTuneFsr, out TextBlock? bannerText)
    {
        bannerText = null;
        bool hasCustomShader = !string.IsNullOrWhiteSpace(activeShaderPath);
        Color borderColor;
        Color bgColor;
        IBrush textBrush;
        string message;
        string? actionLabel = null;
        Action? actionCallback = null;

        if (isLiteProfile)
        {
            borderColor = Color.Parse("#F59E0B");
            bgColor = Color.FromArgb(42, 245, 158, 11);
            textBrush = GetWarningTextBrush();
            message = WiiULoc.T("FsrInterlockLiteBanner");
            actionLabel = WiiULoc.T("FsrInterlockSwitchBalancedBtn");
            actionCallback = () =>
            {
                s.OptimizationProfile = StormOptimizationProfile.Balanced;
                s.RewindEnabled = true;
                _fsr3BlockedNotice = false;
                StormWiiUUiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
                Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
            };
        }
        else if (hasCustomShader)
        {
            borderColor = Color.Parse("#F59E0B");
            bgColor = Color.FromArgb(42, 245, 158, 11);
            textBrush = GetWarningTextBrush();
            message = string.Format(WiiULoc.T("FsrInterlockShaderBanner"), Path.GetFileName(activeShaderPath));
            actionLabel = WiiULoc.T("FsrInterlockResetShaderBtn");
            actionCallback = () =>
            {
                if (StormWiiUUiState.Instance.IsEmulationActive)
                {
                    s.GetOverlayProfileForPlatform(StormWiiUUiState.Instance.Emulator.ActivePlatform).RetroArchShaderPath = string.Empty;
                }
                else
                {
                    foreach (var ov in new[] { s.WiiUOverlayProfile, s.WiiUeShopOverlayProfile, s.WiiUHomebrewOverlayProfile })
                        ov.RetroArchShaderPath = string.Empty;
                }
                StormWiiUUiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
                Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
            };
        }
        else if (canTuneFsr)
        {
            borderColor = Color.Parse("#10B981");
            bgColor = Color.FromArgb(40, 16, 185, 129);
            textBrush = GetSuccessTextBrush();
            message = FormatActiveFsrBanner(s);
        }
        else
        {
            return new Border
            {
                Padding = new Thickness(12, 8),
                Margin = new Thickness(0, 2, 0, 4),
                CornerRadius = new CornerRadius(8),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Child = new TextBlock
                {
                    Text = WiiULoc.T("FsrInterlockSelectFsrHint"),
                    FontSize = 11,
                    Foreground = StormThemeBrushes.SecondaryText,
                    TextWrapping = TextWrapping.Wrap
                }
            };
        }

        var rowPanel = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 12 };
        bannerText = new TextBlock
        {
            Text = message,
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = textBrush,
            TextWrapping = TextWrapping.Wrap,
            VerticalAlignment = VerticalAlignment.Center
        };
        rowPanel.Children.Add(bannerText);
        if (!string.IsNullOrEmpty(actionLabel) && actionCallback != null)
        {
            var btn = new AuroraVolumetricButton
            {
                Height = 30,
                Padding = new Thickness(12, 0),
                VerticalAlignment = VerticalAlignment.Center
            };
            btn.Content = new TextBlock
            {
                Text = actionLabel,
                FontSize = 11,
                FontWeight = FontWeight.SemiBold,
                Foreground = StormThemeBrushes.PrimaryText,
                VerticalAlignment = VerticalAlignment.Center
            };
            btn.Click += (_, _) => actionCallback();
            rowPanel.Children.Add(btn);
            Grid.SetColumn(btn, 1);
        }

        return new Border
        {
            Padding = new Thickness(12, 8),
            Margin = new Thickness(0, 2, 0, 4),
            CornerRadius = new CornerRadius(10),
            Background = new SolidColorBrush(bgColor),
            BorderBrush = new SolidColorBrush(borderColor),
            BorderThickness = new Thickness(1),
            Child = rowPanel
        };
    }

    private void BuildCoversBadgesTab(StackPanel p)
    {
        var s = StormWiiUUiState.Instance.Settings;
        var lib = StormWiiUUiState.Instance.Library;
        p.Children.Add(CreateSectionTitle(WiiULoc.T("RomFoldersTitle")));
        p.Children.Add(BuildRomFoldersCard(s));
        p.Children.Add(CreateSectionTitle(WiiULoc.T("SecCoversTitle")));
        p.Children.Add(CreateCheck(WiiULoc.T("OptLibretroCovers"), s.ShowLibretroCovers, v =>
        {
            s.ShowLibretroCovers = v;
            s.AutoFetchCovers = v;
            lib.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);
            if (v) _ = lib.PreloadAllMissingCoversAsync(s);
        }));
        p.Children.Add(CreateCheck(WiiULoc.T("OptRaCovers"), s.ShowRaCovers, v =>
        {
            s.ShowRaCovers = v;
            lib.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);
            if (v) _ = lib.PreloadAllMissingCoversAsync(s);
        }));
        p.Children.Add(CreateCheck(WiiULoc.T("SgwDirectPlayTitle"), s.SgwDirectPlayEnabled, v => { s.SgwDirectPlayEnabled = v; }));
        p.Children.Add(new TextBlock
        {
            Text = WiiULoc.T("SgwDirectPlayDesc"),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 0, 6)
        });

        var covActions = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 6, 0, 4) };
        var fetchBtn = new AuroraVolumetricButton { IsHero = true, Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 10, 4) };
        fetchBtn.Content = new TextBlock { Text = WiiULoc.T("BtnFetchCoversNow"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        fetchBtn.Click += (_, _) =>
        {
            if (!s.ShowLibretroCovers && !s.ShowRaCovers)
            {
                s.ShowLibretroCovers = true;
                s.AutoFetchCovers = true;
            }
            lib.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);
            CommitSave();
            _ = lib.PreloadAllMissingCoversAsync(s);
            StormWiiUUiState.Instance.NotifyStatus(WiiULoc.T("SetDownloadingCovers"));
            LoadTab(_activeTabIndex);
        };
        covActions.Children.Add(fetchBtn);

        var clearBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 0, 4) };
        clearBtn.Content = new TextBlock { Text = WiiULoc.T("BtnClearCoverCache"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        clearBtn.Click += (_, _) =>
        {
            int removed = lib.ClearCoverCache();
            StormWiiUUiState.Instance.NotifyStatus(WiiULoc.Format("SetCoverCacheClearedFmt", removed));
            CommitSave();
        };
        covActions.Children.Add(clearBtn);
        p.Children.Add(covActions);

        p.Children.Add(CreateSectionTitle(WiiULoc.T("SecBadgesTitle")));
        p.Children.Add(CreateCheck(WiiULoc.T("OptPlatformBadge"), s.ShowPlatformBadge, v => s.ShowPlatformBadge = v));
        p.Children.Add(CreateCheck(WiiULoc.T("OptRegionBadge"), s.ShowRegionBadge, v => s.ShowRegionBadge = v));
        p.Children.Add(CreateCheck(WiiULoc.T("OptHardwareBadges"), s.ShowHardwareBadges, v => s.ShowHardwareBadges = v));
        p.Children.Add(CreateCheck(WiiULoc.T("OptRaBadge"), s.ShowRaBadge, v => s.ShowRaBadge = v));
    }

    private void BuildMultiplayerTab(StackPanel p)
    {
        var s = StormWiiUUiState.Instance.Settings;
        var emu = StormWiiUUiState.Instance.Emulator;

        p.Children.Add(CreateSectionTitle(WiiULoc.T("MpSectionTitle")));
        p.Children.Add(new TextBlock
        {
            Text = WiiULoc.T("MpUiBannerDesc"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });

        p.Children.Add(CreateSectionTitle(WiiULoc.T("DisplayModeLabel")));
        p.Children.Add(CreateCombo(WiiULoc.T("DisplayModeLabel"),
        [
            WiiULoc.T("DisplayModeToggle"),
            "GamePad (DRC) Only",
            WiiULoc.T("DisplayModePip"),
            WiiULoc.T("DisplayModeSplit"),
            WiiULoc.T("DisplayModeTwoWindow")
        ], Math.Clamp((int)s.DisplayMode, 0, 4), i => { s.DisplayMode = (StormWiiUDisplayMode)i; emu.ApplySettings(s); }));
        var swapBtn = new AuroraVolumetricButton { IsHero = true, Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 6, 8, 6), HorizontalAlignment = HorizontalAlignment.Left };
        swapBtn.Content = new TextBlock { Text = WiiULoc.T("SwapTvDrcBtn"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        swapBtn.Click += (_, _) => { emu.SetDrcSwap(!emu.IsDrcSwappedOnTv); _mpFeedback = WiiULoc.T("SwapTvDrcBtn"); LoadTab(_activeTabIndex); };
        p.Children.Add(swapBtn);

        if (!string.IsNullOrWhiteSpace(_mpFeedback))
        {
            p.Children.Add(new TextBlock { Text = _mpFeedback, FontSize = 11.5, Foreground = StormThemeBrushes.AccentSecondary, TextWrapping = TextWrapping.Wrap });
        }
    }

    private void BuildAudioTab(StackPanel p)
    {
        var s = StormWiiUUiState.Instance.Settings;
        p.Children.Add(CreateSectionTitle(WiiULoc.T("AudSecDsp")));
        p.Children.Add(CreateCombo(WiiULoc.T("AudHpLabel"), [WiiULoc.T("AudHpOff"), WiiULoc.T("AudHpAcc"), WiiULoc.T("AudHpDc")], (int)s.AudioHighpassMode, i => s.AudioHighpassMode = (StormAudioHighpassMode)i));
        p.Children.Add(CreateCombo(WiiULoc.T("AudInterpLabel"), [WiiULoc.T("AudInterpNear"), WiiULoc.T("AudInterpLin"), WiiULoc.T("AudInterpHerm")], (int)s.AudioInterpMode, i => s.AudioInterpMode = (StormAudioInterpMode)i));
        p.Children.Add(CreateCheck(WiiULoc.T("AudDrcLabel"), s.DynamicRateControl, v => s.DynamicRateControl = v));
        p.Children.Add(CreateCheck(WiiULoc.T("AudMuteLabel"), s.AudioMuted, v => s.AudioMuted = v));
        p.Children.Add(CreateCheck(WiiULoc.T("AudMuteFfLabel"), s.MuteAudioOnFastForward, v => s.MuteAudioOnFastForward = v));
        p.Children.Add(CreateSlider(WiiULoc.T("AudMasterVolLabel"), 0.0, 2.0, s.MasterVolume, "x", v => s.MasterVolume = (float)v));

        string[] chLabels = [WiiULoc.T("AudCh1"), WiiULoc.T("AudCh2"), WiiULoc.T("AudCh3"), WiiULoc.T("AudCh4"), WiiULoc.T("AudCh5"), WiiULoc.T("AudCh6")];
        for (int i = 0; i < 6; i++)
        {
            int idx = i;
            p.Children.Add(CreateSlider(chLabels[idx], 0.0, 1.5, s.ChannelVolumes[idx], "x", v => s.ChannelVolumes[idx] = (float)v));
        }

                string panoTitle = WiiULoc.T("AudStereoPanoramaTitle");
        var panoLabel = new TextBlock
        {
            Text = s.AudioStereoPanorama <= 0
                ? $"{panoTitle}: {WiiULoc.T("CommonOffState")}"
                : $"{panoTitle}: {s.AudioStereoPanorama}/12",
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
        };
        var panoSlider = new Slider
        {
            Minimum = 0,
            Maximum = 12,
            TickFrequency = 1,
            IsSnapToTickEnabled = true,
            Value = Math.Clamp(s.AudioStereoPanorama, 0, 12),
        };
        panoSlider.PropertyChanged += (_, ch) =>
        {
            if (ch.Property == RangeBase.ValueProperty)
            {
                int lvl = Math.Clamp((int)Math.Round(panoSlider.Value), 0, 12);
                s.AudioStereoPanorama = lvl;
                panoLabel.Text = lvl <= 0
                    ? $"{panoTitle}: {WiiULoc.T("CommonOffState")}"
                    : $"{panoTitle}: {lvl}/12";
                ScheduleDebouncedSave();
            }
        };
        var panoCard = new Border
        {
            Padding = new Thickness(12, 10),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Child = new StackPanel { Spacing = 6, Children = { panoLabel, panoSlider } },
        };
        p.Children.Add(panoCard);
        p.Children.Add(CreateCheck(WiiULoc.T("AudUiSoundsLabel"), s.UiTactileAudioEnabled, v =>
        {
            s.UiTactileAudioEnabled = v;
            AuroraTactileFeedbackService.Instance.Enabled = v;
        }));
    }

    private void BuildSkinsSummaryTab(StackPanel p)
    {
        var s = StormWiiUUiState.Instance.Settings;
        p.Children.Add(CreateSectionTitle(WiiULoc.T("SetSecSkins")));
        p.Children.Add(CreateCheck(WiiULoc.T("SetSkinEnable3d"), s.ConsoleSkinEnabled, v => { s.ConsoleSkinEnabled = v; if (v) { s.GetOverlayProfileForPlatform(StormPlatform.None).BezelTheme = SystemBezelTheme.None; } StormWiiUUiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateCombo("Wii U Console Skin:", Enum.GetNames<WiiUConsoleSkin>().Select(n => n == "None" ? WiiULoc.T("SkinNoneLabel") : n).ToArray(), (int)s.WiiUConsoleSkin, i => { s.WiiUConsoleSkin = (WiiUConsoleSkin)i; if (i != 0) s.ConsoleSkinEnabled = true; StormWiiUUiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateCombo("Nintendo Wii U (Shop) Skin:", Enum.GetNames<WiiUeShopConsoleSkin>().Select(n => n == "None" ? WiiULoc.T("SkinNoneLabel") : n).ToArray(), (int)s.WiiUeShopConsoleSkin, i => { s.WiiUeShopConsoleSkin = (WiiUeShopConsoleSkin)i; if (i != 0) s.ConsoleSkinEnabled = true; StormWiiUUiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateCombo("Nintendo Wii U (Homebrew) Skin:", Enum.GetNames<WiiUHomebrewConsoleSkin>().Select(n => n == "None" ? WiiULoc.T("SkinNoneLabel") : n).ToArray(), (int)s.WiiUHomebrewConsoleSkin, i => { s.WiiUHomebrewConsoleSkin = (WiiUHomebrewConsoleSkin)i; if (i != 0) s.ConsoleSkinEnabled = true; StormWiiUUiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateCheck(WiiULoc.T("SetSkinDimLabel"), s.SkinNightDimming, v => { s.SkinNightDimming = v; StormWiiUUiState.Instance.NotifySkinOrOverlayChanged(); }));

        p.Children.Add(CreateSectionTitle(WiiULoc.T("BezelSectionTitle")));
        string[] bezelNames =
        [
            WiiULoc.T("BezelStyleNone"),
            WiiULoc.T("BezelStyleHardwareArt"),
            WiiULoc.T("BezelStyleCartridge"),
            WiiULoc.T("BezelStyleSuperBorder"),
            WiiULoc.T("BezelStyleCyberArcade"),
            WiiULoc.T("BezelStyleMuseumDark"),
            WiiULoc.T("BezelStyleRetroMagazine"),
            WiiULoc.T("BezelStyleCustom")
        ];
        var activeProf = s.GetOverlayProfileForPlatform(StormWiiUUiState.Instance.Emulator.ActivePlatform == StormPlatform.None ? StormPlatform.WiiU : StormWiiUUiState.Instance.Emulator.ActivePlatform);
        p.Children.Add(CreateCombo(WiiULoc.T("BezelThemeLabel"), bezelNames, (int)activeProf.BezelTheme, i =>
        {
            var theme = (SystemBezelTheme)i;
            if (theme != SystemBezelTheme.None) { s.ConsoleSkinEnabled = false; }
            foreach (var plat in new[] { StormPlatform.WiiU, StormPlatform.WiiUeShop, StormPlatform.WiiUHomebrew })
            {
                s.GetOverlayProfileForPlatform(plat).BezelTheme = theme;
            }
            StormWiiUUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        var openStudioBtn = new AuroraVolumetricButton { IsHero = true, Height = 38, Padding = new Thickness(18, 0), HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 6, 0, 0) };
        openStudioBtn.Content = new TextBlock { Text = WiiULoc.T("SetOpenStudioBtn"), FontSize = 12, FontWeight = FontWeight.Bold, Foreground = Brushes.White, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        openStudioBtn.Click += (_, _) => StormWiiUUiState.Instance.SetNavSection(NavSectionKind.SkinsAndOverlays);
        p.Children.Add(openStudioBtn);
    }

    private void BuildInputTab(StackPanel p)
    {
        var s = StormWiiUUiState.Instance.Settings;
        float[] rwSpeeds = [0.5f, 0.75f, 1.0f, 1.5f, 2.0f, 3.0f, 4.0f];
        string[] rwLabels = ["0.5x", "0.75x", "1x", "1.5x", "2x", "3x", "4x"];
        int curRwIdx = Array.FindIndex(rwSpeeds, x => Math.Abs(x - s.RewindSpeed) < 0.12f);
        p.Children.Add(CreateCombo(WiiULoc.T("SetRewindSpeedLabel"), rwLabels, curRwIdx >= 0 ? curRwIdx : 2, i => s.RewindSpeed = rwSpeeds[i]));
        p.Children.Add(CreateSlider(WiiULoc.T("SetFastForwardLabel"), 1, 8, s.FastForwardMultiplier, "x", v => s.FastForwardMultiplier = (float)v));
        p.Children.Add(CreateCombo(WiiULoc.T("SetFfModeLabel"), [WiiULoc.T("FfModeToggle"), WiiULoc.T("FfModeHold")], string.Equals(s.FastForwardMode, "hold", StringComparison.OrdinalIgnoreCase) ? 1 : 0, i => s.FastForwardMode = i == 1 ? "hold" : "toggle"));
        p.Children.Add(CreateSectionTitle(WiiULoc.T("SetSecKeyboard")));

        var grid = new UniformGrid { Columns = _isWideInputCols ? 2 : 1 };
        _inputBindingsGrid = grid;
        (string Key, string Label)[] bindings =
        [
            ("Up", WiiULoc.T("KeyUpLabel")),
            ("Down", WiiULoc.T("KeyDownLabel")),
            ("Left", WiiULoc.T("KeyLeftLabel")),
            ("Right", WiiULoc.T("KeyRightLabel")),
            ("A", WiiULoc.T("KeyALabel")),
            ("B", WiiULoc.T("KeyBLabel")),
            ("X", "X"),
            ("Y", "Y"),
            ("L", "L"),
            ("R", "R"),
            ("ZL", "ZL"),
            ("ZR", "ZR"),
            ("Plus", "+ (Start)"),
            ("Minus", "- (Select)"),
            ("DrcSwap", WiiULoc.T("SwapTvDrcBtn")),
            ("OpenMenu", WiiULoc.T("KeyOpenMenu")),
            ("FastForward", WiiULoc.T("KeyFfLabel")),
            ("HoldFastForward", WiiULoc.T("KeyHoldFastForward")),
            ("ToggleTouchControls", WiiULoc.T("KeyToggleTouch")),
            ("LockScreenView", WiiULoc.T("KeyLockScreenView")),
            ("Rewind", WiiULoc.T("KeyRewindLabel")),
            ("QuickSave", WiiULoc.T("MenuQuickSave")),
            ("QuickLoad", WiiULoc.T("MenuQuickLoad"))
        ];

        foreach (var b in bindings)
        {
            string currentKey = s.KeyBindings.TryGetValue(b.Key, out string? k) ? k : "-";
            bool listening = _listeningActionKey == b.Key && _listeningPlayer == 1;

            var row = new Border
            {
                Margin = new Thickness(0, 3, 8, 3),
                Padding = new Thickness(10, 6),
                CornerRadius = new CornerRadius(10),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = listening ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
            rg.Children.Add(new TextBlock
            {
                Text = b.Label,
                FontSize = 11.5,
                Foreground = StormThemeBrushes.BodyText,
                VerticalAlignment = VerticalAlignment.Center,
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(0, 0, 8, 0)
            });

            var keyCap = Create3DPhysicalKeyBadge(listening ? WiiULoc.T("SetPressKeyWait") : currentKey, listening);
            rg.Children.Add(keyCap);
            Grid.SetColumn(keyCap, 1);

            row.Child = rg;
            row.PointerPressed += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                _listeningPlayer = 1;
                _listeningActionKey = b.Key;
                Focus();
                ReloadActiveTabPreservingScroll();
            };
            grid.Children.Add(row);
        }
        p.Children.Add(grid);

        p.Children.Add(CreateSectionTitle(WiiULoc.T("SetP2BindingsHeader")));
        var gridP2 = new UniformGrid { Columns = _isWideInputCols ? 2 : 1 };
        (string Key, string Label)[] p2Bindings =
        [
            ("Up", WiiULoc.T("KeyUpLabel")),
            ("Down", WiiULoc.T("KeyDownLabel")),
            ("Left", WiiULoc.T("KeyLeftLabel")),
            ("Right", WiiULoc.T("KeyRightLabel")),
            ("A", WiiULoc.T("KeyALabel")),
            ("B", WiiULoc.T("KeyBLabel")),
            ("X", "X"),
            ("Y", "Y"),
            ("L", "L"),
            ("R", "R"),
            ("ZL", "ZL"),
            ("ZR", "ZR"),
            ("Plus", "+ (Start)"),
            ("Minus", "- (Select)")
        ];
        foreach (var b in p2Bindings)
        {
            string currentKey = s.KeyBindingsP2 != null && s.KeyBindingsP2.TryGetValue(b.Key, out string? k) ? k : "-";
            bool listening = _listeningActionKey == b.Key && _listeningPlayer == 2;

            var row = new Border
            {
                Margin = new Thickness(0, 3, 8, 3),
                Padding = new Thickness(10, 6),
                CornerRadius = new CornerRadius(10),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = listening ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
            rg.Children.Add(new TextBlock
            {
                Text = b.Label,
                FontSize = 11.5,
                Foreground = StormThemeBrushes.BodyText,
                VerticalAlignment = VerticalAlignment.Center,
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(0, 0, 8, 0)
            });

            var keyCap = Create3DPhysicalKeyBadge(listening ? WiiULoc.T("SetPressKeyWait") : currentKey, listening);
            rg.Children.Add(keyCap);
            Grid.SetColumn(keyCap, 1);

            row.Child = rg;
            row.PointerPressed += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                _listeningPlayer = 2;
                _listeningActionKey = b.Key;
                Focus();
                ReloadActiveTabPreservingScroll();
            };
            gridP2.Children.Add(row);
        }
        p.Children.Add(gridP2);

        var resetKeysBtn = new AuroraVolumetricButton { Height = 32, Width = 240, HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 6, 0, 4) };
        resetKeysBtn.Content = new TextBlock { Text = WiiULoc.T("SetResetKeysDefaultBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        resetKeysBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            var defaults = new WiiUAppSettings().KeyBindings;
            s.KeyBindings.Clear();
            foreach (var kv in defaults) s.KeyBindings[kv.Key] = kv.Value;
            _listeningActionKey = null;
            CommitSave(showBanner: true);
            ReloadActiveTabPreservingScroll();
        };
        p.Children.Add(resetKeysBtn);

        p.Children.Add(CreateSectionTitle(WiiULoc.T("SetSecXinput")));
        p.Children.Add(new TextBlock
        {
            Text = $"{WiiULoc.T("SetXinputStatusLabel")} {(StormWiiUUiState.Instance.Emulator.Gamepad.IsSupported ? WiiULoc.T("SetXinputActive") : WiiULoc.T("SetXinputUnavail"))}",
            FontSize = 11.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        p.Children.Add(CreateCheck(WiiULoc.T("SetSwapP1P2Gamepad"), s.SwapP1P2Gamepad, v => { s.SwapP1P2Gamepad = v; StormWiiUUiState.Instance.Emulator.ApplySettings(s); }));
        p.Children.Add(CreateCheck(WiiULoc.T("SetXinputXyTurbo"), s.XInputXYAsTurbo, v => { s.XInputXYAsTurbo = v; StormWiiUUiState.Instance.Emulator.ApplySettings(s); }));
        p.Children.Add(CreateSlider(WiiULoc.T("SetTurboRateLabel"), 5, 30, s.TurboRateHz, "Hz", v => { s.TurboRateHz = (int)Math.Round(v); StormWiiUUiState.Instance.Emulator.ApplySettings(s); }));

        p.Children.Add(CreateSectionTitle(WiiULoc.T("SetXinputHotkeysHeader")));
        string[] xTokenChoices = ["None", "Back", "Start", "LS", "RS", "LB", "RB", "LT", "RT", "Back+Start", "Back+A", "Back+B", "Back+X", "Back+Y", "Back+LB", "Back+RB", "Back+LT", "Back+RT", "Back+Left", "Back+Right", "Back+Up", "Back+Down", "LB+RB", "RStickLeft", "RStickRight", "RStickUp", "RStickDown"];
        (string Action, string Label)[] xHotkeys =
        [
            ("Pause", WiiULoc.T("KeyOpenMenu")),
            ("FastForward", WiiULoc.T("KeyFfLabel")),
            ("SlowMotion", WiiULoc.T("HudSlowMotionOn")),
            ("FrameAdvance", WiiULoc.T("HudFrameAdvance")),
            ("QuickSave", WiiULoc.T("MenuQuickSave")),
            ("QuickLoad", WiiULoc.T("MenuQuickLoad")),
            ("SaveSlotPrev", WiiULoc.T("PauseTabSlots") + " -"),
            ("SaveSlotNext", WiiULoc.T("PauseTabSlots") + " +"),
            ("Screenshot", WiiULoc.T("HudScreenshotBtn")),
            ("MuteAudio", WiiULoc.T("HudAudioMuted")),
            ("DrcSwap", WiiULoc.T("SwapTvDrcBtn")),
        ];
        s.XInputHotkeyBindings ??= new Dictionary<string, string>();
        foreach (var hk in xHotkeys)
        {
            string curTok = s.XInputHotkeyBindings.TryGetValue(hk.Action, out var tv) ? tv : "None";
            int tokIdx = Array.FindIndex(xTokenChoices, x => string.Equals(x, curTok, StringComparison.OrdinalIgnoreCase));
            p.Children.Add(CreateCombo(hk.Label, xTokenChoices, tokIdx >= 0 ? tokIdx : 0, i =>
            {
                s.XInputHotkeyBindings[hk.Action] = xTokenChoices[i];
                StormWiiUUiState.Instance.Emulator.ApplySettings(s);
            }));
        }

        p.Children.Add(CreateSectionTitle(WiiULoc.T("SetRightStickSection")));
        string[] rsActionKeys = ["None", "Rewind", "FastForward", "QuickSave", "QuickLoad", "TurboA", "TurboB", "A", "B", "X", "Y"];
        string[] rsActionLabels =
        [
            WiiULoc.T("RsActNone"),
            WiiULoc.T("KeyRewindLabel"),
            WiiULoc.T("KeyFfLabel"),
            WiiULoc.T("MenuQuickSave"),
            WiiULoc.T("MenuQuickLoad"),
            WiiULoc.T("KeyTurboALabel"),
            WiiULoc.T("KeyTurboBLabel"),
            WiiULoc.T("KeyALabel"),
            WiiULoc.T("KeyBLabel"),
            "X",
            "Y"
        ];
        p.Children.Add(CreateCombo(WiiULoc.T("SetRsLeft"), rsActionLabels, Math.Max(0, Array.IndexOf(rsActionKeys, s.RightStickLeftAction)), i => { s.RightStickLeftAction = rsActionKeys[i]; StormWiiUUiState.Instance.Emulator.ApplySettings(s); }));
        p.Children.Add(CreateCombo(WiiULoc.T("SetRsRight"), rsActionLabels, Math.Max(0, Array.IndexOf(rsActionKeys, s.RightStickRightAction)), i => { s.RightStickRightAction = rsActionKeys[i]; StormWiiUUiState.Instance.Emulator.ApplySettings(s); }));
        p.Children.Add(CreateCombo(WiiULoc.T("SetRsUp"), rsActionLabels, Math.Max(0, Array.IndexOf(rsActionKeys, s.RightStickUpAction)), i => { s.RightStickUpAction = rsActionKeys[i]; StormWiiUUiState.Instance.Emulator.ApplySettings(s); }));
        p.Children.Add(CreateCombo(WiiULoc.T("SetRsDown"), rsActionLabels, Math.Max(0, Array.IndexOf(rsActionKeys, s.RightStickDownAction)), i => { s.RightStickDownAction = rsActionKeys[i]; StormWiiUUiState.Instance.Emulator.ApplySettings(s); }));
    }

    private static Border Create3DPhysicalKeyBadge(string keyName, bool highlighted)
    {
        var accent = StormThemeBrushes.AccentPrimaryColor;
        bool isDark = StormThemeBrushes.IsDark;

        Color topColor = highlighted
            ? accent
            : (isDark ? Color.Parse("#334155") : Color.Parse("#F8FAFC"));
        Color bottomColor = highlighted
            ? Color.FromArgb(200, accent.R, accent.G, accent.B)
            : (isDark ? Color.Parse("#1E293B") : Color.Parse("#E2E8F0"));
        IBrush borderBrush = highlighted
            ? new SolidColorBrush(Colors.White)
            : (isDark
                ? new SolidColorBrush(Color.FromArgb(140, 255, 255, 255))
                : new SolidColorBrush(Color.Parse("#94A3B8")));
        IBrush textBrush = (highlighted || isDark)
            ? Brushes.White
            : new SolidColorBrush(Color.Parse("#0F172A"));
        Color shadowColor = isDark
            ? Color.FromArgb(120, 0, 0, 0)
            : Color.FromArgb(45, 15, 23, 42);

        return new Border
        {
            MinWidth = 68,
            Height = 28,
            Padding = new Thickness(10, 2),
            CornerRadius = new CornerRadius(7),
            Background = new LinearGradientBrush
            {
                StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
                EndPoint = new RelativePoint(0, 1, RelativeUnit.Relative),
                GradientStops =
                {
                    new GradientStop(topColor, 0.0),
                    new GradientStop(bottomColor, 1.0)
                }
            },
            BorderBrush = borderBrush,
            BorderThickness = new Thickness(1, 1, 1, 3),
            BoxShadow = new BoxShadows(new BoxShadow { OffsetX = 0, OffsetY = 2, Blur = 5, Color = shadowColor }),
            Child = new TextBlock
            {
                Text = keyName,
                FontSize = 11,
                FontWeight = FontWeight.Bold,
                FontFamily = new FontFamily("Consolas, Cascadia Mono, monospace"),
                Foreground = textBrush,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            }
        };
    }

    private void OnKeyCaptureKeyDown(object? sender, KeyEventArgs e)
    {
        if (string.IsNullOrWhiteSpace(_listeningActionKey)) return;
        if (e.Key != Key.Escape)
        {
            if (_listeningPlayer == 2)
            {
                StormWiiUUiState.Instance.Settings.KeyBindingsP2 ??= new Dictionary<string, string>();
                StormWiiUUiState.Instance.Settings.KeyBindingsP2[_listeningActionKey] = e.Key.ToString();
            }
            else
            {
                StormWiiUUiState.Instance.Settings.KeyBindings[_listeningActionKey] = e.Key.ToString();
            }
            CommitSave();
        }
        _listeningActionKey = null;
        e.Handled = true;
        LoadTab(_activeTabIndex, preserveScroll: true);
    }

    private void BuildRaTab(StackPanel p)
    {
        var s = StormWiiUUiState.Instance.Settings;
        var ra = StormWiiUUiState.Instance.RetroAchievements;
        p.Children.Add(CreateSectionTitle(WiiULoc.T("SetSecRaAccount")));

        var statusBanner = new Border
        {
            Padding = new Thickness(14, 10),
            CornerRadius = new CornerRadius(10),
            Background = ra.IsLoggedIn
                ? new SolidColorBrush(Color.FromArgb(40, 16, 185, 129))
                : StormThemeBrushes.RowSurface,
            BorderBrush = ra.IsLoggedIn ? new SolidColorBrush(Color.Parse("#10B981")) : StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var statusCol = new StackPanel { Spacing = 4 };
        var statusTitle = new TextBlock
        {
            Text = ra.IsLoggedIn ? WiiULoc.Format("RaUiConnectedFmt", ra.Username) : WiiULoc.T("SetRaNotLinked"),
            FontSize = 13.5,
            FontWeight = FontWeight.Bold,
            Foreground = ra.IsLoggedIn ? GetSuccessTextBrush() : StormThemeBrushes.PrimaryText,
            TextWrapping = TextWrapping.Wrap
        };
        var statusSub = new TextBlock
        {
            Text = ra.IsLoggedIn
                ? $"Hardcore: {ra.Points} {WiiULoc.T("UnitPts")}  |  Casual: {ra.SoftcorePoints} {WiiULoc.T("UnitPts")}{(ra.Rank > 0 ? $"  |  {WiiULoc.T("SetRaRankWord")} #{ra.Rank}" : "")}"
                : WiiULoc.T("SetRaLoginDesc"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        };
        statusCol.Children.Add(statusTitle);
        statusCol.Children.Add(statusSub);
        statusBanner.Child = statusCol;
        p.Children.Add(statusBanner);

        p.Children.Add(CreateTextRow(WiiULoc.T("SetRaUserLabel"), s.RetroAchievementsUsername, t => s.RetroAchievementsUsername = t));

        var passGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,210"), Margin = new Thickness(0, 4) };
        passGrid.Children.Add(new TextBlock
        {
            Text = WiiULoc.T("SetRaPassLabel"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var passBox = new TextBox { PlaceholderText = WiiULoc.T("SetRaPassHint"), PasswordChar = '*', Height = 32, MinWidth = 0 };
        passGrid.Children.Add(passBox);
        Grid.SetColumn(passBox, 1);
        p.Children.Add(passGrid);

        var statusTxt = new TextBlock { Text = ra.LastStatusMessage, FontSize = 11.5, Foreground = StormThemeBrushes.AccentSecondary, TextWrapping = TextWrapping.Wrap };

        var btnRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 10, Margin = new Thickness(0, 4) };

        var loginBtn = new AuroraVolumetricButton { IsHero = true, Height = 34, Padding = new Thickness(16, 0) };
        loginBtn.Content = new TextBlock { Text = WiiULoc.T("SetRaBtnSignIn"), FontSize = 12, FontWeight = FontWeight.Bold, Foreground = Brushes.White, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        loginBtn.Click += async (_, _) =>
        {
            statusTxt.Text = WiiULoc.T("SetRaAuthorizing");
            var res = await ra.LoginAsync(s.RetroAchievementsUsername, passBox.Text ?? string.Empty);
            await Dispatcher.UIThread.InvokeAsync(() =>
            {
                if (res.Success)
                {
                    s.RetroAchievementsUsername = ra.Username;
                    s.RetroAchievementsToken = ra.Token;
                    s.RetroAchievementsPoints = ra.Points;
                    s.RetroAchievementsSoftcorePoints = ra.SoftcorePoints;
                    s.RetroAchievementsRank = ra.Rank;
                    StormWiiUUiState.Instance.Library.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);
                    CommitSave(true);
                    LoadTab(_activeTabIndex);
                }
                else
                {
                    statusTxt.Text = res.Message;
                }
            });
        };
        btnRow.Children.Add(loginBtn);

        if (ra.IsLoggedIn)
        {
            var logoutBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0) };
            logoutBtn.Content = new TextBlock { Text = WiiULoc.T("SetRaBtnSignOut"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = GetDangerTextBrush(), HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
            logoutBtn.Click += (_, _) =>
            {
                ra.Logout();
                s.RetroAchievementsUsername = string.Empty;
                s.RetroAchievementsToken = string.Empty;
                s.RetroAchievementsPoints = 0;
                s.RetroAchievementsSoftcorePoints = 0;
                s.RetroAchievementsRank = 0;
                StormWiiUUiState.Instance.Library.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, string.Empty, string.Empty);
                CommitSave(true);
                LoadTab(_activeTabIndex);
            };
            btnRow.Children.Add(logoutBtn);
        }

        p.Children.Add(btnRow);

        p.Children.Add(statusTxt);

        var hcCheck = new AuroraNeonCheckBox
        {
            Label = WiiULoc.T("SetRaHardcoreLong"),
            IsChecked = s.RetroAchievementsHardcoreMode,
            Margin = new Thickness(0, 2)
        };
        hcCheck.IsCheckedChanged += (_, v) =>
        {
            if (StormWiiUUiState.Instance.IsEmulationActive && v && !StormWiiUUiState.Instance.Emulator.IsHardcoreMode)
            {
                _pendingHardcoreConfirm = true;
                LoadTab(_activeTabIndex);
                return;
            }
            _pendingHardcoreConfirm = false;
            StormWiiUUiState.Instance.SetHardcoreModeFromUi(v);
            LoadTab(_activeTabIndex);
        };
        p.Children.Add(hcCheck);

        if (_pendingHardcoreConfirm && StormWiiUUiState.Instance.IsEmulationActive)
        {
            var confirmCard = new Border
            {
                Padding = new Thickness(12, 9),
                CornerRadius = new CornerRadius(10),
                Background = new SolidColorBrush(Color.FromArgb(45, 245, 158, 11)),
                BorderBrush = new SolidColorBrush(Color.Parse("#F59E0B")),
                BorderThickness = new Thickness(1)
            };
            var cCol = new StackPanel { Spacing = 8 };
            cCol.Children.Add(new TextBlock
            {
                Text = WiiULoc.T("SetRaConfirmTitleMsg"),
                FontSize = 11.5,
                FontWeight = FontWeight.SemiBold,
                Foreground = StormThemeBrushes.PrimaryText,
                TextWrapping = TextWrapping.Wrap
            });
            var cBtns = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8 };
            var okBtn = new AuroraVolumetricButton { IsHero = true, Height = 30, Padding = new Thickness(12, 0) };
            okBtn.Content = new TextBlock { Text = WiiULoc.T("SetBtnConfirmRestart"), FontSize = 11, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
            okBtn.Click += (_, _) =>
            {
                _pendingHardcoreConfirm = false;
                StormWiiUUiState.Instance.SetHardcoreModeFromUi(true);
                LoadTab(_activeTabIndex);
            };
            var cancelBtn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0) };
            cancelBtn.Content = new TextBlock { Text = WiiULoc.T("ActionCancel"), FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
            cancelBtn.Click += (_, _) =>
            {
                _pendingHardcoreConfirm = false;
                LoadTab(_activeTabIndex);
            };
            cBtns.Children.Add(okBtn);
            cBtns.Children.Add(cancelBtn);
            cCol.Children.Add(cBtns);
            confirmCard.Child = cCol;
            p.Children.Add(confirmCard);
        }

        bool isHardcore = s.RetroAchievementsHardcoreMode;
        var rpCheck = CreateCheck(WiiULoc.T("SetRaRichPres"), isHardcore || s.RetroAchievementsRichPresence, v => s.RetroAchievementsRichPresence = v);
        rpCheck.IsEnabled = !isHardcore;
        rpCheck.Opacity = isHardcore ? 0.55 : 1.0;
        p.Children.Add(rpCheck);
        p.Children.Add(CreateCheck(WiiULoc.T("SetRaEnableChk"), s.RetroAchievementsEnabled, v => s.RetroAchievementsEnabled = v));
        p.Children.Add(CreateCheck(WiiULoc.T("SetRaEncoreChk"), s.RetroAchievementsEncoreMode, v => s.RetroAchievementsEncoreMode = v));
        var unoffCheck = CreateCheck(WiiULoc.T("SetRaUnofficialChk"), !isHardcore && s.RetroAchievementsUnofficial, v => s.RetroAchievementsUnofficial = v);
        unoffCheck.IsEnabled = !isHardcore;
        unoffCheck.Opacity = isHardcore ? 0.55 : 1.0;
        p.Children.Add(unoffCheck);
        p.Children.Add(CreateCheck(WiiULoc.T("SetRaNotifPopupsChk"), s.RetroAchievementsNotifications, v => s.RetroAchievementsNotifications = v));
        var lbCheck = CreateCheck(WiiULoc.T("SetRaLbEvalChk"), isHardcore || s.RetroAchievementsLeaderboards, v => s.RetroAchievementsLeaderboards = v);
        lbCheck.IsEnabled = !isHardcore;
        lbCheck.Opacity = isHardcore ? 0.55 : 1.0;
        p.Children.Add(lbCheck);
        p.Children.Add(CreateCheck(WiiULoc.T("SetRaLbPopupsChk"), s.RetroAchievementsShowLeaderboardPopups, v => s.RetroAchievementsShowLeaderboardPopups = v));
        p.Children.Add(CreateCheck(WiiULoc.T("SetRaChallengeIndChk"), s.RetroAchievementsProgressIndicators, v => { s.RetroAchievementsProgressIndicators = v; s.RetroAchievementsChallengeIndicators = v; }));

        var testBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(16, 0), HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 6, 0, 0) };
        testBtn.Content = new TextBlock { Text = WiiULoc.T("RaTestConn"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        testBtn.Click += async (_, _) =>
        {
            statusTxt.Text = WiiULoc.T("RaUiTestingServer");
            var (ok, _, details) = await ra.TestConnectionAsync();
            await Dispatcher.UIThread.InvokeAsync(() => statusTxt.Text = (ok ? "[OK] " : "[FAIL] ") + details);
        };
        p.Children.Add(testBtn);
    }

    private void BuildThemesTab(StackPanel p)
    {
        var s = StormWiiUUiState.Instance.Settings;
        p.Children.Add(CreateSectionTitle(WiiULoc.T("SetSecThemes9")));

        (string Id, string Title, string Sub)[] themes =
        [
            ("MIDNIGHT", "STORM MIDNIGHT", WiiULoc.T("ThemeSubMidnight")),
            ("NIGHT", "STORM NIGHT", WiiULoc.T("ThemeSubNight")),
            ("DARK", "STORM DARK", WiiULoc.T("ThemeSubDark")),
            ("DAY", "STORM DAY", WiiULoc.T("ThemeSubDay")),
            ("FANTASY", "STORM FANTASY", WiiULoc.T("ThemeSubFantasy")),
            ("CYBERPUNK", "STORM CYBERPUNK", WiiULoc.T("ThemeSubCyberpunk")),
            ("WARHAMMER 40K", "STORM WARHAMMER 40K", WiiULoc.T("ThemeSubWh40k")),
            ("ELEMENTAL", "STORM ELEMENTAL", WiiULoc.T("ThemeSubElemental")),
            ("STORM", "STORM AURORA", WiiULoc.T("ThemeSubStorm"))
        ];

        var themesGrid = new UniformGrid { Columns = 3 };
        foreach (var t in themes)
        {
            bool sel = string.Equals(AuroraThemeManager.Instance.CurrentTheme.Id, t.Id, StringComparison.OrdinalIgnoreCase);
            var btn = new Button
            {
                Margin = new Thickness(4),
                Padding = new Thickness(8, 6),
                Background = sel ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,
                BorderBrush = sel ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(8),
                Cursor = new Cursor(StandardCursorType.Hand),
                HorizontalContentAlignment = HorizontalAlignment.Center
            };
            var st = new StackPanel { Spacing = 2, HorizontalAlignment = HorizontalAlignment.Center };
            st.Children.Add(new TextBlock { Text = t.Title, FontSize = 11, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, TextTrimming = TextTrimming.CharacterEllipsis });
            st.Children.Add(new TextBlock { Text = t.Sub, FontSize = 9.5, Foreground = StormThemeBrushes.SecondaryText, HorizontalAlignment = HorizontalAlignment.Center, TextTrimming = TextTrimming.CharacterEllipsis });
            btn.Content = st;
            btn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                s.Theme = t.Id;
                CommitSave();
                AuroraThemeManager.Instance.ApplyTheme(t.Id);
            };
            themesGrid.Children.Add(btn);
        }
        p.Children.Add(themesGrid);

        p.Children.Add(CreateSectionTitle(WiiULoc.T("SetSecAccents13")));
        var accentsWrap = new WrapPanel { Orientation = Orientation.Horizontal };
        foreach (var kind in Enum.GetValues<AuroraAccentKind>())
        {
            var (swatchColor, _) = AuroraThemeManager.ResolveAccentColors(AuroraThemeManager.Instance.CurrentTheme, kind);
            bool activeAccent = AuroraThemeManager.Instance.CurrentAccentOverride == kind;
            var swatchBtn = new Button
            {
                Margin = new Thickness(0, 0, 6, 6),
                Padding = new Thickness(8, 5),
                CornerRadius = new CornerRadius(8),
                Background = activeAccent ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,
                BorderBrush = activeAccent ? new SolidColorBrush(swatchColor) : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
            row.Children.Add(new Border { Width = 12, Height = 12, CornerRadius = new CornerRadius(6), Background = new SolidColorBrush(swatchColor) });
            row.Children.Add(new TextBlock { Text = kind == AuroraAccentKind.DefaultThemeAccent ? WiiULoc.T("SetAccentByTheme") : kind.ToString(), FontSize = 10.5, Foreground = StormThemeBrushes.PrimaryText });
            swatchBtn.Content = row;
            swatchBtn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                s.AccentName = kind.ToString();
                CommitSave();
                AuroraThemeManager.Instance.ApplyTheme(AuroraThemeManager.Instance.CurrentTheme.Id, kind);
            };
            accentsWrap.Children.Add(swatchBtn);
        }
        p.Children.Add(accentsWrap);

        p.Children.Add(CreateSectionTitle(WiiULoc.T("SetSecFonts10")));
        var fontsGrid = new UniformGrid { Columns = 2 };
        foreach (var preset in Enum.GetValues<AuroraTypographyPreset>())
        {
            bool activeFont = AuroraThemeManager.Instance.CurrentTypography == preset;
            var fBtn = new Button
            {
                Margin = new Thickness(3),
                Padding = new Thickness(8, 5),
                CornerRadius = new CornerRadius(6),
                Background = activeFont ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,
                BorderBrush = activeFont ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand),
                HorizontalContentAlignment = HorizontalAlignment.Center,
                Content = new TextBlock { Text = preset.ToString(), FontSize = 11, FontFamily = AuroraThemeManager.ResolveFontFamily(preset), Foreground = StormThemeBrushes.PrimaryText }
            };
            fBtn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                s.TypographyName = preset.ToString();
                CommitSave();
                AuroraThemeManager.Instance.ApplyTheme(AuroraThemeManager.Instance.CurrentTheme.Id, null, preset);
            };
            fontsGrid.Children.Add(fBtn);
        }
        p.Children.Add(fontsGrid);

        p.Children.Add(CreateSectionTitle(WiiULoc.T("SetSecLangUpdater")));
        var langGrid = new UniformGrid { Columns = 4 };
        foreach (var l in WiiULoc.SupportedLanguages)
        {
            bool activeLang = string.Equals(WiiULoc.CurrentLanguage, l.Code, StringComparison.OrdinalIgnoreCase);
            var lBtn = new Button
            {
                Margin = new Thickness(3),
                Padding = new Thickness(6, 5),
                Background = activeLang ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,
                BorderBrush = activeLang ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(6),
                Cursor = new Cursor(StandardCursorType.Hand),
                HorizontalContentAlignment = HorizontalAlignment.Center
            };
            lBtn.Content = new TextBlock
            {
                Text = l.NativeName,
                FontSize = 11,
                FontWeight = activeLang ? FontWeight.Bold : FontWeight.Medium,
                HorizontalAlignment = HorizontalAlignment.Center,
                Foreground = StormThemeBrushes.PrimaryText
            };
            lBtn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                WiiULoc.CurrentLanguage = l.Code;
                s.Language = l.Code;
                CommitSave();
                LoadTab(_activeTabIndex);
            };
            langGrid.Children.Add(lBtn);
        }
        p.Children.Add(langGrid);
        p.Children.Add(CreateSectionTitle(WiiULoc.T("TvCalSectionTitle")));
        string[] tvCardLabels =
        [
            WiiULoc.T("CommonOffState"),
            WiiULoc.T("TvCalWhiteSnow"),
            "UEIT-0167",
            "TIT-0249",
            "SMPTE",
            "Philips PM5544",
            "EBU",
            "Telefunken FuBK",
            "RCA Indian Head",
        ];
        string[] tvCardIds = ["off", "white_snow", "ueit", "tit_0249", "smpte", "pm5544", "ebu", "fubk", "indian_head"];
        int tvIdx = Math.Max(0, Array.IndexOf(tvCardIds, (s.TvCalibrationMode ?? "off").Trim().ToLowerInvariant()));
        p.Children.Add(CreateCombo(
            WiiULoc.T("TvCalPatternLabel"),
            tvCardLabels,
            tvIdx,
            idx =>
            {
                s.TvCalibrationMode = tvCardIds[Math.Clamp(idx, 0, tvCardIds.Length - 1)];
                if (s.TvCalibrationMode == "off") s.TvCalibrationAsBackground = false;
                StormWiiUUiState.Instance.SaveSettings();
                StormWiiUUiState.Instance.NotifyTvCalibrationChanged();
            }));
        p.Children.Add(CreateCheck(
            WiiULoc.T("TvCalUseAsBackground"),
            s.TvCalibrationAsBackground,
            v =>
            {
                if (v && string.Equals(s.TvCalibrationMode, "off", StringComparison.OrdinalIgnoreCase))
                {
                    s.TvCalibrationMode = "white_snow";
                }
                s.TvCalibrationAsBackground = v;
                StormWiiUUiState.Instance.SaveSettings();
                StormWiiUUiState.Instance.NotifyTvCalibrationChanged();
            }));
        var tvPreviewBtn = new AuroraVolumetricButton { Height = 36, Padding = new Thickness(16, 0), HorizontalAlignment = HorizontalAlignment.Left };
        tvPreviewBtn.Content = new TextBlock
        {
            Text = WiiULoc.T("TvCalOpenFullscreen"),
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center,
        };
        tvPreviewBtn.Click += (_, _) => StormWiiUUiState.Instance.RequestTvCalibrationPreview();
        p.Children.Add(tvPreviewBtn);


        var updateCard = new Border
        {
            Padding = new Thickness(14, 12),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var uStack = new StackPanel { Spacing = 8 };
        uStack.Children.Add(new TextBlock
        {
            Text = WiiULoc.Format("SetUpdateMirrorStatusFmt", WiiULoc.AppVersion),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            TextWrapping = TextWrapping.Wrap
        });
        uStack.Children.Add(CreateCheck(WiiULoc.T("SetAutoCheckUpdatesChk"), s.AutoCheckUpdates, v => s.AutoCheckUpdates = v));
        uStack.Children.Add(CreateCombo(
            WiiULoc.T("DefaultUpdateSourceSetting"),
            [WiiULoc.T("UpdateSourceAsk"), "STORM GAMES WORLD", "GitHub"],
            Math.Clamp(s.DefaultUpdateSourceSetting, 0, 2),
            idx => s.DefaultUpdateSourceSetting = Math.Clamp(idx, 0, 2)));
        uStack.Children.Add(CreateCheck(WiiULoc.T("AutoCheckGameUpdatesSetting"), s.AutoCheckGameUpdates, v =>
        {
            s.AutoCheckGameUpdates = v;
            if (v) _ = StormWiiUUiState.Instance.RefreshCatalogAndUpdatesAsync(forceRefresh: false);
        }));
        uStack.Children.Add(CreateCheck(WiiULoc.T("SetCloseToTrayChk"), s.MinimizeToTrayOnClose, v => s.MinimizeToTrayOnClose = v));
        uStack.Children.Add(CreateCheck(WiiULoc.T("SetShowTranslateBtnChk"), s.ShowTranslateButton, v => { s.ShowTranslateButton = v; StormWiiUUiState.Instance.NotifySkinOrOverlayChanged(); }));

        var updBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(16, 0), HorizontalAlignment = HorizontalAlignment.Left };
        var updStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        updStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.UpdateRocket, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        updStack.Children.Add(new TextBlock { Text = WiiULoc.T("SetBtnCheckUpdatesNow"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center });
        updBtn.Content = updStack;
        updBtn.Click += (_, _) => StormWiiUUiState.Instance.RequestUpdateCheck(true);
        uStack.Children.Add(updBtn);
        updateCard.Child = uStack;
        p.Children.Add(updateCard);

        p.Children.Add(CreateSectionTitle(WiiULoc.T("SetSecAboutOpenSource")));
        var aboutCard = new Border
        {
            Padding = new Thickness(14, 10),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var aboutCol = new StackPanel { Spacing = 8 };
        aboutCol.Children.Add(new TextBlock
        {
            Text = WiiULoc.Format("SetAboutMplDescFmt", WiiULoc.AppVersion),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            TextWrapping = TextWrapping.Wrap
        });
        var (aboutVkVer, aboutGlVer) = SkiaLcdViewportControl.ProbeGraphicsApiVersions();
        aboutCol.Children.Add(new TextBlock
        {
            Text = $"{SkiaLcdViewportControl.ActiveRendererInfo} | {string.Format(WiiULoc.T("RendererApiInfoFormat"), aboutVkVer, aboutGlVer)}",
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        var copyDiagBtn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0), HorizontalAlignment = HorizontalAlignment.Left };
        var copyDiagLbl = new TextBlock
        {
            Text = WiiULoc.T("AboutDiagnosticsCopyBtn"),
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        copyDiagBtn.Content = copyDiagLbl;
        copyDiagBtn.Click += async (_, _) =>
        {
            string diag = string.Join("\n",
                $"App: STORM WII U {WiiULoc.AppVersion}",
                $"OS: {Environment.OSVersion}",
                $"CPU Cores: {Environment.ProcessorCount} (64-bit: {Environment.Is64BitOperatingSystem})",
                $"Active Backend: {SkiaLcdViewportControl.ActiveRendererInfo}",
                $"Preferred Renderer: {(s.GraphicsBackend == 1 ? "Vulkan" : "OpenGL")}",
                $"Vulkan: {aboutVkVer} (min 1.1)",
                $"OpenGL: {aboutGlVer} (min 3.0)");
            var clip = TopLevel.GetTopLevel(this)?.Clipboard;
            if (clip != null)
            {
                await clip.SetTextAsync(diag);
                StormWiiUUiState.Instance.NotifyStatus(WiiULoc.T("AboutDiagnosticsCopied"));
            }
        };
        aboutCol.Children.Add(copyDiagBtn);
        var linksWrap = new WrapPanel { Orientation = Orientation.Horizontal };
        linksWrap.Children.Add(CreateExternalLinkBtn($"{WiiULoc.T("PrivacyPolicyLink")} (PRIVACY_POLICY.md)", "https://github.com/ReiKatari/STORM_WII_U/blob/main/PRIVACY_POLICY.md"));
        linksWrap.Children.Add(CreateExternalLinkBtn($"{WiiULoc.T("ThirdPartyLicensesLink")} (THIRD_PARTY_LICENSES.md)", "https://github.com/ReiKatari/STORM_WII_U/blob/main/THIRD_PARTY_LICENSES.md"));
        linksWrap.Children.Add(CreateExternalLinkBtn(WiiULoc.T("SetGithubSourceBtn"), "https://github.com/ReiKatari/STORM_WII_U"));
        linksWrap.Children.Add(CreateExternalLinkBtn("STORM GAMES WORLD", "https://stormgamesworld.ru/programs?repo=STORM_NEW"));
        aboutCol.Children.Add(linksWrap);
        aboutCard.Child = aboutCol;
        p.Children.Add(aboutCard);
    }

    private static AuroraVolumetricButton CreateExternalLinkBtn(string label, string url)
    {
        var btn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0), Margin = new Thickness(0, 0, 8, 6) };
        btn.Content = new TextBlock
        {
            Text = label,
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.Accent,
            VerticalAlignment = VerticalAlignment.Center
        };
        btn.Click += (_, _) =>
        {
            try
            {
                Process.Start(new ProcessStartInfo(url) { UseShellExecute = true });
            }
            catch { }
        };
        return btn;
    }

    private static TextBlock CreateSectionTitle(string title) => new()
    {
        Text = title.ToUpperInvariant(),
        FontSize = 11,
        FontWeight = FontWeight.Bold,
        Foreground = StormThemeBrushes.Accent,
        Margin = new Thickness(0, 6, 0, 2),
        TextWrapping = TextWrapping.Wrap
    };

    private Control CreateCheck(string label, bool initial, Action<bool> onChange, string? tooltip = null)
    {
        var cb = new AuroraNeonCheckBox { Label = label, IsChecked = initial, Margin = new Thickness(0, 2) };
        cb.IsCheckedChanged += (_, chk) =>
        {
            onChange(chk);
            CommitSave();
        };
        return StormTooltipHelper.Apply(cb, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip, revealOnFocus: true);
    }

    private static string FormatSliderLabel(string label, double value, string unit) =>
        unit == "%" ? $"{label} {value:0.##}%" : (string.IsNullOrEmpty(unit) ? $"{label} {value:0.##}" : $"{label} {value:0.##} {unit}");

    private Grid CreateSlider(string label, double min, double max, double initial, string unit, Action<double> onChange, Func<double, double>? quantize = null, string? tooltip = null)
    {
        double initVal = quantize != null ? quantize(initial) : initial;
        var g = new Grid { Margin = new Thickness(0, 4), RowDefinitions = new RowDefinitions("Auto,Auto") };
        var lbl = new TextBlock { Text = FormatSliderLabel(label, initVal, unit), FontSize = 11, Foreground = StormThemeBrushes.BodyText, TextWrapping = TextWrapping.Wrap };
        g.Children.Add(lbl);
        var slider = new AuroraVolumetricSlider { Minimum = min, Maximum = max, Value = Math.Clamp(initVal, min, max), Height = 24 };
        slider.ValueChanged += (_, val) =>
        {
            double qv = quantize != null ? quantize(val) : val;
            lbl.Text = FormatSliderLabel(label, qv, unit);
            onChange(qv);
            ScheduleDebouncedSave();
        };
        StormTooltipHelper.Apply(slider, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip, revealOnFocus: true);
        g.Children.Add(slider);
        Grid.SetRow(slider, 1);
        return StormTooltipHelper.Apply(g, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip);
    }

    private Grid CreateComboWithDesc(string label, string[] options, string[] descriptions, int selectedIndex, Action<int> onSelect, bool reloadAfter = false)
    {
        int clamped = Math.Clamp(selectedIndex, 0, Math.Max(0, options.Length - 1));
        var g = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,Auto"),
            RowDefinitions = new RowDefinitions("Auto,Auto"),
            Margin = new Thickness(0, 4)
        };
        g.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var descText = new TextBlock
        {
            Text = clamped < descriptions.Length ? descriptions[clamped] : string.Empty,
            FontSize = 10.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 2, 12, 2)
        };
        g.Children.Add(descText);
        Grid.SetRow(descText, 1);
        Grid.SetColumnSpan(descText, 2);

        var combo = new ComboBox
        {
            HorizontalAlignment = HorizontalAlignment.Right,
            MinWidth = 200,
            MaxWidth = 260,
            Width = 240,
            ItemsSource = options,
            SelectedIndex = clamped
        };
        string initTip = clamped < descriptions.Length && !string.IsNullOrWhiteSpace(descriptions[clamped]) ? descriptions[clamped] : label;
        StormTooltipHelper.Apply(combo, initTip, revealOnFocus: true);
        combo.SelectionChanged += (_, _) =>
        {
            if (combo.SelectedIndex >= 0)
            {
                int idx = combo.SelectedIndex;
                string nextDesc = idx < descriptions.Length ? descriptions[idx] : string.Empty;
                descText.Text = nextDesc;
                StormTooltipHelper.Apply(combo, !string.IsNullOrWhiteSpace(nextDesc) ? nextDesc : label);
                onSelect(idx);
                CommitSave();
                if (reloadAfter)
                {
                    Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
                }
            }
        };
        g.Children.Add(combo);
        Grid.SetColumn(combo, 1);
        return g;
    }

    private Grid CreateCombo(string label, string[] options, int selectedIndex, Action<int> onSelect, bool reloadAfter = false, string? tooltip = null)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), Margin = new Thickness(0, 4) };
        g.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var combo = new ComboBox
        {
            HorizontalAlignment = HorizontalAlignment.Right,
            MinWidth = 200,
            MaxWidth = 260,
            Width = 240,
            ItemsSource = options,
            SelectedIndex = Math.Clamp(selectedIndex, 0, Math.Max(0, options.Length - 1))
        };
        StormTooltipHelper.Apply(combo, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip, revealOnFocus: true);
        combo.SelectionChanged += (_, _) =>
        {
            if (combo.SelectedIndex >= 0)
            {
                onSelect(combo.SelectedIndex);
                CommitSave();
                if (reloadAfter)
                {
                    Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
                }
            }
        };
        g.Children.Add(combo);
        Grid.SetColumn(combo, 1);
        return StormTooltipHelper.Apply(g, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip);
    }

    private Grid CreateTextRow(string label, string initial, Action<string> onChange, string? tooltip = null)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), Margin = new Thickness(0, 4) };
        g.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var tb = new TextBox { Text = initial, HorizontalAlignment = HorizontalAlignment.Right, MinWidth = 200, MaxWidth = 260, Width = 240, Height = 30 };
        StormTooltipHelper.Apply(tb, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip, revealOnFocus: true);
        tb.TextChanged += (_, _) =>
        {
            onChange(tb.Text ?? string.Empty);
            ScheduleDebouncedSave();
        };
        g.Children.Add(tb);
        Grid.SetColumn(tb, 1);
        return g;
    }

    private Grid CreatePathRow(string label, string initial, string[] patterns, Action<string> onTextChange, Action<string> onPicked, string? tooltip = null)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,210,Auto"), Margin = new Thickness(0, 4) };
        g.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var tb = new TextBox { Text = initial, Height = 30, MinWidth = 0 };
        StormTooltipHelper.Apply(tb, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip, revealOnFocus: true);
        tb.TextChanged += (_, _) => onTextChange(tb.Text ?? string.Empty);
        g.Children.Add(tb);
        Grid.SetColumn(tb, 1);
        var btn = new Button
        {
            Content = "...",
            Foreground = StormThemeBrushes.PrimaryText,
            Width = 34,
            Height = 30,
            Margin = new Thickness(6, 0, 0, 0),
            Cursor = new Cursor(StandardCursorType.Hand),
            HorizontalContentAlignment = HorizontalAlignment.Center,
            VerticalContentAlignment = VerticalAlignment.Center
        };
        StormTooltipHelper.Apply(btn, label, revealOnFocus: true);
        btn.Click += async (_, _) =>
        {
            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider == null) return;
            var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
            {
                Title = label,
                AllowMultiple = false,
                FileTypeFilter = [new FilePickerFileType(label) { Patterns = patterns }, FilePickerFileTypes.All]
            });
            string? path = files.Count > 0 ? files[0].TryGetLocalPath() : null;
            if (!string.IsNullOrWhiteSpace(path))
            {
                tb.Text = path;
                onPicked(path);
            }
        };
        g.Children.Add(btn);
        Grid.SetColumn(btn, 2);
        return g;
    }
}
