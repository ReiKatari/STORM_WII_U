// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Globalization;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Shapes;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Storm.AuroraFluid.Kit.Services;
using StormWiiU.Core.Localization;

namespace StormWiiU.UI.Views.Emulation;

/// <summary>
/// Deterministic 3-gesture state machine for Windows Fast-Forward and Rewind HUD hotkeys:
/// - Single short tap (&lt; 260 ms): Toggle ON / OFF
/// - Press-and-hold (&gt;= 260 ms): Momentary active while held, turns OFF on release (no radial wheel)
/// - Fast Double-Tap (&lt;= 280 ms): Restores pre-tap state cleanly and opens Circular Speed Radial Wheel
/// </summary>
public sealed class SpeedHotkeyGestureHandler
{
    public const long HoldThresholdMs = 260;
    public const long DoubleTapWindowMs = 280;

    private readonly Action<bool> _onActiveChanged;
    private readonly Action _onOpenRadialWheel;

    private bool _isPressed;
    private long _downTimeMs;
    private bool _holdTriggered;
    private bool _preTapLatched;
    private long _lastTapUpMs;

    public bool IsLatched { get; private set; }
    public bool IsMomentary { get; private set; }
    public bool IsActive => IsLatched || IsMomentary;

    public SpeedHotkeyGestureHandler(Action<bool> onActiveChanged, Action onOpenRadialWheel)
    {
        _onActiveChanged = onActiveChanged;
        _onOpenRadialWheel = onOpenRadialWheel;
    }

    public void SyncExternalActive(bool active)
    {
        if (!_isPressed)
        {
            IsLatched = active;
            if (!active) IsMomentary = false;
        }
    }

    public void OnPointerDown(long nowMs, bool currentLatchedState)
    {
        IsLatched = currentLatchedState;
        _isPressed = true;
        _downTimeMs = nowMs;
        _holdTriggered = false;
        if (_lastTapUpMs > 0 && (nowMs - _lastTapUpMs) > DoubleTapWindowMs)
        {
            _lastTapUpMs = 0;
        }
        if (_lastTapUpMs == 0)
        {
            _preTapLatched = IsLatched;
        }
    }

    public void OnHoldTimeout(long nowMs)
    {
        if (!_isPressed || _holdTriggered) return;
        if ((nowMs - _downTimeMs) < HoldThresholdMs) return;
        _holdTriggered = true;
        _lastTapUpMs = 0;
        IsLatched = false;
        IsMomentary = true;
        _onActiveChanged(true);
    }

    public void OnPointerUp(long nowMs)
    {
        if (!_isPressed) return;
        _isPressed = false;
        long heldMs = nowMs - _downTimeMs;
        if (_holdTriggered || heldMs >= HoldThresholdMs)
        {
            _holdTriggered = false;
            IsMomentary = false;
            IsLatched = false;
            _lastTapUpMs = 0;
            _onActiveChanged(false);
            return;
        }

        bool isDoubleTap = _lastTapUpMs > 0 && (_downTimeMs - _lastTapUpMs) <= DoubleTapWindowMs;
        if (isDoubleTap)
        {
            _lastTapUpMs = 0;
            IsMomentary = false;
            IsLatched = _preTapLatched;
            _onActiveChanged(_preTapLatched);
            _onOpenRadialWheel();
        }
        else
        {
            _lastTapUpMs = nowMs;
            IsMomentary = false;
            IsLatched = !IsLatched;
            _onActiveChanged(IsLatched);
        }
    }

    public void OnPointerCancel()
    {
        if (!_isPressed) return;
        _isPressed = false;
        _holdTriggered = false;
        IsMomentary = false;
        _onActiveChanged(IsLatched);
    }
}

/// <summary>
/// Circular Speed Radial Wheel overlay for Windows (1.5x..8x Fast-Forward, 0.5x..4x Rewind).
/// </summary>
public sealed class StormSpeedRadialWheelOverlay : Grid
{
    public static readonly float[] FastForwardPresets = [1.5f, 2.0f, 3.0f, 4.0f, 6.0f, 8.0f];
    public static readonly float[] RewindPresets = [0.5f, 1.0f, 2.0f, 3.0f, 4.0f];

    private const double WheelDiameter = 236;
    private const double OuterRadius = 112;
    private const double InnerRadius = 42;

    private readonly Canvas _wheelCanvas;
    private readonly Border _wheelHost;
    private readonly TextBlock _centerValueText;
    private readonly TextBlock _centerTitleText;

    private float[] _presets = FastForwardPresets;
    private float _currentSpeed = 2.0f;
    private Color _accent = Color.Parse("#F59E0B");
    private int _hoveredIndex = -1;
    private Action<float>? _onSelected;

    public StormSpeedRadialWheelOverlay()
    {
        IsVisible = false;
        Background = new SolidColorBrush(Color.FromArgb(110, 4, 8, 16));
        HorizontalAlignment = HorizontalAlignment.Stretch;
        VerticalAlignment = VerticalAlignment.Stretch;

        _wheelCanvas = new Canvas
        {
            Width = WheelDiameter,
            Height = WheelDiameter,
            IsHitTestVisible = false
        };

        _centerValueText = new TextBlock
        {
            FontSize = 16,
            FontWeight = FontWeight.Black,
            Foreground = Brushes.White,
            HorizontalAlignment = HorizontalAlignment.Center
        };
        _centerTitleText = new TextBlock
        {
            FontSize = 9.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = new SolidColorBrush(Color.Parse("#94A3B8")),
            HorizontalAlignment = HorizontalAlignment.Center
        };

        var hubCenter = new StackPanel
        {
            Spacing = 1,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center,
            IsHitTestVisible = false,
            Children = { _centerValueText, _centerTitleText }
        };

        var wheelGrid = new Grid
        {
            Width = WheelDiameter,
            Height = WheelDiameter,
            Children = { _wheelCanvas, hubCenter }
        };

        _wheelHost = new Border
        {
            Width = WheelDiameter,
            Height = WheelDiameter,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center,
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = wheelGrid
        };

        Children.Add(_wheelHost);

        PointerMoved += (_, e) =>
        {
            if (!IsVisible) return;
            var pt = e.GetPosition(_wheelHost);
            int next = ResolveSectorIndex(pt);
            if (next != _hoveredIndex)
            {
                _hoveredIndex = next;
                RedrawWheel();
            }
        };

        PointerPressed += (_, e) =>
        {
            if (!IsVisible) return;
            e.Handled = true;
            var pt = e.GetPosition(_wheelHost);
            int hit = ResolveSectorIndex(pt);
            if (hit >= 0 && hit < _presets.Length)
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                _onSelected?.Invoke(_presets[hit]);
            }
            Dismiss();
        };
    }

    public void Open(bool isFastForward, float currentSpeed, Action<float> onSelected)
    {
        _presets = isFastForward ? FastForwardPresets : RewindPresets;
        _currentSpeed = currentSpeed;
        _accent = isFastForward ? Color.Parse("#F59E0B") : Color.Parse("#38BDF8");
        _onSelected = onSelected;
        _hoveredIndex = -1;
        _centerTitleText.Text = WiiULoc.T(isFastForward ? "HudFfSpeedWheelTitle" : "HudRewindSpeedWheelTitle");
        _centerValueText.Text = FormatSpeedLabel(currentSpeed);
        _centerValueText.Foreground = new SolidColorBrush(_accent);
        IsVisible = true;
        RedrawWheel();
    }

    public void Dismiss()
    {
        IsVisible = false;
        _hoveredIndex = -1;
        _onSelected = null;
    }

    private static string FormatSpeedLabel(float speed)
    {
        return Math.Abs(speed - MathF.Round(speed)) < 0.05f
            ? $"{MathF.Round(speed).ToString("0", CultureInfo.InvariantCulture)}x"
            : $"{speed.ToString("0.#", CultureInfo.InvariantCulture)}x";
    }

    private int FindClosestIndex(float speed)
    {
        int best = 0;
        float bestDiff = float.MaxValue;
        for (int i = 0; i < _presets.Length; i++)
        {
            float d = Math.Abs(_presets[i] - speed);
            if (d < bestDiff)
            {
                bestDiff = d;
                best = i;
            }
        }
        return best;
    }

    private int ResolveSectorIndex(Point pt)
    {
        double cx = WheelDiameter * 0.5;
        double cy = WheelDiameter * 0.5;
        double dx = pt.X - cx;
        double dy = pt.Y - cy;
        double dist = Math.Sqrt(dx * dx + dy * dy);
        if (dist < InnerRadius || dist > OuterRadius * 1.35) return -1;
        double deg = (Math.Atan2(dy, dx) * 180.0 / Math.PI + 360.0) % 360.0;
        double span = 360.0 / _presets.Length;
        double startOffset = 270.0 - span * 0.5;
        double shifted = (deg - startOffset + 360.0) % 360.0;
        return Math.Clamp((int)(shifted / span), 0, _presets.Length - 1);
    }

    private void RedrawWheel()
    {
        _wheelCanvas.Children.Clear();
        double cx = WheelDiameter * 0.5;
        double cy = WheelDiameter * 0.5;

        var outerBg = new Ellipse
        {
            Width = OuterRadius * 2 + 8,
            Height = OuterRadius * 2 + 8,
            Fill = new SolidColorBrush(Color.FromArgb(236, 8, 14, 24)),
            Stroke = new SolidColorBrush(Color.FromArgb(165, _accent.R, _accent.G, _accent.B)),
            StrokeThickness = 2.0
        };
        Canvas.SetLeft(outerBg, cx - OuterRadius - 4);
        Canvas.SetTop(outerBg, cy - OuterRadius - 4);
        _wheelCanvas.Children.Add(outerBg);

        int activeIdx = FindClosestIndex(_currentSpeed);
        double span = 360.0 / _presets.Length;
        double startOffset = 270.0 - span * 0.5;
        double labelRadius = (InnerRadius + OuterRadius) * 0.5;

        for (int i = 0; i < _presets.Length; i++)
        {
            double a0 = (startOffset + i * span + 1.5) * Math.PI / 180.0;
            double a1 = (startOffset + (i + 1) * span - 1.5) * Math.PI / 180.0;
            bool isHov = _hoveredIndex == i;
            bool isSel = i == activeIdx;

            Color fill = isHov
                ? Color.FromArgb(160, _accent.R, _accent.G, _accent.B)
                : (isSel ? Color.FromArgb(88, _accent.R, _accent.G, _accent.B) : Color.FromArgb(170, 22, 34, 52));

            var geom = new StreamGeometry();
            using (var ctx = geom.Open())
            {
                var p0 = new Point(cx + Math.Cos(a0) * OuterRadius, cy + Math.Sin(a0) * OuterRadius);
                var p1 = new Point(cx + Math.Cos(a1) * OuterRadius, cy + Math.Sin(a1) * OuterRadius);
                var p2 = new Point(cx + Math.Cos(a1) * InnerRadius, cy + Math.Sin(a1) * InnerRadius);
                var p3 = new Point(cx + Math.Cos(a0) * InnerRadius, cy + Math.Sin(a0) * InnerRadius);
                bool largeArc = (a1 - a0) > Math.PI;

                ctx.BeginFigure(p0, isFilled: true);
                ctx.ArcTo(p1, new Size(OuterRadius, OuterRadius), 0, largeArc, SweepDirection.Clockwise);
                ctx.LineTo(p2);
                ctx.ArcTo(p3, new Size(InnerRadius, InnerRadius), 0, largeArc, SweepDirection.CounterClockwise);
                ctx.EndFigure(isClosed: true);
            }

            _wheelCanvas.Children.Add(new Avalonia.Controls.Shapes.Path
            {
                Data = geom,
                Fill = new SolidColorBrush(fill)
            });

            double midRad = (startOffset + (i + 0.5) * span) * Math.PI / 180.0;
            double lx = cx + Math.Cos(midRad) * labelRadius;
            double ly = cy + Math.Sin(midRad) * labelRadius;

            var lbl = new TextBlock
            {
                Text = FormatSpeedLabel(_presets[i]),
                FontSize = isHov ? 13 : 11.5,
                FontWeight = (isHov || isSel) ? FontWeight.Black : FontWeight.Bold,
                Foreground = new SolidColorBrush(isHov ? Colors.White : (isSel ? _accent : Color.Parse("#E2E8F0"))),
                Width = 42,
                TextAlignment = TextAlignment.Center
            };
            Canvas.SetLeft(lbl, lx - 21);
            Canvas.SetTop(lbl, ly - 8);
            _wheelCanvas.Children.Add(lbl);
        }

        var hub = new Ellipse
        {
            Width = InnerRadius * 2,
            Height = InnerRadius * 2,
            Fill = new SolidColorBrush(Color.Parse("#0A111D")),
            Stroke = new SolidColorBrush(Color.FromArgb(204, _accent.R, _accent.G, _accent.B)),
            StrokeThickness = 2.0
        };
        Canvas.SetLeft(hub, cx - InnerRadius);
        Canvas.SetTop(hub, cy - InnerRadius);
        _wheelCanvas.Children.Add(hub);
    }
}
