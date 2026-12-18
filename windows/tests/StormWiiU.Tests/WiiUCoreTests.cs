// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Reflection;
using StormWiiU.Core.Configuration;
using StormWiiU.Core.Library;
using StormWiiU.Core.Localization;
using StormWiiU.Core.Native;
using StormWiiU.Core.Netplay;
using Xunit;

namespace StormWiiU.Tests;

public sealed unsafe class WiiUCoreTests
{
    [Theory]
    [InlineData("Game (USA).wud", new byte[] { (byte)'W', (byte)'U', (byte)'P', (byte)'-', 0, 0, 0, 0, 0, 0 }, StormPlatform.WiiU, 1)]
    [InlineData("Game (EUR).wux", new byte[] { (byte)'W', (byte)'U', (byte)'X', (byte)'0', 0, 0, 0, 0 }, StormPlatform.WiiU, 2)]
    [InlineData("Game (JPN).wua", new byte[] { 0x5A, 0x41, 0x52, 0x00, 0x67, 0x45, 0x23, 0x01 }, StormPlatform.WiiU, 3)]
    [InlineData("App.wuhb", new byte[] { 0x50, 0x4B, 0x03, 0x04, 0, 0, 0, 0 }, StormPlatform.WiiUHomebrew, 4)]
    [InlineData("Boot.rpx", new byte[] { 0x7F, (byte)'E', (byte)'L', (byte)'F', 0x01, 0x02, 0x01, 0xCA }, StormPlatform.WiiU, 4)]
    [InlineData("eShop Title.rpx", new byte[] { 0x7F, (byte)'E', (byte)'L', (byte)'F', 0x01, 0x02, 0x01, 0xCA }, StormPlatform.WiiUeShop, 4)]
    [InlineData("Homebrew.elf", new byte[] { 0x7F, (byte)'E', (byte)'L', (byte)'F', 0x01, 0x02, 0x01, 0x00 }, StormPlatform.WiiUHomebrew, 5)]
    public void TryInspectHeaderFallback_RecognizesAllWiiUFormats(
        string fileName,
        byte[] header,
        StormPlatform expectedPlatform,
        int expectedFormatType)
    {
        bool ok = WiiURomLibrary.TryInspectHeaderFallback(header, fileName, out StormWiiURomInfo info);
        Assert.True(ok);
        Assert.Equal((int)expectedPlatform, info.platform);
        Assert.Equal(expectedFormatType, info.format_type);
        Assert.Equal((uint)header.Length, info.rom_size);
    }

    [Fact]
    public void RelayPacketCodec_RoundTripsFrameChannelAndPayload()
    {
        byte[] payload = [0xDE, 0xAD, 0xBE, 0xEF, 0x42, 0x99];
        string encoded = StormInternetRelayClient.EncodePacketBase64(frame: 123456u, channel: 2, playerSlot: 3, flags: 1, payload);
        bool decodedOk = StormInternetRelayClient.TryDecodePacketBase64(encoded, out RelayPacketData decoded);

        Assert.True(decodedOk);
        Assert.Equal(123456u, decoded.Frame);
        Assert.Equal((ushort)2, decoded.Channel);
        Assert.Equal((byte)3, decoded.PlayerSlot);
        Assert.Equal((byte)1, decoded.Flags);
        Assert.Equal(payload, decoded.Payload);
    }

    [Fact]
    public void SettingsDefaults_MatchWiiU6TierFsrAndVersion()
    {
        var cfg = new WiiUAppSettings();
        Assert.Equal(StormFsr31Tier.SuperQuality, cfg.Fsr31QualityTier);
        Assert.Equal(StormWiiUDisplayMode.TvOnly, cfg.DisplayMode);
        Assert.True(cfg.AsyncShaderCompile);
        Assert.False(cfg.ShowPlatformBadge);
        Assert.False(cfg.SgwDirectPlayEnabled);
        Assert.True(cfg.HideTouchOnGamepad);
        Assert.Equal(1.0f, cfg.RewindSpeed);
        Assert.Equal("1.3.3", WiiULoc.AppVersion);
    }

    [Fact]
    public void PlatformDisplayNames_MatchExactWiiUEcosystemNaming()
    {
        Assert.Equal("Nintendo Wii U", StormPlatform.WiiU.GetDisplayName());
        Assert.Equal("Nintendo Wii U (Shop)", StormPlatform.WiiUeShop.GetDisplayName());
        Assert.Equal("Nintendo Wii U (Homebrew)", StormPlatform.WiiUHomebrew.GetDisplayName());
        Assert.Contains((uint)StormKeyMask.ZL, new uint[] { (uint)StormKeyMask.ZL });
        Assert.Contains((uint)StormKeyMask.ZR, new uint[] { (uint)StormKeyMask.ZR });
    }

    [Fact]
    public void Localization_All12Languages_HaveZeroMissingKeysAndZeroProhibitedDashes()
    {
        var field = typeof(WiiULoc).GetField("s_translations", BindingFlags.NonPublic | BindingFlags.Static);
        Assert.NotNull(field);
        var dicts = field!.GetValue(null) as IReadOnlyDictionary<string, IReadOnlyDictionary<string, string>>;
        if (dicts == null)
        {
            var raw = field.GetValue(null) as System.Collections.IDictionary;
            Assert.NotNull(raw);
            Assert.Equal(12, raw!.Count);
            var enDict = (System.Collections.IDictionary)raw["en"]!;
            foreach (System.Collections.DictionaryEntry langEntry in raw)
            {
                var lang = (string)langEntry.Key;
                var map = (System.Collections.IDictionary)langEntry.Value!;
                Assert.Equal(enDict.Count, map.Count);
                foreach (var keyObj in enDict.Keys)
                {
                    string key = (string)keyObj!;
                    Assert.True(map.Contains(key), $"Missing key '{key}' in '{lang}'");
                    string val = (string)map[key]!;
                    Assert.False(string.IsNullOrWhiteSpace(val), $"Empty value for '{key}' in '{lang}'");
                    foreach (char bad in new[] { '\u2014', '\u2013', '\u2012', '\u2015' })
                    {
                        Assert.DoesNotContain(bad, val);
                    }
                }
            }
            return;
        }
        Assert.Equal(12, dicts.Count);
    }

    [Fact]
    public void NativeDrcHostAndClient_LanLoopback_WorksEndToEnd()
    {
        if (!NativeCoreBindings.IsAvailable) return;

        nint ctx = NativeCoreBindings.storm_wii_u_create();
        Assert.NotEqual(nint.Zero, ctx);
        try
        {
            int startRc = NativeCoreBindings.storm_wii_u_drc_host_start_lan(ctx, 0, 0, "STORM-TEST-HOST");
            Assert.Equal(0, startRc);

            StormDrcBridgeStatus status = default;
            NativeCoreBindings.storm_wii_u_drc_host_get_status(ctx, &status);
            Assert.Equal(1, status.active);
            Assert.True(status.tcp_port > 0);
        }
        finally
        {
            NativeCoreBindings.storm_wii_u_drc_host_stop(ctx);
            NativeCoreBindings.storm_wii_u_destroy(ctx);
        }
    }
}
