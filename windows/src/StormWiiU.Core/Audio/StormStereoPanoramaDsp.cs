// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System;

namespace StormWiiU.Core.Audio;

/// <summary>
/// Dual-stage Stereo Panorama DSP (C# NativeAOT-compatible port of StormAudioStereoPanorama.hpp).
/// Zero heap allocations per frame.
/// - level == 0: bit-exact passthrough
/// - level 1..12:
///   Stage 1: True-stereo M/S widener (1.14x..2.68x) with ~140 Hz mono-bass anchor
///   Stage 2: Mono-compatible pseudo-stereo decorrelator (HP >220 Hz + rate-scaled delay
///            ~12 samples @48kHz + 2-stage all-pass + equal/opposite +x/-x side injection)
///   Limiter: smooth tanh soft-knee limiter above 0.85 (-1.4 dBFS)
/// </summary>
public sealed class StormStereoPanoramaDsp
{
    private const int DelayBufferSize = 64;
    private const int DelayBufferMask = DelayBufferSize - 1;
    private const float Ap1 = 0.62f;
    private const float Ap2 = -0.51f;

    private float _lpSide;
    private float _lpMid;
    private float _ap1X;
    private float _ap1Y;
    private float _ap2X;
    private float _ap2Y;
    private readonly float[] _delayBuf = new float[DelayBufferSize];
    private int _delayPos;
    private float _sampleRateHz = 48000.0f;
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
            Reset();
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

    public static float WidthMultiplier(int level0To12)
    {
        if (level0To12 <= 0) return 1.0f;
        int clamped = Math.Min(level0To12, 12);
        return 1.0f + clamped * 0.14f;
    }

    public static float PseudoGain(int level0To12)
    {
        if (level0To12 <= 0) return 0.0f;
        int clamped = Math.Min(level0To12, 12);
        return clamped * 0.045f;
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

        float width = WidthMultiplier(clamped);
        float pseudoGain = PseudoGain(clamped);
        float alphaBass = 1.0f - MathF.Exp(-6.2831853f * 140.0f / safeSr);
        float alphaMidHp = 1.0f - MathF.Exp(-6.2831853f * 220.0f / safeSr);
        float bassSideScale = 1.0f - 0.30f * (clamped / 12.0f);
        int delaySamples = Math.Clamp((int)MathF.Round(12.0f * (safeSr / 48000.0f)), 4, DelayBufferSize - 4);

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

            // Stage 1: True-stereo M/S widener with ~140 Hz mono-bass anchor
            float widenedSide;
            if (monoBassAnchor)
            {
                _lpSide += alphaBass * (side - _lpSide);
                float highSide = side - _lpSide;
                widenedSide = _lpSide * bassSideScale + highSide * width;
            }
            else
            {
                widenedSide = side * width;
            }

            // Stage 2: Mono-compatible pseudo-stereo decorrelator (HP >220 Hz + delay + 2-stage all-pass)
            _lpMid += alphaMidHp * (mid - _lpMid);
            float midHigh = mid - _lpMid;

            int wpos = _delayPos;
            int rpos = (wpos + DelayBufferSize - delaySamples) & DelayBufferMask;
            float delayed = _delayBuf[rpos];
            _delayBuf[wpos] = midHigh;
            _delayPos = (wpos + 1) & DelayBufferMask;

            float ap1Out = -Ap1 * delayed + _ap1X + Ap1 * _ap1Y;
            _ap1X = delayed;
            _ap1Y = ap1Out;

            float ap2Out = -Ap2 * ap1Out + _ap2X + Ap2 * _ap2Y;
            _ap2X = ap1Out;
            _ap2Y = ap2Out;

            float totalSide = widenedSide + ap2Out * pseudoGain;
            float outL = SoftKneeLimit(mid + totalSide);
            float outR = SoftKneeLimit(mid - totalSide);

            interleavedLr[idx] = FloatToS16(outL);
            interleavedLr[idx + 1] = FloatToS16(outR);
        }
    }
}
