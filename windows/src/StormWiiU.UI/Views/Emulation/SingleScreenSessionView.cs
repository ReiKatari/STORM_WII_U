// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Interactivity;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormWiiU.Core.Configuration;
using StormWiiU.Core.Engine;
using StormWiiU.Core.Localization;
using StormWiiU.Core.Native;
using StormWiiU.Core.Paths;
using StormWiiU.Core.Subsystems;
using StormWiiU.UI.Common;
using StormWiiU.UI.Windows;

namespace StormWiiU.UI.Views.Emulation;

/// <summary>
/// Single-screen Nintendo Wii U / Shop / Homebrew emulation viewport with WriteableBitmap rendering,
/// SkiaSharp 3D console skin frame, per-system interactive GamePad DRC overlay (L/R/ZL/ZR/Sticks),
/// keyboard + XInput (P1 & P2 + Hotkeys) + touch/pointer merging, and quick-action HUD bar.
/// </summary>
public class SingleScreenSessionView : Grid
{
    private readonly Border _hudBar;
    private readonly TextBlock _statsText;
    private readonly TextBlock _ffText;
    private readonly Button _ffBtn;
    private readonly TextBlock _skinLabel;
    private readonly Button _skinBtn;
    private readonly TextBlock _ovLabel;
    private readonly Button _ovBtn;
    private readonly TextBlock _rwLabel;
    private readonly Button _rwBtn;
    private readonly TextBlock _fsLabel;
    private readonly Button _fsBtn;
    private readonly TextBlock _svLabel;
    private readonly Button _svBtn;
    private readonly TextBlock _ldLabel;
    private readonly Button _ldBtn;
    private readonly TextBlock _ssLabel;
    private readonly Button _ssBtn;
    private readonly TextBlock _psLabel;
    private readonly Button _psBtn;
    private readonly TextBlock _exLabel;
    private readonly Button _exBtn;
    private readonly TextBlock _shakeLabel;
    private readonly Button _shakeBtn;
    private readonly Button _drcWinBtn;
    private readonly TextBlock _drcWinLabel;
    private readonly Button _drcPhoneBtn;
    private readonly TextBlock _drcPhoneLabel;
    private GamePadDrcWindow? _drcWindow;
    private readonly Border _drcPipBorder;
    private readonly Image _drcPipImage;
    private WriteableBitmap? _drcPipBitmap;
    private byte[] _drcPipBgra = new byte[854 * 480 * 4];
    private long _drcPipSeq;
    private bool _drcPipPointerDown;
    private readonly Button _trBtn;
    private readonly List<TextBlock> _collapsibleHudLabels = [];
    private readonly Grid _stageHost;
    private readonly Image _chassisImage;
    private readonly SkiaLcdViewportControl _lcdViewport;
    private readonly Image _overlayImage;
    private readonly Border _fpsHudOverlay;
    private readonly TextBlock _fpsHudText;
    private readonly Border _fsExitBanner;
    private readonly TextBlock _fsExitBannerLabel;
    private readonly WiiU3DBootOverlay _bootSplash;
    private readonly EmulationPauseOverlay _pauseOverlay;
    private readonly StormSpeedRadialWheelOverlay _speedWheelOverlay;
    private readonly SpeedHotkeyGestureHandler _ffGestureHandler;
    private readonly SpeedHotkeyGestureHandler _rwGestureHandler;
    private readonly DispatcherTimer _uiTimer;
    private readonly DispatcherTimer _shakePulseTimer;
    private bool _fgLoopActive;
    private bool _fgLoopScheduled;

    // Live RetroAchievements HUD overlays
    private readonly Border _raBannerCard;
    private readonly TextBlock _raBannerTitle;
    private readonly TextBlock _raBannerSub;
    private readonly DispatcherTimer _raBannerTimer;

    private readonly Border _raToastCard;
    private readonly TextBlock _raToastBadge;
    private readonly TextBlock _raToastTitle;
    private readonly TextBlock _raToastDesc;
    private readonly DispatcherTimer _raToastTimer;

    private readonly Border _raChallengePill;
    private readonly TextBlock _raChallengeText;
    private readonly Border _raMeasuredPill;
    private readonly TextBlock _raMeasuredText;
    private readonly DispatcherTimer _raMeasuredTimer;
    private readonly Border _raLeaderboardPill;
    private readonly TextBlock _raLeaderboardText;
    private readonly DispatcherTimer _raLeaderboardTimer;

    private int _lcdW;
    private int _lcdH;
    private Rect _lastViewportRect;

    private StormPlatform _lastSkinPlatform = StormPlatform.None;
    private string _lastSkinKey = string.Empty;
    private uint _lastOverlayMask = uint.MaxValue;
    private string _lastOverlayKey = string.Empty;
    private List<OverlayHitbox> _hitboxes = [];
    private uint _keyboardMask;
    private uint _keyboardMaskP2;
    private uint _pointerOverlayMask;
    private uint _keyboardTurboMask;
    private uint _pointerOverlayTurboMask;
    private uint _hudShakeMask;
    private float _overlayLx;
    private float _overlayLy;
    private float _overlayRx;
    private float _overlayRy;
    private OverlayHitboxKind _activeStickDrag = OverlayHitboxKind.Button;
    private Rect _activeStickBounds;
    private int _activeSlot;
    private bool _isPointerDownOnOverlay;

    public SingleScreenSessionView()
    {
        Background = Brushes.Black;
        Focusable = true;
        RowDefinitions = new RowDefinitions("Auto,*");

        // Top HUD Bar (responsive WrapPanel + collapsible labels below 1060px)
        _hudBar = new Border
        {
            MinHeight = 38,
            Background = new SolidColorBrush(Color.FromArgb(230, 12, 16, 28)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(55, 255, 255, 255)),
            BorderThickness = new Thickness(0, 0, 0, 1),
            Padding = new Thickness(10, 4)
        };
        var hudGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 10 };

        var actionsWrap = new WrapPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
        var skinBtn = CreateHudPill(AuroraIconKind.ShaderPrism, WiiULoc.T("HudSkinBtn"), Color.Parse("#8BAC0F"), CyclePlatformSkin);
        _skinBtn = skinBtn.Btn;
        _skinLabel = skinBtn.Label;
        actionsWrap.Children.Add(skinBtn.Btn);

        var ovBtn = CreateHudPill(AuroraIconKind.DualScreenLayout, WiiULoc.T("HudOverlayBtn"), Color.Parse("#7B42F6"), ToggleControlsDeck);
        _ovBtn = ovBtn.Btn;
        _ovLabel = ovBtn.Label;
        _collapsibleHudLabels.Add(ovBtn.Label);
        actionsWrap.Children.Add(ovBtn.Btn);

        var rwBtn = CreateHudPill(AuroraIconKind.RewindVortex, WiiULoc.T("HudRewindBtn"), Color.Parse("#38BDF8"), static () => { });
        _rwBtn = rwBtn.Btn;
        _rwLabel = rwBtn.Label;
        _collapsibleHudLabels.Add(rwBtn.Label);
        actionsWrap.Children.Add(rwBtn.Btn);

        var ffPair = CreateHudPill(AuroraIconKind.FastForwardBolt, WiiULoc.Format("HudFastForwardFmt", 1.0f), Color.Parse("#F59E0B"), static () => { });
        _ffBtn = ffPair.Btn;
        _ffText = ffPair.Label;
        actionsWrap.Children.Add(ffPair.Btn);

        var drcSwapBtn = CreateHudPill(AuroraIconKind.DualScreenLayout, WiiULoc.T("SwapTvDrcBtn"), Color.Parse("#009AC7"), ToggleDrcSwap);
        _shakeBtn = drcSwapBtn.Btn;
        _shakeLabel = drcSwapBtn.Label;
        _shakeBtn.IsVisible = true;
        _collapsibleHudLabels.Add(drcSwapBtn.Label);
        actionsWrap.Children.Add(drcSwapBtn.Btn);

        var drcWinBtn = CreateHudPill(AuroraIconKind.FullScreenExpand, WiiULoc.T("OpenDrcWindowBtn"), Color.Parse("#2563EB"), ToggleSecondDrcWindow);
        _drcWinBtn = drcWinBtn.Btn;
        _drcWinLabel = drcWinBtn.Label;
        _collapsibleHudLabels.Add(drcWinBtn.Label);
        actionsWrap.Children.Add(drcWinBtn.Btn);

        var drcPhoneBtn = CreateHudPill(AuroraIconKind.GamepadController, "Phone DRC", Color.Parse("#10B981"), TogglePhoneDrcCompanion);
        _drcPhoneBtn = drcPhoneBtn.Btn;
        _drcPhoneLabel = drcPhoneBtn.Label;
        _collapsibleHudLabels.Add(drcPhoneBtn.Label);
        actionsWrap.Children.Add(drcPhoneBtn.Btn);

        var fsBtn = CreateHudPill(AuroraIconKind.FullScreenExpand, WiiULoc.T("HudFullscreenBtn"), Color.Parse("#06B6D4"), () => StormWiiUUiState.Instance.RequestToggleFullscreen());
        _fsBtn = fsBtn.Btn;
        _fsLabel = fsBtn.Label;
        _collapsibleHudLabels.Add(fsBtn.Label);
        actionsWrap.Children.Add(fsBtn.Btn);

        var svBtn = CreateHudPill(AuroraIconKind.SaveSlotRibbon, WiiULoc.T("HudSaveStateBtn"), Color.Parse("#10B981"), () => PerformQuickSave(_activeSlot));
        _svBtn = svBtn.Btn;
        _svLabel = svBtn.Label;
        _collapsibleHudLabels.Add(svBtn.Label);
        actionsWrap.Children.Add(svBtn.Btn);

        var ldBtn = CreateHudPill(AuroraIconKind.LoadSlotArrow, WiiULoc.T("HudLoadStateBtn"), Color.Parse("#38BDF8"), () => PerformQuickLoad(_activeSlot));
        _ldBtn = ldBtn.Btn;
        _ldLabel = ldBtn.Label;
        _collapsibleHudLabels.Add(ldBtn.Label);
        actionsWrap.Children.Add(ldBtn.Btn);

        var ssBtn = CreateHudPill(AuroraIconKind.ScreenshotCamera, WiiULoc.T("HudScreenshotBtn"), Color.Parse("#EC4899"), TakeScreenshot);
        _ssBtn = ssBtn.Btn;
        _ssLabel = ssBtn.Label;
        _collapsibleHudLabels.Add(ssBtn.Label);
        actionsWrap.Children.Add(ssBtn.Btn);

        var psBtn = CreateHudPill(AuroraIconKind.PauseTwin, WiiULoc.T("HudPauseBtn"), Color.Parse("#F59E0B"), TogglePauseMenu);
        _psBtn = psBtn.Btn;
        _psLabel = psBtn.Label;
        _collapsibleHudLabels.Add(psBtn.Label);
        actionsWrap.Children.Add(psBtn.Btn);

        var trBtn = CreateHudPill(AuroraIconKind.AiTranslatorSpark, WiiULoc.T("HudTranslateBtn"), Color.Parse("#A855F7"), () =>
            StormWiiUUiState.Instance.NotifyStatus(WiiULoc.T("HudTranslateReady")));
        _trBtn = trBtn.Btn;
        _trBtn.IsVisible = StormWiiUUiState.Instance.Settings.ShowTranslateButton;
        _collapsibleHudLabels.Add(trBtn.Label);
        actionsWrap.Children.Add(trBtn.Btn);

        var exBtn = CreateHudPill(AuroraIconKind.StopOctagon, WiiULoc.T("HudExitBtn"), Color.Parse("#EF4444"), () => StormWiiUUiState.Instance.StopEmulation());
        _exBtn = exBtn.Btn;
        _exLabel = exBtn.Label;
        _collapsibleHudLabels.Add(exBtn.Label);
        actionsWrap.Children.Add(exBtn.Btn);

        hudGrid.Children.Add(actionsWrap);

        _statsText = new TextBlock
        {
            Text = "59.7 FPS",
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = new SolidColorBrush(Color.Parse("#CBD5E1")),
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Center
        };
        hudGrid.Children.Add(_statsText);
        Grid.SetColumn(_statsText, 1);

        _hudBar.Child = hudGrid;
        Children.Add(_hudBar);

        PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty && Bounds.Width > 0)
            {
                bool compact = Bounds.Width < 1060;
                foreach (var lbl in _collapsibleHudLabels) lbl.IsVisible = !compact;
            }
        };

        // Stage Viewport
        _stageHost = new Grid { ClipToBounds = true, Background = new SolidColorBrush(Color.Parse("#070911")) };
        _chassisImage = new Image { Stretch = Stretch.Fill, IsHitTestVisible = false };
        _lcdViewport = new SkiaLcdViewportControl
        {
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Top,
            IsHitTestVisible = false
        };
        _overlayImage = new Image { Stretch = Stretch.Fill, Cursor = new Cursor(StandardCursorType.Hand) };

        _overlayImage.PointerPressed += OnOverlayPointerPressed;
        _overlayImage.PointerMoved += OnOverlayPointerMoved;
        _overlayImage.PointerReleased += OnOverlayPointerReleased;
        _overlayImage.PointerCaptureLost += (_, _) => ReleaseOverlayButtons();

        _stageHost.Children.Add(_chassisImage);
        _stageHost.Children.Add(_lcdViewport);
        _stageHost.Children.Add(_overlayImage);

        _drcPipImage = new Image
        {
            Stretch = Stretch.Uniform,
            Width = 284,
            Height = 160,
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        _drcPipImage.PointerPressed += OnDrcPipPointerPressed;
        _drcPipImage.PointerMoved += OnDrcPipPointerMoved;
        _drcPipImage.PointerReleased += (_, _) =>
        {
            _drcPipPointerDown = false;
            StormWiiUUiState.Instance.Emulator.SetDrcTouch(0f, 0f, false);
        };
        _drcPipImage.PointerCaptureLost += (_, _) =>
        {
            _drcPipPointerDown = false;
            StormWiiUUiState.Instance.Emulator.SetDrcTouch(0f, 0f, false);
        };
        _drcPipBorder = new Border
        {
            IsVisible = false,
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Bottom,
            Margin = new Thickness(0, 0, 16, 16),
            Padding = new Thickness(4),
            CornerRadius = new CornerRadius(10),
            Background = new SolidColorBrush(Color.FromArgb(220, 10, 14, 24)),
            BorderBrush = new SolidColorBrush(Color.Parse("#009AC7")),
            BorderThickness = new Thickness(2),
            Child = _drcPipImage
        };
        _stageHost.Children.Add(_drcPipBorder);

        // Toggleable FPS / Frame-Time HUD Overlay (F3 + Settings.ShowFpsOverlay)
        _fpsHudText = new TextBlock
        {
            Text = "59.7 FPS  |  16.7 ms",
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            FontFamily = new FontFamily("Consolas, Cascadia Mono, monospace"),
            Foreground = new SolidColorBrush(Color.Parse("#38BDF8"))
        };
        _fpsHudOverlay = new Border
        {
            IsVisible = StormWiiUUiState.Instance.Settings.ShowFpsOverlay,
            IsHitTestVisible = false,
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(14, 14, 0, 0),
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(205, 10, 14, 24)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(95, 56, 189, 248)),
            BorderThickness = new Thickness(1),
            Child = _fpsHudText
        };
        _stageHost.Children.Add(_fpsHudOverlay);

        // Fullscreen Top-Center Hover-Reveal Exit Banner (STORM DS Parity #15)
        _fsExitBannerLabel = new TextBlock
        {
            Text = WiiULoc.T("HudExitFullscreenBanner"),
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            Foreground = Brushes.White,
            VerticalAlignment = VerticalAlignment.Center
        };
        var fsExitRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, VerticalAlignment = VerticalAlignment.Center };
        fsExitRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.FullScreenExpand, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        fsExitRow.Children.Add(_fsExitBannerLabel);
        _fsExitBanner = new Border
        {
            IsVisible = false,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(0, 12, 0, 0),
            Padding = new Thickness(16, 8),
            CornerRadius = new CornerRadius(10),
            Background = new SolidColorBrush(Color.FromArgb(232, 12, 16, 28)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(140, 56, 189, 248)),
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = fsExitRow
        };
        _fsExitBanner.PointerPressed += (_, e) =>
        {
            e.Handled = true;
            AuroraTactileFeedbackService.Instance.PlayClick();
            _fsExitBanner.IsVisible = false;
            StormWiiUUiState.Instance.RequestToggleFullscreen();
        };
        _stageHost.Children.Add(_fsExitBanner);

        _stageHost.AddHandler(PointerMovedEvent, OnStagePointerMoved, RoutingStrategies.Tunnel);
        _stageHost.PointerExited += (_, _) => _fsExitBanner.IsVisible = false;

        // Live RetroAchievements HUD Layer
        var raHudLayer = new Grid { IsHitTestVisible = false, Margin = new Thickness(14) };

        _raBannerTitle = new TextBlock { FontSize = 13, FontWeight = FontWeight.Black, Foreground = Brushes.White, HorizontalAlignment = HorizontalAlignment.Center };
        _raBannerSub = new TextBlock { FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = new SolidColorBrush(Color.Parse("#E2E8F0")), HorizontalAlignment = HorizontalAlignment.Center };
        _raBannerCard = new Border
        {
            IsVisible = false,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Top,
            Padding = new Thickness(18, 9),
            CornerRadius = new CornerRadius(12),
            Background = new SolidColorBrush(Color.FromArgb(230, 11, 15, 25)),
            BorderThickness = new Thickness(1.5),
            Child = new StackPanel
            {
                Spacing = 2,
                Children = { _raBannerTitle, _raBannerSub }
            }
        };
        raHudLayer.Children.Add(_raBannerCard);

        _raToastBadge = new TextBlock { FontSize = 10, FontWeight = FontWeight.Black };
        _raToastTitle = new TextBlock { FontSize = 12.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, TextWrapping = TextWrapping.Wrap };
        _raToastDesc = new TextBlock { FontSize = 11, Foreground = new SolidColorBrush(Color.Parse("#CBD5E1")), TextWrapping = TextWrapping.Wrap };
        _raToastCard = new Border
        {
            IsVisible = false,
            MaxWidth = 340,
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Top,
            Padding = new Thickness(14, 10),
            CornerRadius = new CornerRadius(12),
            Background = new SolidColorBrush(Color.FromArgb(236, 15, 23, 42)),
            BorderBrush = new SolidColorBrush(Color.Parse("#FACC15")),
            BorderThickness = new Thickness(1.5),
            Child = new StackPanel
            {
                Spacing = 3,
                Children =
                {
                    new StackPanel
                    {
                        Orientation = Orientation.Horizontal,
                        Spacing = 6,
                        Children =
                        {
                            new AuroraVectorIcon { Kind = AuroraIconKind.TrophyCrown, Size = 15, VerticalAlignment = VerticalAlignment.Center },
                            _raToastBadge
                        }
                    },
                    _raToastTitle,
                    _raToastDesc
                }
            }
        };
        raHudLayer.Children.Add(_raToastCard);

        var statusBottomStack = new StackPanel
        {
            Spacing = 6,
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Bottom
        };

        _raChallengeText = new TextBlock { FontSize = 11, FontWeight = FontWeight.Bold, Foreground = new SolidColorBrush(Color.Parse("#FDE047")) };
        _raChallengePill = new Border
        {
            IsVisible = false,
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(220, 30, 27, 15)),
            BorderBrush = new SolidColorBrush(Color.Parse("#FACC15")),
            BorderThickness = new Thickness(1),
            Child = _raChallengeText
        };
        statusBottomStack.Children.Add(_raChallengePill);

        _raMeasuredText = new TextBlock { FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = new SolidColorBrush(Color.Parse("#BAE6FD")) };
        _raMeasuredPill = new Border
        {
            IsVisible = false,
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(220, 12, 24, 38)),
            BorderBrush = new SolidColorBrush(Color.Parse("#38BDF8")),
            BorderThickness = new Thickness(1),
            Child = _raMeasuredText
        };
        statusBottomStack.Children.Add(_raMeasuredPill);

        _raLeaderboardText = new TextBlock { FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = new SolidColorBrush(Color.Parse("#DDD6FE")) };
        _raLeaderboardPill = new Border
        {
            IsVisible = false,
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(220, 24, 16, 42)),
            BorderBrush = new SolidColorBrush(Color.Parse("#A855F7")),
            BorderThickness = new Thickness(1),
            Child = _raLeaderboardText
        };
        statusBottomStack.Children.Add(_raLeaderboardPill);

        raHudLayer.Children.Add(statusBottomStack);
        _stageHost.Children.Add(raHudLayer);

        _raBannerTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4) };
        _raBannerTimer.Tick += (_, _) => { _raBannerTimer.Stop(); _raBannerCard.IsVisible = false; };

        _raToastTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4.5) };
        _raToastTimer.Tick += (_, _) => { _raToastTimer.Stop(); _raToastCard.IsVisible = false; };

        _raMeasuredTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4) };
        _raMeasuredTimer.Tick += (_, _) => { _raMeasuredTimer.Stop(); _raMeasuredPill.IsVisible = false; };

        _raLeaderboardTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4) };
        _raLeaderboardTimer.Tick += (_, _) => { _raLeaderboardTimer.Stop(); _raLeaderboardPill.IsVisible = false; };

        _stageHost.PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty) InvalidateStageVisuals(force: true);
        };
        Children.Add(_stageHost);
        Grid.SetRow(_stageHost, 1);

        // 3D Boot Splash
        _bootSplash = new WiiU3DBootOverlay();
        Children.Add(_bootSplash);
        Grid.SetRowSpan(_bootSplash, 2);

        // Circular Speed Radial Wheel Overlay (Rule 27: Fast-Forward 1.5x..8x & Rewind 0.5x..4x)
        _speedWheelOverlay = new StormSpeedRadialWheelOverlay();
        Children.Add(_speedWheelOverlay);
        Grid.SetRowSpan(_speedWheelOverlay, 2);

        _ffGestureHandler = new SpeedHotkeyGestureHandler(
            onActiveChanged: active =>
            {
                var emuRef = StormWiiUUiState.Instance.Emulator;
                float mult = Math.Clamp(StormWiiUUiState.Instance.Settings.FastForwardMultiplier, 1.5f, 8.0f);
                emuRef.SetFastForward(active, mult);
                UpdateSpeedHotkeyVisuals();
                Focus();
            },
            onOpenRadialWheel: () =>
            {
                float cur = Math.Clamp(StormWiiUUiState.Instance.Settings.FastForwardMultiplier, 1.5f, 8.0f);
                _speedWheelOverlay.Open(isFastForward: true, cur, chosen =>
                {
                    var s = StormWiiUUiState.Instance.Settings;
                    s.FastForwardMultiplier = Math.Clamp(chosen, 1.5f, 8.0f);
                    StormWiiUUiState.Instance.SaveSettings();
                    var emuRef = StormWiiUUiState.Instance.Emulator;
                    if (emuRef.IsFastForward)
                    {
                        emuRef.SetFastForward(true, s.FastForwardMultiplier);
                    }
                    UpdateSpeedHotkeyVisuals();
                    Focus();
                });
            });

        _rwGestureHandler = new SpeedHotkeyGestureHandler(
            onActiveChanged: active =>
            {
                StormWiiUUiState.Instance.Emulator.SetRewindActive(active);
                UpdateSpeedHotkeyVisuals();
                Focus();
            },
            onOpenRadialWheel: () =>
            {
                float cur = Math.Clamp(StormWiiUUiState.Instance.Settings.RewindSpeed, 0.5f, 4.0f);
                _speedWheelOverlay.Open(isFastForward: false, cur, chosen =>
                {
                    var s = StormWiiUUiState.Instance.Settings;
                    s.RewindSpeed = Math.Clamp(chosen, 0.5f, 4.0f);
                    StormWiiUUiState.Instance.Emulator.ApplySettings(s);
                    StormWiiUUiState.Instance.SaveSettings();
                    UpdateSpeedHotkeyVisuals();
                    Focus();
                });
            });

        AttachSpeedHotkeyGestures(_ffBtn, _ffGestureHandler, () => StormWiiUUiState.Instance.Emulator.IsFastForward);
        AttachSpeedHotkeyGestures(_rwBtn, _rwGestureHandler, () => StormWiiUUiState.Instance.Emulator.IsRewindActive);

        // Pause Overlay
        _pauseOverlay = new EmulationPauseOverlay { IsVisible = false };
        _pauseOverlay.ResumeRequested += () => SetPauseOverlay(false);
        _pauseOverlay.StopRequested += () => StormWiiUUiState.Instance.StopEmulation();
        _pauseOverlay.SaveSlotRequested += PerformQuickSave;
        _pauseOverlay.LoadSlotRequested += PerformQuickLoad;
        _pauseOverlay.RewindRequested += PerformRewind;
        _pauseOverlay.ResetRequested += () =>
        {
            StormWiiUUiState.Instance.Emulator.Reset();
            SetPauseOverlay(false);
        };
        Children.Add(_pauseOverlay);
        Grid.SetRowSpan(_pauseOverlay, 2);

        _uiTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(16) };
        _uiTimer.Tick += OnUiTick;

        _shakePulseTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(220) };
        _shakePulseTimer.Tick += (_, _) =>
        {
            _shakePulseTimer.Stop();
            _hudShakeMask = 0;
            PushMasks();
        };

        StormWiiUUiState.Instance.EmulationStarted += OnEmulationStarted;
        StormWiiUUiState.Instance.EmulationStopped += OnEmulationStopped;
        WiiULoc.LanguageChanged += _ => Dispatcher.UIThread.Post(RefreshLocalization);
        StormWiiUUiState.Instance.SettingsSaved += () => Dispatcher.UIThread.Post(() =>
        {
            _fpsHudOverlay.IsVisible = StormWiiUUiState.Instance.Settings.ShowFpsOverlay;
            _trBtn.IsVisible = StormWiiUUiState.Instance.Settings.ShowTranslateButton;
            UpdateHardcoreHudButtons();
            EnsureFrameGenLoop();
        });
        StormWiiUUiState.Instance.SkinOrOverlayChanged += () =>
        {
            _trBtn.IsVisible = StormWiiUUiState.Instance.Settings.ShowTranslateButton;
            InvalidateStageVisuals(force: true);
            EnsureFrameGenLoop();
        };
        StormWiiUUiState.Instance.FullscreenChanged += fs =>
        {
            _hudBar.IsVisible = !fs;
            if (!fs) _fsExitBanner.IsVisible = false;
            InvalidateStageVisuals(force: true);
        };

        var emu = StormWiiUUiState.Instance.Emulator;
        emu.RaSessionActivated += (session, hardcore) => Dispatcher.UIThread.Post(() =>
        {
            UpdateHardcoreHudButtons();
            ShowStartupBanner(session, hardcore);
        });
        emu.RaAchievementUnlocked += (ach, hardcore) => Dispatcher.UIThread.Post(() => ShowUnlockToast(ach, hardcore));
        emu.RaChallengePrimedChanged += (_, title, isPrimed) => Dispatcher.UIThread.Post(() => UpdateChallengePill(title, isPrimed));
        emu.RaMeasuredProgressUpdated += (_, title, val, target, fmt) => Dispatcher.UIThread.Post(() => ShowMeasuredPill(title, val, target, fmt));
        emu.RaLeaderboardUpdated += (_, title, score, fmt, type) => Dispatcher.UIThread.Post(() => UpdateLeaderboardPill(title, score, fmt, type));
        emu.HotkeyTriggered += action => Dispatcher.UIThread.Post(() => HandleGamepadHotkey(action));
        emu.SpeedStateChanged += () => Dispatcher.UIThread.Post(UpdateSpeedHotkeyVisuals);

        KeyDown += OnViewKeyDown;
        KeyUp += OnViewKeyUp;
        LostFocus += (_, _) =>
        {
            _keyboardMask = 0;
            _keyboardMaskP2 = 0;
            _pointerOverlayMask = 0;
            _hudShakeMask = 0;
            _shakePulseTimer.Stop();
            PushMasks();
        };
    }

    private void OnEmulationStarted(WiiURomRecord rom)
    {
        _pauseOverlay.IsVisible = false;
        _keyboardMask = 0;
        _keyboardMaskP2 = 0;
        _pointerOverlayMask = 0;
        _hudShakeMask = 0;
        _shakePulseTimer.Stop();
        _shakeBtn.IsVisible = true;
        _trBtn.IsVisible = StormWiiUUiState.Instance.Settings.ShowTranslateButton;
        _fpsHudOverlay.IsVisible = StormWiiUUiState.Instance.Settings.ShowFpsOverlay;
        _fsExitBanner.IsVisible = false;
        if (StormWiiUUiState.Instance.Settings.DisplayMode == StormWiiUDisplayMode.DualWindow)
        {
            OpenSecondDrcWindow();
        }
        UpdateFastForwardLabel();
        _raBannerCard.IsVisible = false;
        _raToastCard.IsVisible = false;
        _raChallengePill.IsVisible = false;
        _raMeasuredPill.IsVisible = false;
        _raLeaderboardPill.IsVisible = false;
        UpdateHardcoreHudButtons();
        InvalidateStageVisuals(force: true);
        if (StormWiiUUiState.Instance.Settings.Show3DBootSplash)
        {
            _bootSplash.PlayForPlatform(rom.Platform, "STORM CORE");
        }
        if (!_uiTimer.IsEnabled) _uiTimer.Start();
        EnsureFrameGenLoop();
        Focus();
    }

    private void OnEmulationStopped()
    {
        _fgLoopActive = false;
        _fgLoopScheduled = false;
        _uiTimer.Stop();
        _shakePulseTimer.Stop();
        _hudShakeMask = 0;
        _fsExitBanner.IsVisible = false;
        _fpsHudOverlay.IsVisible = false;
        _lcdViewport.ResetHistory();
        _raBannerTimer.Stop();
        _raToastTimer.Stop();
        _raMeasuredTimer.Stop();
        _raLeaderboardTimer.Stop();
        _raBannerCard.IsVisible = false;
        _raToastCard.IsVisible = false;
        _raChallengePill.IsVisible = false;
        _raMeasuredPill.IsVisible = false;
        _raLeaderboardPill.IsVisible = false;
        _bootSplash.Dismiss();
        _pauseOverlay.IsVisible = false;
        _speedWheelOverlay.Dismiss();
        UpdateSpeedHotkeyVisuals();
        _drcPipBorder.IsVisible = false;
        if (_drcWindow != null)
        {
            try { _drcWindow.Close(); } catch { }
            _drcWindow = null;
        }
    }

    private void RefreshLocalization()
    {
        ToolTip.SetTip(_skinBtn, WiiULoc.T("HudSkinBtn"));
        if (!StormWiiUUiState.Instance.IsEmulationActive)
        {
            _skinLabel.Text = WiiULoc.T("HudSkinBtn");
        }
        else
        {
            var plat = StormWiiUUiState.Instance.Emulator.ActivePlatform;
            if (plat == StormPlatform.None) plat = StormPlatform.WiiU;
            var palette = WiiUConsoleSkinRenderer.ResolvePalette(plat, StormWiiUUiState.Instance.Settings);
            _skinLabel.Text = palette.DisplayName == "None" ? WiiULoc.T("SkinNoneLabel") : palette.DisplayName;
        }

        _ovLabel.Text = WiiULoc.T("HudOverlayBtn");
        ToolTip.SetTip(_ovBtn, _ovLabel.Text);
        _rwLabel.Text = WiiULoc.T("HudRewindBtn");
        UpdateFastForwardLabel();
        _fsLabel.Text = WiiULoc.T("HudFullscreenBtn");
        ToolTip.SetTip(_fsBtn, _fsLabel.Text);
        _svLabel.Text = WiiULoc.T("HudSaveStateBtn");
        ToolTip.SetTip(_svBtn, _svLabel.Text);
        _ldLabel.Text = WiiULoc.T("HudLoadStateBtn");
        _ssLabel.Text = WiiULoc.T("HudScreenshotBtn");
        ToolTip.SetTip(_ssBtn, _ssLabel.Text);
        _psLabel.Text = WiiULoc.T("HudPauseBtn");
        ToolTip.SetTip(_psBtn, _psLabel.Text);
        _exLabel.Text = WiiULoc.T("HudExitBtn");
        ToolTip.SetTip(_exBtn, _exLabel.Text);
        _shakeLabel.Text = WiiULoc.T("SwapTvDrcBtn");
        ToolTip.SetTip(_shakeBtn, _shakeLabel.Text);
        _drcWinLabel.Text = WiiULoc.T("OpenDrcWindowBtn");
        ToolTip.SetTip(_drcWinBtn, _drcWinLabel.Text);
        _fsExitBannerLabel.Text = WiiULoc.T("HudExitFullscreenBanner");
        UpdateHardcoreHudButtons();
    }

    private void UpdateFastForwardLabel()
    {
        UpdateSpeedHotkeyVisuals();
    }

    private void UpdateSpeedHotkeyVisuals()
    {
        var emu = StormWiiUUiState.Instance.Emulator;
        bool ffOn = emu.IsFastForward;
        bool rwOn = emu.IsRewindActive;
        _ffGestureHandler.SyncExternalActive(ffOn);
        _rwGestureHandler.SyncExternalActive(rwOn);

        string ffTxt = WiiULoc.Format("HudFastForwardFmt", ffOn ? emu.FastForwardMultiplier : 1.0f);
        _ffText.Text = ffTxt;
        ToolTip.SetTip(_ffBtn, ffTxt);
        Color ffAccent = Color.Parse("#F59E0B");
        _ffBtn.Background = new SolidColorBrush(Color.FromArgb(ffOn ? (byte)115 : (byte)40, ffAccent.R, ffAccent.G, ffAccent.B));
        _ffBtn.BorderBrush = new SolidColorBrush(Color.FromArgb(ffOn ? (byte)255 : (byte)100, ffAccent.R, ffAccent.G, ffAccent.B));
        _ffBtn.BorderThickness = new Thickness(ffOn ? 1.6 : 1.0);

        string rwTxt = rwOn ? WiiULoc.T("HudRewindActive") : WiiULoc.T("HudRewindBtn");
        _rwLabel.Text = rwTxt;
        if (!emu.IsHardcoreMode) ToolTip.SetTip(_rwBtn, rwTxt);
        Color rwAccent = Color.Parse("#38BDF8");
        _rwBtn.Background = new SolidColorBrush(Color.FromArgb(rwOn ? (byte)115 : (byte)40, rwAccent.R, rwAccent.G, rwAccent.B));
        _rwBtn.BorderBrush = new SolidColorBrush(Color.FromArgb(rwOn ? (byte)255 : (byte)100, rwAccent.R, rwAccent.G, rwAccent.B));
        _rwBtn.BorderThickness = new Thickness(rwOn ? 1.6 : 1.0);
    }

    private static void AttachSpeedHotkeyGestures(Button btn, SpeedHotkeyGestureHandler handler, Func<bool> activeGetter)
    {
        DispatcherTimer? holdTimer = null;
        btn.AddHandler(InputElement.PointerPressedEvent, (_, e) =>
        {
            if (!btn.IsEnabled) return;
            e.Handled = true;
            AuroraTactileFeedbackService.Instance.PlayClick();
            long nowMs = Environment.TickCount64;
            handler.OnPointerDown(nowMs, activeGetter());
            holdTimer?.Stop();
            holdTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(SpeedHotkeyGestureHandler.HoldThresholdMs) };
            holdTimer.Tick += (_, _) =>
            {
                holdTimer?.Stop();
                handler.OnHoldTimeout(Environment.TickCount64);
            };
            holdTimer.Start();
        }, RoutingStrategies.Tunnel);

        btn.AddHandler(InputElement.PointerReleasedEvent, (_, e) =>
        {
            e.Handled = true;
            holdTimer?.Stop();
            handler.OnPointerUp(Environment.TickCount64);
        }, RoutingStrategies.Tunnel);

        btn.PointerCaptureLost += (_, _) =>
        {
            holdTimer?.Stop();
            handler.OnPointerCancel();
        };
    }

    private void UpdateHardcoreHudButtons()
    {
        bool hc = StormWiiUUiState.Instance.Emulator.IsHardcoreMode;
        _rwBtn.IsEnabled = !hc;
        _rwBtn.Opacity = hc ? 0.42 : 1.0;
        ToolTip.SetTip(_rwBtn, hc ? WiiULoc.T("CoreRewindHardcoreBlocked") : WiiULoc.T("HudRewindBtn"));

        _ldBtn.IsEnabled = !hc;
        _ldBtn.Opacity = hc ? 0.42 : 1.0;
        ToolTip.SetTip(_ldBtn, hc ? WiiULoc.T("CoreLoadHardcoreBlocked") : WiiULoc.T("HudLoadStateBtn"));
    }

    private void ShowStartupBanner(RaGameSessionInfo session, bool hardcore)
    {
        Color accent = hardcore ? Color.Parse("#FACC15") : Color.Parse("#38BDF8");
        _raBannerCard.BorderBrush = new SolidColorBrush(accent);
        _raBannerTitle.Foreground = new SolidColorBrush(accent);
        _raBannerTitle.Text = hardcore ? WiiULoc.T("RaBannerHardcore") : WiiULoc.T("RaBannerCasual");
        _raBannerSub.Text = $"{session.GameTitle}  |  {session.UnlockedCount} / {session.TotalCount}";
        _raBannerCard.IsVisible = true;
        _raBannerTimer.Stop();
        _raBannerTimer.Start();
    }

    private void ShowUnlockToast(RaAchievementInfo ach, bool hardcore)
    {
        if (!StormWiiUUiState.Instance.Settings.RetroAchievementsNotifications) return;
        Color accent = hardcore ? Color.Parse("#FACC15") : Color.Parse("#38BDF8");
        _raToastCard.BorderBrush = new SolidColorBrush(accent);
        _raToastBadge.Foreground = new SolidColorBrush(accent);
        string modeTag = hardcore ? WiiULoc.T("RaBadgeHardcore") : WiiULoc.T("RaBadgeCasual");
        _raToastBadge.Text = WiiULoc.Format("RaTrophyUnlockedFmt", modeTag, ach.Points);
        _raToastTitle.Text = ach.Title;
        _raToastDesc.Text = ach.Description;
        _raToastCard.IsVisible = true;
        _raToastTimer.Stop();
        _raToastTimer.Start();
        AuroraTactileFeedbackService.Instance.PlayAchievementChime();
    }

    private void UpdateChallengePill(string title, bool isPrimed)
    {
        if (!StormWiiUUiState.Instance.Settings.RetroAchievementsChallengeIndicators)
        {
            _raChallengePill.IsVisible = false;
            return;
        }
        var primed = StormWiiUUiState.Instance.Emulator.GetPrimedAchievementsSnapshot();
        if (primed.Count == 0 && !isPrimed)
        {
            _raChallengePill.IsVisible = false;
            return;
        }
        _raChallengeText.Text = primed.Count > 1
            ? WiiULoc.Format("RaChallengeManyFmt", primed.Count, title)
            : WiiULoc.Format("RaChallengeSingleFmt", title);
        _raChallengePill.IsVisible = true;
    }

    private void ShowMeasuredPill(string title, int val, int target, string fmt)
    {
        if (!StormWiiUUiState.Instance.Settings.RetroAchievementsProgressIndicators) return;
        string progress = !string.IsNullOrWhiteSpace(fmt) ? fmt : $"{val}/{target}";
        _raMeasuredText.Text = $"{title}: {progress}";
        _raMeasuredPill.IsVisible = true;
        _raMeasuredTimer.Stop();
        _raMeasuredTimer.Start();
    }

    private void UpdateLeaderboardPill(string title, int score, string fmt, StormRaEventType type)
    {
        if (!StormWiiUUiState.Instance.Settings.RetroAchievementsShowLeaderboardPopups) return;
        string valText = !string.IsNullOrWhiteSpace(fmt) ? fmt : score.ToString();
        _raLeaderboardText.Text = type switch
        {
            StormRaEventType.LboardStarted => WiiULoc.Format("RaLbBannerFmt", title),
            StormRaEventType.LboardUpdated => $"{title}: {valText}",
            StormRaEventType.LboardTriggered => WiiULoc.Format("RaLbSubmittedFmt", title, valText),
            StormRaEventType.LboardCanceled => WiiULoc.Format("RaLbCanceledFmt", title),
            _ => $"{title}: {valText}",
        };
        _raLeaderboardPill.IsVisible = true;
        _raLeaderboardTimer.Stop();
        if (type is StormRaEventType.LboardTriggered or StormRaEventType.LboardCanceled)
        {
            _raLeaderboardTimer.Start();
        }
    }

    private void OnUiTick(object? sender, EventArgs e)
    {
        if (!StormWiiUUiState.Instance.IsEmulationActive || StormWiiUUiState.Instance.IsPaused) return;

        var emu = StormWiiUUiState.Instance.Emulator;
        emu.PollRaEvents();

        if (ShouldRunFgLoop())
        {
            EnsureFrameGenLoop();
        }
        else
        {
            _fgLoopActive = false;
        }

        if (!_fgLoopActive && !_fgLoopScheduled)
        {
            PushFrameToViewport();
        }

        uint gpMask = emu.Gamepad.PollButtonMask(out _, out _);
        uint visualMask = _keyboardMask | _pointerOverlayMask | _hudShakeMask | gpMask;
        if (visualMask != _lastOverlayMask)
        {
            _lastOverlayMask = visualMask;
            RefreshOverlayBitmapOnly(visualMask);
        }

        var metrics = StormWiiUUiState.Instance.LastMetrics;
        if (metrics.Width > 0)
        {
            string rumbleTxt = metrics.RumbleIntensity > 0.05f ? WiiULoc.T("HudRumbleSuffix") : string.Empty;
            string fgTxt = StormWiiUUiState.Instance.Settings.FrameGeneration ? " | FG 120" : string.Empty;
            _statsText.Text = $"{metrics.MeasuredFps:0.0} FPS{fgTxt} | {metrics.ActiveCore} ({metrics.Width}x{metrics.Height}){rumbleTxt}";
            if (_fpsHudOverlay.IsVisible)
            {
                _fpsHudText.Text = $"{metrics.MeasuredFps:0.0} FPS{fgTxt}  |  {metrics.FrameTimeMs:0.0} ms  |  {metrics.ActiveCore}";
            }
        }
    }

    private static bool ShouldRunFgLoop()
    {
        var st = StormWiiUUiState.Instance;
        return st.Settings.FrameGeneration &&
               st.IsEmulationActive &&
               !st.IsPaused &&
               st.Emulator.IsRunning &&
               !st.Emulator.IsPaused;
    }

    private void EnsureFrameGenLoop()
    {
        if (!ShouldRunFgLoop())
        {
            _fgLoopActive = false;
            return;
        }

        if (_fgLoopScheduled) return;
        if (TopLevel.GetTopLevel(this) == null) return;

        _fgLoopActive = true;
        ScheduleNextFgFrame();
    }

    private void ScheduleNextFgFrame()
    {
        if (_fgLoopScheduled) return;
        if (!ShouldRunFgLoop())
        {
            _fgLoopActive = false;
            return;
        }

        var top = TopLevel.GetTopLevel(this);
        if (top == null)
        {
            _fgLoopActive = false;
            return;
        }

        _fgLoopScheduled = true;
        top.RequestAnimationFrame(_ =>
        {
            _fgLoopScheduled = false;
            if (!ShouldRunFgLoop())
            {
                _fgLoopActive = false;
                return;
            }

            _fgLoopActive = true;
            PushFrameToViewport();
            ScheduleNextFgFrame();
        });
    }

    private void PushFrameToViewport()
    {
        var emu = StormWiiUUiState.Instance.Emulator;
        var settings = StormWiiUUiState.Instance.Settings;
        var effectiveFilter = emu.ResolveEffectiveVideoFilter(settings);

        var plat = emu.ActivePlatform == StormPlatform.None ? StormPlatform.WiiU : emu.ActivePlatform;
        var activeProf = settings.GetOverlayProfileForPlatform(plat);
        _lcdViewport.UpdateFromSession(
            emu,
            effectiveFilter,
            settings.FsrSharpness,
            settings.FsrQualityMode,
            settings.FrameGeneration,
            settings.Depth3dMode,
            settings.Depth3dStrength,
            activeProf.RetroArchShaderPath);

        if (_lcdViewport.SourceWidth > 0 && _lcdViewport.SourceHeight > 0 &&
            (_lcdW != _lcdViewport.SourceWidth || _lcdH != _lcdViewport.SourceHeight))
        {
            _lcdW = _lcdViewport.SourceWidth;
            _lcdH = _lcdViewport.SourceHeight;
            InvalidateStageVisuals(force: true);
        }

        bool showPip = emu.IsRunning &&
            (settings.DisplayMode is StormWiiUDisplayMode.PictureInPicture or StormWiiUDisplayMode.Split);
        _drcPipBorder.IsVisible = showPip;
        if (showPip)
        {
            PumpDrcPipFrame(emu);
        }
    }

    protected override void OnDetachedFromVisualTree(VisualTreeAttachmentEventArgs e)
    {
        _fgLoopActive = false;
        _fgLoopScheduled = false;
        base.OnDetachedFromVisualTree(e);
    }

    private void InvalidateStageVisuals(bool force)
    {
        int w = (int)Math.Round(_stageHost.Bounds.Width);
        int h = (int)Math.Round(_stageHost.Bounds.Height);
        if (w < 64 || h < 64) return;

        var settings = StormWiiUUiState.Instance.Settings;
        var plat = StormWiiUUiState.Instance.Emulator.ActivePlatform;
        if (plat == StormPlatform.None) plat = StormPlatform.WiiU;
        _shakeBtn.IsVisible = true;

        int natW = _lcdW > 0 ? _lcdW : 1280;
        int natH = _lcdH > 0 ? _lcdH : 720;

        var palette = WiiUConsoleSkinRenderer.ResolvePalette(plat, settings);
        _skinLabel.Text = palette.DisplayName == "None" ? WiiULoc.T("SkinNoneLabel") : palette.DisplayName;

        var vp = WiiUConsoleSkinRenderer.ComputeScreenViewport(w, h, natW, natH, plat, settings);
        _lastViewportRect = vp;
        var activeProf = settings.GetOverlayProfileForPlatform(plat);
        int rot = activeProf.ScreenRect?.RotationDeg ?? 0;
        bool rotSwap = rot == 90 || rot == 270;
        double imgW = rotSwap ? vp.Height : vp.Width;
        double imgH = rotSwap ? vp.Width : vp.Height;
        double imgX = vp.X + (vp.Width - imgW) * 0.5;
        double imgY = vp.Y + (vp.Height - imgH) * 0.5;

        _lcdViewport.Width = imgW;
        _lcdViewport.Height = imgH;
        _lcdViewport.Margin = new Thickness(imgX, imgY, 0, 0);
        _lcdViewport.RenderTransformOrigin = new RelativePoint(0.5, 0.5, RelativeUnit.Relative);
        _lcdViewport.RenderTransform = rot != 0 ? new RotateTransform(rot) : null;
        _lcdViewport.InvalidateVisual();

        var prof = settings.GetOverlayProfileForPlatform(plat);
        bool hideSkin = WiiUConsoleSkinRenderer.ShouldHideSkinForScreen(plat, settings);
        bool showBezel = hideSkin &&
                         prof.BezelTheme != SystemBezelTheme.None &&
                         (prof.ScreenRect?.ScreenPreset ?? 0) != 2 &&
                         !(StormWiiUUiState.Instance.IsFullscreen && (prof.ScreenRect?.HideSkinInFullscreen ?? true));

        _chassisImage.IsVisible = !hideSkin || showBezel;
        string skinKey = $"{w}x{h}|{plat}|{settings.ConsoleSkinEnabled}|{palette.DisplayName}|{settings.SkinNightDimming}|{hideSkin}|{showBezel}|{prof.BezelTheme}|{prof.CustomBezelPath}|{prof.BezelDimmingPercent}|{vp.X},{vp.Y},{vp.Width},{vp.Height}";
        if ((!hideSkin || showBezel) && (force || skinKey != _lastSkinKey || _lastSkinPlatform != plat))
        {
            _lastSkinKey = skinKey;
            _lastSkinPlatform = plat;
            _chassisImage.Source = !hideSkin
                ? WiiUConsoleSkinRenderer.RenderChassisBitmap(w, h, vp, plat, palette, settings.SkinNightDimming)
                : WiiUBezelRenderer.RenderBezelBitmap(w, h, vp, plat, prof);
        }

        string ovKey = $"{w}x{h}|{plat}|{prof.OverlayLayout}|{prof.ButtonStyle}|{prof.Opacity:0.00}|{prof.Scale:0.00}|{prof.ShowControlsDeck}|{prof.ShowPlatformActions}|{prof.ShowTurboButtons}|{prof.SeparateABButtons}|{prof.AbSpacingPercent}|{prof.BezelTheme}|{vp.X},{vp.Y}";
        if (force || ovKey != _lastOverlayKey)
        {
            _lastOverlayKey = ovKey;
            _hitboxes = WiiUOverlayRenderer.ComputeHitboxes(w, h, prof, plat);
            RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
        }
    }

    private void RefreshOverlayBitmapOnly(uint pressedMask)
    {
        int w = (int)Math.Round(_stageHost.Bounds.Width);
        int h = (int)Math.Round(_stageHost.Bounds.Height);
        if (w < 64 || h < 64) return;

        var settings = StormWiiUUiState.Instance.Settings;
        var plat = StormWiiUUiState.Instance.Emulator.ActivePlatform;
        if (plat == StormPlatform.None) plat = StormPlatform.WiiU;
        var prof = settings.GetOverlayProfileForPlatform(plat);
        var vp = _lastViewportRect.Width > 0
            ? _lastViewportRect
            : new Rect(_lcdViewport.Margin.Left, _lcdViewport.Margin.Top, _lcdViewport.Width, _lcdViewport.Height);
        _overlayImage.Source = WiiUOverlayRenderer.RenderOverlayBitmap(
            w, h, vp, plat, prof, pressedMask, _pointerOverlayTurboMask,
            hideControlsDeck: !settings.ShowTouchControls,
            stickLx: _overlayLx, stickLy: _overlayLy,
            stickRx: _overlayRx, stickRy: _overlayRy,
            drcSwapped: StormWiiUUiState.Instance.Emulator.IsDrcSwappedOnTv);
    }

    private void OnOverlayPointerPressed(object? sender, PointerPressedEventArgs e)
    {
        Focus();
        _isPointerDownOnOverlay = true;
        e.Pointer.Capture(_overlayImage);
        Point pos = e.GetPosition(_overlayImage);
        _activeStickDrag = OverlayHitboxKind.Button;
        foreach (var hb in _hitboxes)
        {
            if (!hb.Bounds.Contains(pos)) continue;
            if (hb.Kind == OverlayHitboxKind.TvSwap)
            {
                ToggleDrcSwap();
                return;
            }
            if (hb.Kind is OverlayHitboxKind.LeftStick or OverlayHitboxKind.RightStick)
            {
                _activeStickDrag = hb.Kind;
                _activeStickBounds = hb.Bounds;
                UpdateStickDrag(pos);
                return;
            }
        }
        UpdatePointerHit(pos);
        UpdateDrcViewportTouch(pos, pressed: true);
    }

    private void OnOverlayPointerMoved(object? sender, PointerEventArgs e)
    {
        if (_isPointerDownOnOverlay)
        {
            Point pos = e.GetPosition(_overlayImage);
            if (_activeStickDrag is OverlayHitboxKind.LeftStick or OverlayHitboxKind.RightStick)
            {
                UpdateStickDrag(pos);
                return;
            }
            UpdatePointerHit(pos);
            UpdateDrcViewportTouch(pos, pressed: true);
        }
    }

    private void UpdateStickDrag(Point pos)
    {
        float cx = (float)_activeStickBounds.Center.X;
        float cy = (float)_activeStickBounds.Center.Y;
        float maxR = (float)Math.Max(8.0, _activeStickBounds.Width * 0.44);
        float dx = (float)pos.X - cx;
        float dy = (float)pos.Y - cy;
        float dist = MathF.Sqrt(dx * dx + dy * dy);
        if (dist > maxR)
        {
            float s = maxR / dist;
            dx *= s;
            dy *= s;
        }
        float nx = Math.Clamp(dx / maxR, -1f, 1f);
        float ny = Math.Clamp(-dy / maxR, -1f, 1f);
        if (_activeStickDrag == OverlayHitboxKind.LeftStick) { _overlayLx = nx; _overlayLy = ny; }
        else { _overlayRx = nx; _overlayRy = ny; }
        StormWiiUUiState.Instance.Emulator.SetOverlaySticks(_overlayLx, _overlayLy, _overlayRx, _overlayRy);
        RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
    }

    private void OnOverlayPointerReleased(object? sender, PointerReleasedEventArgs e)
    {
        if (e.Pointer.Captured == _overlayImage)
        {
            e.Pointer.Capture(null);
        }
        UpdateDrcViewportTouch(e.GetPosition(_overlayImage), pressed: false);
        ReleaseOverlayButtons();
    }

    private void UpdateDrcViewportTouch(Point p, bool pressed)
    {
        var emu = StormWiiUUiState.Instance.Emulator;
        var st = StormWiiUUiState.Instance.Settings;
        bool mainIsDrc = emu.IsDrcSwappedOnTv || st.DisplayMode == StormWiiUDisplayMode.DrcOnly;
        if (!mainIsDrc || _hitboxes.Any(hb => hb.Bounds.Contains(p)))
        {
            return;
        }
        var vp = _lastViewportRect;
        if (vp.Width <= 1 || vp.Height <= 1) return;
        float nx = (float)Math.Clamp((p.X - vp.X) / vp.Width, 0.0, 1.0);
        float ny = (float)Math.Clamp((p.Y - vp.Y) / vp.Height, 0.0, 1.0);
        emu.SetDrcTouch(nx, ny, pressed && vp.Contains(p));
    }

    private void OnDrcPipPointerPressed(object? sender, PointerPressedEventArgs e)
    {
        _drcPipPointerDown = true;
        ForwardPipTouch(e, true);
    }

    private void OnDrcPipPointerMoved(object? sender, PointerEventArgs e)
    {
        if (_drcPipPointerDown) ForwardPipTouch(e, true);
    }

    private void ForwardPipTouch(PointerEventArgs e, bool down)
    {
        Rect b = _drcPipImage.Bounds;
        if (b.Width <= 1 || b.Height <= 1) return;
        Point pt = e.GetPosition(_drcPipImage);
        StormWiiUUiState.Instance.Emulator.SetDrcTouch(
            Math.Clamp((float)(pt.X / b.Width), 0f, 1f),
            Math.Clamp((float)(pt.Y / b.Height), 0f, 1f),
            down);
    }

    private unsafe void PumpDrcPipFrame(WiiUEmulatorSession emu)
    {
        if (!emu.CopyLatestDrcFrameBgra(ref _drcPipBgra, out int w, out int h, out long seq)) return;
        if (seq == _drcPipSeq || w <= 0 || h <= 0) return;
        _drcPipSeq = seq;
        if (_drcPipBitmap == null || _drcPipBitmap.PixelSize.Width != w || _drcPipBitmap.PixelSize.Height != h)
        {
            _drcPipBitmap?.Dispose();
            _drcPipBitmap = new WriteableBitmap(new PixelSize(w, h), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Opaque);
            _drcPipImage.Source = _drcPipBitmap;
        }
        using (var fb = _drcPipBitmap.Lock())
        {
            fixed (byte* src = _drcPipBgra)
            {
                Buffer.MemoryCopy(src, (void*)fb.Address, fb.RowBytes * h, Math.Min(_drcPipBgra.Length, fb.RowBytes * h));
            }
        }
        _drcPipImage.InvalidateVisual();
    }

    private void ReleaseOverlayButtons()
    {
        _isPointerDownOnOverlay = false;
        _pointerOverlayMask = 0;
        _pointerOverlayTurboMask = 0;
        if (_activeStickDrag is OverlayHitboxKind.LeftStick or OverlayHitboxKind.RightStick)
        {
            if (_activeStickDrag == OverlayHitboxKind.LeftStick) { _overlayLx = 0f; _overlayLy = 0f; }
            else { _overlayRx = 0f; _overlayRy = 0f; }
            StormWiiUUiState.Instance.Emulator.SetOverlaySticks(_overlayLx, _overlayLy, _overlayRx, _overlayRy);
            _activeStickDrag = OverlayHitboxKind.Button;
        }
        PushMasks();
        RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
    }

    private void UpdatePointerHit(Point p)
    {
        uint mask = 0;
        uint turboMask = 0;
        foreach (var hb in _hitboxes)
        {
            if (hb.Bounds.Contains(p))
            {
                if (hb.IsTurbo) turboMask |= (uint)hb.Key;
                else mask |= (uint)hb.Key;
            }
        }
        if (mask != _pointerOverlayMask || turboMask != _pointerOverlayTurboMask)
        {
            _pointerOverlayMask = mask;
            _pointerOverlayTurboMask = turboMask;
            PushMasks();
            RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
        }
    }

    private void OnStagePointerMoved(object? sender, PointerEventArgs e)
    {
        if (!StormWiiUUiState.Instance.IsFullscreen)
        {
            if (_fsExitBanner.IsVisible) _fsExitBanner.IsVisible = false;
            return;
        }

        Point pos = e.GetPosition(_stageHost);
        if (pos.Y <= 54)
        {
            if (!_fsExitBanner.IsVisible) _fsExitBanner.IsVisible = true;
        }
        else if (pos.Y > 74 && _fsExitBanner.IsVisible)
        {
            _fsExitBanner.IsVisible = false;
        }
    }

    private void PushMasks()
    {
        var emu = StormWiiUUiState.Instance.Emulator;
        emu.SetKeyboardMask(_keyboardMask);
        emu.SetKeyboardMaskP2(_keyboardMaskP2);
        emu.SetOverlayMask(_pointerOverlayMask | _hudShakeMask);
        emu.SetKeyboardTurboMask(_keyboardTurboMask);
        emu.SetOverlayTurboMask(_pointerOverlayTurboMask);
    }

    private void ToggleDrcSwap()
    {
        var emu = StormWiiUUiState.Instance.Emulator;
        bool next = !emu.IsDrcSwappedOnTv;
        emu.SetDrcSwap(next);
        StormWiiUUiState.Instance.NotifyStatus(next ? "Showing GamePad (DRC) on main view" : "Showing TV on main view");
        Focus();
    }

    private void OpenSecondDrcWindow()
    {
        if (_drcWindow == null)
        {
            _drcWindow = new GamePadDrcWindow();
            _drcWindow.Closed += (_, _) => _drcWindow = null;
            _drcWindow.Show();
        }
        else
        {
            _drcWindow.Activate();
        }
    }

    private void ToggleSecondDrcWindow()
    {
        if (_drcWindow == null) OpenSecondDrcWindow();
        else { _drcWindow.Close(); _drcWindow = null; }
        Focus();
    }

    private async void TogglePhoneDrcCompanion()
    {
        var emu = StormWiiUUiState.Instance.Emulator;
        var s = StormWiiUUiState.Instance.Settings;
        if (emu.DrcCompanion.IsActive)
        {
            emu.DrcCompanion.Stop();
            _drcPhoneLabel.Text = "Phone DRC";
            StormWiiUUiState.Instance.NotifyStatus(WiiULoc.T("DrcBridgeStatusIdle"));
        }
        else
        {
            string title = StormWiiUUiState.Instance.SelectedRom?.GetDisplayTitle() ?? "Wii U GamePad";
            bool ok = await emu.DrcCompanion.StartAsync(emu.NativeContext, title, s.EnableDrcCompanionRelay);
            _drcPhoneLabel.Text = ok && !string.IsNullOrWhiteSpace(emu.DrcCompanion.RoomCode)
                ? $"Phone: {emu.DrcCompanion.RoomCode}"
                : "Phone DRC";
            StormWiiUUiState.Instance.NotifyStatus(emu.DrcCompanion.StatusMessage);
        }
        Focus();
    }

    private void OnViewKeyDown(object? sender, KeyEventArgs e)
    {
        if (e.Source is TextBox || TopLevel.GetTopLevel(this)?.FocusManager?.GetFocusedElement() is TextBox)
        {
            return;
        }

        var settings = StormWiiUUiState.Instance.Settings;
        if (e.Key == Key.Escape || MatchesBindingOrDefault(e.Key, settings.KeyBindings, "Pause", Key.P))
        {
            TogglePauseMenu();
            e.Handled = true;
            return;
        }
        if (_pauseOverlay.IsVisible)
        {
            return;
        }

        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "ShowFps", Key.F3))
        {
            settings.ShowFpsOverlay = !settings.ShowFpsOverlay;
            _fpsHudOverlay.IsVisible = settings.ShowFpsOverlay;
            StormWiiUUiState.Instance.SaveSettings();
            StormWiiUUiState.Instance.NotifyStatus(WiiULoc.T(settings.ShowFpsOverlay ? "HudFpsOverlayOn" : "HudFpsOverlayOff"));
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "QuickSave", Key.F5))
        {
            PerformQuickSave(_activeSlot);
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "SlotPrev", Key.F6))
        {
            _activeSlot = (_activeSlot + WiiUEmulatorSession.SavestateSlotCount - 1) % WiiUEmulatorSession.SavestateSlotCount;
            StormWiiUUiState.Instance.NotifyStatus(WiiULoc.Format("HudSlotSelectedFmt", _activeSlot + 1));
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "SlotNext", Key.F7))
        {
            _activeSlot = (_activeSlot + 1) % WiiUEmulatorSession.SavestateSlotCount;
            StormWiiUUiState.Instance.NotifyStatus(WiiULoc.Format("HudSlotSelectedFmt", _activeSlot + 1));
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "QuickLoad", Key.F8))
        {
            PerformQuickLoad(_activeSlot);
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "Reset", Key.F9))
        {
            StormWiiUUiState.Instance.Emulator.Reset();
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "Screenshot", Key.F12))
        {
            TakeScreenshot();
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "Mute", Key.M))
        {
            settings.AudioMuted = !settings.AudioMuted;
            StormWiiUUiState.Instance.SaveSettings();
            StormWiiUUiState.Instance.NotifyStatus(WiiULoc.T(settings.AudioMuted ? "HudAudioMuted" : "HudAudioUnmuted"));
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "VolumeUp") ||
            ((e.KeyModifiers & KeyModifiers.Control) == 0 && e.Key is Key.VolumeUp or Key.OemPlus or Key.Add))
        {
            settings.MasterVolume = Math.Clamp((float)Math.Round(settings.MasterVolume + 0.1f, 2), 0.0f, 2.0f);
            settings.AudioMuted = false;
            StormWiiUUiState.Instance.SaveSettings();
            StormWiiUUiState.Instance.NotifyStatus(WiiULoc.Format("HudVolumeFmt", (int)Math.Round(settings.MasterVolume * 100)));
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "VolumeDown") ||
            ((e.KeyModifiers & KeyModifiers.Control) == 0 && e.Key is Key.VolumeDown or Key.OemMinus or Key.Subtract))
        {
            settings.MasterVolume = Math.Clamp((float)Math.Round(settings.MasterVolume - 0.1f, 2), 0.0f, 2.0f);
            StormWiiUUiState.Instance.SaveSettings();
            StormWiiUUiState.Instance.NotifyStatus(WiiULoc.Format("HudVolumeFmt", (int)Math.Round(settings.MasterVolume * 100)));
            e.Handled = true;
            return;
        }

        if (MatchesBinding(e.Key, settings.KeyBindings, "OpenMenu"))
        {
            TogglePauseMenu();
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "ToggleTouchControls"))
        {
            settings.ShowTouchControls = !settings.ShowTouchControls;
            RefreshOverlayBitmapOnly(0);
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "LockScreenView"))
        {
            settings.ScreenViewLocked = !settings.ScreenViewLocked;
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "HoldFastForward"))
        {
            var emu = StormWiiUUiState.Instance.Emulator;
            if (!emu.IsFastForward) { emu.SetFastForward(true, settings.FastForwardMultiplier); UpdateFastForwardLabel(); }
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "FastForward"))
        {
            var emu = StormWiiUUiState.Instance.Emulator;
            if (string.Equals(settings.FastForwardMode, "hold", StringComparison.OrdinalIgnoreCase))
            {
                if (!emu.IsFastForward) { emu.SetFastForward(true, settings.FastForwardMultiplier); UpdateFastForwardLabel(); }
            }
            else
            {
                ToggleFastForward();
            }
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "DrcSwap", Key.Tab))
        {
            ToggleDrcSwap();
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "Rewind"))
        {
            PerformRewind();
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "SlowMotion"))
        {
            HandleGamepadHotkey("SlowMotion");
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "FrameAdvance"))
        {
            HandleGamepadHotkey("FrameAdvance");
            e.Handled = true;
            return;
        }

        uint bit = MapKeyToMask(e.Key, settings.KeyBindings);
        uint turboBit = MapKeyToTurboMask(e.Key, settings.KeyBindings);
        uint bitP2 = settings.KeyBindingsP2 != null ? MapKeyToMask(e.Key, settings.KeyBindingsP2) : 0;
        if (bit != 0 || turboBit != 0 || bitP2 != 0)
        {
            _keyboardMask |= bit;
            _keyboardMaskP2 |= bitP2;
            _keyboardTurboMask |= turboBit;
            PushMasks();
            e.Handled = true;
        }
    }

    private void OnViewKeyUp(object? sender, KeyEventArgs e)
    {
        if (_pauseOverlay.IsVisible || e.Source is TextBox || TopLevel.GetTopLevel(this)?.FocusManager?.GetFocusedElement() is TextBox)
        {
            return;
        }
        var settings = StormWiiUUiState.Instance.Settings;
        if (MatchesBinding(e.Key, settings.KeyBindings, "HoldFastForward"))
        {
            StormWiiUUiState.Instance.Emulator.SetFastForward(false, 1.0f);
            UpdateFastForwardLabel();
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "FastForward") &&
            string.Equals(settings.FastForwardMode, "hold", StringComparison.OrdinalIgnoreCase))
        {
            StormWiiUUiState.Instance.Emulator.SetFastForward(false, 1.0f);
            UpdateFastForwardLabel();
            e.Handled = true;
            return;
        }

        uint bit = MapKeyToMask(e.Key, settings.KeyBindings);
        uint turboBit = MapKeyToTurboMask(e.Key, settings.KeyBindings);
        uint bitP2 = settings.KeyBindingsP2 != null ? MapKeyToMask(e.Key, settings.KeyBindingsP2) : 0;
        if (bit != 0 || turboBit != 0 || bitP2 != 0)
        {
            _keyboardMask &= ~bit;
            _keyboardMaskP2 &= ~bitP2;
            _keyboardTurboMask &= ~turboBit;
            PushMasks();
            e.Handled = true;
        }
    }

    private void HandleGamepadHotkey(string action)
    {
        if (!StormWiiUUiState.Instance.IsEmulationActive) return;
        var emu = StormWiiUUiState.Instance.Emulator;
        var settings = StormWiiUUiState.Instance.Settings;
        switch (action)
        {
            case "Pause":
                TogglePauseMenu();
                break;
            case "FastForward":
                if (!_pauseOverlay.IsVisible) ToggleFastForward();
                break;
            case "SlowMotion":
                emu.ToggleSlowMotion();
                StormWiiUUiState.Instance.NotifyStatus(WiiULoc.T(emu.IsSlowMotion ? "HudSlowMotionOn" : "HudSlowMotionOff"));
                break;
            case "FrameAdvance":
                emu.StepSingleFrame();
                PushFrameToViewport();
                StormWiiUUiState.Instance.NotifyStatus(WiiULoc.T("HudFrameAdvance"));
                break;
            case "QuickSave":
                PerformQuickSave(_activeSlot);
                break;
            case "QuickLoad":
                PerformQuickLoad(_activeSlot);
                break;
            case "SaveSlotPrev":
                _activeSlot = (_activeSlot + WiiUEmulatorSession.SavestateSlotCount - 1) % WiiUEmulatorSession.SavestateSlotCount;
                StormWiiUUiState.Instance.NotifyStatus(WiiULoc.Format("HudSlotSelectedFmt", _activeSlot + 1));
                break;
            case "SaveSlotNext":
                _activeSlot = (_activeSlot + 1) % WiiUEmulatorSession.SavestateSlotCount;
                StormWiiUUiState.Instance.NotifyStatus(WiiULoc.Format("HudSlotSelectedFmt", _activeSlot + 1));
                break;
            case "Screenshot":
                TakeScreenshot();
                break;
            case "MuteAudio":
                settings.AudioMuted = !settings.AudioMuted;
                StormWiiUUiState.Instance.SaveSettings();
                StormWiiUUiState.Instance.NotifyStatus(WiiULoc.T(settings.AudioMuted ? "HudAudioMuted" : "HudAudioUnmuted"));
                break;
            case "DrcSwap":
                ToggleDrcSwap();
                break;
            case "Rewind":
                PerformRewind();
                break;
        }
    }

    private static uint MapKeyToTurboMask(Key key, Dictionary<string, string> map)
    {
        if (MatchesBinding(key, map, "TurboA")) return (uint)StormKeyMask.A;
        if (MatchesBinding(key, map, "TurboB")) return (uint)StormKeyMask.B;
        return 0;
    }

    private static bool MatchesBinding(Key key, Dictionary<string, string> map, string action)
    {
        return map.TryGetValue(action, out string? name) &&
               Enum.TryParse<Key>(name, true, out var parsed) &&
               parsed == key;
    }

    private static bool MatchesBindingOrDefault(Key key, Dictionary<string, string> map, string action, Key fallback)
    {
        if (map.TryGetValue(action, out string? name) && Enum.TryParse<Key>(name, true, out var parsed))
        {
            return parsed == key;
        }
        return key == fallback;
    }

    private static uint MapKeyToMask(Key key, Dictionary<string, string> map)
    {
        if (MatchesBinding(key, map, "Up")) return (uint)StormKeyMask.Up;
        if (MatchesBinding(key, map, "Down")) return (uint)StormKeyMask.Down;
        if (MatchesBinding(key, map, "Left")) return (uint)StormKeyMask.Left;
        if (MatchesBinding(key, map, "Right")) return (uint)StormKeyMask.Right;
        if (MatchesBinding(key, map, "A")) return (uint)StormKeyMask.A;
        if (MatchesBinding(key, map, "B")) return (uint)StormKeyMask.B;
        if (MatchesBinding(key, map, "X")) return (uint)StormKeyMask.X;
        if (MatchesBinding(key, map, "Y")) return (uint)StormKeyMask.Y;
        if (MatchesBinding(key, map, "L")) return (uint)StormKeyMask.L;
        if (MatchesBinding(key, map, "R")) return (uint)StormKeyMask.R;
        if (MatchesBinding(key, map, "ZL")) return (uint)StormKeyMask.ZL;
        if (MatchesBinding(key, map, "ZR")) return (uint)StormKeyMask.ZR;
        if (MatchesBinding(key, map, "Plus") || MatchesBinding(key, map, "Start")) return (uint)StormKeyMask.Plus;
        if (MatchesBinding(key, map, "Minus") || MatchesBinding(key, map, "Select")) return (uint)StormKeyMask.Minus;
        if (MatchesBinding(key, map, "Mic")) return (uint)StormKeyMask.Mic;
        if (MatchesBinding(key, map, "Power")) return (uint)StormKeyMask.Power;
        return 0;
    }

    private void CyclePlatformSkin()
    {
        var s = StormWiiUUiState.Instance.Settings;
        var plat = StormWiiUUiState.Instance.Emulator.ActivePlatform;
        if (!s.ConsoleSkinEnabled)
        {
            s.ConsoleSkinEnabled = true;
            if (plat == StormPlatform.WiiUeShop && s.WiiUeShopConsoleSkin == WiiUeShopConsoleSkin.None) s.WiiUeShopConsoleSkin = WiiUeShopConsoleSkin.ClassicBlue;
            else if (plat == StormPlatform.WiiUHomebrew && s.WiiUHomebrewConsoleSkin == WiiUHomebrewConsoleSkin.None) s.WiiUHomebrewConsoleSkin = WiiUHomebrewConsoleSkin.AromaCyan;
            else if (s.WiiUConsoleSkin == WiiUConsoleSkin.None) s.WiiUConsoleSkin = WiiUConsoleSkin.DeluxeBlack;
            StormWiiUUiState.Instance.NotifySkinOrOverlayChanged();
            Focus();
            return;
        }

        bool turnedOff = false;
        switch (plat)
        {
            case StormPlatform.WiiUeShop:
                s.WiiUeShopConsoleSkin = (WiiUeShopConsoleSkin)(((int)s.WiiUeShopConsoleSkin + 1) % Enum.GetValues<WiiUeShopConsoleSkin>().Length);
                turnedOff = s.WiiUeShopConsoleSkin == WiiUeShopConsoleSkin.None;
                break;
            case StormPlatform.WiiUHomebrew:
                s.WiiUHomebrewConsoleSkin = (WiiUHomebrewConsoleSkin)(((int)s.WiiUHomebrewConsoleSkin + 1) % Enum.GetValues<WiiUHomebrewConsoleSkin>().Length);
                turnedOff = s.WiiUHomebrewConsoleSkin == WiiUHomebrewConsoleSkin.None;
                break;
            default:
                s.WiiUConsoleSkin = (WiiUConsoleSkin)(((int)s.WiiUConsoleSkin + 1) % Enum.GetValues<WiiUConsoleSkin>().Length);
                turnedOff = s.WiiUConsoleSkin == WiiUConsoleSkin.None;
                break;
        }
        if (turnedOff) s.ConsoleSkinEnabled = false;
        StormWiiUUiState.Instance.NotifySkinOrOverlayChanged();
        Focus();
    }

    private void ToggleControlsDeck()
    {
        var plat = StormWiiUUiState.Instance.Emulator.ActivePlatform;
        if (plat == StormPlatform.None) plat = StormPlatform.WiiU;
        var prof = StormWiiUUiState.Instance.Settings.GetOverlayProfileForPlatform(plat);
        prof.ShowControlsDeck = !prof.ShowControlsDeck;
        StormWiiUUiState.Instance.NotifySkinOrOverlayChanged();
        Focus();
    }

    private void ToggleFastForward()
    {
        var emu = StormWiiUUiState.Instance.Emulator;
        bool next = !emu.IsFastForward;
        float mult = StormWiiUUiState.Instance.Settings.FastForwardMultiplier;
        emu.SetFastForward(next, mult);
        UpdateFastForwardLabel();
        Focus();
    }

    private void TogglePauseMenu() => SetPauseOverlay(!_pauseOverlay.IsVisible);

    private void SetPauseOverlay(bool open)
    {
        _pauseOverlay.IsVisible = open;
        if (open)
        {
            _speedWheelOverlay.Dismiss();
            _keyboardMask = 0;
            _keyboardMaskP2 = 0;
            _pointerOverlayMask = 0;
            PushMasks();
        }
        StormWiiUUiState.Instance.SetPaused(open);
        UpdateSpeedHotkeyVisuals();
        if (open)
        {
            _fgLoopActive = false;
            _pauseOverlay.RefreshOnOpen();
        }
        else
        {
            EnsureFrameGenLoop();
            Focus();
        }
    }

    private void PerformQuickSave(int slot)
    {
        _activeSlot = slot;
        var emu = StormWiiUUiState.Instance.Emulator;
        if (emu.SaveState(slot))
        {
            byte[] snap = [];
            emu.CopyCurrentFrameBgra(ref snap, out int w, out int h);
            if (snap.Length > 0)
            {
                string thumbPath = StormWiiUPaths.GetSaveStateThumbnailPath(emu.ActiveRomKey, slot);
                BitmapHelper.SaveBgraPng(snap, w, h, thumbPath);
            }
            AuroraTactileFeedbackService.Instance.PlayAchievementChime();
        }
    }

    private void PerformQuickLoad(int slot)
    {
        if (StormWiiUUiState.Instance.Emulator.IsHardcoreMode ||
            !StormWiiUUiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("loadstate"))
        {
            StormWiiUUiState.Instance.NotifyStatus(WiiULoc.T("CoreLoadHardcoreBlocked"));
            return;
        }
        _activeSlot = slot;
        if (StormWiiUUiState.Instance.Emulator.LoadState(slot))
        {
            PushFrameToViewport();
            if (_pauseOverlay.IsVisible)
            {
                SetPauseOverlay(false);
            }
            AuroraTactileFeedbackService.Instance.PlayClick();
        }
    }

    private void PerformRewind()
    {
        if (StormWiiUUiState.Instance.Emulator.IsHardcoreMode ||
            !StormWiiUUiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("rewind"))
        {
            StormWiiUUiState.Instance.NotifyStatus(WiiULoc.T("CoreRewindHardcoreBlocked"));
            return;
        }
        if (StormWiiUUiState.Instance.Emulator.RewindStep())
        {
            PushFrameToViewport();
            StormWiiUUiState.Instance.NotifyStatus(WiiULoc.T("HudRewindDone"));
        }
    }

    private void TakeScreenshot()
    {
        try
        {
            byte[] snap = [];
            int bytes = StormWiiUUiState.Instance.Emulator.CopyCurrentFrameBgra(ref snap, out int w, out int h);
            if (bytes <= 0) return;
            string key = StormWiiUPaths.SanitizeFileKey(StormWiiUUiState.Instance.Emulator.ActiveRomKey);
            string file = Path.Combine(StormWiiUPaths.ScreenshotsDirectory, $"{key}_{DateTime.Now:yyyyMMdd_HHmmss}.png");
            BitmapHelper.SaveBgraPng(snap, w, h, file);
            AuroraTactileFeedbackService.Instance.PlayAchievementChime();
            StormWiiUUiState.Instance.NotifyStatus(WiiULoc.Format("HudScreenshotSavedFmt", Path.GetFileName(file)));
        }
        catch (Exception ex)
        {
            StormWiiUUiState.Instance.NotifyStatus(WiiULoc.Format("HudScreenshotErrFmt", ex.Message));
        }
    }

    private static (TextBlock Label, Button Btn) CreateHudPill(AuroraIconKind icon, string text, Color accent, Action onClick)
    {
        var btn = new Button
        {
            Height = 28,
            Margin = new Thickness(0, 2, 6, 2),
            Padding = new Thickness(8, 2),
            Background = new SolidColorBrush(Color.FromArgb(40, accent.R, accent.G, accent.B)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(100, accent.R, accent.G, accent.B)),
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(7),
            Cursor = new Cursor(StandardCursorType.Hand),
            VerticalAlignment = VerticalAlignment.Center
        };
        ToolTip.SetTip(btn, text);
        var s = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 5, VerticalAlignment = VerticalAlignment.Center };
        s.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        var tb = new TextBlock { Text = text, FontSize = 11, FontWeight = FontWeight.Medium, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        s.Children.Add(tb);
        btn.Content = s;
        btn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        return (tb, btn);
    }
}
