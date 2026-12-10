// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using SkiaSharp;
using StormWiiU.Core.Configuration;
using StormWiiU.Core.Native;

namespace StormWiiU.UI.Views.Emulation;

public sealed record ButtonStylePalette(
    string DisplayName,
    SKColor DeckFill,
    SKColor DpadColor,
    SKColor ButtonAFill,
    SKColor ButtonBFill,
    SKColor TriggerFill,
    SKColor StartSelectFill,
    SKColor GlyphColor,
    SKColor GlowColor
);

public enum OverlayHitboxKind
{
    Button = 0,
    LeftStick = 1,
    RightStick = 2,
    TvSwap = 3,
}

public readonly record struct OverlayHitbox(StormKeyMask Key, Rect Bounds, bool IsTurbo = false, OverlayHitboxKind Kind = OverlayHitboxKind.Button);

/// <summary>
/// Per-System Overlay & Interactive Button Deck renderer using SkiaSharp.
/// Renders selectable bezel/deck styles and authentic Nintendo Wii U GamePad controls.
/// </summary>
public static class GbcaOverlayRenderer
{
    public static ButtonStylePalette GetButtonPalette(OverlayButtonStyle style) => style switch
    {
        OverlayButtonStyle.WiiUGamePad => new("Wii U GamePad", new SKColor(20, 22, 30, 155), SKColor.Parse("#1F232B"), SKColor.Parse("#009AC7"), SKColor.Parse("#EF4444"), SKColor.Parse("#475569"), SKColor.Parse("#334155"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#38BDF8")),
        OverlayButtonStyle.WiiUProBlack => new("Wii U Pro Black", new SKColor(15, 17, 24, 160), SKColor.Parse("#18181B"), SKColor.Parse("#3B82F6"), SKColor.Parse("#EF4444"), SKColor.Parse("#52525B"), SKColor.Parse("#27272A"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#60A5FA")),
        OverlayButtonStyle.WiiUWhite => new("Wii U Basic White", new SKColor(240, 244, 248, 150), SKColor.Parse("#E2E8F0"), SKColor.Parse("#0284C7"), SKColor.Parse("#DC2626"), SKColor.Parse("#94A3B8"), SKColor.Parse("#CBD5E1"), SKColor.Parse("#0F172A"), SKColor.Parse("#009AC7")),
        OverlayButtonStyle.StormNeon => new("STORM NEON", new SKColor(14, 16, 32, 150), SKColor.Parse("#1E293B"), SKColor.Parse("#6366F1"), SKColor.Parse("#8B5CF6"), SKColor.Parse("#06B6D4"), SKColor.Parse("#334155"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#22D3EE")),
        OverlayButtonStyle.MatteDark => new("Matte Dark", new SKColor(18, 20, 26, 165), SKColor.Parse("#272A35"), SKColor.Parse("#323644"), SKColor.Parse("#323644"), SKColor.Parse("#272A35"), SKColor.Parse("#1F222D"), SKColor.Parse("#E2E8F0"), SKColor.Parse("#94A3B8")),
        OverlayButtonStyle.CrystalGlass => new("Crystal Glass", new SKColor(255, 255, 255, 90), new SKColor(226, 232, 240, 135), new SKColor(56, 189, 248, 150), new SKColor(168, 85, 247, 150), new SKColor(203, 213, 225, 135), new SKColor(148, 163, 184, 135), SKColor.Parse("#FFFFFF"), SKColor.Parse("#38BDF8")),
        OverlayButtonStyle.Cyberpunk => new("Cyberpunk", new SKColor(16, 12, 28, 160), SKColor.Parse("#1F1A38"), SKColor.Parse("#FCEE09"), SKColor.Parse("#FF007F"), SKColor.Parse("#00F0FF"), SKColor.Parse("#312E81"), SKColor.Parse("#0B0A10"), SKColor.Parse("#FF007F")),
        OverlayButtonStyle.Sakura => new("Sakura", new SKColor(80, 28, 52, 145), SKColor.Parse("#FBCFE8"), SKColor.Parse("#F472B6"), SKColor.Parse("#EC4899"), SKColor.Parse("#F9A8D4"), SKColor.Parse("#9D174D"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#F472B6")),
        OverlayButtonStyle.CrimsonGold => new("Crimson Gold", new SKColor(85, 16, 16, 160), SKColor.Parse("#27272A"), SKColor.Parse("#D4AF37"), SKColor.Parse("#D4AF37"), SKColor.Parse("#B45309"), SKColor.Parse("#52525B"), SKColor.Parse("#18181B"), SKColor.Parse("#FACC15")),
        OverlayButtonStyle.EmeraldMint => new("Emerald Mint", new SKColor(20, 83, 45, 150), SKColor.Parse("#15803D"), SKColor.Parse("#BEF264"), SKColor.Parse("#4ADE80"), SKColor.Parse("#22C55E"), SKColor.Parse("#166534"), SKColor.Parse("#052E16"), SKColor.Parse("#84CC16")),
        OverlayButtonStyle.MinimalBlack => new("Minimal Black", new SKColor(12, 13, 18, 170), SKColor.Parse("#1F222A"), SKColor.Parse("#2D323E"), SKColor.Parse("#2D323E"), SKColor.Parse("#374151"), SKColor.Parse("#181A20"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#E2E8F0")),
        OverlayButtonStyle.SmokedGlass => new("Smoked Glass", new SKColor(31, 41, 55, 125), new SKColor(75, 85, 99, 165), new SKColor(107, 114, 128, 175), new SKColor(107, 114, 128, 175), new SKColor(55, 65, 81, 165), new SKColor(31, 41, 55, 170), SKColor.Parse("#F3F4F6"), SKColor.Parse("#9CA3AF")),
        OverlayButtonStyle.StudioCyan => new("Studio Cyan", new SKColor(15, 23, 42, 155), SKColor.Parse("#1E293B"), SKColor.Parse("#06B6D4"), SKColor.Parse("#38BDF8"), SKColor.Parse("#0EA5E9"), SKColor.Parse("#334155"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#22D3EE")),
        _ => new("STORM NEON", new SKColor(14, 16, 32, 150), SKColor.Parse("#1E293B"), SKColor.Parse("#6366F1"), SKColor.Parse("#8B5CF6"), SKColor.Parse("#06B6D4"), SKColor.Parse("#334155"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#22D3EE")),
    };

    public static List<OverlayHitbox> ComputeHitboxes(int width, int height, SystemOverlayProfile profile, StormPlatform platform = StormPlatform.None)
    {
        var boxes = new List<OverlayHitbox>();
        if (!profile.ShowControlsDeck || width < 120 || height < 120) return boxes;

        double s = Math.Clamp(profile.Scale, 0.5, 2.0);
        double deckH = Math.Clamp(height * 0.21 * s, 82, 165);
        double cy = height - deckH * 0.55;

        double auxW = Math.Clamp(52 * s, 38, 72);
        double auxH = Math.Clamp(20 * s, 16, 25);
        double leftColX = 14;
        boxes.Add(new(StormKeyMask.ZL, new Rect(leftColX, Math.Max(8, cy - auxH * 1.65), auxW, auxH)));
        boxes.Add(new(StormKeyMask.L, new Rect(leftColX, cy - auxH * 0.5, auxW, auxH)));
        double stickClickR = Math.Clamp(deckH * 0.125, 11, 19);
        boxes.Add(new(StormKeyMask.L3, new Rect(leftColX + auxW * 0.5 - stickClickR, cy + auxH * 0.72, stickClickR * 2, stickClickR * 2)));

        // Left Analog Stick + D-Pad cleanly side-by-side without overlapping
        double stickR = Math.Clamp(deckH * 0.27, 20, 40);
        double lStickCx = leftColX + auxW + 12 + stickR;
        double lStickCy = cy - 4;
        boxes.Add(new(StormKeyMask.None, new Rect(lStickCx - stickR, lStickCy - stickR, stickR * 2, stickR * 2), Kind: OverlayHitboxKind.LeftStick));

        double dpadR = Math.Clamp(deckH * 0.29, 22, 42);
        double dpadCx = lStickCx + stickR + 12 + dpadR;
        double arm = dpadR * 0.72;
        boxes.Add(new(StormKeyMask.Up, new Rect(dpadCx - arm * 0.5, cy - dpadR, arm, arm)));
        boxes.Add(new(StormKeyMask.Down, new Rect(dpadCx - arm * 0.5, cy + dpadR - arm, arm, arm)));
        boxes.Add(new(StormKeyMask.Left, new Rect(dpadCx - dpadR, cy - arm * 0.5, arm, arm)));
        boxes.Add(new(StormKeyMask.Right, new Rect(dpadCx + dpadR - arm, cy - arm * 0.5, arm, arm)));

        // Right triggers + R3 on far right
        double rightColX = width - auxW - 14;
        boxes.Add(new(StormKeyMask.ZR, new Rect(rightColX, Math.Max(8, cy - auxH * 1.65), auxW, auxH)));
        boxes.Add(new(StormKeyMask.R, new Rect(rightColX, cy - auxH * 0.5, auxW, auxH)));
        boxes.Add(new(StormKeyMask.R3, new Rect(rightColX + auxW * 0.5 - stickClickR, cy + auxH * 0.72, stickClickR * 2, stickClickR * 2)));

        // Wii U X / Y / A / B diamond on right
        double btnR = Math.Clamp(deckH * 0.145, 13, 24);
        double spacingFactor = Math.Clamp(profile.AbSpacingPercent, 95, 200) / 100.0;
        double diamondOffset = btnR * (profile.SeparateABButtons ? 1.38 : 1.25) * spacingFactor;
        double abBaseX = rightColX - 16 - btnR - diamondOffset;
        boxes.Add(new(StormKeyMask.X, new Rect(abBaseX - btnR, cy - diamondOffset - btnR, btnR * 2, btnR * 2)));
        boxes.Add(new(StormKeyMask.B, new Rect(abBaseX - btnR, cy + diamondOffset - btnR, btnR * 2, btnR * 2)));
        boxes.Add(new(StormKeyMask.Y, new Rect(abBaseX - diamondOffset - btnR, cy - btnR, btnR * 2, btnR * 2)));
        boxes.Add(new(StormKeyMask.A, new Rect(abBaseX + diamondOffset - btnR, cy - btnR, btnR * 2, btnR * 2)));

        double rightNextLeft = abBaseX - diamondOffset - btnR;
        if (profile.ShowTurboButtons)
        {
            double tR = Math.Clamp(btnR * 0.72, 10, 17);
            double tbCx = rightNextLeft - 10 - tR;
            boxes.Add(new(StormKeyMask.B, new Rect(tbCx - tR, cy + tR * 0.35 - tR, tR * 2, tR * 2), IsTurbo: true));
            boxes.Add(new(StormKeyMask.A, new Rect(tbCx - tR, cy - tR * 1.45 - tR, tR * 2, tR * 2), IsTurbo: true));
            rightNextLeft = tbCx - tR;
        }

        // Right Analog Stick cleanly to the left of X/Y/A/B (and turbo buttons)
        double rStickCx = rightNextLeft - 12 - stickR;
        double rStickCy = cy - 4;
        boxes.Add(new(StormKeyMask.None, new Rect(rStickCx - stickR, rStickCy - stickR, stickR * 2, stickR * 2), Kind: OverlayHitboxKind.RightStick));

        // Center-bottom Wii U strip: - (Minus), TV swap, HOME, + (Plus)
        double pillW = Math.Clamp(48 * s, 38, 66);
        double pillH = Math.Clamp(18 * s, 15, 24);
        double pillY = height - pillH - 10;
        double gapP = Math.Clamp(10 * s, 6, 16);
        double rowW = pillW * 4 + gapP * 3;
        double rowStartX = Math.Max(dpadCx + dpadR + 10, (width - rowW) * 0.5);
        if (rowStartX + rowW <= rStickCx - stickR - 8)
        {
            boxes.Add(new(StormKeyMask.Minus, new Rect(rowStartX, pillY, pillW, pillH)));
            boxes.Add(new(StormKeyMask.Tv, new Rect(rowStartX + (pillW + gapP) * 1, pillY, pillW, pillH), Kind: OverlayHitboxKind.TvSwap));
            boxes.Add(new(StormKeyMask.Home, new Rect(rowStartX + (pillW + gapP) * 2, pillY, pillW, pillH)));
            boxes.Add(new(StormKeyMask.Plus, new Rect(rowStartX + (pillW + gapP) * 3, pillY, pillW, pillH)));
        }
        else
        {
            boxes.Add(new(StormKeyMask.Minus, new Rect(Math.Max(14, dpadCx - pillW * 0.5), height - pillH - 6, pillW, pillH)));
            boxes.Add(new(StormKeyMask.Plus, new Rect(Math.Min(width - pillW - 14, abBaseX - pillW * 0.5), height - pillH - 6, pillW, pillH)));
            double sysY = Math.Max(8, cy - stickR - pillH - 8);
            boxes.Add(new(StormKeyMask.Tv, new Rect(width * 0.5 - pillW - 4, sysY, pillW, pillH), Kind: OverlayHitboxKind.TvSwap));
            boxes.Add(new(StormKeyMask.Home, new Rect(width * 0.5 + 4, sysY, pillW, pillH)));
        }

        return boxes;
    }

    public static WriteableBitmap RenderOverlayBitmap(
        int width,
        int height,
        Rect screenRect,
        StormPlatform platform,
        SystemOverlayProfile profile,
        uint pressedMask,
        uint pressedTurboMask = 0,
        bool hideControlsDeck = false,
        float stickLx = 0f,
        float stickLy = 0f,
        float stickRx = 0f,
        float stickRy = 0f,
        bool drcSwapped = false)
    {
        int w = Math.Max(64, width);
        int h = Math.Max(64, height);
        var wb = new WriteableBitmap(new PixelSize(w, h), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);

        using var locked = wb.Lock();
        var info = new SKImageInfo(w, h, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColors.Transparent);

        byte alpha = (byte)Math.Clamp((int)(profile.Opacity * 255f), 25, 255);
        var pal = GetButtonPalette(profile.ButtonStyle);

        // 1. Optional LCD Bezel Frame Overlay around screenRect
        DrawBezelOverlay(canvas, screenRect, profile.OverlayLayout, pal, alpha);

        // 2. Interactive / Live Status Button Deck
        if (profile.ShowControlsDeck && !hideControlsDeck)
        {
            var hitboxes = ComputeHitboxes(w, h, profile, platform);
            DrawButtonDeck(canvas, w, h, profile, pal, hitboxes, pressedMask, alpha, platform, pressedTurboMask, stickLx, stickLy, stickRx, stickRy, drcSwapped);
        }

        canvas.Flush();
        return wb;
    }

    public static WriteableBitmap RenderPreviewBitmap(int width, int height, StormPlatform platform, SystemOverlayProfile profile)
    {
        var wb = new WriteableBitmap(new PixelSize(width, height), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);
        using var locked = wb.Lock();
        var info = new SKImageInfo(width, height, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColor.Parse("#0B0D16"));

        var pal = GetButtonPalette(profile.ButtonStyle);
        var screenRect = new Rect(18, 10, width - 36, height * 0.50);
        DrawBezelOverlay(canvas, screenRect, profile.OverlayLayout, pal, 240);

        if (profile.ShowControlsDeck)
        {
            var miniProfile = new SystemOverlayProfile
            {
                OverlayLayout = profile.OverlayLayout,
                ButtonStyle = profile.ButtonStyle,
                Opacity = profile.Opacity,
                Scale = 0.72f,
                ShowControlsDeck = true,
                ShowPlatformActions = profile.ShowPlatformActions,
                SeparateABButtons = profile.SeparateABButtons,
                AbSpacingPercent = profile.AbSpacingPercent
            };
            var hitboxes = ComputeHitboxes(width, height, miniProfile, platform);
            DrawButtonDeck(canvas, width, height, miniProfile, pal, hitboxes, (uint)(StormKeyMask.A | StormKeyMask.Right), 240, platform);
        }

        canvas.Flush();
        return wb;
    }

    private static void DrawBezelOverlay(SKCanvas canvas, Rect screenRect, OverlayBezelStyle style, ButtonStylePalette pal, byte alpha)
    {
        if (style == OverlayBezelStyle.None) return;

        var r = new SKRect((float)screenRect.X - 4, (float)screenRect.Y - 4, (float)screenRect.Right + 4, (float)screenRect.Bottom + 4);
        var rr = new SKRoundRect(r, 8f, 8f);

        using var stroke = new SKPaint
        {
            Style = SKPaintStyle.Stroke,
            StrokeWidth = style is OverlayBezelStyle.StormNeonDeck or OverlayBezelStyle.CyberGrid ? 2.4f : 1.5f,
            Color = (style is OverlayBezelStyle.StormNeonDeck or OverlayBezelStyle.CyberGrid ? pal.GlowColor : SKColor.Parse("#94A3B8")).WithAlpha(alpha),
            IsAntialias = true
        };
        canvas.DrawRoundRect(rr, stroke);

        if (style == OverlayBezelStyle.StormNeonDeck)
        {
            using var glow = new SKPaint
            {
                Style = SKPaintStyle.Stroke,
                StrokeWidth = 4f,
                Color = pal.GlowColor.WithAlpha((byte)(alpha / 3)),
                MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, 5f),
                IsAntialias = true
            };
            canvas.DrawRoundRect(rr, glow);
        }
        else if (style == OverlayBezelStyle.CyberGrid)
        {
            using var cornerPaint = new SKPaint { Color = pal.GlowColor.WithAlpha(alpha), StrokeWidth = 3f, IsAntialias = true };
            float cl = 14f;
            canvas.DrawLine(r.Left, r.Top, r.Left + cl, r.Top, cornerPaint);
            canvas.DrawLine(r.Left, r.Top, r.Left, r.Top + cl, cornerPaint);
            canvas.DrawLine(r.Right - cl, r.Top, r.Right, r.Top, cornerPaint);
            canvas.DrawLine(r.Right, r.Top, r.Right, r.Top + cl, cornerPaint);
            canvas.DrawLine(r.Left, r.Bottom, r.Left + cl, r.Bottom, cornerPaint);
            canvas.DrawLine(r.Left, r.Bottom - cl, r.Left, r.Bottom, cornerPaint);
            canvas.DrawLine(r.Right - cl, r.Bottom, r.Right, r.Bottom, cornerPaint);
            canvas.DrawLine(r.Right, r.Bottom - cl, r.Right, r.Bottom, cornerPaint);
        }
    }

    private static void DrawButtonDeck(
        SKCanvas canvas,
        int w,
        int h,
        SystemOverlayProfile profile,
        ButtonStylePalette pal,
        List<OverlayHitbox> hitboxes,
        uint pressedMask,
        byte alpha,
        StormPlatform platform,
        uint pressedTurboMask = 0,
        float stickLx = 0f,
        float stickLy = 0f,
        float stickRx = 0f,
        float stickRy = 0f,
        bool drcSwapped = false)
    {
        if (profile.OverlayLayout is OverlayBezelStyle.GlassDeck or OverlayBezelStyle.StormNeonDeck or OverlayBezelStyle.RetroPlastic)
        {
            float deckH = (float)Math.Clamp(h * 0.21 * profile.Scale, 76, 165);
            var deckRect = new SKRect(10, h - deckH - 4, w - 10, h - 4);
            var deckColor = pal.DeckFill.WithAlpha((byte)Math.Clamp((int)(pal.DeckFill.Alpha * (alpha / 255f)), 25, 210));
            using var deckPaint = new SKPaint { Color = deckColor, IsAntialias = true };
            canvas.DrawRoundRect(new SKRoundRect(deckRect, 14f), deckPaint);

            using var rim = new SKPaint
            {
                Style = SKPaintStyle.Stroke,
                StrokeWidth = 1.2f,
                Color = pal.GlowColor.WithAlpha((byte)(alpha * 0.45)),
                IsAntialias = true
            };
            canvas.DrawRoundRect(new SKRoundRect(deckRect, 14f), rim);
        }

        foreach (var box in hitboxes)
        {
            var r = new SKRect((float)box.Bounds.X, (float)box.Bounds.Y, (float)box.Bounds.Right, (float)box.Bounds.Bottom);
            if (box.Kind is OverlayHitboxKind.LeftStick or OverlayHitboxKind.RightStick)
            {
                bool isLeft = box.Kind == OverlayHitboxKind.LeftStick;
                float sx = isLeft ? stickLx : stickRx;
                float sy = isLeft ? stickLy : stickRy;
                DrawAnalogStick(canvas, r.MidX, r.MidY, r.Width * 0.48f, sx, sy, pal, alpha, isLeft ? "L" : "R");
                continue;
            }
            if (box.IsTurbo)
            {
                bool tPressed = (pressedTurboMask & (uint)box.Key) != 0;
                SKColor tFill = tPressed ? pal.GlowColor : SKColor.Parse("#D97706");
                string tLabel = box.Key == StormKeyMask.A ? "TA" : "TB";
                DrawRoundButton(canvas, r.MidX, r.MidY, r.Width * 0.46f, tFill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), tLabel, tPressed, pal.GlowColor);
                continue;
            }

            bool pressed = (pressedMask & (uint)box.Key) != 0 || (box.Kind == OverlayHitboxKind.TvSwap && drcSwapped);

            if (box.Key is StormKeyMask.A or StormKeyMask.B or StormKeyMask.X or StormKeyMask.Y or StormKeyMask.L3 or StormKeyMask.R3)
            {
                SKColor fill = box.Key is StormKeyMask.L3 or StormKeyMask.R3
                    ? pal.TriggerFill
                    : (box.Key is StormKeyMask.A or StormKeyMask.X ? pal.ButtonAFill : pal.ButtonBFill);
                if (pressed) fill = pal.GlowColor;
                string label = box.Key switch
                {
                    StormKeyMask.A => "A",
                    StormKeyMask.B => "B",
                    StormKeyMask.X => "X",
                    StormKeyMask.Y => "Y",
                    StormKeyMask.L3 => "L3",
                    _ => "R3",
                };
                DrawRoundButton(canvas, r.MidX, r.MidY, r.Width * 0.46f, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), label, pressed, pal.GlowColor);
            }
            else if (box.Key is StormKeyMask.Plus or StormKeyMask.Minus or StormKeyMask.Power or StormKeyMask.Home or StormKeyMask.Tv)
            {
                SKColor fill = pressed ? pal.GlowColor : pal.StartSelectFill;
                string label = box.Key switch
                {
                    StormKeyMask.Plus => "+",
                    StormKeyMask.Power => "PWR",
                    StormKeyMask.Home => "HOME",
                    StormKeyMask.Tv => "TV",
                    _ => "-",
                };
                DrawPillButton(canvas, r, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), label, pressed, pal.GlowColor);
            }
            else if (box.Key is StormKeyMask.L or StormKeyMask.R or StormKeyMask.ZL or StormKeyMask.ZR or StormKeyMask.Mic)
            {
                SKColor fill = pressed ? pal.GlowColor : pal.TriggerFill;
                string label = box.Key switch
                {
                    StormKeyMask.L => "L",
                    StormKeyMask.R => "R",
                    StormKeyMask.ZL => "ZL",
                    StormKeyMask.ZR => "ZR",
                    _ => "MIC",
                };
                DrawPillButton(canvas, r, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), label, pressed, pal.GlowColor);
            }
            else
            {
                SKColor fill = pressed ? pal.GlowColor : pal.DpadColor;
                string arrow = box.Key switch
                {
                    StormKeyMask.Up => "^",
                    StormKeyMask.Down => "v",
                    StormKeyMask.Left => "<",
                    _ => ">",
                };
                DrawDpadSegment(canvas, r, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), arrow, pressed);
            }
        }
    }

    private static void DrawRoundButton(SKCanvas canvas, float cx, float cy, float radius, SKColor fill, SKColor glyphCol, string text, bool pressed, SKColor glow)
    {
        if (pressed)
        {
            using var gp = new SKPaint { Color = glow.WithAlpha(160), MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, 6f), IsAntialias = true };
            canvas.DrawCircle(cx, cy, radius + 3f, gp);
        }
        using (var p = new SKPaint
        {
            Shader = SKShader.CreateRadialGradient(new SKPoint(cx - radius * 0.25f, cy - radius * 0.25f), radius * 1.3f, [fill, new SKColor((byte)(fill.Red * 0.65), (byte)(fill.Green * 0.65), (byte)(fill.Blue * 0.65), fill.Alpha)], SKShaderTileMode.Clamp),
            IsAntialias = true
        })
        {
            canvas.DrawCircle(cx, cy, radius, p);
        }
        using var border = new SKPaint { Style = SKPaintStyle.Stroke, StrokeWidth = 1.4f, Color = new SKColor((byte)(255), (byte)(255), (byte)(255), (byte)(140)), IsAntialias = true };
        canvas.DrawCircle(cx, cy, radius, border);

        using var tf = SKTypeface.FromFamilyName("Segoe UI", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright);
        using var font = new SKFont(tf, Math.Max(10f, radius * 0.92f));
        using var tp = new SKPaint { Color = glyphCol, IsAntialias = true };
        var fm = font.Metrics;
        float textY = cy - (fm.Ascent + fm.Descent) * 0.5f;
        canvas.DrawText(text, cx, textY, SKTextAlign.Center, font, tp);
    }

    private static void DrawPillButton(SKCanvas canvas, SKRect rect, SKColor fill, SKColor glyphCol, string text, bool pressed, SKColor glow)
    {
        if (pressed)
        {
            using var gp = new SKPaint { Color = glow.WithAlpha(150), MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, 5f), IsAntialias = true };
            canvas.DrawRoundRect(new SKRoundRect(rect, rect.Height * 0.5f), gp);
        }
        using var p = new SKPaint { Color = fill, IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, rect.Height * 0.5f), p);
        using var border = new SKPaint { Style = SKPaintStyle.Stroke, StrokeWidth = 1.1f, Color = new SKColor((byte)(255), (byte)(255), (byte)(255), (byte)(130)), IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, rect.Height * 0.5f), border);

        using var tf = SKTypeface.FromFamilyName("Segoe UI", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright);
        using var font = new SKFont(tf, Math.Clamp(rect.Height * 0.56f, 8.5f, 12f));
        using var tp = new SKPaint { Color = glyphCol, IsAntialias = true };
        var fm = font.Metrics;
        float textY = rect.MidY - (fm.Ascent + fm.Descent) * 0.5f;
        canvas.DrawText(text, rect.MidX, textY, SKTextAlign.Center, font, tp);
    }

    private static void DrawDpadSegment(SKCanvas canvas, SKRect rect, SKColor fill, SKColor glyphCol, string arrow, bool pressed)
    {
        using var p = new SKPaint { Color = fill, IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, 5f), p);
        using var border = new SKPaint { Style = SKPaintStyle.Stroke, StrokeWidth = pressed ? 1.6f : 1.0f, Color = new SKColor((byte)(255), (byte)(255), (byte)(255), (byte)(110)), IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, 5f), border);

        using var tf = SKTypeface.FromFamilyName("Consolas", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright);
        using var font = new SKFont(tf, Math.Clamp(rect.Height * 0.56f, 9f, 13f));
        using var tp = new SKPaint { Color = glyphCol, IsAntialias = true };
        var fm = font.Metrics;
        float textY = rect.MidY - (fm.Ascent + fm.Descent) * 0.5f;
        canvas.DrawText(arrow, rect.MidX, textY, SKTextAlign.Center, font, tp);
    }

    private static void DrawAnalogStick(SKCanvas canvas, float cx, float cy, float radius, float nx, float ny, ButtonStylePalette pal, byte alpha, string badge)
    {
        bool active = Math.Abs(nx) > 0.05f || Math.Abs(ny) > 0.05f;
        using (var well = new SKPaint { Color = pal.DeckFill.WithAlpha((byte)Math.Clamp((int)alpha, 90, 225)), IsAntialias = true })
        {
            canvas.DrawCircle(cx, cy, radius, well);
        }
        using (var ring = new SKPaint { Style = SKPaintStyle.Stroke, StrokeWidth = active ? 2.0f : 1.3f, Color = (active ? pal.GlowColor : pal.DpadColor).WithAlpha(alpha), IsAntialias = true })
        {
            canvas.DrawCircle(cx, cy, radius, ring);
        }

        float travel = radius * 0.44f;
        float knobX = cx + Math.Clamp(nx, -1f, 1f) * travel;
        float knobY = cy - Math.Clamp(ny, -1f, 1f) * travel;
        float knobR = radius * 0.50f;
        SKColor knobCol = active ? pal.GlowColor : pal.DpadColor;
        DrawRoundButton(canvas, knobX, knobY, knobR, knobCol.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), badge, active, pal.GlowColor);
    }
}
