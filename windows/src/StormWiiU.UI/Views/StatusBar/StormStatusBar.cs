// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormWiiU.Core.Engine;
using StormWiiU.Core.Library;
using StormWiiU.Core.Localization;
using StormWiiU.Core.Configuration;
using StormWiiU.Core.Native;
using StormWiiU.UI.Common;
using StormWiiU.UI.Views.Emulation;

namespace StormWiiU.UI.Views.StatusBar;

public class StormStatusBar : Border
{
    private readonly TextBlock _countText;
    private readonly TextBlock _gpuText;
    private readonly TextBlock _audioText;
    private readonly TextBlock _statusText;
    private readonly TextBlock _clockText;
    private readonly DispatcherTimer _timer;
    private long _lastMetricsPostTickMs;
    private long _notificationUntilTickMs;

    public StormStatusBar()
    {
        Height = 28;
        BorderThickness = new Thickness(0, 1, 0, 0);
        Padding = new Thickness(14, 0);

        var grid = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto") };

        var leftStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        leftStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.LibraryGrid, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        _countText = new TextBlock { Text = GbcaLoc.FormatGamesCount(0), FontSize = 11, VerticalAlignment = VerticalAlignment.Center };
        leftStack.Children.Add(_countText);
        grid.Children.Add(leftStack);

        var midStack = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 16,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };

        var gpuRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 4 };
        gpuRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.VulkanFlame, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        _gpuText = new TextBlock { Text = FormatGpuPillText(), FontSize = 10.5, VerticalAlignment = VerticalAlignment.Center };
        gpuRow.Children.Add(_gpuText);
        midStack.Children.Add(gpuRow);

        var audioRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 4 };
        audioRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.AudioWaveDsp, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        _audioText = new TextBlock { Text = FormatAudioText(null), FontSize = 10.5, VerticalAlignment = VerticalAlignment.Center };
        audioRow.Children.Add(_audioText);
        midStack.Children.Add(audioRow);

        var msgRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 4 };
        msgRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.ShieldVerified, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        _statusText = new TextBlock { Text = GbcaLoc.T("StatusCoresReady"), FontSize = 10.5, VerticalAlignment = VerticalAlignment.Center };
        msgRow.Children.Add(_statusText);
        midStack.Children.Add(msgRow);

        grid.Children.Add(midStack);
        Grid.SetColumn(midStack, 1);

        _clockText = new TextBlock
        {
            Text = $"{DateTime.Now:dd.MM.yyyy HH:mm}",
            FontSize = 11,
            VerticalAlignment = VerticalAlignment.Center
        };
        grid.Children.Add(_clockText);
        Grid.SetColumn(_clockText, 2);

        Child = grid;

        _timer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(500) };
        _timer.Tick += (_, _) =>
        {
            _clockText.Text = $"{DateTime.Now:dd.MM.yyyy HH:mm}";
            _audioText.Text = FormatAudioText(StormWiiUUiState.Instance.IsEmulationActive ? StormWiiUUiState.Instance.LastMetrics : null);
        };
        _timer.Start();

        StormWiiUUiState.Instance.Library.LibraryChanged += UpdateCount;
        StormWiiUUiState.Instance.FilterChanged += UpdateCount;
        StormWiiUUiState.Instance.SettingsSaved += RefreshLiveIndicators;
        StormWiiUUiState.Instance.StatusNotification += msg =>
        {
            if (!string.IsNullOrWhiteSpace(msg))
            {
                Dispatcher.UIThread.Post(() =>
                {
                    _notificationUntilTickMs = Environment.TickCount64 + 4000;
                    _statusText.Text = msg;
                    DispatcherTimer.RunOnce(() =>
                    {
                        if (Environment.TickCount64 >= _notificationUntilTickMs)
                        {
                            ResetIdleStatusText();
                        }
                    }, TimeSpan.FromSeconds(4));
                });
            }
        };

        AttachedToVisualTree += (_, _) =>
        {
            GbcaLoc.LanguageChanged -= OnLanguageChanged;
            GbcaLoc.LanguageChanged += OnLanguageChanged;
            SkiaLcdViewportControl.RendererInfoDetected -= OnRendererInfoDetected;
            SkiaLcdViewportControl.RendererInfoDetected += OnRendererInfoDetected;
            StormWiiUUiState.Instance.Emulator.FrameCompleted -= OnFrameCompleted;
            StormWiiUUiState.Instance.Emulator.FrameCompleted += OnFrameCompleted;
            StormWiiUUiState.Instance.EmulationStarted -= OnEmulationStarted;
            StormWiiUUiState.Instance.EmulationStarted += OnEmulationStarted;
            StormWiiUUiState.Instance.EmulationStopped -= OnEmulationStopped;
            StormWiiUUiState.Instance.EmulationStopped += OnEmulationStopped;
            ApplyLocalization();
        };

        DetachedFromVisualTree += (_, _) =>
        {
            GbcaLoc.LanguageChanged -= OnLanguageChanged;
            SkiaLcdViewportControl.RendererInfoDetected -= OnRendererInfoDetected;
            StormWiiUUiState.Instance.Emulator.FrameCompleted -= OnFrameCompleted;
            StormWiiUUiState.Instance.EmulationStarted -= OnEmulationStarted;
            StormWiiUUiState.Instance.EmulationStopped -= OnEmulationStopped;
        };

        StormThemeBrushes.BindTheme(this, () =>
        {
            Background = StormThemeBrushes.ChromeSurface;
            BorderBrush = StormThemeBrushes.SubtleBorder;
            _countText.Foreground = StormThemeBrushes.BodyText;
            _gpuText.Foreground = new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#10B981") : Color.Parse("#047857"));
            _audioText.Foreground = StormThemeBrushes.IsDark
                ? StormThemeBrushes.Accent
                : new SolidColorBrush(Color.Parse("#0369A1"));
            _statusText.Foreground = StormThemeBrushes.IsDark
                ? StormThemeBrushes.AccentSecondary
                : StormThemeBrushes.PrimaryText;
            _clockText.Foreground = StormThemeBrushes.SecondaryText;
        });

        UpdateCount();
    }

    private void OnRendererInfoDetected(string _)
    {
        Dispatcher.UIThread.Post(() => _gpuText.Text = FormatGpuPillText());
    }

    private void RefreshLiveIndicators()
    {
        Dispatcher.UIThread.Post(() =>
        {
            _gpuText.Text = FormatGpuPillText();
            _audioText.Text = FormatAudioText(StormWiiUUiState.Instance.IsEmulationActive ? StormWiiUUiState.Instance.LastMetrics : null);
        });
    }

    private static string FormatGpuPillText()
    {
        string raw = SkiaLcdViewportControl.ActiveRendererInfo;
        if (string.IsNullOrWhiteSpace(raw) || string.Equals(raw, GbcaLoc.T("GpuBackendAuto"), StringComparison.Ordinal))
        {
            return GbcaLoc.T("StatusGpuAuto");
        }
        int paren = raw.IndexOf(" (");
        return paren > 0 ? raw[..paren] : raw;
    }

    private static string FormatAudioText(GbcaFrameMetrics? metrics)
    {
        var state = StormWiiUUiState.Instance;
        var s = state.Settings;
        bool ffMuted = state.IsEmulationActive && state.Emulator.IsFastForward && s.MuteAudioOnFastForward;
        if (s.AudioMuted || ffMuted)
        {
            return GbcaLoc.T("StatusAudioMuted");
        }
        string interp = s.AudioInterpMode switch
        {
            StormAudioInterpMode.Nearest => "Nearest",
            StormAudioInterpMode.Linear => "Linear",
            _ => "Hermite",
        };
        if (metrics.HasValue && metrics.Value.FrameTimeMs > 0.05)
        {
            return $"48 {GbcaLoc.T("UnitKhz")} {interp} | {metrics.Value.FrameTimeMs:0.1} {GbcaLoc.T("UnitMs")}";
        }
        return GbcaLoc.T("StatusAudioDsp");
    }

    private void OnEmulationStarted(GbcaRomRecord _)
    {
        Dispatcher.UIThread.Post(() =>
        {
            RefreshLiveIndicators();
            ResetIdleStatusText();
        });
    }

    private void OnEmulationStopped()
    {
        Dispatcher.UIThread.Post(() =>
        {
            RefreshLiveIndicators();
            ResetIdleStatusText();
        });
    }

    private void OnFrameCompleted(GbcaFrameMetrics metrics)
    {
        if (Environment.TickCount64 < _notificationUntilTickMs) return;
        long now = Environment.TickCount64;
        long prev = Interlocked.Read(ref _lastMetricsPostTickMs);
        if (now - prev < 240) return;
        if (Interlocked.CompareExchange(ref _lastMetricsPostTickMs, now, prev) != prev) return;

        Dispatcher.UIThread.Post(() =>
        {
            if (!StormWiiUUiState.Instance.IsEmulationActive || Environment.TickCount64 < _notificationUntilTickMs) return;
            _audioText.Text = FormatAudioText(metrics);
            _statusText.Text = GbcaLoc.Format("StatusMetricsFmt", metrics.ActiveCore, metrics.MeasuredFps, metrics.FrameTimeMs);
        });
    }

    private void OnLanguageChanged(string _) => ApplyLocalization();

    private void ApplyLocalization()
    {
        if (!Dispatcher.UIThread.CheckAccess())
        {
            Dispatcher.UIThread.Post(ApplyLocalization);
            return;
        }
        UpdateCount();
        _gpuText.Text = FormatGpuPillText();
        _audioText.Text = FormatAudioText(StormWiiUUiState.Instance.IsEmulationActive ? StormWiiUUiState.Instance.LastMetrics : null);
        if (Environment.TickCount64 >= _notificationUntilTickMs)
        {
            ResetIdleStatusText();
        }
    }

    private void ResetIdleStatusText()
    {
        if (StormWiiUUiState.Instance.IsEmulationActive)
        {
            var m = StormWiiUUiState.Instance.LastMetrics;
            if (!string.IsNullOrWhiteSpace(m.ActiveCore))
            {
                _statusText.Text = GbcaLoc.Format("StatusMetricsFmt", m.ActiveCore, m.MeasuredFps, m.FrameTimeMs);
                return;
            }
        }
        _statusText.Text = GbcaLoc.T("StatusCoresReady");
    }

    private void UpdateCount()
    {
        if (!Dispatcher.UIThread.CheckAccess())
        {
            Dispatcher.UIThread.Post(UpdateCount);
            return;
        }
        int count = StormWiiUUiState.Instance.GetFilteredRoms().Count;
        _countText.Text = GbcaLoc.FormatGamesCount(count);
    }
}
