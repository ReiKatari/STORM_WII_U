// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Collections.Concurrent;
using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using System.Text;
using System.Text.Json;
using StormWiiU.Core.Native;

namespace StormWiiU.Core.Netplay;

/// <summary>
/// PC-to-Mobile STORM DRC Bridge Host Service:
/// - Opens LAN TCP stream + UDP discovery (port 34810) via storm_wii_u_drc_host_start_lan
/// - Optionally creates an Internet SGW relay room (mode=drc_companion) with a 6-char room code
/// - Streams live 854x480 DRC GamePad frames and 48kHz PCM audio to the mobile companion
/// - Feeds mobile touch/buttons/sticks/gyro back into Cemu VPAD/DRC controller
/// </summary>
public sealed unsafe class DrcCompanionHostService : IDisposable
{
    public const ushort DefaultDiscoveryPort = 34810;
    public const string SgwNetplayApiUrl = StormInternetRelayClient.SgwNetplayApiUrl;

    private readonly HttpClient _http = new() { Timeout = TimeSpan.FromSeconds(8) };
    private readonly ConcurrentQueue<string> _relayOutbound = new();
    private StormDrcRelaySendCallback? _relayCallback;
    private CancellationTokenSource? _relayCts;
    private Task? _relayTask;
    private nint _nativeCtx;
    private string _peerId = $"drc-host-{Guid.NewGuid():N}"[..16];
    private long _lastSeq;

    public bool IsActive { get; private set; }
    public string HostIp { get; private set; } = "127.0.0.1";
    public ushort TcpPort { get; private set; }
    public ushort DiscoveryPort { get; private set; } = DefaultDiscoveryPort;
    public string RoomCode { get; private set; } = string.Empty;
    public string StatusMessage { get; private set; } = "Stopped";
    public bool ClientConnected { get; private set; }
    public ulong FramesSent { get; private set; }
    public ulong InputPacketsRx { get; private set; }
    public ulong GyroPacketsRx { get; private set; }

    public string LocalEndpointText => IsActive && TcpPort > 0 ? $"{HostIp}:{TcpPort}" : "-";

    public async Task<bool> StartAsync(nint nativeCtx, string gameTitle, bool enableInternetRelay = true, CancellationToken ct = default)
    {
        Stop();
        if (nativeCtx == nint.Zero || !NativeCoreBindings.IsAvailable)
        {
            StatusMessage = "Native core unavailable";
            return false;
        }

        _nativeCtx = nativeCtx;
        string hostName = Environment.MachineName;
        int rc = NativeCoreBindings.storm_wii_u_drc_host_start_lan(nativeCtx, 0, DefaultDiscoveryPort, hostName);
        if (rc != 0)
        {
            rc = NativeCoreBindings.storm_wii_u_drc_host_start_lan(nativeCtx, 0, 0, hostName);
        }
        if (rc != 0)
        {
            StatusMessage = "Failed to start LAN DRC Bridge";
            return false;
        }

        HostIp = ResolveLanIPv4();
        StormDrcBridgeStatus st = default;
        NativeCoreBindings.storm_wii_u_drc_host_get_status(nativeCtx, &st);
        TcpPort = st.tcp_port;
        DiscoveryPort = st.discovery_port;
        IsActive = true;
        StatusMessage = $"LAN ready at {HostIp}:{TcpPort}";

        if (enableInternetRelay)
        {
            var (ok, code, err) = await CreateSgwDrcRoomAsync(gameTitle, hostName, ct).ConfigureAwait(false);
            if (ok && !string.IsNullOrWhiteSpace(code))
            {
                RoomCode = code;
                _relayCallback = OnNativeRelaySend;
                nint cbPtr = Marshal.GetFunctionPointerForDelegate(_relayCallback);
                NativeCoreBindings.storm_wii_u_drc_host_set_relay_sender(nativeCtx, cbPtr, nint.Zero);
                StartRelayLoop();
                StatusMessage = $"LAN {HostIp}:{TcpPort} | Room {RoomCode}";
            }
            else if (!string.IsNullOrWhiteSpace(err))
            {
                StatusMessage = $"LAN {HostIp}:{TcpPort} (Relay offline: {err})";
            }
        }

        return true;
    }

    public void Poll(nint nativeCtx)
    {
        if (!IsActive || nativeCtx == nint.Zero || !NativeCoreBindings.IsAvailable) return;
        NativeCoreBindings.storm_wii_u_drc_host_poll(nativeCtx, 0);
    }

    public void RefreshStatus()
    {
        if (!IsActive || _nativeCtx == nint.Zero || !NativeCoreBindings.IsAvailable) return;
        StormDrcBridgeStatus st = default;
        if (NativeCoreBindings.storm_wii_u_drc_host_get_status(_nativeCtx, &st) == 0)
        {
            TcpPort = st.tcp_port;
            DiscoveryPort = st.discovery_port;
            ClientConnected = st.client_connected != 0;
            FramesSent = st.frames_sent;
            InputPacketsRx = st.input_packets_rx;
            GyroPacketsRx = st.gyro_packets_rx;
        }
    }

    public void Stop()
    {
        _relayCts?.Cancel();
        try { _relayTask?.Wait(400); } catch { }
        _relayTask = null;
        _relayCts?.Dispose();
        _relayCts = null;

        if (_nativeCtx != nint.Zero && NativeCoreBindings.IsAvailable)
        {
            try
            {
                NativeCoreBindings.storm_wii_u_drc_host_set_relay_sender(_nativeCtx, nint.Zero, nint.Zero);
                NativeCoreBindings.storm_wii_u_drc_host_stop(_nativeCtx);
            }
            catch { }
        }
        _relayCallback = null;
        while (_relayOutbound.TryDequeue(out _)) { }
        _nativeCtx = nint.Zero;
        IsActive = false;
        TcpPort = 0;
        RoomCode = string.Empty;
        ClientConnected = false;
        StatusMessage = "Stopped";
    }

    private int OnNativeRelaySend(byte* data, nuint size, nint _)
    {
        if (data == null || size == 0 || size > 512 * 1024) return 0;
        byte[] copy = new ReadOnlySpan<byte>(data, (int)size).ToArray();
        _relayOutbound.Enqueue(Convert.ToBase64String(copy));
        return 1;
    }

    private async Task<(bool Ok, string RoomCode, string? Error)> CreateSgwDrcRoomAsync(string gameTitle, string hostName, CancellationToken ct)
    {
        try
        {
            _peerId = $"drc-host-{Guid.NewGuid():N}"[..16];
            var req = new Dictionary<string, object?>
            {
                ["action"] = "CREATE_ROOM",
                ["emulator"] = "STORM WII U",
                ["platform"] = "Nintendo Wii U",
                ["mode"] = "drc_companion",
                ["gameTitle"] = string.IsNullOrWhiteSpace(gameTitle) ? "Wii U GamePad" : gameTitle,
                ["hostName"] = string.IsNullOrWhiteSpace(hostName) ? "PC Host" : hostName,
                ["peerId"] = _peerId,
            };
            using var content = new StringContent(JsonSerializer.Serialize(req), Encoding.UTF8, "application/json");
            using var resp = await _http.PostAsync(SgwNetplayApiUrl, content, ct).ConfigureAwait(false);
            string body = await resp.Content.ReadAsStringAsync(ct).ConfigureAwait(false);
            if (!resp.IsSuccessStatusCode) return (false, string.Empty, $"HTTP {(int)resp.StatusCode}");
            using var doc = JsonDocument.Parse(body);
            if (doc.RootElement.TryGetProperty("roomCode", out var rcEl))
            {
                return (true, rcEl.GetString() ?? string.Empty, null);
            }
            return (false, string.Empty, "Missing roomCode");
        }
        catch (Exception ex)
        {
            return (false, string.Empty, ex.Message);
        }
    }

    private void StartRelayLoop()
    {
        _relayCts = new CancellationTokenSource();
        var ct = _relayCts.Token;
        _relayTask = Task.Run(async () =>
        {
            while (!ct.IsCancellationRequested && !string.IsNullOrWhiteSpace(RoomCode))
            {
                try
                {
                    await FlushRelayOutboundAsync(ct).ConfigureAwait(false);
                    await PullRelayInboundAsync(ct).ConfigureAwait(false);
                }
                catch (OperationCanceledException) { break; }
                catch { }
                await Task.Delay(33, ct).ConfigureAwait(false);
            }
        }, ct);
    }

    private async Task FlushRelayOutboundAsync(CancellationToken ct)
    {
        if (_relayOutbound.IsEmpty || string.IsNullOrWhiteSpace(RoomCode)) return;
        var batch = new List<object>(8);
        while (batch.Count < 8 && _relayOutbound.TryDequeue(out string? b64))
        {
            batch.Add(new { channel = "drc", payload = b64 });
        }
        if (batch.Count == 0) return;
        var req = new { action = "RELAY_PUSH", roomCode = RoomCode, peerId = _peerId, packets = batch };
        using var content = new StringContent(JsonSerializer.Serialize(req), Encoding.UTF8, "application/json");
        await _http.PostAsync(SgwNetplayApiUrl, content, ct).ConfigureAwait(false);
    }

    private async Task PullRelayInboundAsync(CancellationToken ct)
    {
        if (_nativeCtx == nint.Zero || string.IsNullOrWhiteSpace(RoomCode)) return;
        var req = new { action = "RELAY_PULL", roomCode = RoomCode, peerId = _peerId, afterSeq = _lastSeq };
        using var content = new StringContent(JsonSerializer.Serialize(req), Encoding.UTF8, "application/json");
        using var resp = await _http.PostAsync(SgwNetplayApiUrl, content, ct).ConfigureAwait(false);
        if (!resp.IsSuccessStatusCode) return;
        string body = await resp.Content.ReadAsStringAsync(ct).ConfigureAwait(false);
        using var doc = JsonDocument.Parse(body);
        if (doc.RootElement.TryGetProperty("latestSeq", out var seqEl))
        {
            _lastSeq = Math.Max(_lastSeq, seqEl.GetInt64());
        }
        if (doc.RootElement.TryGetProperty("packets", out var arr) && arr.ValueKind == JsonValueKind.Array)
        {
            foreach (var p in arr.EnumerateArray())
            {
                string sender = p.TryGetProperty("senderId", out var sEl) ? (sEl.GetString() ?? string.Empty) : string.Empty;
                if (sender == _peerId) continue;
                string b64 = p.TryGetProperty("payload", out var payEl) ? (payEl.GetString() ?? string.Empty) : string.Empty;
                if (string.IsNullOrWhiteSpace(b64)) continue;
                byte[] raw;
                try { raw = Convert.FromBase64String(b64); }
                catch { continue; }
                fixed (byte* ptr = raw)
                {
                    NativeCoreBindings.storm_wii_u_drc_host_push_relay_bytes(_nativeCtx, ptr, (nuint)raw.Length);
                }
            }
        }
    }

    public static string ResolveLanIPv4()
    {
        try
        {
            foreach (var ni in NetworkInterface.GetAllNetworkInterfaces())
            {
                if (ni.OperationalStatus != OperationalStatus.Up || ni.NetworkInterfaceType == NetworkInterfaceType.Loopback)
                    continue;
                foreach (var ua in ni.GetIPProperties().UnicastAddresses)
                {
                    if (ua.Address.AddressFamily == AddressFamily.InterNetwork && !IPAddress.IsLoopback(ua.Address))
                        return ua.Address.ToString();
                }
            }
        }
        catch { }
        return "127.0.0.1";
    }

    public void Dispose() => Stop();
}
