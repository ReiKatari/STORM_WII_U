// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using Avalonia.Threading;
using StormWiiU.Core.Localization;
using StormWiiU.UI.Common;

namespace StormWiiU.UI.Windows;

/// <summary>
/// Detachable Second Desktop Window ("GamePad (DRC)") for 2-Window Wii U Desktop Mode.
/// Renders live 854x480 DRC GamePad framebuffer and forwards mouse/touch clicks directly
/// to Wii U DRC touchscreen coordinates.
/// </summary>
public sealed class GamePadDrcWindow : Window
{
    private readonly Image _drcImage;
    private readonly TextBlock _statusLabel;
    private readonly DispatcherTimer _renderTimer;
    private WriteableBitmap? _bitmap;
    private byte[] _drcBgra = new byte[854 * 480 * 4];
    private long _lastSeq;
    private bool _pointerDown;

    public GamePadDrcWindow()
    {
        Title = GbcaLoc.T("DrcWindowTitle");
        Width = 880;
        Height = 540;
        MinWidth = 427;
        MinHeight = 270;
        Background = Brushes.Black;

        var root = new Grid { RowDefinitions = new RowDefinitions("Auto,*") };
        var bar = new Border
        {
            Background = new SolidColorBrush(Color.FromArgb(220, 12, 16, 28)),
            Padding = new Thickness(12, 6)
        };
        _statusLabel = new TextBlock
        {
            Text = "GamePad (DRC) - 854x480 | Touch Active",
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = Brushes.White
        };
        bar.Child = _statusLabel;
        root.Children.Add(bar);

        _drcImage = new Image
        {
            Stretch = Stretch.Uniform,
            HorizontalAlignment = HorizontalAlignment.Stretch,
            VerticalAlignment = VerticalAlignment.Stretch,
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        _drcImage.PointerPressed += OnPointerDownOrMove;
        _drcImage.PointerMoved += OnPointerDownOrMove;
        _drcImage.PointerReleased += (_, _) =>
        {
            _pointerDown = false;
            StormWiiUUiState.Instance.Emulator.SetDrcTouch(0f, 0f, false);
        };
        _drcImage.PointerCaptureLost += (_, _) =>
        {
            _pointerDown = false;
            StormWiiUUiState.Instance.Emulator.SetDrcTouch(0f, 0f, false);
        };

        var frameHost = new Border { Background = Brushes.Black, Child = _drcImage };
        root.Children.Add(frameHost);
        Grid.SetRow(frameHost, 1);

        Content = root;

        _renderTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(16) };
        _renderTimer.Tick += (_, _) => PumpDrcFrame();
        _renderTimer.Start();

        Opened += (_, _) => StormWiiUUiState.Instance.Emulator.SetPadWindowOpen(true);
        Closed += (_, _) =>
        {
            _renderTimer.Stop();
            StormWiiUUiState.Instance.Emulator.SetDrcTouch(0f, 0f, false);
        };
    }

    private void OnPointerDownOrMove(object? sender, PointerEventArgs e)
    {
        if (e is PointerPressedEventArgs)
        {
            _pointerDown = true;
        }
        else if (!_pointerDown)
        {
            return;
        }

        Rect b = _drcImage.Bounds;
        if (b.Width <= 1 || b.Height <= 1) return;
        Point pt = e.GetPosition(_drcImage);
        float nx = Math.Clamp((float)(pt.X / b.Width), 0f, 1f);
        float ny = Math.Clamp((float)(pt.Y / b.Height), 0f, 1f);
        StormWiiUUiState.Instance.Emulator.SetDrcTouch(nx, ny, true);
    }

    private unsafe void PumpDrcFrame()
    {
        var emu = StormWiiUUiState.Instance.Emulator;
        if (!emu.IsRunning) return;
        if (!emu.CopyLatestDrcFrameBgra(ref _drcBgra, out int w, out int h, out long seq)) return;
        if (seq == _lastSeq || w <= 0 || h <= 0) return;
        _lastSeq = seq;

        if (_bitmap == null || _bitmap.PixelSize.Width != w || _bitmap.PixelSize.Height != h)
        {
            _bitmap?.Dispose();
            _bitmap = new WriteableBitmap(
                new PixelSize(w, h),
                new Vector(96, 96),
                PixelFormat.Bgra8888,
                AlphaFormat.Opaque);
            _drcImage.Source = _bitmap;
        }

        using (var fb = _bitmap.Lock())
        {
            int copyBytes = Math.Min(_drcBgra.Length, fb.RowBytes * h);
            fixed (byte* src = _drcBgra)
            {
                Buffer.MemoryCopy(src, (void*)fb.Address, fb.RowBytes * h, copyBytes);
            }
        }
        _drcImage.InvalidateVisual();
    }
}
