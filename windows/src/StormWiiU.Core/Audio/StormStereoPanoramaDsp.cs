// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System;

namespace StormWiiU.Core.Audio;

/// <summary>
/// Aggressive clip-free dual-tap Haas Stereo Panorama DSP (C# NativeAOT-compatible port of StormAudioStereoPanorama.hpp).
/// Zero heap allocations per frame.
/// - level == 0: bit-exact passthrough
/// - level 1..12: concave curve pow(t, 0.68), Stage-1 M/S widener (1.52x..3.80x, 125 Hz mono-bass anchor),
///   Stage-2 dual-tap Haas decorrelator (HP >150 Hz, 86/211 sample taps @48kHz, 2-stage all-pass), soft-knee limiter @0.85.
/// </summary>
public sealed class StormStereoPanoramaDsp
{
    private const int DelayBufferSize = 512;
    private const int DelayBufferMask = DelayBufferSize - 1;
    private const float Ap1 = 0.65f;
    private const float Ap2 = -0.54f;

    private float _lpSide;
    private float _lpMid;
    private float _ap1X;
    private float _ap1Y;
    private float _ap2X;
    private float _ap2Y;
    private readonly float[] _delayBuf = new float[DelayBufferSize];
    private int _delayPos;
    private float _sampleRateHz = 48000.0f;
    private float _cachedSrHz;
    private float _cachedAlphaBass;
    private float _cachedAlphaMidHp;
    private int _cachedDelaySamples = 86;
    private int _cachedDelayLongSamples = 211;
    private bool _initialized;

    public int Level { get; set; }

    public void Reset()
    {
        _lpSide = 0.0f;
        _lpMid = 0.0f;
        _ap1X = 0.0f;
        _ap1Y = 0.0f;
        _ap2X = 0.0f;
        _ap2Y = 0.0f;
        Array.Clear(_delayBuf);
        _delayPos = 0;
        _initialized = false;
    }

    public void SetSampleRate(float sampleRateHz)
    {
        float clamped = (sampleRateHz > 8000.0f && sampleRateHz <= 384000.0f) ? sampleRateHz : 48000.0f;
        if (MathF.Abs(clamped - _sampleRateHz) > 1.0f)
        {
            _sampleRateHz = clamped;
            _cachedSrHz = 0.0f;
            Reset();
        }
    }

    private void EnsureSrCache(float safeSr)
    {
        if (MathF.Abs(safeSr - _cachedSrHz) > 0.5f)
        {
            _cachedSrHz = safeSr;
            _cachedAlphaBass = 1.0f - MathF.Exp(-6.2831853f * 125.0f / safeSr);
            _cachedAlphaMidHp = 1.0f - MathF.Exp(-6.2831853f * 150.0f / safeSr);
            _cachedDelaySamples = Math.Clamp((int)MathF.Round(86.0f * (safeSr / 48000.0f)), 8, 220);
            _cachedDelayLongSamples = Math.Clamp((int)MathF.Round(211.0f * (safeSr / 48000.0f)), 16, 480);
        }
    }

    public void SetLevel(int level0To12)
    {
        int clamped = Math.Clamp(level0To12, 0, 12);
        if (clamped == 0 && Level != 0)
        {
            Reset();
        }
        Level = clamped;
    }

    private static float Curve(int level0To12)
    {
        if (level0To12 <= 0) return 0.0f;
        float t = Math.Min(level0To12, 12) / 12.0f;
        return MathF.Pow(t, 0.68f);
    }

    public static float WidthMultiplier(int level0To12)
    {
        if (level0To12 <= 0) return 1.0f;
        return 1.0f + 2.80f * Curve(level0To12);
    }

    public static float PseudoGain(int level0To12)
    {
        if (level0To12 <= 0) return 0.0f;
        return 0.96f * Curve(level0To12);
    }

    private static float SoftKneeLimit(float x)
    {
        float absX = MathF.Abs(x);
        if (absX <= 0.85f) return x;
        float sign = x < 0.0f ? -1.0f : 1.0f;
        float excess = (absX - 0.85f) / 0.15f;
        float compressed = 0.85f + 0.15f * MathF.Tanh(excess);
        return sign * MathF.Min(compressed, 0.9999f);
    }

    private static short FloatToS16(float x)
    {
        float clamped = Math.Clamp(x, -1.0f, 1.0f);
        int rounded = (int)MathF.Round(clamped * 32767.0f, MidpointRounding.AwayFromZero);
        if (rounded > 32767) return 32767;
        if (rounded < -32767) return -32767;
        return (short)rounded;
    }

    public void ProcessInterleavedS16(Span<short> interleavedLr, int frameCount, int level0To12, float sampleRateHz = 48000.0f, bool monoBassAnchor = true)
    {
        if (frameCount <= 0 || level0To12 <= 0 || interleavedLr.Length < frameCount * 2)
        {
            return;
        }

        int clamped = Math.Min(level0To12, 12);
        SetSampleRate(sampleRateHz);
        float safeSr = _sampleRateHz;
        EnsureSrCache(safeSr);

        float e = Curve(clamped);
        float width = 1.0f + 2.80f * e;
        float pseudoGain = 0.96f * e;
        float midTrim = 1.0f - 0.08f * e;
        float bassSideScale = 1.0f - 0.45f * e;

        if (!_initialized)
        {
            float l0 = interleavedLr[0] / 32768.0f;
            float r0 = interleavedLr[1] / 32768.0f;
            _lpSide = 0.5f * (l0 - r0);
            _lpMid = 0.5f * (l0 + r0);
            _initialized = true;
        }

        for (int i = 0; i < frameCount; i++)
        {
            int idx = i * 2;
            float l = interleavedLr[idx] / 32768.0f;
            float r = interleavedLr[idx + 1] / 32768.0f;

            float mid = 0.5f * (l + r);
            float side = 0.5f * (l - r);

            // Stage 1: True-stereo M/S widener with ~125 Hz mono-bass anchor
            float widenedSide;
            if (monoBassAnchor)
            {
                _lpSide += _cachedAlphaBass * (side - _lpSide);
                float highSide = side - _lpSide;
                widenedSide = _lpSide * bassSideScale + highSide * width;
            }
            else
            {
                widenedSide = side * width;
            }

            // Stage 2: Aggressive dual-tap Haas mono-compatible pseudo-stereo decorrelator (HP >150 Hz)
            _lpMid += _cachedAlphaMidHp * (mid - _lpMid);
            float midHigh = mid - _lpMid;

            int wpos = _delayPos;
            float delayedShort = _delayBuf[(wpos + DelayBufferSize - _cachedDelaySamples) & DelayBufferMask];
            float delayedLong = _delayBuf[(wpos + DelayBufferSize - _cachedDelayLongSamples) & DelayBufferMask];
            _delayBuf[wpos] = midHigh;
            _delayPos = (wpos + 1) & DelayBufferMask;

            float ap1Out = -Ap1 * delayedShort + _ap1X + Ap1 * _ap1Y;
            _ap1X = delayedShort;
            _ap1Y = ap1Out;

            float ap2Out = -Ap2 * ap1Out + _ap2X + Ap2 * _ap2Y;
            _ap2X = ap1Out;
            _ap2Y = ap2Out;

            float decorr = 0.72f * ap2Out - 0.42f * delayedLong;
            float midOut = mid * midTrim;
            float totalSide = widenedSide + decorr * pseudoGain;
            float outL = SoftKneeLimit(midOut + totalSide);
            float outR = SoftKneeLimit(midOut - totalSide);

            interleavedLr[idx] = FloatToS16(outL);
            interleavedLr[idx + 1] = FloatToS16(outR);
        }
    }
}
