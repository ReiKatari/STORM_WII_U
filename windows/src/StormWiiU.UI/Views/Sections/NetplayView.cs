// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormWiiU.Core.Localization;
using StormWiiU.Core.Native;
using StormWiiU.UI.Common;

namespace StormWiiU.UI.Views.Sections;

/// <summary>
/// Wii U Multiplayer, Screen Mode & PC-to-Mobile STORM DRC Bridge Host panel:
/// - Toggle "Stream GamePad to Phone (LAN / Internet)"
/// - Shows LAN IP:Port (UDP discovery 34810) and 6-char SGW Room Code (mode=drc_companion)
/// - Live frames sent / mobile touch+gyro packets received telemetry
/// </summary>
public class NetplayView : ScrollViewer
{
    private readonly TextBlock _titleBlock;
    private readonly TextBlock _linkStatusText;
    private readonly TextBlock _modeSummaryText;
    private readonly TextBlock _actionNoteText;
    private readonly TextBlock _endpointValueText;
    private readonly TextBlock _roomCodeValueText;
    private readonly TextBlock _statsValueText;
    private readonly AuroraNeonCheckBox _drcStreamToggle;
    private readonly ComboBox _displayModeCombo;
    private readonly DispatcherTimer _pollTimer;

    public NetplayView()
    {
        Margin = new Thickness(16, 8, 16, 8);
        Padding = new Thickness(0, 0, 14, 0);

        var rootStack = new StackPanel { Spacing = 14 };
        rootStack.Children.Add(new UnifiedNetplay4ModeCard());

        var card = new AuroraGlassCard { Padding = new Thickness(18), SpotlightEnabled = true };
        var stack = new StackPanel { Spacing = 10 };

        var titleRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, VerticalAlignment = VerticalAlignment.Center };
        titleRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.GamepadController, Size = 22, VerticalAlignment = VerticalAlignment.Center });
        _titleBlock = new TextBlock { Text = GbcaLoc.T("DrcBridgeTitle"), FontSize = 15, FontWeight = FontWeight.Bold, TextWrapping = TextWrapping.Wrap };
        titleRow.Children.Add(_titleBlock);
        stack.Children.Add(titleRow);

        _linkStatusText = new TextBlock { FontSize = 12.5, FontWeight = FontWeight.SemiBold, TextWrapping = TextWrapping.Wrap };
        _modeSummaryText = new TextBlock { Text = GbcaLoc.T("MpUiBannerDesc"), FontSize = 11.5, TextWrapping = TextWrapping.Wrap };
        _actionNoteText = new TextBlock { FontSize = 11.5, TextWrapping = TextWrapping.Wrap };
        stack.Children.Add(_linkStatusText);
        stack.Children.Add(_modeSummaryText);

        var s = StormWiiUUiState.Instance.Settings;
        var emu = StormWiiUUiState.Instance.Emulator;

        _drcStreamToggle = new AuroraNeonCheckBox
        {
            Label = GbcaLoc.T("DrcBridgeToggle"),
            IsChecked = emu.DrcCompanion.IsActive
        };
        _drcStreamToggle.IsCheckedChanged += async (_, enabled) =>
        {
            if (enabled)
            {
                string title = StormWiiUUiState.Instance.SelectedRom?.GetDisplayTitle() ?? "Wii U GamePad";
                bool ok = await emu.DrcCompanion.StartAsync(emu.NativeContext, title, s.EnableDrcCompanionRelay);
                _actionNoteText.Text = emu.DrcCompanion.StatusMessage;
                if (!ok) _drcStreamToggle.IsChecked = false;
            }
            else
            {
                emu.DrcCompanion.Stop();
                _actionNoteText.Text = GbcaLoc.T("DrcBridgeStatusIdle");
            }
            RefreshData();
        };
        stack.Children.Add(_drcStreamToggle);

        _endpointValueText = new TextBlock { FontSize = 12.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.Accent, VerticalAlignment = VerticalAlignment.Center };
        _roomCodeValueText = new TextBlock { FontSize = 14, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.AccentSecondary, VerticalAlignment = VerticalAlignment.Center };
        _statsValueText = new TextBlock { FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, VerticalAlignment = VerticalAlignment.Center };

        stack.Children.Add(CreateInputRow(GbcaLoc.T("DrcBridgeEndpointLabel"), _endpointValueText));
        stack.Children.Add(CreateInputRow(GbcaLoc.T("DrcBridgeRoomLabel"), _roomCodeValueText));
        stack.Children.Add(_statsValueText);

        _displayModeCombo = new ComboBox
        {
            HorizontalAlignment = HorizontalAlignment.Right,
            MinWidth = 220,
            MaxWidth = 360,
            Width = 320,
            ItemsSource = new[]
            {
                GbcaLoc.T("DisplayModeToggle"),
                "GamePad (DRC) Only",
                GbcaLoc.T("DisplayModePip"),
                GbcaLoc.T("DisplayModeSplit"),
                GbcaLoc.T("DisplayModeTwoWindow")
            },
            SelectedIndex = Math.Clamp((int)s.DisplayMode, 0, 4)
        };
        _displayModeCombo.SelectionChanged += (_, _) =>
        {
            if (_displayModeCombo.SelectedIndex < 0) return;
            StormWiiUUiState.Instance.Settings.DisplayMode = (StormWiiUDisplayMode)Math.Clamp(_displayModeCombo.SelectedIndex, 0, 4);
            StormWiiUUiState.Instance.Emulator.ApplySettings(StormWiiUUiState.Instance.Settings);
            StormWiiUUiState.Instance.SaveSettings();
            RefreshData();
        };
        stack.Children.Add(CreateInputRow(GbcaLoc.T("DisplayModeLabel"), _displayModeCombo));

        var btnRow = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 6, 0, 0) };
        btnRow.Children.Add(CreateBtn(AuroraIconKind.SpeedGauge, GbcaLoc.T("SwapTvDrcBtn"), () =>
        {
            emu.SetDrcSwap(!emu.IsDrcSwappedOnTv);
            _actionNoteText.Text = GbcaLoc.T("SwapTvDrcBtn");
        }, isHero: true));

        btnRow.Children.Add(CreateBtn(AuroraIconKind.SettingsCore, GbcaLoc.T("NavSettings"), () =>
            StormWiiUUiState.Instance.SetNavSection(NavSectionKind.Settings)));
        stack.Children.Add(btnRow);
        stack.Children.Add(_actionNoteText);

        card.Content = stack;
        rootStack.Children.Add(card);
        Content = rootStack;

        _pollTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(500) };
        _pollTimer.Tick += (_, _) => RefreshData();
        _pollTimer.Start();

        StormThemeBrushes.BindTheme(this, RefreshData);
        GbcaLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(RefreshData);
        RefreshData();
    }

    public void RefreshData()
    {
        if (!Dispatcher.UIThread.CheckAccess())
        {
            Dispatcher.UIThread.Post(RefreshData);
            return;
        }
        var drc = StormWiiUUiState.Instance.Emulator.DrcCompanion;
        drc.RefreshStatus();
        _titleBlock.Text = GbcaLoc.T("DrcBridgeTitle");
        _modeSummaryText.Text = GbcaLoc.T("MpUiBannerDesc");
        _linkStatusText.Text = !drc.IsActive
            ? GbcaLoc.T("DrcBridgeStatusIdle")
            : (drc.ClientConnected ? GbcaLoc.T("DrcBridgeStatusActive") : GbcaLoc.T("DrcBridgeStatusWait"));
        _linkStatusText.Foreground = drc.ClientConnected ? Brushes.LimeGreen : StormThemeBrushes.Accent;
        _endpointValueText.Text = drc.LocalEndpointText;
        _roomCodeValueText.Text = string.IsNullOrWhiteSpace(drc.RoomCode) ? "-" : drc.RoomCode;
        _statsValueText.Text = $"Frames: {drc.FramesSent} | Touch/Buttons RX: {drc.InputPacketsRx} | Gyro RX: {drc.GyroPacketsRx}";
    }

    private static Grid CreateInputRow(string labelText, Control inputCtrl)
    {
        var g = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,Auto"),
            ColumnSpacing = 12
        };
        g.Children.Add(new TextBlock
        {
            Text = labelText,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap
        });
        g.Children.Add(inputCtrl);
        Grid.SetColumn(inputCtrl, 1);
        return g;
    }

    private AuroraVolumetricButton CreateBtn(AuroraIconKind icon, string text, Action onClick, bool isHero = false)
    {
        var btn = new AuroraVolumetricButton
        {
            IsHero = isHero,
            Height = 32,
            Padding = new Thickness(12, 2),
            Margin = new Thickness(0, 0, 8, 6)
        };
        var sp = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        sp.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        sp.Children.Add(new TextBlock
        {
            Text = text,
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = isHero ? Brushes.White : StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        });
        btn.Content = sp;
        btn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        return btn;
    }
}
