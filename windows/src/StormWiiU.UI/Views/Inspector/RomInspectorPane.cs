// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform.Storage;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormWiiU.Core.Configuration;
using StormWiiU.Core.Library;
using StormWiiU.Core.Localization;
using StormWiiU.Core.Native;
using StormWiiU.Core.Paths;
using StormWiiU.UI.Common;
using StormWiiU.UI.Views.Bento;

namespace StormWiiU.UI.Views.Inspector;

public class RomInspectorPane : Border
{
    private readonly Image _coverImage;
    private readonly Border _coverFrame;
    private readonly TextBlock _headerTitle;
    private readonly TextBlock _slotsHeader;
    private readonly TextBlock _profileHeader;
    private readonly TextBlock _titleText;
    private readonly TextBlock _metaText;
    private readonly WrapPanel _badgesRow;
    private readonly TextBlock _skinVal;
    private readonly TextBlock _overlayVal;
    private readonly TextBlock _coreVal;
    private readonly TextBlock _playBtnText;
    private readonly AuroraVolumetricButton _deleteBtn;
    private readonly TextBlock _deleteBtnText;
    private readonly UniformGrid _slotsGrid;
    private readonly AuroraVolumetricButton _sgwUpdateBtn;
    private readonly TextBlock _sgwUpdateBtnText;
    private readonly TextBlock _sgwUpdateHint;
    private readonly List<Border> _dividers = [];
    private readonly List<TextBlock> _metaLabels = [];
    private readonly List<(Button Btn, TextBlock Label)> _tabButtons = [];
    private readonly Action<WiiURomRecord, int>? _onOpenModalTab;
    private WiiURomRecord? _currentRom;

    public RomInspectorPane(Action<WiiURomRecord, int>? onOpenModalTab = null)
    {
        _onOpenModalTab = onOpenModalTab;
        Width = 330;
        HorizontalAlignment = HorizontalAlignment.Right;
        VerticalAlignment = VerticalAlignment.Stretch;
        BorderThickness = new Thickness(1, 0, 0, 0);

        var scroll = new ScrollViewer
        {
            Padding = new Thickness(14, 12, 14, 12),
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled
        };

        var stack = new StackPanel { Spacing = 10 };

        _headerTitle = new TextBlock
        {
            Text = WiiULoc.T("InspectorTitle"),
            FontSize = 10,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            HorizontalAlignment = HorizontalAlignment.Center
        };
        stack.Children.Add(_headerTitle);

        _coverFrame = new Border
        {
            Width = 148,
            Height = 148,
            CornerRadius = new CornerRadius(12),
            Background = StormThemeBrushes.RowSurface,
            BorderThickness = new Thickness(1),
            HorizontalAlignment = HorizontalAlignment.Center,
            ClipToBounds = true,
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        _coverImage = new Image { Stretch = Stretch.Uniform };
        _coverFrame.Child = _coverImage;
        _coverFrame.PointerPressed += (_, _) =>
        {
            if (_currentRom != null) StormWiiUUiState.Instance.RequestCoverViewer(_currentRom);
        };
        ToolTip.SetTip(_coverFrame, WiiULoc.T("HeroViewFullCoverTip"));
        stack.Children.Add(_coverFrame);

        _titleText = new TextBlock
        {
            Text = WiiULoc.T("InspectorSelectGame"),
            FontSize = 14,
            FontWeight = FontWeight.Bold,
            TextAlignment = TextAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            MaxLines = 4
        };
        stack.Children.Add(_titleText);

        _badgesRow = new WrapPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Center };
        stack.Children.Add(_badgesRow);

        _metaText = new TextBlock
        {
            Text = "CRC32: -",
            FontSize = 11,
            HorizontalAlignment = HorizontalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            TextAlignment = TextAlignment.Center
        };
        stack.Children.Add(_metaText);

        var playBtn = new AuroraVolumetricButton { IsHero = true, Height = 42, HorizontalAlignment = HorizontalAlignment.Stretch };
        var playStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        playStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.PlayPrism, Size = 16, VerticalAlignment = VerticalAlignment.Center });
        _playBtnText = new TextBlock { Text = WiiULoc.T("HeroLaunchGame"), FontSize = 13, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        playStack.Children.Add(_playBtnText);
        playBtn.Content = playStack;
        playBtn.Click += async (_, _) =>
        {
            if (_currentRom != null)
            {
                StormWiiUUiState.Instance.StartEmulation(_currentRom);
                return;
            }

            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider != null)
            {
                var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
                {
                    Title = WiiULoc.T("MenuOpenRom"),
                    AllowMultiple = false,
                    FileTypeFilter =
                    [
                        new FilePickerFileType(WiiULoc.T("DialogRomFilterName"))
                        {
                            Patterns = ["*.wud", "*.wux", "*.wua", "*.wuhb", "*.rpx", "*.elf", "*.iso", "*.tmd", "*.zip", "*.7z"]
                        },
                        FilePickerFileTypes.All
                    ]
                });
                string? localPath = files.Count > 0 ? files[0].TryGetLocalPath() : null;
                if (!string.IsNullOrWhiteSpace(localPath) && File.Exists(localPath))
                {
                    StormWiiUUiState.Instance.StartRomFromPath(localPath);
                }
            }
        };
        stack.Children.Add(playBtn);

        _deleteBtn = new AuroraVolumetricButton
        {
            IsVisible = false,
            Height = 32,
            HorizontalAlignment = HorizontalAlignment.Stretch
        };
        _deleteBtnText = new TextBlock
        {
            Text = WiiULoc.T("BtnDeleteGame"),
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = new SolidColorBrush(Color.Parse("#EF4444")),
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };
        _deleteBtn.Content = _deleteBtnText;
        _deleteBtn.Click += (_, _) =>
        {
            if (_currentRom != null && !_currentRom.IsCloudSgw)
                StormWiiUUiState.Instance.RequestDeleteRom(_currentRom);
        };
        stack.Children.Add(_deleteBtn);

        _sgwUpdateBtn = new AuroraVolumetricButton
        {
            IsVisible = false,
            Height = 36,
            HorizontalAlignment = HorizontalAlignment.Stretch
        };
        var updStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        updStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.UpdateRocket, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        _sgwUpdateBtnText = new TextBlock { Text = WiiULoc.T("BtnUpdateFromSgw"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        updStack.Children.Add(_sgwUpdateBtnText);
        _sgwUpdateBtn.Content = updStack;
        _sgwUpdateBtn.Click += async (_, _) => await RunSgwUpdateAsync();
        stack.Children.Add(_sgwUpdateBtn);

        _sgwUpdateHint = new TextBlock
        {
            IsVisible = false,
            FontSize = 10,
            Foreground = new SolidColorBrush(Color.Parse("#10B981")),
            TextWrapping = TextWrapping.Wrap,
            TextAlignment = TextAlignment.Center
        };
        stack.Children.Add(_sgwUpdateHint);

        var div1 = new Border { Height = 1, Background = StormThemeBrushes.SubtleBorder, Margin = new Thickness(0, 2) };
        _dividers.Add(div1);
        stack.Children.Add(div1);

        _slotsHeader = new TextBlock
        {
            Text = WiiULoc.T("InspectorQuickSlots"),
            FontSize = 10,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.SecondaryText
        };
        stack.Children.Add(_slotsHeader);
        _slotsGrid = new UniformGrid { Columns = 2, Rows = 2 };
        stack.Children.Add(_slotsGrid);

        var div2 = new Border { Height = 1, Background = StormThemeBrushes.SubtleBorder, Margin = new Thickness(0, 2) };
        _dividers.Add(div2);
        stack.Children.Add(div2);

        _profileHeader = new TextBlock
        {
            Text = WiiULoc.T("InspectorSystemProfile"),
            FontSize = 10,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.SecondaryText
        };
        stack.Children.Add(_profileHeader);
        stack.Children.Add(CreateMetaRow(WiiULoc.T("InspectorActiveCore"), out _coreVal));
        stack.Children.Add(CreateMetaRow(WiiULoc.T("InspectorSkin"), out _skinVal));
        stack.Children.Add(CreateMetaRow(WiiULoc.T("InspectorOverlay"), out _overlayVal));

        var tabsRow = new UniformGrid { Columns = 3, Margin = new Thickness(0, 6, 0, 0) };
        tabsRow.Children.Add(CreateTabBtn(AuroraIconKind.InfoCrystal, WiiULoc.T("InspectorBtnProps"), 0));
        tabsRow.Children.Add(CreateTabBtn(AuroraIconKind.CheatMatrix, WiiULoc.T("InspectorBtnCheats"), 1));
        tabsRow.Children.Add(CreateTabBtn(AuroraIconKind.TrophyCrown, WiiULoc.T("RomDetailsTabAchievements"), 2));
        stack.Children.Add(tabsRow);

        scroll.Content = stack;
        Child = scroll;

        void OnLanguageChanged(string _) => ApplyLocalization();
        AttachedToVisualTree += (_, _) =>
        {
            WiiULoc.LanguageChanged -= OnLanguageChanged;
            WiiULoc.LanguageChanged += OnLanguageChanged;
            ApplyLocalization();
        };
        DetachedFromVisualTree += (_, _) => WiiULoc.LanguageChanged -= OnLanguageChanged;

        StormWiiUUiState.Instance.RomSelected += UpdatePane;
        StormWiiUUiState.Instance.RomUpdatesChanged += () => Avalonia.Threading.Dispatcher.UIThread.Post(() => UpdatePane(_currentRom));
        StormWiiUUiState.Instance.SettingsSaved += () => Avalonia.Threading.Dispatcher.UIThread.Post(() => UpdatePane(_currentRom));
        StormWiiUUiState.Instance.SkinOrOverlayChanged += () => Avalonia.Threading.Dispatcher.UIThread.Post(() => UpdatePane(_currentRom));
        StormWiiUUiState.Instance.Library.CoverArtUpdated += updated =>
        {
            if (_currentRom != null && string.Equals(updated.FilePath, _currentRom.FilePath, StringComparison.OrdinalIgnoreCase))
            {
                Avalonia.Threading.Dispatcher.UIThread.Post(() => UpdatePane(_currentRom));
            }
        };

        StormThemeBrushes.BindTheme(this, () =>
        {
            Background = StormThemeBrushes.GlassPanel;
            BorderBrush = StormThemeBrushes.SubtleBorder;
            _headerTitle.Foreground = StormThemeBrushes.Accent;
            _slotsHeader.Foreground = StormThemeBrushes.SecondaryText;
            _profileHeader.Foreground = StormThemeBrushes.SecondaryText;
            _coverFrame.Background = StormThemeBrushes.RowSurface;
            _coverFrame.BorderBrush = StormThemeBrushes.StrongBorder;
            _titleText.Foreground = StormThemeBrushes.PrimaryText;
            _metaText.Foreground = StormThemeBrushes.SecondaryText;
            foreach (var d in _dividers) d.Background = StormThemeBrushes.SubtleBorder;
            foreach (var lbl in _metaLabels) lbl.Foreground = StormThemeBrushes.SecondaryText;
            _coreVal.Foreground = StormThemeBrushes.BodyText;
            _skinVal.Foreground = StormThemeBrushes.BodyText;
            _overlayVal.Foreground = StormThemeBrushes.BodyText;
            foreach (var (btn, tb) in _tabButtons)
            {
                btn.Background = StormThemeBrushes.RowSurface;
                btn.BorderBrush = StormThemeBrushes.SubtleBorder;
                tb.Foreground = StormThemeBrushes.BodyText;
            }
            UpdatePane(_currentRom);
        });
        UpdatePane(StormWiiUUiState.Instance.SelectedRom);
    }

    private Button CreateTabBtn(AuroraIconKind icon, string title, int tabIdx)
    {
        var btn = new Button
        {
            Margin = new Thickness(2),
            Padding = new Thickness(4, 6),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(8),
            Cursor = new Cursor(StandardCursorType.Hand),
            HorizontalContentAlignment = HorizontalAlignment.Center
        };
        var s = new StackPanel { Spacing = 3, HorizontalAlignment = HorizontalAlignment.Center };
        s.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 14, HorizontalAlignment = HorizontalAlignment.Center });
        var tb = new TextBlock { Text = title, FontSize = 10, FontWeight = FontWeight.Medium, Foreground = StormThemeBrushes.BodyText, HorizontalAlignment = HorizontalAlignment.Center };
        s.Children.Add(tb);
        btn.Content = s;
        btn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            if (_currentRom != null) _onOpenModalTab?.Invoke(_currentRom, tabIdx);
        };
        _tabButtons.Add((btn, tb));
        return btn;
    }

    private Grid CreateMetaRow(string label, out TextBlock valText)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*"), ColumnSpacing = 8, Margin = new Thickness(0, 2) };
        var lbl = new TextBlock { Text = label, FontSize = 11, Foreground = StormThemeBrushes.SecondaryText };
        _metaLabels.Add(lbl);
        g.Children.Add(lbl);
        valText = new TextBlock { Text = "-", FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.BodyText, HorizontalAlignment = HorizontalAlignment.Right, TextTrimming = TextTrimming.CharacterEllipsis };
        g.Children.Add(valText);
        Grid.SetColumn(valText, 1);
        return g;
    }

    public void ApplyLocalization()
    {
        if (!Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
        {
            Avalonia.Threading.Dispatcher.UIThread.Post(ApplyLocalization);
            return;
        }
        _headerTitle.Text = WiiULoc.T("InspectorTitle");
        ToolTip.SetTip(_coverFrame, WiiULoc.T("HeroViewFullCoverTip"));
        _playBtnText.Text = WiiULoc.T("HeroLaunchGame");
        _deleteBtnText.Text = WiiULoc.T("BtnDeleteGame");
        _slotsHeader.Text = WiiULoc.T("InspectorQuickSlots");
        _profileHeader.Text = WiiULoc.T("InspectorSystemProfile");
        if (_metaLabels.Count >= 3)
        {
            _metaLabels[0].Text = WiiULoc.T("InspectorActiveCore");
            _metaLabels[1].Text = WiiULoc.T("InspectorSkin");
            _metaLabels[2].Text = WiiULoc.T("InspectorOverlay");
        }
        if (_tabButtons.Count >= 3)
        {
            _tabButtons[0].Label.Text = WiiULoc.T("InspectorBtnProps");
            _tabButtons[1].Label.Text = WiiULoc.T("InspectorBtnCheats");
            _tabButtons[2].Label.Text = WiiULoc.T("RomDetailsTabAchievements");
        }
        UpdatePane(_currentRom);
    }

    private void UpdatePane(WiiURomRecord? rom)
    {
        if (!Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
        {
            Avalonia.Threading.Dispatcher.UIThread.Post(() => UpdatePane(rom));
            return;
        }
        _currentRom = rom;
        _badgesRow.Children.Clear();
        _slotsGrid.Children.Clear();

        var s = StormWiiUUiState.Instance.Settings;
        bool showCover = s.ShowLibretroCovers || s.ShowRaCovers;
        var plat = rom?.Platform ?? StormPlatform.WiiU;

        _coreVal.Text = "STORM WII U";
        string skinRaw = s.GetActiveSkinName(plat);
        _skinVal.Text = string.Equals(skinRaw, "None", StringComparison.OrdinalIgnoreCase)
            ? WiiULoc.T("SkinNoneLabel")
            : skinRaw;
        string overlayRaw = s.GetOverlayProfileForPlatform(plat).ButtonStyle.ToString();
        _overlayVal.Text = string.Equals(overlayRaw, "None", StringComparison.OrdinalIgnoreCase)
            ? WiiULoc.T("SkinNoneLabel")
            : overlayRaw;

        for (int i = 0; i < 4; i++)
        {
            _slotsGrid.Children.Add(CreateSlotTile(i));
        }

        if (rom == null)
        {
            _titleText.Text = $"STORM WII U {WiiULoc.AppVersion}";
            _metaText.Text = WiiULoc.T("InspectorSelectInList");
            _coverImage.Source = null;
            _coverFrame.IsVisible = false;
            _deleteBtn.IsVisible = false;
            _sgwUpdateBtn.IsVisible = false;
            _sgwUpdateHint.IsVisible = false;
            return;
        }
        _deleteBtn.IsVisible = !rom.IsCloudSgw;

        var upd = StormWiiUUiState.Instance.GetUpdateForRom(rom);
        if (upd != null)
        {
            _sgwUpdateBtn.IsVisible = true;
            _sgwUpdateBtn.IsEnabled = true;
            _sgwUpdateBtn.BorderBrush = new SolidColorBrush(Color.Parse("#10B981"));
            _sgwUpdateBtnText.Text = WiiULoc.T("BtnUpdateFromSgw");
            _sgwUpdateBtnText.Foreground = StormThemeBrushes.PrimaryText;
            _sgwUpdateHint.IsVisible = true;
            _sgwUpdateHint.Text = $"{upd.LocalVersion} -> {upd.RemoteVersion} | {WiiULoc.T("SgwSaveMigrationNote")}";
            ToolTip.SetTip(_sgwUpdateBtn, WiiULoc.T("CatalogUpdateTooltip"));
        }
        else
        {
            _sgwUpdateBtn.IsVisible = false;
            _sgwUpdateHint.IsVisible = false;
        }

        if (s.ShowPlatformBadge)
        {
            _badgesRow.Children.Add(BentoRomCard.CreateTagBadge(rom.PlatformShortName, BentoRomCard.GetPlatformBadgeColor(rom.Platform), true));
        }
        if (s.ShowRegionBadge)
        {
            _badgesRow.Children.Add(BentoRomCard.CreateTagBadge(rom.RegionBadgeCode, Color.Parse("#38BDF8"), false));
        }
        if (s.ShowHardwareBadges)
        {
            BentoRomCard.AddHardwareBadges(_badgesRow, rom.HardwareFlags);
        }
        if (s.ShowRaBadge)
        {
            _badgesRow.Children.Add(BentoRomCard.CreateTagBadge("RA", Color.Parse("#F59E0B"), true));
        }
        _badgesRow.IsVisible = _badgesRow.Children.Count > 0;

        _titleText.Text = rom.GetDisplayTitle();
        string ext = Path.GetExtension(rom.FileName).ToUpperInvariant(); if (string.IsNullOrWhiteSpace(ext)) ext = "-";
        _metaText.Text = $"{ext} | {BentoRomCard.FormatRomSize(rom.RomSize)} | CRC32: {rom.Crc32Hex}";
        _coverImage.Source = showCover ? BitmapHelper.LoadBitmapCached(rom.CoverLocalPath) : null;
        _coverFrame.IsVisible = showCover;
    }

    private Control CreateSlotTile(int slotIdx)
    {
        string timeText = WiiULoc.T("SlotEmptyWord");
        bool hasFile = false;
        if (_currentRom != null)
        {
            string key = !string.IsNullOrWhiteSpace(_currentRom.FileName) ? _currentRom.FileName : _currentRom.GameCode;
            string path = StormWiiUPaths.GetSaveStateFilePath(key, slotIdx);
            if (File.Exists(path))
            {
                hasFile = true;
                timeText = $"{File.GetLastWriteTime(path):HH:mm dd.MM}";
            }
        }

        var border = new Border
        {
            Margin = new Thickness(3),
            Padding = new Thickness(7, 5),
            CornerRadius = new CornerRadius(8),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var row = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
        var sp = new StackPanel { Spacing = 2 };
        sp.Children.Add(new TextBlock { Text = WiiULoc.Format("SlotNumberFmt", slotIdx + 1), FontSize = 10.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText });
        sp.Children.Add(new TextBlock { Text = timeText, FontSize = 9.5, Foreground = StormThemeBrushes.SecondaryText });
        row.Children.Add(sp);
        Grid.SetColumn(sp, 0);

        var slotIcon = new AuroraVectorIcon
        {
            Kind = hasFile ? AuroraIconKind.LoadSlotArrow : AuroraIconKind.SaveSlotRibbon,
            Size = 13,
            VerticalAlignment = VerticalAlignment.Center
        };
        row.Children.Add(slotIcon);
        Grid.SetColumn(slotIcon, 1);

        border.Child = row;
        border.PointerEntered += (_, _) =>
        {
            border.Background = StormThemeBrushes.HoverSurface;
            AuroraTactileFeedbackService.Instance.PlayHoverTick();
        };
        border.PointerExited += (_, _) => border.Background = StormThemeBrushes.RowSurface;
        border.PointerPressed += (_, e) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            if (!StormWiiUUiState.Instance.IsEmulationActive)
            {
                if (_currentRom == null) return;
                if (StormWiiUUiState.Instance.StartEmulation(_currentRom) &&
                    hasFile &&
                    StormWiiUUiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("loadstate"))
                {
                    StormWiiUUiState.Instance.Emulator.LoadState(slotIdx);
                }
                return;
            }

            bool isRight = e.GetCurrentPoint(border).Properties.IsRightButtonPressed;
            if (hasFile && !isRight)
            {
                if (StormWiiUUiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("loadstate"))
                {
                    StormWiiUUiState.Instance.Emulator.LoadState(slotIdx);
                }
            }
            else
            {
                StormWiiUUiState.Instance.Emulator.SaveState(slotIdx);
                UpdatePane(_currentRom);
            }
        };
        return border;
    }

    private async Task RunSgwUpdateAsync()
    {
        if (_currentRom == null) return;
        var upd = StormWiiUUiState.Instance.GetUpdateForRom(_currentRom);
        if (upd == null) return;

        _sgwUpdateBtn.IsEnabled = false;
        var progress = new Progress<Core.Subsystems.SgwDownloadProgress>(p =>
        {
            Avalonia.Threading.Dispatcher.UIThread.Post(() =>
            {
                if (p.TotalBytes > 1)
                {
                    int pct = (int)Math.Clamp((double)p.DownloadedBytes * 100.0 / p.TotalBytes, 0.0, 100.0);
                    _sgwUpdateBtnText.Text = $"{pct}%";
                }
                else if (!string.IsNullOrWhiteSpace(p.StatusText))
                {
                    _sgwUpdateBtnText.Text = p.StatusText;
                }
            });
        });

        try
        {
            var res = await StormWiiUUiState.Instance.DownloadCatalogGameAsync(upd.RemoteGame, _currentRom, progress);
            if (!res.Success && !string.IsNullOrWhiteSpace(res.ErrorMessage))
            {
                StormWiiUUiState.Instance.NotifyStatus(res.ErrorMessage);
            }
        }
        finally
        {
            Avalonia.Threading.Dispatcher.UIThread.Post(() => UpdatePane(_currentRom));
        }
    }
}
