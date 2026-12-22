#include "StormAudioStereoPanorama.hpp"
#include "storm_wii_u_core.h"
#include "storm_drc_bridge.hpp"
#include "storm_netplay_transport.hpp"

#include <atomic>
#include <cassert>
#include <chrono>
#include <cmath>
#include <cstdio>
#include <cstring>
#include <filesystem>
#include <fstream>
#include <thread>
#include <vector>

namespace {

static std::vector<uint8_t> make_synthetic_rpx() {
    // Minimal ELF/RPX header (0x7F 'E' 'L' 'F', 32-bit big-endian PowerPC Espresso)
    std::vector<uint8_t> rpx(4096, 0x00);
    rpx[0] = 0x7F;
    rpx[1] = 'E';
    rpx[2] = 'L';
    rpx[3] = 'F';
    rpx[4] = 1; // EI_CLASS = 32-bit
    rpx[5] = 2; // EI_DATA = big-endian
    rpx[6] = 1; // EI_VERSION
    return rpx;
}

static bool test_cemu_core_and_formats() {
    StormWiiUContext* ctx = storm_wii_u_create();
    if (!ctx) {
        std::printf("[FAIL] storm_wii_u_create returned null\n");
        return false;
    }

    StormWiiUConfig cfg{};
    storm_wii_u_get_default_config(&cfg);
    if (cfg.fsr31_quality_tier != STORM_FSR31_SUPER_QUALITY) {
        std::printf("[FAIL] default FSR 3.1 tier should be SUPER_QUALITY (80%%)\n");
        storm_wii_u_destroy(ctx);
        return false;
    }
    if (storm_wii_u_set_config(ctx, &cfg) != 0) {
        std::printf("[FAIL] storm_wii_u_set_config failed\n");
        storm_wii_u_destroy(ctx);
        return false;
    }

    // Format inspection checks for .wud, .wux, .wua, .wuhb, .rpx, .elf
    const auto rpx = make_synthetic_rpx();
    StormWiiURomInfo rinfo{};
    if (storm_wii_u_inspect_rom_buffer(rpx.data(), rpx.size(), "boot_test.rpx", &rinfo) != 0 ||
        rinfo.platform != STORM_PLATFORM_WII_U_HOMEBREW || rinfo.format_type != 5) {
        std::printf("[FAIL] inspect RPX failed\n");
        storm_wii_u_destroy(ctx);
        return false;
    }
    std::vector<uint8_t> wux(64, 0);
    wux[0] = 'W'; wux[1] = 'U'; wux[2] = 'X'; wux[3] = '0';
    if (storm_wii_u_inspect_rom_buffer(wux.data(), wux.size(), "game.wux", &rinfo) != 0 ||
        rinfo.platform != STORM_PLATFORM_WII_U || rinfo.format_type != 2) {
        std::printf("[FAIL] inspect WUX failed\n");
        storm_wii_u_destroy(ctx);
        return false;
    }
    std::vector<uint8_t> wua(64, 0);
    if (storm_wii_u_inspect_rom_buffer(wua.data(), wua.size(), "title.wua", &rinfo) != 0 ||
        rinfo.platform != STORM_PLATFORM_WII_U || rinfo.format_type != 3) {
        std::printf("[FAIL] inspect WUA failed\n");
        storm_wii_u_destroy(ctx);
        return false;
    }
    if (storm_wii_u_inspect_rom_buffer(wua.data(), wua.size(), "eshop/title.wua", &rinfo) != 0 ||
        rinfo.platform != STORM_PLATFORM_WII_U_ESHOP || rinfo.format_type != 3) {
        std::printf("[FAIL] inspect eShop WUA failed\n");
        storm_wii_u_destroy(ctx);
        return false;
    }
    std::vector<uint8_t> wuhb(64, 0);
    wuhb[0] = 'W'; wuhb[1] = 'U'; wuhb[2] = 'H'; wuhb[3] = 'B';
    if (storm_wii_u_inspect_rom_buffer(wuhb.data(), wuhb.size(), "CONSOLES/Nintendo Wii U/Connect4U.wuhb", &rinfo) != 0 ||
        rinfo.platform != STORM_PLATFORM_WII_U_HOMEBREW || rinfo.format_type != 4) {
        std::printf("[FAIL] inspect WUHB inside Nintendo Wii U must stay HOMEBREW\n");
        storm_wii_u_destroy(ctx);
        return false;
    }
    std::vector<uint8_t> iso_dummy(64, 0);
    if (storm_wii_u_inspect_rom_buffer(iso_dummy.data(), iso_dummy.size(), "CONSOLES/Nintendo Wii U/game.iso", &rinfo) != 0 ||
        rinfo.platform != STORM_PLATFORM_WII_U || rinfo.format_type != 1) {
        std::printf("[FAIL] inspect retail WUD ISO failed\n");
        storm_wii_u_destroy(ctx);
        return false;
    }

    if (storm_wii_u_load_rom_buffer(ctx, rpx.data(), rpx.size(), "smoke_test.rpx") != 0) {
        std::printf("[FAIL] load_rom_buffer failed\n");
        storm_wii_u_destroy(ctx);
        return false;
    }

    int tv_w = 0, tv_h = 0, drc_w = 0, drc_h = 0;
    float fps = 0.0f;
    storm_wii_u_get_video_info(ctx, &tv_w, &tv_h, &fps);
    storm_wii_u_get_drc_video_info(ctx, &drc_w, &drc_h, &fps);
    if (tv_w != 1280 || tv_h != 720 || drc_w != 854 || drc_h != 480) {
        std::printf("[FAIL] unexpected TV/DRC dims: TV=%dx%d DRC=%dx%d\n", tv_w, tv_h, drc_w, drc_h);
        storm_wii_u_destroy(ctx);
        return false;
    }

    storm_wii_u_set_vpad_input(ctx, STORM_KEY_A | STORM_KEY_ZR, 0.25f, -0.5f, 0.0f, 0.0f,
                               0.5f, 0.5f, 1, 0.1f, 0.2f, 0.3f, 0.0f, 0.0f, -1.0f);
    for (int f = 0; f < 5; ++f) {
        if (storm_wii_u_run_frame(ctx) != 0) {
            std::printf("[FAIL] run_frame failed\n");
            storm_wii_u_destroy(ctx);
            return false;
        }
    }

    std::vector<uint32_t> tv_fb(static_cast<size_t>(tv_w) * tv_h, 0);
    std::vector<uint32_t> drc_fb(static_cast<size_t>(drc_w) * drc_h, 0);
    if (storm_wii_u_copy_frame(ctx, tv_fb.data(), tv_w, STORM_PIXEL_FORMAT_RGBA8888) != 0 ||
        storm_wii_u_copy_drc_frame(ctx, drc_fb.data(), drc_w, STORM_PIXEL_FORMAT_RGBA8888) != 0) {
        std::printf("[FAIL] copy TV/DRC frame failed\n");
        storm_wii_u_destroy(ctx);
        return false;
    }
    if (tv_fb[0] == 0 || drc_fb[0] == 0) {
        std::printf("[FAIL] zero TV/DRC framebuffer\n");
        storm_wii_u_destroy(ctx);
        return false;
    }

    StormWiiUCompilerStats stats{};
    if (storm_wii_u_get_compiler_stats(ctx, &stats) != 0 ||
        std::strcmp(stats.compiler_name, STORM_COMPILER_BRAND_NAME) != 0 ||
        std::strcmp(stats.core_name, STORM_CORE_BRAND_NAME) != 0) {
        std::printf("[FAIL] compiler stats invalid\n");
        storm_wii_u_destroy(ctx);
        return false;
    }

    storm_wii_u_unload_rom(ctx);
    storm_wii_u_destroy(ctx);
    std::printf("[PASS] Cemu Core Init + TV (%dx%d) + DRC (%dx%d) + Formats + VPAD\n", tv_w, tv_h, drc_w, drc_h);
    return true;
}

static bool test_simd_triple_buffer_and_netplay() {
    int hw_simd = 0;
    const char* simd_name = storm_wii_u_b2_detect_simd(&hw_simd);
    constexpr int px_count = 640 * 480;
    std::vector<uint32_t> src(px_count);
    for (int i = 0; i < px_count; ++i) src[i] = 0xFF000000u | static_cast<uint32_t>(i * 2654435761u);
    std::vector<uint32_t> dst_simd(px_count), dst_scalar(px_count);
    storm_wii_u_b2_swizzle_rgba_to_bgra(src.data(), dst_simd.data(), px_count, 1);
    storm_wii_u_b2_swizzle_rgba_to_bgra(src.data(), dst_scalar.data(), px_count, 0);
    if (std::memcmp(dst_simd.data(), dst_scalar.data(), dst_simd.size() * sizeof(uint32_t)) != 0) {
        std::printf("[FAIL] SIMD swizzle mismatch\n");
        return false;
    }

    struct TBSlot { uint32_t seq = 0; };
    storm::StormTripleBuffer<TBSlot> tb;
    tb.reset();
    for (uint32_t s = 1; s <= 100; ++s) {
        tb.begin_write().seq = s;
        tb.publish_write();
    }
    TBSlot* r = nullptr;
    if (!tb.try_acquire_read(&r) || !r || r->seq != 100) {
        std::printf("[FAIL] StormTripleBuffer failed\n");
        return false;
    }

    StormWiiUContext* host = storm_wii_u_create();
    StormWiiUContext* cli = storm_wii_u_create();
    if (storm_wii_u_netplay_start_local(host, "Mario Kart 8") != 0) {
        std::printf("[FAIL] Netplay local failed\n");
        storm_wii_u_destroy(host); storm_wii_u_destroy(cli);
        return false;
    }
    storm_wii_u_netplay_send_input(host, 10u, 0u, STORM_KEY_A);
    uint32_t rf = 0, rm = 0; uint8_t rs = 0;
    if (storm_wii_u_netplay_poll_input(host, &rf, &rs, &rm) != 1 || rf != 10u || rm != STORM_KEY_A) {
        std::printf("[FAIL] Netplay loopback input failed\n");
        storm_wii_u_destroy(host); storm_wii_u_destroy(cli);
        return false;
    }
    storm_wii_u_netplay_stop(host);
    storm_wii_u_destroy(cli);
    storm_wii_u_destroy(host);
    std::printf("[PASS] SIMD (%s, hw=%d) + TripleBuffer + Netplay\n", simd_name ? simd_name : "?", hw_simd);
    return true;
}

struct RelayPipe {
    storm::drc::DrcHost* host = nullptr;
    storm::drc::DrcClient* client = nullptr;
};

static bool test_drc_bridge_loopback() {
    // 1. Direct LAN TCP loopback via C API
    StormWiiUContext* ctx = storm_wii_u_create();
    if (storm_wii_u_drc_host_start_lan(ctx, 0u, 0u, "STORM-WIIU-SMOKE") != 0) {
        std::printf("[FAIL] drc_host_start_lan failed\n");
        storm_wii_u_destroy(ctx);
        return false;
    }
    StormDrcBridgeStatus st{};
    storm_wii_u_drc_host_get_status(ctx, &st);
    if (!st.active || st.tcp_port == 0) {
        std::printf("[FAIL] drc_host port invalid\n");
        storm_wii_u_destroy(ctx);
        return false;
    }

    StormDrcClientHandle* cli = storm_drc_client_create();
    if (storm_drc_client_connect_tcp(cli, "127.0.0.1", st.tcp_port) != 0) {
        std::printf("[FAIL] drc_client_connect_tcp failed\n");
        storm_drc_client_destroy(cli);
        storm_wii_u_destroy(ctx);
        return false;
    }
    for (int i = 0; i < 30; ++i) {
        storm_wii_u_drc_host_poll(ctx, 5u);
        storm_wii_u_drc_host_get_status(ctx, &st);
        if (st.client_connected) break;
    }
    if (!st.client_connected) {
        std::printf("[FAIL] drc_host did not accept loopback client\n");
        storm_drc_client_destroy(cli);
        storm_wii_u_destroy(ctx);
        return false;
    }

    std::vector<uint32_t> frame(854u * 480u, 0xFF113355u);
    frame[100] = 0xFFE8C020u;
    if (storm_wii_u_drc_host_send_frame(ctx, frame.data(), 0, 1) != 0) {
        std::printf("[FAIL] drc_host_send_frame failed\n");
        storm_drc_client_destroy(cli);
        storm_wii_u_destroy(ctx);
        return false;
    }

    uint64_t rx_frames = 0;
    std::vector<uint32_t> rx_fb(854u * 480u, 0);
    for (int i = 0; i < 50; ++i) {
        storm_drc_client_poll(cli, 10u);
        if (storm_drc_client_copy_frame(cli, rx_fb.data(), &rx_frames) == 0 && rx_frames >= 1u) break;
    }
    if (rx_frames < 1u || rx_fb != frame) {
        std::printf("[FAIL] DRC loopback framebuffer mismatch (rx_frames=%llu)\n", static_cast<unsigned long long>(rx_frames));
        storm_drc_client_destroy(cli);
        storm_wii_u_destroy(ctx);
        return false;
    }

    std::vector<int16_t> pcm(576 * 2, 1234);
    storm_wii_u_drc_host_send_audio(ctx, pcm.data(), 576u, 48000u, 2u);
    std::vector<int16_t> rx_pcm(576 * 2, 0);
    int rx_audio_frames = 0;
    for (int i = 0; i < 40 && rx_audio_frames == 0; ++i) {
        storm_drc_client_poll(cli, 10u);
        uint32_t sr = 0; uint16_t ch = 0;
        rx_audio_frames = storm_drc_client_pop_audio(cli, rx_pcm.data(), 576, &sr, &ch);
    }
    if (rx_audio_frames != 576 || rx_pcm[0] != 1234) {
        std::printf("[FAIL] DRC loopback audio mismatch (frames=%d)\n", rx_audio_frames);
        storm_drc_client_destroy(cli);
        storm_wii_u_destroy(ctx);
        return false;
    }

    storm_drc_client_send_input(cli, 427.5f, 240.0f, 1, STORM_KEY_A | STORM_KEY_ZR, 0.5f, -0.5f, 0.1f, 0.2f);
    storm_drc_client_send_gyro_accel(cli, 0.3f, -0.4f, 0.5f, 0.0f, 0.0f, -9.81f);
    for (int i = 0; i < 40; ++i) {
        storm_wii_u_drc_host_poll(ctx, 10u);
        storm_wii_u_drc_host_get_status(ctx, &st);
        if (st.input_packets_rx >= 1u && st.gyro_packets_rx >= 1u) break;
    }
    if (st.input_packets_rx < 1u || st.gyro_packets_rx < 1u) {
        std::printf("[FAIL] DRC loopback input/gyro rx failed (in=%llu gyro=%llu)\n",
                    static_cast<unsigned long long>(st.input_packets_rx),
                    static_cast<unsigned long long>(st.gyro_packets_rx));
        storm_drc_client_destroy(cli);
        storm_wii_u_destroy(ctx);
        return false;
    }

    storm_drc_client_destroy(cli);
    storm_wii_u_drc_host_stop(ctx);
    storm_wii_u_destroy(ctx);

    // 2. Relay-mode (SGW Internet drc_companion) loopback test via exported C ABI
    StormWiiUContext* rhost = storm_wii_u_create();
    StormDrcClientHandle* rclient = storm_drc_client_create();
    if (!rhost || !rclient) {
        std::printf("[FAIL] DRC relay alloc failed\n");
        if (rclient) storm_drc_client_destroy(rclient);
        if (rhost) storm_wii_u_destroy(rhost);
        return false;
    }
    storm_wii_u_drc_host_set_relay_sender(
        rhost,
        [](const uint8_t* data, size_t size, void* user_data) -> int {
            return storm_drc_client_push_relay_bytes(static_cast<StormDrcClientHandle*>(user_data), data, size) == 0 ? 1 : 0;
        },
        rclient);
    storm_drc_client_set_relay_sender(
        rclient,
        [](const uint8_t* data, size_t size, void* user_data) -> int {
            return storm_wii_u_drc_host_push_relay_bytes(static_cast<StormWiiUContext*>(user_data), data, size) == 0 ? 1 : 0;
        },
        rhost);
    std::vector<uint32_t> relayOut(frame.size(), 0u);
    uint64_t relayFramesRx = 0u;
    int rc_send = storm_wii_u_drc_host_send_frame(rhost, frame.data(), 1, 1);
    int rc_copy = storm_drc_client_copy_frame(rclient, relayOut.data(), &relayFramesRx);
    if (rc_send != 0 || rc_copy != 0 || relayFramesRx != 1u || relayOut != frame) {
        size_t diff_idx = 0;
        while (diff_idx < frame.size() && relayOut[diff_idx] == frame[diff_idx]) ++diff_idx;
        std::printf("[FAIL] DRC relay loopback failed (send=%d copy=%d rx=%llu diff=%zu)\n",
                    rc_send, rc_copy, static_cast<unsigned long long>(relayFramesRx), diff_idx);
        storm_drc_client_destroy(rclient);
        storm_wii_u_destroy(rhost);
        return false;
    }
    if (storm_drc_client_send_input(rclient, 123.0f, 234.0f, 1, 0x0002u, 0.0f, 0.0f, 0.0f, 0.0f) != 0) {
        std::printf("[FAIL] DRC relay input send failed\n");
        storm_drc_client_destroy(rclient);
        storm_wii_u_destroy(rhost);
        return false;
    }
    StormDrcBridgeStatus rstatus{};
    storm_wii_u_drc_host_get_status(rhost, &rstatus);
    if (rstatus.input_packets_rx < 1u) {
        std::printf("[FAIL] DRC relay input loopback failed (rx=%llu)\n",
                    static_cast<unsigned long long>(rstatus.input_packets_rx));
        storm_drc_client_destroy(rclient);
        storm_wii_u_destroy(rhost);
        return false;
    }
    storm_drc_client_destroy(rclient);
    storm_wii_u_destroy(rhost);

    std::printf("[PASS] DRC Bridge LAN + SGW Relay Loopback (854x480 video + 48kHz audio + touch + gyro)\n");
    return true;
}

static bool test_large_rom_file_inspection_regression() {
    namespace fs = std::filesystem;
    const fs::path temp_path = fs::temp_directory_path() / "storm_wii_u_regression_5mb.rpx";
    constexpr size_t kLargeSize = 6u * 1024u * 1024u; // 6 MB > 1 MB CRC cap and >> 64 B header
    {
        std::vector<uint8_t> chunk(65536u, 0x5Au);
        std::ofstream out(temp_path, std::ios::binary | std::ios::trunc);
        if (!out) {
            std::printf("[FAIL] could not create temp >5MB RPX at %s\n", temp_path.string().c_str());
            return false;
        }
        uint8_t hdr[8] = { 0x7F, 'E', 'L', 'F', 1, 2, 1, 0 };
        std::memcpy(chunk.data(), hdr, sizeof(hdr));
        size_t remaining = kLargeSize;
        while (remaining > 0) {
            const size_t w = remaining < chunk.size() ? remaining : chunk.size();
            out.write(reinterpret_cast<const char*>(chunk.data()), static_cast<std::streamsize>(w));
            std::fill(chunk.begin(), chunk.begin() + 8, 0xA5u);
            remaining -= w;
        }
    }

    StormWiiURomInfo info{};
    const std::string pstr = temp_path.string();
    const int rc = storm_wii_u_inspect_rom_file(pstr.c_str(), &info);
    std::error_code ec;
    fs::remove(temp_path, ec);

    if (rc != 0 || info.rom_size != kLargeSize || info.crc32 == 0u ||
        info.platform != STORM_PLATFORM_WII_U_HOMEBREW || info.format_type != 5) {
        std::printf("[FAIL] large >5MB ROM file inspection regression failed (rc=%d size=%u crc=%08x fmt=%d)\n",
                    rc, info.rom_size, info.crc32, info.format_type);
        return false;
    }

    // Verify invalid/missing paths fail cleanly without crash
    if (storm_wii_u_inspect_rom_file("", &info) == 0 ||
        storm_wii_u_inspect_rom_file("Z:\\__nonexistent_storm_wii_u_title__.wuhb", &info) == 0) {
        std::printf("[FAIL] invalid ROM path should fail cleanly\n");
        return false;
    }

    // Verify 1440p config scaling works
    StormWiiUContext* ctx = storm_wii_u_create();
    StormWiiUConfig cfg{};
    storm_wii_u_get_default_config(&cfg);
    cfg.tv_resolution_mode = 2; // 2560x1440
    storm_wii_u_set_config(ctx, &cfg);
    int w = 0, h = 0; float fps = 0.0f;
    storm_wii_u_get_video_info(ctx, &w, &h, &fps);
    storm_wii_u_destroy(ctx);
    if (w != 2560 || h != 1440) {
        std::printf("[FAIL] 1440p TV config expected 2560x1440, got %dx%d\n", w, h);
        return false;
    }

    std::printf("[PASS] Large >5MB ROM Inspection OOB Regression + 1440p Scaling\n");
    return true;
}

} // namespace

static bool test_stereo_panorama_e319_dsp() {
    const int levels[] = {0, 1, 3, 6, 12};
    double seps[5] = {};
    constexpr size_t kFrames = 512;
    std::vector<int16_t> base(kFrames * 2, 0);
    for (size_t i = 0; i < kFrames; ++i) {
        const double s = 12000.0 * std::sin(2.0 * 3.14159265358979323846 * 880.0 * static_cast<double>(i) / 48000.0);
        const int16_t v = static_cast<int16_t>(s);
        base[i * 2] = v;
        base[i * 2 + 1] = v;
    }
    for (int li = 0; li < 5; ++li) {
        std::vector<int16_t> buf = base;
        storm::audio::StormStereoPanoramaState st;
        storm::audio::storm_apply_stereo_panorama_s16(buf.data(), kFrames, levels[li], st, 48000.0f, true);
        if (levels[li] == 0 && buf != base) {
            std::fprintf(stderr, "FAIL: E319 stereo panorama L0 not bit-exact\n");
            return false;
        }
        double acc = 0.0;
        for (size_t i = 0; i < kFrames; ++i) {
            const double d = static_cast<double>(buf[i * 2]) - static_cast<double>(buf[i * 2 + 1]);
            acc += std::fabs(d);
        }
        seps[li] = acc / static_cast<double>(kFrames);
    }
    if (!(seps[0] == 0.0 && seps[1] > 0.0 && seps[1] < seps[2] && seps[2] < seps[3] && seps[3] < seps[4])) {
        std::fprintf(stderr, "FAIL: E319 separation not monotonic: %.1f %.1f %.1f %.1f %.1f\n",
                     seps[0], seps[1], seps[2], seps[3], seps[4]);
        return false;
    }
    std::printf("[PASS] E319 Stereo Panorama dual-tap Haas (sep: L1=%.0f < L3=%.0f < L6=%.0f < L12=%.0f)\n",
                seps[1], seps[2], seps[3], seps[4]);
    return true;
}

int main() {
    bool ok = true;
    ok &= test_cemu_core_and_formats();
    ok &= test_large_rom_file_inspection_regression();
    ok &= test_simd_triple_buffer_and_netplay();
    ok &= test_drc_bridge_loopback();
    if (ok) {
        std::printf("ALL STORM WII U SMOKE TESTS PASSED\n");
    }
    storm_wii_u_global_shutdown();
    ok &= test_stereo_panorama_e319_dsp();
    return ok ? 0 : 1;
}
