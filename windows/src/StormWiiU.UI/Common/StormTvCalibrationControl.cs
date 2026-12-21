// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System;
using System.IO;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform;
using Avalonia.Rendering.SceneGraph;
using Avalonia.Skia;
using Avalonia.Threading;
using SkiaSharp;

namespace StormWiiU.UI.Common;

public enum StormTvCalibrationMode
{
    Off = 0,
    WhiteSnow = 1,
    Ueit = 2,
    Tit0249 = 3,
    Smpte = 4,
    Pm5544 = 5,
    Ebu = 6,
    Fubk = 7,
    IndianHead = 8,
}

public static class StormTvCalibrationModes
{
    public static readonly StormTvCalibrationMode[] Selectable =
    [
        StormTvCalibrationMode.WhiteSnow,
        StormTvCalibrationMode.Ueit,
        StormTvCalibrationMode.Tit0249,
        StormTvCalibrationMode.Smpte,
        StormTvCalibrationMode.Pm5544,
        StormTvCalibrationMode.Ebu,
        StormTvCalibrationMode.Fubk,
        StormTvCalibrationMode.IndianHead,
    ];

    public static string ToId(StormTvCalibrationMode mode) => mode switch
    {
        StormTvCalibrationMode.WhiteSnow => "white_snow",
        StormTvCalibrationMode.Ueit => "ueit",
        StormTvCalibrationMode.Tit0249 => "tit_0249",
        StormTvCalibrationMode.Smpte => "smpte",
        StormTvCalibrationMode.Pm5544 => "pm5544",
        StormTvCalibrationMode.Ebu => "ebu",
        StormTvCalibrationMode.Fubk => "fubk",
        StormTvCalibrationMode.IndianHead => "indian_head",
        _ => "off",
    };

    public static StormTvCalibrationMode FromId(string? id) => (id ?? string.Empty).Trim().ToLowerInvariant() switch
    {
        "white_snow" => StormTvCalibrationMode.WhiteSnow,
        "ueit" => StormTvCalibrationMode.Ueit,
        "tit_0249" => StormTvCalibrationMode.Tit0249,
        "smpte" => StormTvCalibrationMode.Smpte,
        "pm5544" => StormTvCalibrationMode.Pm5544,
        "ebu" => StormTvCalibrationMode.Ebu,
        "fubk" => StormTvCalibrationMode.Fubk,
        "indian_head" => StormTvCalibrationMode.IndianHead,
        _ => StormTvCalibrationMode.Off,
    };

    public static string DisplayLabel(StormTvCalibrationMode mode) => mode switch
    {
        StormTvCalibrationMode.WhiteSnow => "White Snow",
        StormTvCalibrationMode.Ueit => "UEIT-0167",
        StormTvCalibrationMode.Tit0249 => "TIT-0249",
        StormTvCalibrationMode.Smpte => "SMPTE",
        StormTvCalibrationMode.Pm5544 => "Philips PM5544",
        StormTvCalibrationMode.Ebu => "EBU",
        StormTvCalibrationMode.Fubk => "Telefunken FuBK",
        StormTvCalibrationMode.IndianHead => "RCA Indian Head",
        _ => "Off",
    };

    public static StormTvCalibrationMode Next(StormTvCalibrationMode current)
    {
        int idx = Array.IndexOf(Selectable, current);
        return idx < 0 ? Selectable[0] : Selectable[(idx + 1) % Selectable.Length];
    }

    public static StormTvCalibrationMode Prev(StormTvCalibrationMode current)
    {
        int idx = Array.IndexOf(Selectable, current);
        return idx < 0 ? Selectable[^1] : Selectable[(idx - 1 + Selectable.Length) % Selectable.Length];
    }
}

/// <summary>
/// GPU-accelerated SkiaSharp TV calibration background layer matching Android StormTvCalibrationCanvas.
/// Renders analog CRT White Snow + 7 authentic broadcast calibration cards (0 fake STORM labels)
/// inside an aspect-correct 4:3 frame with 0.52 dark / 0.38 light opacity and 0.22 / 0.30 scrim.
/// </summary>
public sealed class StormTvCalibrationBackgroundControl : Control
{
    public const float DefaultDarkOpacity = 0.52f;
    public const float DefaultLightOpacity = 0.38f;
    public const float DefaultDarkScrim = 0.22f;
    public const float DefaultLightScrim = 0.30f;

    private StormTvCalibrationMode _mode = StormTvCalibrationMode.Off;
    private bool _enabled;
    private bool _isDarkTheme = true;
    private float _opacityOverride = -1f;
    private bool _showScrim = true;
    private uint _noiseSeed = 0x5A3C9E17u;
    private DispatcherTimer? _snowTimer;

    private static SKBitmap? s_indianHeadBitmap;
    private static bool s_indianHeadAttempted;
    private SKBitmap? _snowBitmap;

    public StormTvCalibrationMode Mode
    {
        get => _mode;
        set
        {
            if (_mode != value)
            {
                _mode = value;
                UpdateTimer();
                InvalidateVisual();
            }
        }
    }

    public bool IsLayerEnabled
    {
        get => _enabled;
        set
        {
            if (_enabled != value)
            {
                _enabled = value;
                UpdateTimer();
                InvalidateVisual();
            }
        }
    }

    public bool IsDarkTheme
    {
        get => _isDarkTheme;
        set
        {
            if (_isDarkTheme != value)
            {
                _isDarkTheme = value;
                InvalidateVisual();
            }
        }
    }

    public float OpacityOverride
    {
        get => _opacityOverride;
        set
        {
            _opacityOverride = value;
            InvalidateVisual();
        }
    }

    public bool ShowScrim
    {
        get => _showScrim;
        set
        {
            if (_showScrim != value)
            {
                _showScrim = value;
                InvalidateVisual();
            }
        }
    }

    public StormTvCalibrationBackgroundControl()
    {
        ClipToBounds = true;
        IsHitTestVisible = false;
    }

    public void Configure(string? modeId, bool enabled, bool isDarkTheme, bool showScrim = true, float opacityOverride = -1f)
    {
        _mode = StormTvCalibrationModes.FromId(modeId);
        _enabled = enabled && _mode != StormTvCalibrationMode.Off;
        _isDarkTheme = isDarkTheme;
        _showScrim = showScrim;
        _opacityOverride = opacityOverride;
        IsVisible = _enabled;
        UpdateTimer();
        InvalidateVisual();
    }

    private void UpdateTimer()
    {
        bool needSnow = _enabled && _mode == StormTvCalibrationMode.WhiteSnow && IsVisible && VisualRoot != null;
        if (needSnow)
        {
            if (_snowTimer == null)
            {
                _snowTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(42) };
                _snowTimer.Tick += (_, _) =>
                {
                    _noiseSeed ^= (_noiseSeed << 13);
                    _noiseSeed ^= (_noiseSeed >> 17);
                    _noiseSeed ^= (_noiseSeed << 5);
                    InvalidateVisual();
                };
            }
            if (!_snowTimer.IsEnabled) _snowTimer.Start();
        }
        else
        {
            _snowTimer?.Stop();
        }
    }

    protected override void OnAttachedToVisualTree(VisualTreeAttachmentEventArgs e)
    {
        base.OnAttachedToVisualTree(e);
        UpdateTimer();
    }

    protected override void OnDetachedFromVisualTree(VisualTreeAttachmentEventArgs e)
    {
        base.OnDetachedFromVisualTree(e);
        _snowTimer?.Stop();
        _snowBitmap?.Dispose();
        _snowBitmap = null;
    }

    public override void Render(DrawingContext context)
    {
        if (!_enabled || _mode == StormTvCalibrationMode.Off) return;
        var bounds = new Rect(0, 0, Bounds.Width, Bounds.Height);
        if (bounds.Width <= 1 || bounds.Height <= 1) return;

        float effectiveOpacity = _opacityOverride > 0f
            ? Math.Clamp(_opacityOverride, 0.05f, 1.0f)
            : (_isDarkTheme ? DefaultDarkOpacity : DefaultLightOpacity);

        context.Custom(new CalibrationDrawOperation(
            bounds,
            _mode,
            effectiveOpacity,
            _isDarkTheme,
            _showScrim,
            _noiseSeed,
            EnsureSnowBitmap,
            EnsureIndianHeadBitmap));
    }

    private SKBitmap EnsureSnowBitmap()
    {
        if (_snowBitmap == null)
        {
            _snowBitmap = new SKBitmap(320, 180, SKColorType.Bgra8888, SKAlphaType.Opaque);
        }
        return _snowBitmap;
    }

    private static SKBitmap? EnsureIndianHeadBitmap()
    {
        if (s_indianHeadAttempted) return s_indianHeadBitmap;
        s_indianHeadAttempted = true;
        try
        {
            var uri = new Uri("avares://StormWiiU.UI/Assets/tv_card_indian_head.png");
            if (AssetLoader.Exists(uri))
            {
                using var stream = AssetLoader.Open(uri);
                s_indianHeadBitmap = SKBitmap.Decode(stream);
                if (s_indianHeadBitmap != null) return s_indianHeadBitmap;
            }
        }
        catch { }

        try
        {
            string local = Path.Combine(AppContext.BaseDirectory, "assets", "tv_card_indian_head.png");
            if (File.Exists(local))
            {
                s_indianHeadBitmap = SKBitmap.Decode(local);
            }
        }
        catch { }
        return s_indianHeadBitmap;
    }

    private sealed class CalibrationDrawOperation : ICustomDrawOperation
    {
        private readonly Rect _bounds;
        private readonly StormTvCalibrationMode _mode;
        private readonly float _opacity;
        private readonly bool _isDark;
        private readonly bool _showScrim;
        private readonly uint _seed;
        private readonly Func<SKBitmap> _getSnow;
        private readonly Func<SKBitmap?> _getIndianHead;

        public CalibrationDrawOperation(
            Rect bounds,
            StormTvCalibrationMode mode,
            float opacity,
            bool isDark,
            bool showScrim,
            uint seed,
            Func<SKBitmap> getSnow,
            Func<SKBitmap?> getIndianHead)
        {
            _bounds = bounds;
            _mode = mode;
            _opacity = opacity;
            _isDark = isDark;
            _showScrim = showScrim;
            _seed = seed;
            _getSnow = getSnow;
            _getIndianHead = getIndianHead;
        }

        public Rect Bounds => _bounds;
        public void Dispose() { }
        public bool Equals(ICustomDrawOperation? other) => false;
        public bool HitTest(Point p) => false;

        public void Render(ImmediateDrawingContext context)
        {
            var leaseFeature = context.TryGetFeature(typeof(ISkiaSharpApiLeaseFeature)) as ISkiaSharpApiLeaseFeature;
            if (leaseFeature == null) return;
            using var lease = leaseFeature.Lease();
            var canvas = lease.SkCanvas;
            float w = (float)_bounds.Width;
            float h = (float)_bounds.Height;
            if (w <= 1f || h <= 1f) return;

            int saved = canvas.Save();
            using (var layerPaint = new SKPaint { Color = SKColors.White.WithAlpha((byte)Math.Clamp((int)(_opacity * 255f), 0, 255)) })
            {
                canvas.SaveLayer(new SKRect(0, 0, w, h), layerPaint);
                DrawMode(canvas, w, h);
                canvas.Restore();
            }
            canvas.RestoreToCount(saved);

            if (_showScrim)
            {
                byte a = _isDark ? (byte)(DefaultDarkScrim * 255f) : (byte)(DefaultLightScrim * 255f);
                var scrimColor = _isDark ? new SKColor(10, 12, 18, a) : new SKColor(246, 247, 250, a);
                using var p = new SKPaint { Color = scrimColor, Style = SKPaintStyle.Fill };
                canvas.DrawRect(0, 0, w, h, p);
            }
        }

        private void DrawMode(SKCanvas c, float w, float h)
        {
            if (_mode == StormTvCalibrationMode.WhiteSnow)
            {
                DrawWhiteSnow(c, w, h);
                return;
            }
            if (_mode == StormTvCalibrationMode.Ebu)
            {
                DrawEbu(c, w, h);
                return;
            }

            // Aspect-correct 4:3 frame inside viewport so circles remain true circles
            float targetAspect = 4f / 3f;
            float fw = w;
            float fh = h;
            if (w / h > targetAspect) fw = h * targetAspect;
            else fh = w / targetAspect;
            float fx = (w - fw) * 0.5f;
            float fy = (h - fh) * 0.5f;

            using (var bg = new SKPaint { Color = _mode == StormTvCalibrationMode.Fubk ? new SKColor(0x3D, 0x3D, 0x3D) : new SKColor(0x0E, 0x0E, 0x10) })
            {
                c.DrawRect(0, 0, w, h, bg);
            }

            int s = c.Save();
            c.Translate(fx, fy);
            c.ClipRect(new SKRect(0, 0, fw, fh));
            switch (_mode)
            {
                case StormTvCalibrationMode.Ueit: DrawUeit(c, fw, fh); break;
                case StormTvCalibrationMode.Tit0249: DrawTit0249(c, fw, fh); break;
                case StormTvCalibrationMode.Smpte: DrawSmpte(c, fw, fh); break;
                case StormTvCalibrationMode.Pm5544: DrawPm5544(c, fw, fh); break;
                case StormTvCalibrationMode.Fubk: DrawFubk(c, fw, fh); break;
                case StormTvCalibrationMode.IndianHead: DrawIndianHead(c, fw, fh); break;
            }
            c.RestoreToCount(s);
        }

        private void DrawWhiteSnow(SKCanvas c, float w, float h)
        {
            var bmp = _getSnow();
            int bw = bmp.Width;
            int bh = bmp.Height;
            uint x = _seed == 0 ? 0x5A3C9E17u : _seed;
            unsafe
            {
                uint* ptr = (uint*)bmp.GetPixels().ToPointer();
                int count = bw * bh;
                for (int i = 0; i < count; i++)
                {
                    x ^= x << 13;
                    x ^= x >> 17;
                    x ^= x << 5;
                    byte v = (byte)(x & 0xFF);
                    byte r = (byte)Math.Min(255, v + (v > 128 ? 4 : 0));
                    byte b = (byte)Math.Max(0, v - 4);
                    ptr[i] = 0xFF000000u | ((uint)r << 16) | ((uint)v << 8) | b;
                }
            }
            bmp.NotifyPixelsChanged();
            using var paint = new SKPaint { IsAntialias = false };
            c.DrawBitmap(bmp, new SKRect(0, 0, w, h), paint);
        }

        private static void DrawRectColor(SKCanvas c, float x, float y, float w, float h, uint argb)
        {
            using var p = new SKPaint { Color = new SKColor(argb), Style = SKPaintStyle.Fill, IsAntialias = false };
            c.DrawRect(x, y, w, h, p);
        }

        private static void DrawEbu(SKCanvas c, float w, float h)
        {
            uint[] bars = [0xFFFFFFFFu, 0xFFFFFF00u, 0xFF00FFFFu, 0xFF00FF00u, 0xFFFF00FFu, 0xFFFF0000u, 0xFF0000FFu, 0xFF000000u];
            float bw = w / bars.Length;
            for (int i = 0; i < bars.Length; i++)
            {
                DrawRectColor(c, i * bw, 0, bw + 1f, h, bars[i]);
            }
        }

        private static void DrawSmpte(SKCanvas c, float w, float h)
        {
            uint[] top = [0xFFC0C0C0u, 0xFFC0C000u, 0xFF00C0C0u, 0xFF00C000u, 0xFFC000C0u, 0xFFC00000u, 0xFF0000C0u];
            uint[] mid = [0xFF0000C0u, 0xFF131313u, 0xFFC000C0u, 0xFF131313u, 0xFF00C0C0u, 0xFF131313u, 0xFFC0C0C0u];
            float bw = w / 7f;
            float y1 = h * 0.67f;
            float y2 = h * 0.75f;
            for (int i = 0; i < 7; i++)
            {
                DrawRectColor(c, i * bw, 0, bw + 1f, y1, top[i]);
                DrawRectColor(c, i * bw, y1, bw + 1f, y2 - y1, mid[i]);
            }
            DrawRectColor(c, 0, y2, w * (1.25f / 7f), h - y2, 0xFF00214Cu);
            DrawRectColor(c, w * (1.25f / 7f), y2, w * (1.25f / 7f), h - y2, 0xFFFFFFFFu);
            DrawRectColor(c, w * (2.5f / 7f), y2, w * (1.25f / 7f), h - y2, 0xFF32006Au);
            DrawRectColor(c, w * (3.75f / 7f), y2, w * (3.25f / 7f), h - y2, 0xFF131313u);
            float plugeX = w * (5f / 7f);
            float plugeW = w / 21f;
            DrawRectColor(c, plugeX, y2, plugeW, h - y2, 0xFF090909u);
            DrawRectColor(c, plugeX + plugeW, y2, plugeW, h - y2, 0xFF131313u);
            DrawRectColor(c, plugeX + plugeW * 2f, y2, plugeW, h - y2, 0xFF1D1D1Du);
        }

        private static void DrawGrid(SKCanvas c, float w, float h, int cols, int rows, uint bgArgb, uint lineArgb, float stroke)
        {
            DrawRectColor(c, 0, 0, w, h, bgArgb);
            using var lp = new SKPaint { Color = new SKColor(lineArgb), StrokeWidth = stroke, Style = SKPaintStyle.Stroke, IsAntialias = false };
            for (int i = 0; i <= cols; i++)
            {
                float x = i * (w / cols);
                c.DrawLine(x, 0, x, h, lp);
            }
            for (int j = 0; j <= rows; j++)
            {
                float y = j * (h / rows);
                c.DrawLine(0, y, w, y, lp);
            }
        }

        private static void DrawUeit(SKCanvas c, float w, float h)
        {
            DrawGrid(c, w, h, 16, 12, 0xFF4A4A4Au, 0xFFD0D0D0u, Math.Max(1f, w * 0.002f));
            // Castellated border
            float cellW = w / 16f;
            float cellH = h / 12f;
            for (int i = 0; i < 16; i++)
            {
                DrawRectColor(c, i * cellW, 0, cellW, cellH * 0.25f, (i % 2 == 0) ? 0xFFEAEAEAu : 0xFF151515u);
                DrawRectColor(c, i * cellW, h - cellH * 0.25f, cellW, cellH * 0.25f, (i % 2 == 0) ? 0xFF151515u : 0xFFEAEAEAu);
            }
            // Corner circles
            float cr = h * 0.11f;
            using (var fill = new SKPaint { Color = new SKColor(0xFF9E9E9Eu), IsAntialias = true })
            using (var ring = new SKPaint { Color = SKColors.White, Style = SKPaintStyle.Stroke, StrokeWidth = Math.Max(1.5f, w * 0.003f), IsAntialias = true })
            {
                SKPoint[] corners = [new(cellW * 2f, cellH * 2f), new(w - cellW * 2f, cellH * 2f), new(cellW * 2f, h - cellH * 2f), new(w - cellW * 2f, h - cellH * 2f)];
                foreach (var pt in corners)
                {
                    c.DrawCircle(pt.X, pt.Y, cr, fill);
                    c.DrawCircle(pt.X, pt.Y, cr, ring);
                }
            }
            // Central circle
            float cx = w * 0.5f;
            float cy = h * 0.5f;
            float R = h * 0.44f;
            int sc = c.Save();
            using (var clipPath = new SKPath())
            {
                clipPath.AddCircle(cx, cy, R);
                c.ClipPath(clipPath, SKClipOperation.Intersect, true);
                DrawRectColor(c, cx - R, cy - R, R * 2f, R * 2f, 0xFF6E6E6Eu);
                // Pastel 6 color bars
                uint[] pastel = [0xFFD8D882u, 0xFF82D8D8u, 0xFF82D882u, 0xFFD882D8u, 0xFFD88282u, 0xFF8282D8u];
                float pw = (R * 2f) / 6f;
                for (int i = 0; i < 6; i++) DrawRectColor(c, cx - R + i * pw, cy - R * 0.55f, pw + 1f, R * 0.24f, pastel[i]);
                // 10-step grayscale
                float gw = (R * 2f) / 10f;
                for (int i = 0; i < 10; i++)
                {
                    byte v = (byte)(i * 28);
                    DrawRectColor(c, cx - R + i * gw, cy - R * 0.30f, gw + 1f, R * 0.22f, 0xFF000000u | ((uint)v << 16) | ((uint)v << 8) | v);
                }
                // Equator multiburst
                DrawRectColor(c, cx - R, cy - R * 0.08f, R * 2f, R * 0.16f, 0xFF202020u);
                int[] freqs = [2, 3, 4, 5, 4, 3, 2];
                float mbW = (R * 1.7f) / freqs.Length;
                for (int i = 0; i < freqs.Length; i++)
                {
                    float bx = cx - R * 0.85f + i * mbW;
                    int bars = freqs[i] * 4;
                    float sw = mbW / bars;
                    for (int k = 0; k < bars; k++)
                    {
                        DrawRectColor(c, bx + k * sw, cy - R * 0.06f, sw + 0.5f, R * 0.12f, (k % 2 == 0) ? 0xFFEAEAEAu : 0xFF141414u);
                    }
                }
                // Full 75% color bars (first bar 75% light gray)
                uint[] full = [0xFFC0C0C0u, 0xFFC0C000u, 0xFF00C0C0u, 0xFF00C000u, 0xFFC000C0u, 0xFFC00000u, 0xFF0000C0u];
                float fw2 = (R * 2f) / 7f;
                for (int i = 0; i < 7; i++) DrawRectColor(c, cx - R + i * fw2, cy + R * 0.08f, fw2 + 1f, R * 0.42f, full[i]);
                // Bottom alternating squares
                float sqW = (R * 2f) / 10f;
                for (int i = 0; i < 10; i++) DrawRectColor(c, cx - R + i * sqW, cy + R * 0.50f, sqW + 1f, R * 0.50f, (i % 2 == 0) ? 0xFF101010u : 0xFFD0D0D0u);
            }
            c.RestoreToCount(sc);
            using (var circleStroke = new SKPaint { Color = SKColors.White, Style = SKPaintStyle.Stroke, StrokeWidth = Math.Max(2f, w * 0.004f), IsAntialias = true })
            {
                c.DrawCircle(cx, cy, R, circleStroke);
            }
        }

        private static void DrawTit0249(SKCanvas c, float w, float h)
        {
            DrawGrid(c, w, h, 16, 12, 0xFF888888u, 0xFF1E1E1Eu, Math.Max(1f, w * 0.002f));
            float cellW = w / 16f;
            float cellH = h / 12f;
            // Clean gray border cells 2..7
            for (int i = 0; i < 16; i++)
            {
                DrawRectColor(c, i * cellW, 0, cellW, cellH * 0.8f, 0xFF9A9A9Au);
                DrawRectColor(c, i * cellW, h - cellH * 0.8f, cellW, cellH * 0.8f, 0xFF9A9A9Au);
            }
            // Corner white circles shrunk slightly so Cyrillic border labels remain 100% visible
            float cr = h * 0.118f;
            SKPoint[] corners = [new(w * 0.140f, h * 0.152f), new(w * 0.860f, h * 0.152f), new(w * 0.140f, h * 0.848f), new(w * 0.860f, h * 0.848f)];
            using (var wf = new SKPaint { Color = SKColors.White, IsAntialias = true })
            using (var bs = new SKPaint { Color = SKColors.Black, Style = SKPaintStyle.Stroke, StrokeWidth = Math.Max(1.5f, w * 0.0025f), IsAntialias = true })
            {
                foreach (var pt in corners)
                {
                    c.DrawCircle(pt.X, pt.Y, cr, wf);
                    c.DrawCircle(pt.X, pt.Y, cr, bs);
                    c.DrawCircle(pt.X, pt.Y, cr * 0.45f, bs);
                }
            }
            // Central circle
            float cx = w * 0.5f;
            float cy = h * 0.5f;
            float R = h * 0.42f;
            using (var wf = new SKPaint { Color = new SKColor(0xFFF2F2F2u), IsAntialias = true })
            using (var bs = new SKPaint { Color = SKColors.Black, Style = SKPaintStyle.Stroke, StrokeWidth = Math.Max(2f, w * 0.004f), IsAntialias = true })
            {
                c.DrawCircle(cx, cy, R, wf);
                c.DrawCircle(cx, cy, R, bs);
                c.DrawCircle(cx, cy, R * 0.14f, bs);
                c.DrawLine(cx - R, cy, cx + R, cy, bs);
                c.DrawLine(cx, cy - R, cx, cy + R, bs);
            }
            // Grayscale bars inside central circle
            for (int k = 0; k < 6; k++)
            {
                byte v = (byte)(35 + k * 42);
                DrawRectColor(c, cx - R * 0.62f + k * (R * 1.24f / 6f), cy - R * 0.34f, R * 1.24f / 6f + 1f, R * 0.12f, 0xFF000000u | ((uint)v << 16) | ((uint)v << 8) | v);
            }
            using var labelFont = new SKFont(SKTypeface.Default, Math.Max(10f, h * 0.042f));
            using var labelPaint = new SKPaint { Color = SKColors.Black, IsAntialias = true };
            c.DrawText("0249", cx, cy + R * 0.30f, SKTextAlign.Center, labelFont, labelPaint);
            // Border labels drawn on top pass
            using var borderFont = new SKFont(SKTypeface.Default, Math.Max(9f, h * 0.036f));
            string[] topNums = ["2", "3", "4", "5", "6", "7"];
            for (int i = 0; i < topNums.Length; i++)
            {
                float lx = w * (0.18f + i * 0.128f);
                c.DrawText(topNums[i], lx, cellH * 0.52f, SKTextAlign.Center, borderFont, labelPaint);
                c.DrawText(topNums[i], lx, h - cellH * 0.28f, SKTextAlign.Center, borderFont, labelPaint);
            }
            string[] sideLetters = ["\u0411", "\u0412", "\u0413", "\u0414"];
            for (int i = 0; i < sideLetters.Length; i++)
            {
                float ly = h * (0.19f + i * 0.205f);
                c.DrawText(sideLetters[i], cellW * 0.42f, ly, SKTextAlign.Center, borderFont, labelPaint);
                c.DrawText(sideLetters[i], w - cellW * 0.42f, ly, SKTextAlign.Center, borderFont, labelPaint);
            }
        }

        private static void DrawPm5544(SKCanvas c, float w, float h)
        {
            DrawGrid(c, w, h, 16, 12, 0xFF565656u, 0xFFDCDCDCu, Math.Max(1f, w * 0.002f));
            float cellW = w / 16f;
            float cellH = h / 12f;
            // Side PAL chroma bars
            DrawRectColor(c, 0, cellH, cellW * 1.1f, h * 0.35f, 0xFF9C843Cu);
            DrawRectColor(c, 0, h * 0.55f, cellW * 1.1f, h * 0.35f, 0xFF4C689Cu);
            DrawRectColor(c, w - cellW * 1.1f, cellH, cellW * 1.1f, h * 0.35f, 0xFF4C8E74u);
            DrawRectColor(c, w - cellW * 1.1f, h * 0.55f, cellW * 1.1f, h * 0.35f, 0xFF8C4C68u);

            float cx = w * 0.5f;
            float cy = h * 0.5f;
            float R = h * 0.44f;
            int sc = c.Save();
            using (var clip = new SKPath())
            {
                clip.AddCircle(cx, cy, R);
                c.ClipPath(clip, SKClipOperation.Intersect, true);
                DrawRectColor(c, cx - R, cy - R, R * 2f, R * 2f, 0xFFDCDCDCu);
                // Blank black top ID box (zero fake text)
                DrawRectColor(c, cx - R * 0.42f, cy - R * 0.72f, R * 0.84f, R * 0.17f, 0xFF000000u);
                // 6 color bars
                uint[] cols = [0xFFD8D800u, 0xFF00D8D8u, 0xFF00D800u, 0xFFD800D8u, 0xFFD80000u, 0xFF0000D8u];
                float bw = (R * 2f) / 6f;
                for (int i = 0; i < 6; i++) DrawRectColor(c, cx - R + i * bw, cy - R * 0.36f, bw + 1f, R * 0.30f, cols[i]);
                // Black equator band + center cross
                DrawRectColor(c, cx - R, cy - R * 0.06f, R * 2f, R * 0.12f, 0xFF000000u);
                DrawRectColor(c, cx - R * 0.02f, cy - R * 0.06f, R * 0.04f, R * 0.12f, 0xFFFFFFFFu);
                // 5-band multiburst
                int[] freqs = [1, 2, 3, 4, 5];
                float mbW = (R * 1.6f) / freqs.Length;
                for (int i = 0; i < freqs.Length; i++)
                {
                    int stripes = freqs[i] * 6;
                    float bx = cx - R * 0.8f + i * mbW;
                    float sw = mbW / stripes;
                    for (int k = 0; k < stripes; k++) DrawRectColor(c, bx + k * sw, cy + R * 0.08f, sw + 0.5f, R * 0.24f, (k % 2 == 0) ? 0xFFEAEAEAu : 0xFF151515u);
                }
                // 6-step grayscale
                float gw = (R * 1.8f) / 6f;
                for (int i = 0; i < 6; i++)
                {
                    byte v = (byte)(i * 51);
                    DrawRectColor(c, cx - R * 0.9f + i * gw, cy + R * 0.34f, gw + 1f, R * 0.16f, 0xFF000000u | ((uint)v << 16) | ((uint)v << 8) | v);
                }
                // Bottom ID box + yellow segment with centered red rectangle
                DrawRectColor(c, cx - R * 0.42f, cy + R * 0.54f, R * 0.84f, R * 0.14f, 0xFF000000u);
                DrawRectColor(c, cx - R, cy + R * 0.72f, R * 2f, R * 0.30f, 0xFFD8D800u);
                DrawRectColor(c, cx - R * 0.12f, cy + R * 0.72f, R * 0.24f, R * 0.30f, 0xFFD80000u);
            }
            c.RestoreToCount(sc);
            using var ring = new SKPaint { Color = SKColors.White, Style = SKPaintStyle.Stroke, StrokeWidth = Math.Max(2f, w * 0.004f), IsAntialias = true };
            c.DrawCircle(cx, cy, R, ring);
        }

        private static void DrawFubk(SKCanvas c, float w, float h)
        {
            DrawGrid(c, w, h, 16, 12, 0xFF3D3D3Du, 0xFFFFFFFFu, Math.Max(1f, w * 0.002f));
            float cx = w * 0.5f;
            float cy = h * 0.5f;
            float R = h * 0.44f;
            using (var ring = new SKPaint { Color = SKColors.White, Style = SKPaintStyle.Stroke, StrokeWidth = Math.Max(1.5f, w * 0.003f), IsAntialias = true })
            {
                c.DrawCircle(cx, cy, R, ring);
            }
            float ix = cx - R * 0.72f;
            float iw = R * 1.44f;
            // 8 color bars (first bar 75% light gray)
            uint[] bars = [0xFFC0C0C0u, 0xFFC0C000u, 0xFF00C0C0u, 0xFF00C000u, 0xFFC000C0u, 0xFFC00000u, 0xFF0000C0u, 0xFF101010u];
            float bw = iw / bars.Length;
            for (int i = 0; i < bars.Length; i++) DrawRectColor(c, ix + i * bw, cy - R * 0.62f, bw + 1f, R * 0.34f, bars[i]);
            // 5-step grayscale split by white center line
            for (int i = 0; i < 5; i++)
            {
                byte v = (byte)(i * 63);
                DrawRectColor(c, ix + i * (iw / 5f), cy - R * 0.24f, iw / 5f + 1f, R * 0.22f, 0xFF000000u | ((uint)v << 16) | ((uint)v << 8) | v);
            }
            DrawRectColor(c, cx - 1f, cy - R * 0.24f, 2f, R * 0.22f, 0xFFFFFFFFu);
            // Golden-ochre bar + multiburst
            DrawRectColor(c, ix, cy + R * 0.04f, iw * 0.65f, R * 0.22f, 0xFF202020u);
            DrawRectColor(c, ix + iw * 0.65f, cy + R * 0.04f, iw * 0.35f, R * 0.22f, 0xFFB57C00u);
            // Bottom red/blue chroma ramps
            using (var rGrad = new SKPaint { Shader = SKShader.CreateLinearGradient(new(ix, cy + R * 0.32f), new(ix + iw * 0.5f, cy + R * 0.32f), [new SKColor(0xD0, 0x00, 0x00), SKColors.Black], SKShaderTileMode.Clamp) })
            {
                c.DrawRect(ix, cy + R * 0.32f, iw * 0.5f, R * 0.16f, rGrad);
            }
            using (var bGrad = new SKPaint { Shader = SKShader.CreateLinearGradient(new(ix + iw * 0.5f, cy + R * 0.32f), new(ix + iw, cy + R * 0.32f), [SKColors.Black, new SKColor(0x00, 0x30, 0xD0)], SKShaderTileMode.Clamp) })
            {
                c.DrawRect(ix + iw * 0.5f, cy + R * 0.32f, iw * 0.5f, R * 0.16f, bGrad);
            }
        }

        private void DrawIndianHead(SKCanvas c, float w, float h)
        {
            var bmp = _getIndianHead();
            if (bmp != null)
            {
                using var paint = new SKPaint { IsAntialias = true };
                c.DrawBitmap(bmp, new SKRect(0, 0, w, h), paint);
                return;
            }
            // Safe procedural monochrome fallback with zero fake brand text
            DrawRectColor(c, 0, 0, w, h, 0xFF1A1A1Au);
            using var ws = new SKPaint { Color = SKColors.White, Style = SKPaintStyle.Stroke, StrokeWidth = Math.Max(2f, w * 0.004f), IsAntialias = true };
            c.DrawCircle(w * 0.5f, h * 0.5f, h * 0.42f, ws);
            c.DrawCircle(w * 0.5f, h * 0.5f, h * 0.25f, ws);
            c.DrawLine(0, h * 0.5f, w, h * 0.5f, ws);
            c.DrawLine(w * 0.5f, 0, w * 0.5f, h, ws);
        }
    }
}

/// <summary>
/// Fullscreen TV Calibration card viewer modal for Windows (Avalonia UI).
/// Supports cycling cards, Esc/close, and persisting BOTH mode and background toggle ON.
/// </summary>
public sealed class StormTvCalibrationFullscreenOverlay : Border
{
    private StormTvCalibrationMode _currentMode;
    private bool _bgActive;
    private readonly StormTvCalibrationBackgroundControl _preview;
    private readonly TextBlock _titleText;
    private readonly ToggleSwitch _bgToggle;
    private readonly Action<string, bool> _onApply;
    private readonly Action _onClose;

    public StormTvCalibrationFullscreenOverlay(
        string? initialModeId,
        bool backgroundEnabled,
        bool isDarkTheme,
        string toggleLabel,
        Action<string, bool> onApply,
        Action onClose)
    {
        _onApply = onApply;
        _onClose = onClose;
        var parsed = StormTvCalibrationModes.FromId(initialModeId);
        _currentMode = parsed == StormTvCalibrationMode.Off ? StormTvCalibrationMode.WhiteSnow : parsed;
        _bgActive = backgroundEnabled;

        Background = Brushes.Black;
        Focusable = true;

        var root = new Grid();
        _preview = new StormTvCalibrationBackgroundControl();
        _preview.Configure(StormTvCalibrationModes.ToId(_currentMode), true, isDarkTheme, showScrim: false, opacityOverride: 1.0f);
        root.Children.Add(_preview);

        var topBar = new Border
        {
            Background = new SolidColorBrush(Color.FromArgb(185, 8, 12, 20)),
            CornerRadius = new CornerRadius(12),
            Padding = new Thickness(14, 8),
            Margin = new Thickness(16),
            VerticalAlignment = VerticalAlignment.Top,
            HorizontalAlignment = HorizontalAlignment.Stretch,
        };
        var topRow = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto") };
        _titleText = new TextBlock
        {
            Text = StormTvCalibrationModes.DisplayLabel(_currentMode),
            FontSize = 15,
            FontWeight = FontWeight.Bold,
            Foreground = Brushes.White,
            VerticalAlignment = VerticalAlignment.Center,
        };
        topRow.Children.Add(_titleText);

        var closeBtn = new Button
        {
            Content = "X",
            Width = 34,
            Height = 34,
            Background = new SolidColorBrush(Color.FromArgb(120, 40, 48, 64)),
            Foreground = Brushes.White,
            CornerRadius = new CornerRadius(8),
            HorizontalContentAlignment = HorizontalAlignment.Center,
            VerticalContentAlignment = VerticalAlignment.Center,
        };
        closeBtn.Click += (_, _) => _onClose();
        topRow.Children.Add(closeBtn);
        Grid.SetColumn(closeBtn, 2);
        topBar.Child = topRow;
        root.Children.Add(topBar);

        var bottomBar = new Border
        {
            Background = new SolidColorBrush(Color.FromArgb(195, 8, 12, 20)),
            CornerRadius = new CornerRadius(14),
            Padding = new Thickness(14, 10),
            Margin = new Thickness(16),
            VerticalAlignment = VerticalAlignment.Bottom,
            HorizontalAlignment = HorizontalAlignment.Center,
        };
        var bottomStack = new StackPanel { Spacing = 8 };
        var cardsRow = new WrapPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Center };
        foreach (var mode in StormTvCalibrationModes.Selectable)
        {
            var m = mode;
            var btn = new Button
            {
                Content = StormTvCalibrationModes.DisplayLabel(m),
                Margin = new Thickness(3),
                Padding = new Thickness(10, 6),
                CornerRadius = new CornerRadius(8),
                Background = new SolidColorBrush(Color.FromArgb(160, 24, 34, 52)),
                Foreground = Brushes.White,
            };
            btn.Click += (_, _) =>
            {
                _currentMode = m;
                _titleText.Text = StormTvCalibrationModes.DisplayLabel(m);
                _preview.Configure(StormTvCalibrationModes.ToId(m), true, isDarkTheme, showScrim: false, opacityOverride: 1.0f);
                _onApply(StormTvCalibrationModes.ToId(m), _bgActive);
            };
            cardsRow.Children.Add(btn);
        }
        bottomStack.Children.Add(cardsRow);

        var toggleRow = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 12,
            HorizontalAlignment = HorizontalAlignment.Center,
        };
        toggleRow.Children.Add(new TextBlock
        {
            Text = toggleLabel,
            Foreground = Brushes.White,
            FontWeight = FontWeight.SemiBold,
            VerticalAlignment = VerticalAlignment.Center,
        });
        _bgToggle = new ToggleSwitch { IsChecked = _bgActive, OnContent = "", OffContent = "" };
        _bgToggle.IsCheckedChanged += (_, _) =>
        {
            _bgActive = _bgToggle.IsChecked == true;
            _onApply(StormTvCalibrationModes.ToId(_currentMode), _bgActive);
        };
        toggleRow.Children.Add(_bgToggle);
        bottomStack.Children.Add(toggleRow);

        bottomBar.Child = bottomStack;
        root.Children.Add(bottomBar);

        Child = root;
        KeyDown += (_, e) =>
        {
            if (e.Key == Key.Escape) { _onClose(); e.Handled = true; }
            else if (e.Key == Key.Left)
            {
                _currentMode = StormTvCalibrationModes.Prev(_currentMode);
                _titleText.Text = StormTvCalibrationModes.DisplayLabel(_currentMode);
                _preview.Configure(StormTvCalibrationModes.ToId(_currentMode), true, isDarkTheme, showScrim: false, opacityOverride: 1.0f);
                _onApply(StormTvCalibrationModes.ToId(_currentMode), _bgActive);
                e.Handled = true;
            }
            else if (e.Key == Key.Right)
            {
                _currentMode = StormTvCalibrationModes.Next(_currentMode);
                _titleText.Text = StormTvCalibrationModes.DisplayLabel(_currentMode);
                _preview.Configure(StormTvCalibrationModes.ToId(_currentMode), true, isDarkTheme, showScrim: false, opacityOverride: 1.0f);
                _onApply(StormTvCalibrationModes.ToId(_currentMode), _bgActive);
                e.Handled = true;
            }
        };
    }
}
