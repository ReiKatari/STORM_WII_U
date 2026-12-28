#include "Common/precompiled.h"
#include "storm_wii_u_core.h"
#include "storm_internal.hpp"
#include "storm_drc_bridge.hpp"

#include "WindowSystem.h"
#include "util/crypto/aes128.h"
#include "Cafe/CafeSystem.h"
#include "Cafe/TitleList/TitleInfo.h"
#include "Cafe/TitleList/TitleList.h"
#include "Cafe/TitleList/SaveList.h"
#include "Cafe/GraphicPack/GraphicPack2.h"
#include "Cafe/HW/Latte/Core/Latte.h"
#include "Cafe/HW/Latte/Core/LatteOverlay.h"
#include "Cafe/HW/Latte/Core/LatteTexture.h"
#include "Cafe/HW/Latte/Core/LatteTextureLoader.h"
#include "Cafe/HW/Latte/Core/LatteCachedFBO.h"
#include "Cafe/HW/Latte/Core/LatteQueryObject.h"
#include "Cafe/HW/Latte/Renderer/Renderer.h"
#include "Cafe/HW/Latte/Renderer/RendererShader.h"
#include "Cafe/HW/Latte/Renderer/RendererOuputShader.h"
#include "Cafe/HW/Espresso/PPCState.h"
#include "Cafe/HW/MMU/MMU.h"
#include "Cafe/OS/libs/coreinit/coreinit_Thread.h"
#include "Cafe/OS/libs/mic/mic.h"
#include "Cafe/OS/libs/nfc/nfc.h"
#include "Cafe/OS/libs/nn_nfp/nn_nfp.h"
#include "Cafe/OS/libs/snd_core/ax.h"

void mic_feedSamples(uint32 drcIndex, sint16* sampleData, sint32 numSamples);
void nnNfp_unloadAmiibo();
#include "config/ActiveSettings.h"
#include "config/CemuConfig.h"
#include "config/NetworkSettings.h"
#include "audio/IAudioAPI.h"
#include "audio/IAudioInputAPI.h"
#include "input/InputManager.h"
#include "input/api/Controller.h"
#include "input/emulated/ProController.h"
#include "input/emulated/VPADController.h"
#include "Common/MemPtr.h"
#include "Common/cpu_features.h"

#include <algorithm>
#include <array>
#include <atomic>
#include <cctype>
#include <chrono>
#include <cmath>
#include <cstdio>
#include <cstring>
#include <deque>
#include <mutex>
#include <shared_mutex>
#include <string>
#include <vector>

#ifdef _WIN32
#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#include <windows.h>
#endif

namespace {

constexpr uint32_t kDefaultTvWidth = STORM_WII_U_TV_DEFAULT_W;
constexpr uint32_t kDefaultTvHeight = STORM_WII_U_TV_DEFAULT_H;
constexpr uint32_t kDrcWidth = STORM_WII_U_DRC_WIDTH;
constexpr uint32_t kDrcHeight = STORM_WII_U_DRC_HEIGHT;

struct VideoSlot {
    int width = 0;
    int height = 0;
    std::vector<uint32_t> rgba;
};

struct ActiveCaptureBridge {
    std::mutex mu;
    storm::StormTripleBuffer<VideoSlot>* tv_triple = nullptr;
    storm::StormTripleBuffer<VideoSlot>* drc_triple = nullptr;
    storm::AudioDsp* tv_audio = nullptr;
    storm::AudioDsp* drc_audio = nullptr;
    storm::drc::DrcHost* drc_host = nullptr;
    std::atomic<int> target_tv_w{static_cast<int>(kDefaultTvWidth)};
    std::atomic<int> target_tv_h{static_cast<int>(kDefaultTvHeight)};
    std::atomic<uint64_t> tv_frames{0};
    std::atomic<uint64_t> drc_frames{0};
    StormWiiUAudioConfig audio_cfg{};
};

ActiveCaptureBridge g_bridge;

static void init_default_audio_cfg(StormWiiUAudioConfig& cfg) {
    cfg.highpass_mode = STORM_AUDIO_HIGHPASS_ACCURATE;
    cfg.interp_mode = STORM_AUDIO_INTERP_HERMITE;
    for (int i = 0; i < 6; ++i) cfg.channel_volumes[i] = 1.0f;
    cfg.master_volume = 1.0f;
    cfg.dynamic_rate_control = 1;
    cfg.drc_max_skew = 0.005f;
    cfg.target_sample_rate = 48000;
}

static void scale_rgba_bilinear_or_copy(const uint32_t* src, int sw, int sh, int dst_w, int dst_h, std::vector<uint32_t>& out) {
    if (dst_w <= 0 || dst_h <= 0) {
        out.clear();
        return;
    }
    out.resize(static_cast<size_t>(dst_w) * static_cast<size_t>(dst_h));
    if (!src || sw <= 0 || sh <= 0) {
        std::fill(out.begin(), out.end(), 0xFF000000u);
        return;
    }
    if (sw == dst_w && sh == dst_h) {
        std::memcpy(out.data(), src, out.size() * sizeof(uint32_t));
        return;
    }
    if (sw == 1 && sh == 1) {
        std::fill(out.begin(), out.end(), src[0]);
        return;
    }
    const float scale_x = static_cast<float>(sw) / static_cast<float>(dst_w);
    const float scale_y = static_cast<float>(sh) / static_cast<float>(dst_h);
    for (int y = 0; y < dst_h; ++y) {
        const float fy = std::clamp((static_cast<float>(y) + 0.5f) * scale_y - 0.5f, 0.0f, static_cast<float>(sh - 1));
        const int y0 = static_cast<int>(fy);
        const int y1 = std::min(y0 + 1, sh - 1);
        const float wy = fy - static_cast<float>(y0);
        const int wy_i = static_cast<int>(wy * 256.0f + 0.5f);
        const int iwy_i = 256 - wy_i;
        const uint32_t* row0 = src + static_cast<size_t>(y0) * static_cast<size_t>(sw);
        const uint32_t* row1 = src + static_cast<size_t>(y1) * static_cast<size_t>(sw);
        uint32_t* drow = out.data() + static_cast<size_t>(y) * static_cast<size_t>(dst_w);
        for (int x = 0; x < dst_w; ++x) {
            const float fx = std::clamp((static_cast<float>(x) + 0.5f) * scale_x - 0.5f, 0.0f, static_cast<float>(sw - 1));
            const int x0 = static_cast<int>(fx);
            const int x1 = std::min(x0 + 1, sw - 1);
            const float wx = fx - static_cast<float>(x0);
            const int wx_i = static_cast<int>(wx * 256.0f + 0.5f);
            const int iwx_i = 256 - wx_i;

            const uint32_t p00 = row0[x0];
            const uint32_t p10 = row0[x1];
            const uint32_t p01 = row1[x0];
            const uint32_t p11 = row1[x1];

            const int w00 = iwx_i * iwy_i;
            const int w10 = wx_i * iwy_i;
            const int w01 = iwx_i * wy_i;
            const int w11 = wx_i * wy_i;

            const uint32_t c0 = ((p00 & 0xFFu) * w00 + (p10 & 0xFFu) * w10 + (p01 & 0xFFu) * w01 + (p11 & 0xFFu) * w11 + 32768) >> 16;
            const uint32_t c1 = (((p00 >> 8) & 0xFFu) * w00 + ((p10 >> 8) & 0xFFu) * w10 + ((p01 >> 8) & 0xFFu) * w01 + ((p11 >> 8) & 0xFFu) * w11 + 32768) >> 16;
            const uint32_t c2 = (((p00 >> 16) & 0xFFu) * w00 + ((p10 >> 16) & 0xFFu) * w10 + ((p01 >> 16) & 0xFFu) * w01 + ((p11 >> 16) & 0xFFu) * w11 + 32768) >> 16;
            const uint32_t c3 = (((p00 >> 24) & 0xFFu) * w00 + ((p10 >> 24) & 0xFFu) * w10 + ((p01 >> 24) & 0xFFu) * w01 + ((p11 >> 24) & 0xFFu) * w11 + 32768) >> 16;

            drow[x] = (c3 << 24) | (c2 << 16) | (c1 << 8) | c0;
        }
    }
}

// ============================================================================
// Headless Audio Capture Device (hooks Cemu g_tvAudio and g_padAudio)
// ============================================================================
class StormAudioCaptureAPI final : public IAudioAPI {
public:
    StormAudioCaptureAPI(bool is_drc, uint32 samplerate, uint32 channels, uint32 samples_per_block)
        : IAudioAPI(samplerate, channels, samples_per_block, 16), is_drc_(is_drc) {
        m_playing = true;
    }

    AudioAPI GetType() const override { return AudioAPI::Cubeb; }

    bool NeedAdditionalBlocks() const override { return true; }

    bool FeedBlock(sint16* data) override {
        if (!data || m_samplesPerBlock == 0) return true;
        std::vector<int16_t> stereo;
        const uint32 ch = std::max<uint32>(1, m_channels);
        if (ch == 2) {
            std::lock_guard<std::mutex> lk(g_bridge.mu);
            storm::AudioDsp* dsp = is_drc_ ? g_bridge.drc_audio : g_bridge.tv_audio;
            if (dsp) {
                dsp->push_source_frames(data, static_cast<int>(m_samplesPerBlock), static_cast<double>(m_samplerate), g_bridge.audio_cfg);
            }
            if (is_drc_ && g_bridge.drc_host && g_bridge.drc_host->hasClient()) {
                g_bridge.drc_host->sendAudio(data, static_cast<uint16_t>(m_samplesPerBlock), m_samplerate, 2u);
            }
        } else {
            stereo.resize(static_cast<size_t>(m_samplesPerBlock) * 2u);
            for (uint32 i = 0; i < m_samplesPerBlock; ++i) {
                if (ch == 1) {
                    stereo[i * 2] = stereo[i * 2 + 1] = data[i];
                } else {
                    stereo[i * 2] = data[i * ch + 0];
                    stereo[i * 2 + 1] = data[i * ch + 1];
                }
            }
            std::lock_guard<std::mutex> lk(g_bridge.mu);
            storm::AudioDsp* dsp = is_drc_ ? g_bridge.drc_audio : g_bridge.tv_audio;
            if (dsp) {
                dsp->push_source_frames(stereo.data(), static_cast<int>(m_samplesPerBlock), static_cast<double>(m_samplerate), g_bridge.audio_cfg);
            }
            if (is_drc_ && g_bridge.drc_host && g_bridge.drc_host->hasClient()) {
                g_bridge.drc_host->sendAudio(stereo.data(), static_cast<uint16_t>(m_samplesPerBlock), m_samplerate, 2u);
            }
        }
        return true;
    }

    bool Play() override {
        m_playing = true;
        return true;
    }

    bool Stop() override {
        m_playing = false;
        return true;
    }

private:
    bool is_drc_;
};

// ============================================================================
// Headless Capture Controller (bridges local + DRC Companion input to VPAD)
// ============================================================================
class StormDrcController final : public ControllerBase {
public:
    StormDrcController()
        : ControllerBase("storm-wiiu-drc-0", "STORM Wii U GamePad") {}

    std::string_view api_name() const override { return "Keyboard"; }
    InputAPI::Type api() const override { return InputAPI::Keyboard; }
    bool is_connected() override { return true; }

    void set_state(uint32_t buttons, float lx, float ly, float rx, float ry,
                   float tx, float ty, bool tdown,
                   float gx, float gy, float gz, float ax, float ay, float az) {
        std::lock_guard<std::mutex> lk(mu_);
        buttons_ = buttons;
        lx_ = std::clamp(lx, -1.0f, 1.0f);
        ly_ = std::clamp(ly, -1.0f, 1.0f);
        rx_ = std::clamp(rx, -1.0f, 1.0f);
        ry_ = std::clamp(ry, -1.0f, 1.0f);
        prev_tx_ = tx_;
        prev_ty_ = ty_;
        tx_ = std::clamp(tx, 0.0f, 1.0f);
        ty_ = std::clamp(ty, 0.0f, 1.0f);
        tdown_ = tdown;
        gx_ = gx; gy_ = gy; gz_ = gz;
        ax_ = ax; ay_ = ay; az_ = az;
    }

    ControllerState raw_state() override {
        std::lock_guard<std::mutex> lk(mu_);
        ControllerState s{};
        s.axis = {lx_, ly_};
        s.rotation = {rx_, ry_};
        s.trigger = {
            (buttons_ & STORM_KEY_ZL) ? 1.0f : 0.0f,
            (buttons_ & STORM_KEY_ZR) ? 1.0f : 0.0f
        };
        auto map_btn = [&](uint32_t mask, uint32 bid) {
            if (buttons_ & mask) s.buttons.SetButtonState(bid, true);
        };
        map_btn(STORM_KEY_A, kButton0);
        map_btn(STORM_KEY_B, kButton1);
        map_btn(STORM_KEY_X, kButton2);
        map_btn(STORM_KEY_Y, kButton3);
        map_btn(STORM_KEY_L, kButton4);
        map_btn(STORM_KEY_R, kButton5);
        map_btn(STORM_KEY_ZL, kButton6);
        map_btn(STORM_KEY_ZR, kButton7);
        map_btn(STORM_KEY_PLUS, kButton8);
        map_btn(STORM_KEY_MINUS, kButton9);
        map_btn(STORM_KEY_HOME, kButton10);
        map_btn(STORM_KEY_UP, kButton11);
        map_btn(STORM_KEY_DOWN, kButton12);
        map_btn(STORM_KEY_LEFT, kButton13);
        map_btn(STORM_KEY_RIGHT, kButton14);
        map_btn(STORM_KEY_L3, kButton15);
        map_btn(STORM_KEY_R3, kButton16);
        map_btn(STORM_KEY_MIC, kButton17);
        return s;
    }

    bool has_position() override {
        std::lock_guard<std::mutex> lk(mu_);
        return tdown_;
    }

    glm::vec2 get_position() override {
        std::lock_guard<std::mutex> lk(mu_);
        return {tx_, ty_};
    }

    glm::vec2 get_prev_position() override {
        std::lock_guard<std::mutex> lk(mu_);
        return {prev_tx_, prev_ty_};
    }

    bool has_motion() override { return true; }

    MotionSample get_motion_sample() override {
        std::lock_guard<std::mutex> lk(mu_);
        float acc[3] = {ax_, ay_, az_};
        float gyro[3] = {gx_, gy_, gz_};
        float orient[3] = {0.0f, 0.0f, 0.0f};
        float quat[4] = {1.0f, 0.0f, 0.0f, 0.0f};
        float mag = std::sqrt(ax_ * ax_ + ay_ * ay_ + az_ * az_);
        return MotionSample(acc, mag > 0.01f ? mag : 1.0f, gyro, orient, quat);
    }

private:
    std::mutex mu_;
    uint32_t buttons_ = 0;
    float lx_ = 0.0f, ly_ = 0.0f, rx_ = 0.0f, ry_ = 0.0f;
    float tx_ = 0.5f, ty_ = 0.5f, prev_tx_ = 0.5f, prev_ty_ = 0.5f;
    bool tdown_ = false;
    float gx_ = 0.0f, gy_ = 0.0f, gz_ = 0.0f;
    float ax_ = 0.0f, ay_ = 0.0f, az_ = -1.0f;
};

// ============================================================================
// Headless Offscreen Renderer (captures TV & DRC GamePad framebuffers)
// ============================================================================
class StormLatteTexture final : public LatteTexture {
public:
    StormLatteTexture(Latte::E_DIM dim, MPTR physAddress, MPTR physMipAddress,
                      Latte::E_GX2SURFFMT format, uint32 width, uint32 height,
                      uint32 depth, uint32 pitch, uint32 mipLevels, uint32 swizzle,
                      Latte::E_HWTILEMODE tileMode, bool isDepth)
        : LatteTexture(dim, physAddress, physMipAddress, format, width, height, depth, pitch, mipLevels, swizzle, tileMode, isDepth)
        , pix_w(std::max(1, static_cast<int>(width)))
        , pix_h(std::max(1, static_cast<int>(height))) {}

    void AllocateOnHost() override {
        pix_w = std::max(1, width);
        pix_h = std::max(1, height);
        const size_t px = static_cast<size_t>(pix_w) * static_cast<size_t>(pix_h);
        rgba_pixels.assign(px, 0xFF000000u);
    }

    LatteTextureView* CreateView(Latte::E_DIM vdim, Latte::E_GX2SURFFMT vfmt, sint32 firstMip, sint32 mipCount, sint32 firstSlice, sint32 sliceCount) override {
        return new LatteTextureView(this, firstMip, mipCount, firstSlice, sliceCount, vdim, vfmt, true);
    }

    int pix_w = 1;
    int pix_h = 1;
    std::vector<uint32_t> rgba_pixels;
};

class StormRendererShader final : public RendererShader {
public:
    StormRendererShader(ShaderType type, uint64 baseHash, uint64 auxHash, bool isGameShader, bool isGfxPackShader)
        : RendererShader(type, baseHash, auxHash, isGameShader, isGfxPackShader) {}

    void PreponeCompilation(bool /*isRenderThread*/) override {}
    bool IsCompiled() override { return true; }
    bool WaitForCompiled() override { return true; }
};

class StormTextureReadback final : public LatteTextureReadbackInfo {
public:
    explicit StormTextureReadback(LatteTextureView* tv) : LatteTextureReadbackInfo(tv) {
        if (tv && tv->baseTexture) {
            auto* st = static_cast<StormLatteTexture*>(tv->baseTexture);
            data_copy.resize(st->rgba_pixels.size() * 4u);
            if (!data_copy.empty()) {
                std::memcpy(data_copy.data(), st->rgba_pixels.data(), data_copy.size());
            }
        }
    }
    void StartTransfer() override {}
    bool IsFinished() override { return true; }
    uint8* GetData() override { return data_copy.empty() ? nullptr : data_copy.data(); }
    std::vector<uint8> data_copy;
};

class StormQueryObject final : public LatteQueryObject {
public:
    bool getResult(uint64& numSamplesPassed) override { numSamplesPassed = 1; return true; }
    void begin() override {}
    void end() override { queryEnded = true; }
};

class StormCaptureRenderer final : public Renderer {
public:
    RendererAPI GetType() override { return RendererAPI::Vulkan; }

    void Initialize() override {
        if (!initialized_) {
            Renderer::Initialize();
            initialized_ = true;
        }
        g_isGPUInitFinished = true;
    }

    void Shutdown() override {
        if (initialized_) {
            Renderer::Shutdown();
            initialized_ = false;
        }
    }

    bool IsPadWindowActive() override { return WindowSystem::IsPadWindowOpen(); }

    void ClearColorbuffer(bool /*padView*/) override {}

    void DrawEmptyFrame(bool mainWindow) override {
        std::vector<uint32_t> blank;
        if (mainWindow) {
            const int tw = std::max(320, g_bridge.target_tv_w.load());
            const int th = std::max(240, g_bridge.target_tv_h.load());
            blank.assign(static_cast<size_t>(tw) * th, 0xFF0A101Cu);
            publish_frame(blank.data(), tw, th, false);
        } else {
            blank.assign(static_cast<size_t>(kDrcWidth) * kDrcHeight, 0xFF0C1422u);
            publish_frame(blank.data(), static_cast<int>(kDrcWidth), static_cast<int>(kDrcHeight), true);
        }
    }

    void SwapBuffers(bool swapTV, bool swapDRC) override {
        if (swapTV) {
            g_bridge.tv_frames.fetch_add(1, std::memory_order_relaxed);
            if (!last_tv_rgba_.empty() && last_tv_w_ > 0 && last_tv_h_ > 0) {
                publish_frame(last_tv_rgba_.data(), last_tv_w_, last_tv_h_, false);
            }
        }
        if (swapDRC) {
            g_bridge.drc_frames.fetch_add(1, std::memory_order_relaxed);
            if (!last_drc_rgba_.empty() && last_drc_w_ > 0 && last_drc_h_ > 0) {
                publish_frame(last_drc_rgba_.data(), last_drc_w_, last_drc_h_, true);
            }
        }
    }

    void DrawBackbufferQuad(LatteTextureView* texView, RendererOutputShader* /*shader*/, bool /*useLinearTexFilter*/,
                            sint32 /*imageX*/, sint32 /*imageY*/, sint32 /*imageWidth*/, sint32 /*imageHeight*/,
                            bool padView, bool /*clearBackground*/) override {
        if (!texView || !texView->baseTexture) return;
        auto* st = static_cast<StormLatteTexture*>(texView->baseTexture);
        if (st->rgba_pixels.empty()) return;
        const int fw = st->pix_w > 0 ? st->pix_w : std::max(1, st->width);
        const int fh = st->pix_h > 0 ? st->pix_h : std::max(1, st->height);
        const size_t pxCount = static_cast<size_t>(fw) * static_cast<size_t>(fh);
        if (st->rgba_pixels.size() < pxCount) return;
        if (padView) {
            last_drc_w_ = fw;
            last_drc_h_ = fh;
            last_drc_rgba_.assign(st->rgba_pixels.begin(), st->rgba_pixels.begin() + pxCount);
            for (auto& px : last_drc_rgba_) px |= 0xFF000000u;
            publish_frame(last_drc_rgba_.data(), fw, fh, true);
        } else {
            last_tv_w_ = fw;
            last_tv_h_ = fh;
            last_tv_rgba_.assign(st->rgba_pixels.begin(), st->rgba_pixels.begin() + pxCount);
            for (auto& px : last_tv_rgba_) px |= 0xFF000000u;
            publish_frame(last_tv_rgba_.data(), fw, fh, false);
        }
    }

    bool BeginFrame(bool /*mainWindow*/) override { return true; }
    void Flush(bool /*waitIdle*/) override {}
    void NotifyLatteCommandProcessorIdle() override {}
    bool ImguiBegin(bool /*mainWindow*/) override { return false; }
    void ImguiEnd() override {}
    ImTextureID GenerateTexture(const std::vector<uint8>& data, const Vector2i& size) override {
        if (size.x > 0 && size.y > 0 &&
            ((size.x == 1280 && size.y == 720) || (size.x == 854 && size.y == 480)) &&
            data.size() >= static_cast<size_t>(size.x) * static_cast<size_t>(size.y) * 4u) {
            publish_frame(reinterpret_cast<const uint32_t*>(data.data()), size.x, size.y, size.x == 854);
        }
        return nullptr;
    }
    void DeleteTexture(ImTextureID /*id*/) override {}
    void DeleteFontTextures() override {}
    void AppendOverlayDebugInfo() override {}

    void renderTarget_setViewport(float, float, float, float, float, float, bool) override {}
    void renderTarget_setScissor(sint32, sint32, sint32, sint32) override {}

    LatteCachedFBO* rendertarget_createCachedFBO(uint64 key) override { return new LatteCachedFBO(key); }
    void rendertarget_deleteCachedFBO(LatteCachedFBO* /*cfbo*/) override {}
    void rendertarget_bindFramebufferObject(LatteCachedFBO* /*cfbo*/) override {}

    void* texture_acquireTextureUploadBuffer(uint32 size) override {
        return std::malloc(std::max<uint32>(size, 16u));
    }
    void texture_releaseTextureUploadBuffer(uint8* mem) override { std::free(mem); }

    TextureDecoder* texture_chooseDecodedFormat(Latte::E_GX2SURFFMT /*format*/, bool isDepth, Latte::E_DIM /*dim*/, uint32 /*width*/, uint32 /*height*/) override {
        if (isDepth) return TextureDecoder_R32_FLOAT::getInstance();
        return TextureDecoder_R8_G8_B8_A8::getInstance();
    }

    void texture_clearSlice(LatteTexture* /*hostTexture*/, sint32 /*sliceIndex*/, sint32 /*mipIndex*/) override {}

    void texture_loadSlice(LatteTexture* hostTexture, sint32 width, sint32 height, sint32 /*depth*/, void* pixelData,
                           sint32 sliceIndex, sint32 mipIndex, uint32 /*compressedImageSize*/) override {
        if (!hostTexture || !pixelData || mipIndex != 0 || sliceIndex != 0) return;
        auto* st = static_cast<StormLatteTexture*>(hostTexture);
        const int w = std::max(1, width);
        const int h = std::max(1, height);
        const size_t n = static_cast<size_t>(w) * static_cast<size_t>(h);
        if (st->rgba_pixels.size() != n) st->rgba_pixels.resize(n);
        st->pix_w = w;
        st->pix_h = h;
        std::memcpy(st->rgba_pixels.data(), pixelData, n * sizeof(uint32_t));
    }

    void texture_clearColorSlice(LatteTexture* hostTexture, sint32 /*sliceIndex*/, sint32 mipIndex, float r, float g, float b, float a) override {
        if (!hostTexture || mipIndex != 0) return;
        auto* st = static_cast<StormLatteTexture*>(hostTexture);
        if (st->rgba_pixels.empty()) {
            st->pix_w = std::max(1, st->width);
            st->pix_h = std::max(1, st->height);
            st->rgba_pixels.resize(static_cast<size_t>(st->pix_w) * static_cast<size_t>(st->pix_h));
        }
        auto clamp_u8 = [](float v) -> uint32_t {
            int iv = static_cast<int>(std::clamp(v, 0.0f, 1.0f) * 255.0f + 0.5f);
            return static_cast<uint32_t>(std::clamp(iv, 0, 255));
        };
        const uint32_t px = (clamp_u8(a) << 24) | (clamp_u8(b) << 16) | (clamp_u8(g) << 8) | clamp_u8(r);
        std::fill(st->rgba_pixels.begin(), st->rgba_pixels.end(), px);
    }

    void texture_clearDepthSlice(LatteTexture*, uint32, sint32, bool, bool, float, uint32) override {}

    LatteTexture* texture_createTextureEx(Latte::E_DIM dim, MPTR physAddress, MPTR physMipAddress, Latte::E_GX2SURFFMT format,
                                          uint32 width, uint32 height, uint32 depth, uint32 pitch, uint32 mipLevels,
                                          uint32 swizzle, Latte::E_HWTILEMODE tileMode, bool isDepth) override {
        return new StormLatteTexture(dim, physAddress, physMipAddress, format, width, height, depth, pitch, mipLevels, swizzle, tileMode, isDepth);
    }

    void texture_setLatteTexture(LatteTextureView*, uint32) override {}
    void texture_copyImageSubData(LatteTexture* src, sint32, sint32, sint32, sint32, LatteTexture* dst, sint32, sint32, sint32, sint32, sint32, sint32, sint32) override {
        if (!src || !dst) return;
        auto* s = static_cast<StormLatteTexture*>(src);
        auto* d = static_cast<StormLatteTexture*>(dst);
        if (!s->rgba_pixels.empty()) {
            d->pix_w = s->pix_w;
            d->pix_h = s->pix_h;
            d->rgba_pixels = s->rgba_pixels;
        }
    }

    LatteTextureReadbackInfo* texture_createReadback(LatteTextureView* textureView) override {
        return new StormTextureReadback(textureView);
    }

    void surfaceCopy_copySurfaceWithFormatConversion(LatteTexture* sourceTexture, sint32, sint32, LatteTexture* destinationTexture, sint32, sint32, sint32, sint32) override {
        if (!sourceTexture || !destinationTexture) return;
        auto* s = static_cast<StormLatteTexture*>(sourceTexture);
        auto* d = static_cast<StormLatteTexture*>(destinationTexture);
        if (!s->rgba_pixels.empty()) {
            d->pix_w = s->pix_w;
            d->pix_h = s->pix_h;
            d->rgba_pixels = s->rgba_pixels;
        }
    }

    void bufferCache_init(const sint32) override {}
    void bufferCache_upload(uint8*, sint32, uint32) override {}
    void bufferCache_copy(uint32, uint32, uint32) override {}
    void bufferCache_copyStreamoutToMainBuffer(uint32, uint32, uint32) override {}
    void buffer_bindVertexBuffer(uint32, uint32, uint32) override {}
    void buffer_bindUniformBuffer(LatteConst::ShaderType, uint32, uint32, uint32) override {}

    RendererShader* shader_create(RendererShader::ShaderType type, uint64 baseHash, uint64 auxHash, const std::string&, bool, bool isGfxPackSource) override {
        return new StormRendererShader(type, baseHash, auxHash, !isGfxPackSource, isGfxPackSource);
    }

    void streamout_setupXfbBuffer(uint32, sint32, uint32, uint32) override {}
    void streamout_begin() override {}
    void streamout_rendererFinishDrawcall() override {}
    void draw_beginSequence() override {}
    void draw_execute(uint32, uint32, uint32, uint32, MPTR, Latte::LATTE_VGT_DMA_INDEX_TYPE::E_INDEX_TYPE, bool) override {}
    void draw_endSequence() override {}

    IndexAllocation indexData_reserveIndexMemory(uint32 size) override {
        void* p = std::malloc(std::max<uint32>(size, 16u));
        return IndexAllocation{p, p};
    }
    void indexData_releaseIndexMemory(IndexAllocation& allocation) override {
        std::free(allocation.rendererInternal);
        allocation.mem = nullptr;
        allocation.rendererInternal = nullptr;
    }
    void indexData_uploadIndexMemory(IndexAllocation&) override {}

    LatteQueryObject* occlusionQuery_create() override { return new StormQueryObject(); }
    void occlusionQuery_destroy(LatteQueryObject* q) override { delete q; }
    void occlusionQuery_flush() override {}
    void occlusionQuery_updateState() override {}

private:
    bool initialized_ = false;
    std::vector<uint32_t> last_tv_rgba_;
    std::vector<uint32_t> last_drc_rgba_;
    int last_tv_w_ = 0;
    int last_tv_h_ = 0;
    int last_drc_w_ = 0;
    int last_drc_h_ = 0;

    static void publish_frame(const uint32_t* rgba, int w, int h, bool is_drc) {
        std::lock_guard<std::mutex> lk(g_bridge.mu);
        if (is_drc) {
            if (g_bridge.drc_triple) {
                VideoSlot& slot = g_bridge.drc_triple->begin_write();
                slot.width = static_cast<int>(kDrcWidth);
                slot.height = static_cast<int>(kDrcHeight);
                scale_rgba_bilinear_or_copy(rgba, w, h, slot.width, slot.height, slot.rgba);
                g_bridge.drc_triple->publish_write();
                if (g_bridge.drc_host && g_bridge.drc_host->hasClient()) {
                    g_bridge.drc_host->sendFrame(slot.rgba.data(), false, false);
                }
            }
        } else {
            if (g_bridge.tv_triple) {
                VideoSlot& slot = g_bridge.tv_triple->begin_write();
                slot.width = std::max(320, g_bridge.target_tv_w.load());
                slot.height = std::max(240, g_bridge.target_tv_h.load());
                scale_rgba_bilinear_or_copy(rgba, w, h, slot.width, slot.height, slot.rgba);
                g_bridge.tv_triple->publish_write();
            }
        }
    }
};

// Global core one-time initialization
std::once_flag g_cemu_init_once;
bool g_cemu_initialized = false;
std::shared_ptr<StormDrcController> g_drc_controller;
std::shared_ptr<StormDrcController> g_pro_controller_p2;
std::mutex g_pending_paths_mu;
std::string g_pending_mlc_path;
std::string g_pending_keys_path;
std::string g_pending_fonts_dir;

static void copy_keys_and_fonts_unlocked(const std::string& keys_path, const std::string& fonts_dir,
                                         const fs::path& cfg_dir, const fs::path& data_dir) {
    std::error_code ec;
    if (!keys_path.empty()) {
        fs::path src(keys_path);
        fs::path dst = cfg_dir / "keys.txt";
        if (fs::exists(src, ec) && !dst.empty()) {
            fs::create_directories(cfg_dir, ec);
            fs::copy_file(src, dst, fs::copy_options::overwrite_existing, ec);
        }
    }
    if (!fonts_dir.empty()) {
        fs::path froot(fonts_dir);
        fs::path dst_shared = data_dir / "resources/sharedFonts";
        if (!dst_shared.empty()) {
            fs::create_directories(dst_shared, ec);
            static constexpr const char* kFontFiles[] = {
                "CafeCn.ttf", "CafeKr.ttf", "CafeStd.ttf", "CafeTw.ttf"
            };
            for (const char* fname : kFontFiles) {
                const fs::path dst = dst_shared / fname;
                const fs::path candidates[] = {
                    froot / fname,
                    froot / "sharedFonts" / fname,
                    froot / "resources" / "sharedFonts" / fname,
                };
                for (const fs::path& src : candidates) {
                    if (fs::exists(src, ec) && src != dst) {
                        fs::copy_file(src, dst, fs::copy_options::overwrite_existing, ec);
                        break;
                    }
                }
            }
        }
    }
}

fs::path get_default_cemu_root() {
#ifdef _WIN32
    wchar_t buf[MAX_PATH]{};
    DWORD n = GetEnvironmentVariableW(L"LOCALAPPDATA", buf, MAX_PATH);
    fs::path base = (n > 0 && n < MAX_PATH) ? fs::path(buf) : fs::temp_directory_path();
    return base / "STORM_WII_U" / "cemu_data";
#else
    return fs::temp_directory_path() / "storm_wii_u_cemu";
#endif
}

void ensure_cemu_initialized(const std::string& custom_mlc = "") {
    std::call_once(g_cemu_init_once, [&]() {
        std::string pending_mlc, pending_keys, pending_fonts;
        {
            std::lock_guard<std::mutex> plk(g_pending_paths_mu);
            pending_mlc = !custom_mlc.empty() ? custom_mlc : g_pending_mlc_path;
            pending_keys = g_pending_keys_path;
            pending_fonts = g_pending_fonts_dir;
        }
        fs::path root = (!pending_mlc.empty() && fs::path(pending_mlc).has_parent_path())
            ? fs::path(pending_mlc).parent_path()
            : get_default_cemu_root();
        fs::path user_dir = root / "user";
        fs::path cfg_dir = root / "config";
        fs::path cache_dir = root / "cache";
        fs::path data_dir = root / "data";
        fs::path mlc_dir = pending_mlc.empty() ? (root / "mlc01") : fs::path(pending_mlc);
        std::error_code ec;
        fs::create_directories(user_dir, ec);
        fs::create_directories(cfg_dir, ec);
        fs::create_directories(cache_dir, ec);
        fs::create_directories(data_dir, ec);
        fs::create_directories(mlc_dir / "sys", ec);
        fs::create_directories(mlc_dir / "usr/title/00050000", ec);
        fs::create_directories(mlc_dir / "usr/title/0005000c", ec);
        fs::create_directories(mlc_dir / "usr/title/0005000e", ec);
        fs::create_directories(cfg_dir / "controllerProfiles", ec);

        // Copy keys.txt and sharedFonts BEFORE ActiveSettings::SetPaths / TitleList init
        copy_keys_and_fonts_unlocked(pending_keys, pending_fonts, cfg_dir, data_dir);

        std::set<fs::path> failed;
        ActiveSettings::SetPaths(true, root / "STORM_WII_U.exe", user_dir, cfg_dir, cache_dir, data_dir, failed);
        GetConfigHandle().SetFilename((cfg_dir / "settings.xml").generic_wstring());
        AES128_init();
        PPCTimer_init();
        GetConfigHandle().Load();
        if (NetworkConfig::XMLExists()) {
            n_config.Load();
        }
        IAudioAPI::InitializeStatic();
        IAudioInputAPI::InitializeStatic();
        GraphicPack2::LoadAll();
        InputManager::instance().load();
        LatteOverlay_init();
        CafeSystem::Initialize();
        CafeTitleList::Initialize(user_dir / "title_list_cache.xml");
        CafeTitleList::SetMLCPath(mlc_dir);
        CafeSaveList::Initialize();
        CafeSaveList::SetMLCPath(mlc_dir);

        if (!g_renderer) {
            g_renderer = std::make_unique<StormCaptureRenderer>();
            g_renderer->Initialize();
        }

        {
            std::unique_lock<std::shared_mutex> alock(g_audioMutex);
            constexpr int AX_FRAMES_PER_GROUP = 4;
            const uint32 block_samples = snd_core::AX_SAMPLES_PER_3MS_48KHZ * AX_FRAMES_PER_GROUP;
            g_tvAudio = std::make_unique<StormAudioCaptureAPI>(false, 48000, 2, block_samples);
            g_padAudio = std::make_unique<StormAudioCaptureAPI>(true, 48000, 2, block_samples);
        }

        g_drc_controller = std::make_shared<StormDrcController>();
        std::shared_ptr<VPADController> vpad0;
        if (auto vpad = InputManager::instance().get_vpad_controller(0)) {
            vpad->add_controller(g_drc_controller);
            vpad0 = vpad;
        } else {
            auto created = InputManager::instance().set_controller(0, EmulatedController::VPAD, g_drc_controller);
            vpad0 = std::dynamic_pointer_cast<VPADController>(created);
        }
        if (vpad0) {
            vpad0->set_mapping(VPADController::kButtonId_A, g_drc_controller, kButton0);
            vpad0->set_mapping(VPADController::kButtonId_B, g_drc_controller, kButton1);
            vpad0->set_mapping(VPADController::kButtonId_X, g_drc_controller, kButton2);
            vpad0->set_mapping(VPADController::kButtonId_Y, g_drc_controller, kButton3);
            vpad0->set_mapping(VPADController::kButtonId_L, g_drc_controller, kButton4);
            vpad0->set_mapping(VPADController::kButtonId_R, g_drc_controller, kButton5);
            vpad0->set_mapping(VPADController::kButtonId_ZL, g_drc_controller, kButton6);
            vpad0->set_mapping(VPADController::kButtonId_ZR, g_drc_controller, kButton7);
            vpad0->set_mapping(VPADController::kButtonId_Plus, g_drc_controller, kButton8);
            vpad0->set_mapping(VPADController::kButtonId_Minus, g_drc_controller, kButton9);
            vpad0->set_mapping(VPADController::kButtonId_Home, g_drc_controller, kButton10);
            vpad0->set_mapping(VPADController::kButtonId_Up, g_drc_controller, kButton11);
            vpad0->set_mapping(VPADController::kButtonId_Down, g_drc_controller, kButton12);
            vpad0->set_mapping(VPADController::kButtonId_Left, g_drc_controller, kButton13);
            vpad0->set_mapping(VPADController::kButtonId_Right, g_drc_controller, kButton14);
            vpad0->set_mapping(VPADController::kButtonId_StickL, g_drc_controller, kButton15);
            vpad0->set_mapping(VPADController::kButtonId_StickR, g_drc_controller, kButton16);
            vpad0->set_mapping(VPADController::kButtonId_StickL_Up, g_drc_controller, kAxisYP);
            vpad0->set_mapping(VPADController::kButtonId_StickL_Down, g_drc_controller, kAxisYN);
            vpad0->set_mapping(VPADController::kButtonId_StickL_Left, g_drc_controller, kAxisXN);
            vpad0->set_mapping(VPADController::kButtonId_StickL_Right, g_drc_controller, kAxisXP);
            vpad0->set_mapping(VPADController::kButtonId_StickR_Up, g_drc_controller, kRotationYP);
            vpad0->set_mapping(VPADController::kButtonId_StickR_Down, g_drc_controller, kRotationYN);
            vpad0->set_mapping(VPADController::kButtonId_StickR_Left, g_drc_controller, kRotationXN);
            vpad0->set_mapping(VPADController::kButtonId_StickR_Right, g_drc_controller, kRotationXP);
            vpad0->set_mapping(VPADController::kButtonId_Mic, g_drc_controller, kButton17);
        }

        g_pro_controller_p2 = std::make_shared<StormDrcController>();
        auto pro_created = InputManager::instance().set_controller(1, EmulatedController::Pro, g_pro_controller_p2);
        if (auto pro1 = std::dynamic_pointer_cast<ProController>(pro_created)) {
            pro1->set_mapping(ProController::kButtonId_A, g_pro_controller_p2, kButton0);
            pro1->set_mapping(ProController::kButtonId_B, g_pro_controller_p2, kButton1);
            pro1->set_mapping(ProController::kButtonId_X, g_pro_controller_p2, kButton2);
            pro1->set_mapping(ProController::kButtonId_Y, g_pro_controller_p2, kButton3);
            pro1->set_mapping(ProController::kButtonId_L, g_pro_controller_p2, kButton4);
            pro1->set_mapping(ProController::kButtonId_R, g_pro_controller_p2, kButton5);
            pro1->set_mapping(ProController::kButtonId_ZL, g_pro_controller_p2, kButton6);
            pro1->set_mapping(ProController::kButtonId_ZR, g_pro_controller_p2, kButton7);
            pro1->set_mapping(ProController::kButtonId_Plus, g_pro_controller_p2, kButton8);
            pro1->set_mapping(ProController::kButtonId_Minus, g_pro_controller_p2, kButton9);
            pro1->set_mapping(ProController::kButtonId_Home, g_pro_controller_p2, kButton10);
            pro1->set_mapping(ProController::kButtonId_Up, g_pro_controller_p2, kButton11);
            pro1->set_mapping(ProController::kButtonId_Down, g_pro_controller_p2, kButton12);
            pro1->set_mapping(ProController::kButtonId_Left, g_pro_controller_p2, kButton13);
            pro1->set_mapping(ProController::kButtonId_Right, g_pro_controller_p2, kButton14);
            pro1->set_mapping(ProController::kButtonId_StickL, g_pro_controller_p2, kButton15);
            pro1->set_mapping(ProController::kButtonId_StickR, g_pro_controller_p2, kButton16);
            pro1->set_mapping(ProController::kButtonId_StickL_Up, g_pro_controller_p2, kAxisYP);
            pro1->set_mapping(ProController::kButtonId_StickL_Down, g_pro_controller_p2, kAxisYN);
            pro1->set_mapping(ProController::kButtonId_StickL_Left, g_pro_controller_p2, kAxisXN);
            pro1->set_mapping(ProController::kButtonId_StickL_Right, g_pro_controller_p2, kAxisXP);
            pro1->set_mapping(ProController::kButtonId_StickR_Up, g_pro_controller_p2, kRotationYP);
            pro1->set_mapping(ProController::kButtonId_StickR_Down, g_pro_controller_p2, kRotationYN);
            pro1->set_mapping(ProController::kButtonId_StickR_Left, g_pro_controller_p2, kRotationXN);
            pro1->set_mapping(ProController::kButtonId_StickR_Right, g_pro_controller_p2, kRotationXP);
        }
        g_cemu_initialized = true;
    });
}

static std::string to_lower_ascii(std::string s) {
    for (char& c : s) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    return s;
}

static std::string extract_stem(const char* path) {
    if (!path || !path[0]) return "Wii U Title";
    fs::path p(path);
    std::string stem = p.stem().string();
    return stem.empty() ? "Wii U Title" : stem;
}

static int detect_wiiu_format_by_bytes_and_name(const uint8_t* data, size_t size, const char* name) {
    const std::string low = name ? to_lower_ascii(name) : "";
    if (size >= 4 && data[0] == 'W' && data[1] == 'U' && data[2] == 'X' && data[3] == '0') return 2; // WUX
    if (size >= 4 && data[0] == 0x7F && data[1] == 'E' && data[2] == 'L' && data[3] == 'F') {
        if (low.ends_with(".elf")) return 6;
        return 5; // RPX
    }
    if (size >= 4 && data[0] == 'W' && data[1] == 'U' && data[2] == 'H' && data[3] == 'B') return 4; // WUHB
    if (low.ends_with(".wud") || low.ends_with(".iso")) return 1;
    if (low.ends_with(".wux")) return 2;
    if (low.ends_with(".wua")) return 3;
    if (low.ends_with(".wuhb")) return 4;
    if (low.ends_with(".rpx")) return 5;
    if (low.ends_with(".elf")) return 6;
    if (low.ends_with("title.tmd") || low.ends_with(".tmd")) return 7;
    return 0;
}

static int resolve_wiiu_platform_for_format(int fmt_type, const char* path_hint) {
    const std::string low = path_hint ? to_lower_ascii(path_hint) : "";
    // .wuhb and .elf ALWAYS classify as Homebrew regardless of parent folder
    if (fmt_type == 4 || fmt_type == 6 || low.ends_with(".wuhb") || low.ends_with(".elf")) {
        return STORM_PLATFORM_WII_U_HOMEBREW;
    }
    const bool is_loadiine = low.find("/code/") != std::string::npos || low.find("\\code\\") != std::string::npos;
    const bool mentions_homebrew = low.find("homebrew") != std::string::npos;
    const bool mentions_eshop = low.find("eshop") != std::string::npos || low.find("(shop)") != std::string::npos || low.find("wii u shop") != std::string::npos;
    if (mentions_homebrew) return STORM_PLATFORM_WII_U_HOMEBREW;
    // Standalone .rpx (without Loadiine code/) is Homebrew
    if (fmt_type == 5 && !is_loadiine) {
        return STORM_PLATFORM_WII_U_HOMEBREW;
    }
    if (mentions_eshop) return STORM_PLATFORM_WII_U_ESHOP;
    return STORM_PLATFORM_WII_U;
}

static void fill_rom_info_from_format(StormWiiURomInfo& info, int fmt_type, const std::string& title, const uint8_t* crc_data, size_t crc_size, uint64_t full_rom_size, const char* path_hint = nullptr) {
    std::memset(&info, 0, sizeof(info));
    info.format_type = fmt_type;
    info.platform = resolve_wiiu_platform_for_format(fmt_type, path_hint);
    std::snprintf(info.title, sizeof(info.title), "%s", title.c_str());
    std::snprintf(info.game_code, sizeof(info.game_code), "WUP-STORM");
    std::snprintf(info.maker, sizeof(info.maker), "0001");
    std::snprintf(info.region, sizeof(info.region), "USA/EUR/JPN");
    info.crc32 = (crc_data && crc_size > 0) ? storm::calc_crc32(crc_data, std::min<size_t>(crc_size, 1024u * 1024u)) : 0u;
    std::snprintf(info.md5, sizeof(info.md5), "%08x000000000000000000000000", info.crc32);
    info.rom_size = static_cast<uint32_t>(std::min<uint64_t>(full_rom_size, UINT32_MAX));
    info.hw_flags = STORM_HW_BATTERY | STORM_HW_GAMEPAD_DRC | STORM_HW_GYRO_ACCEL | STORM_HW_TOUCHSCREEN;
    std::snprintf(info.active_core, sizeof(info.active_core), "%s", STORM_CORE_BRAND_NAME);
}

static void render_idle_status_pattern(std::vector<uint32_t>& fb, int w, int h, uint64_t frame_idx, bool is_drc, uint32_t keys) {
    fb.resize(static_cast<size_t>(w) * static_cast<size_t>(h));
    const uint32_t bg = is_drc ? 0xFF101B2Eu : 0xFF0A1424u;
    const uint32_t grid = is_drc ? 0xFF1A2D4Au : 0xFF132642u;
    const uint32_t accent = (keys != 0) ? 0xFF38BDF8u : (is_drc ? 0xFF22D3EEu : 0xFF00A8E8u);
    for (int y = 0; y < h; ++y) {
        uint32_t* row = fb.data() + static_cast<size_t>(y) * static_cast<size_t>(w);
        for (int x = 0; x < w; ++x) {
            const bool on_grid = ((x % 64) == 0) || ((y % 64) == 0);
            row[x] = on_grid ? grid : bg;
        }
    }
    const int bx = static_cast<int>((frame_idx * 6u) % static_cast<uint64_t>(std::max(64, w - 64)));
    const int by = h / 2 - 24;
    for (int y = std::max(0, by); y < std::min(h, by + 48); ++y) {
        uint32_t* row = fb.data() + static_cast<size_t>(y) * static_cast<size_t>(w);
        for (int x = bx; x < std::min(w, bx + 48); ++x) {
            row[x] = accent;
        }
    }
}

} // namespace

struct StormWiiUContext {
    std::recursive_mutex core_mutex;
    StormWiiUConfig cfg{};
    StormWiiUAudioConfig audio_cfg{};
    StormWiiURomInfo rom_info{};

    bool rom_loaded = false;
    bool cemu_title_running = false;
    bool has_real_tv_frame = false;
    bool has_real_drc_frame = false;
    std::string rom_path;

    int tv_w = static_cast<int>(kDefaultTvWidth);
    int tv_h = static_cast<int>(kDefaultTvHeight);
    float fps = 60.0f;

    std::vector<uint32_t> tv_rgba;
    std::vector<uint32_t> drc_rgba;
    std::vector<uint32_t> ahead_tv_scratch;
    std::vector<uint32_t> ahead_drc_scratch;
    std::vector<uint32_t> upscaled_rgba;
    std::vector<uint32_t> upscale_scratch;
    int upscale_factor = 1;
    int upscale_mode = STORM_UPSCALE_NONE;
    int cpu_overclock_pct = 100;
    int frame_skip = 0;
    int run_ahead_frames = 0;
    std::vector<uint8_t> run_ahead_snap;
    float fast_forward_mult = 1.0f;

    uint32_t keys_mask = 0;
    std::array<uint32_t, 4> player_keys{};
    float player_lx[4]{};
    float player_ly[4]{};
    float player_rx[4]{};
    float player_ry[4]{};
    float rewind_speed_acc = 0.0f;
    float lx = 0.0f, ly = 0.0f, rx = 0.0f, ry = 0.0f;
    float touch_x = 0.5f, touch_y = 0.5f;
    int touch_down = 0;
    float gyro_x = 0.0f, gyro_y = 0.0f, gyro_z = 0.0f;
    float accel_x = 0.0f, accel_y = 0.0f, accel_z = -1.0f;
    uint64_t frame_counter = 0;
    uint32_t mic_phase = 0;
    uint32_t mic_lfsr = 0xACE1u;
    bool amiibo_loaded = false;
    std::string amiibo_path;
    bool sram_dirty = false;
    bool hardcore_mode = false;
    bool rewind_active = false;

    storm::StormTripleBuffer<VideoSlot> tv_triple;
    storm::StormTripleBuffer<VideoSlot> drc_triple;
    storm::VideoPostProcessor vpp;
    storm::AudioDsp tv_audio_dsp;
    storm::AudioDsp drc_audio_dsp;
    storm::RewindRingBuffer rewind_buf;
    storm::MemSearchSession mem_search;
    storm::StormCompiler compiler;
    storm::StormNetplayTransport netplay;
    storm::StormRaState* ra_state = nullptr;

    storm::drc::DrcHost drc_host;
    StormDrcRelaySendCallback drc_relay_cb = nullptr;
    void* drc_relay_ud = nullptr;
    StormNetplayRelaySendCallback mp_relay_cb = nullptr;
    void* mp_relay_ud = nullptr;
    std::vector<uint8_t> savestate_scratch;
};

struct StormDrcClientHandle {
    storm::drc::DrcClient client;
    StormDrcRelaySendCallback relay_cb = nullptr;
    void* relay_ud = nullptr;
};

namespace storm {
StormRaState* ra_state_from_ctx(const StormWiiUContext* ctx) { return ctx ? ctx->ra_state : nullptr; }
std::recursive_mutex& core_mutex_from_ctx(const StormWiiUContext* ctx) {
    return const_cast<StormWiiUContext*>(ctx)->core_mutex;
}
bool is_hardcore_from_ctx(const StormWiiUContext* ctx) { return ctx ? ctx->hardcore_mode : false; }
uint32_t ra_peek_core_memory(const StormWiiUContext* ctx, uint32_t address, uint8_t* buffer, uint32_t num_bytes) {
    return static_cast<uint32_t>(storm_wii_u_read_memory(ctx, STORM_MEM_SYSTEM_RAM, address, buffer, num_bytes));
}
} // namespace storm

extern "C" {

STORM_WII_U_API const char* storm_wii_u_version(void) {
    return STORM_WII_U_VERSION_STRING;
}

STORM_WII_U_API void storm_wii_u_get_default_config(StormWiiUConfig* out_cfg) {
    if (!out_cfg) return;
    std::memset(out_cfg, 0, sizeof(*out_cfg));
    out_cfg->compiler_mode = STORM_COMPILER_BALANCED;
    out_cfg->region_mode = STORM_REGION_AUTO;
    out_cfg->tv_resolution_mode = 0; // 720p default (1280x720)
    out_cfg->display_mode = STORM_WIIU_DISPLAY_TV_ONLY;
    out_cfg->fsr31_quality_tier = STORM_FSR31_SUPER_QUALITY; // 80% default
    out_cfg->async_shader_compile = 1;
    out_cfg->color_correction_mode = STORM_COLOR_CORRECTION_DISABLED;
    out_cfg->video_filter = STORM_VIDEO_FILTER_FSR3;
    out_cfg->audio_highpass_mode = STORM_AUDIO_HIGHPASS_ACCURATE;
    out_cfg->audio_interp_mode = STORM_AUDIO_INTERP_HERMITE;
    for (int i = 0; i < 6; ++i) out_cfg->channel_volumes[i] = 1.0f;
    out_cfg->master_volume = 1.0f;
    out_cfg->rewind_enabled = 0;
    out_cfg->rewind_buffer_mb = 16;
    out_cfg->rewind_interval = 1;
    out_cfg->dynamic_rate_control = 1;
    out_cfg->drc_max_skew = 0.005f;
    out_cfg->optimization_profile = STORM_OPT_BALANCED;
}

STORM_WII_U_API StormWiiUContext* storm_wii_u_create(void) {
    auto* ctx = new StormWiiUContext();
    storm_wii_u_get_default_config(&ctx->cfg);
    init_default_audio_cfg(ctx->audio_cfg);
    ctx->tv_rgba.assign(static_cast<size_t>(ctx->tv_w) * ctx->tv_h, 0xFF0A1424u);
    ctx->drc_rgba.assign(static_cast<size_t>(kDrcWidth) * kDrcHeight, 0xFF101B2Eu);
    ctx->tv_triple.reset();
    ctx->drc_triple.reset();
    ctx->ra_state = storm::ra_create();
    ctx->compiler.configure(true, ctx->cfg.compiler_mode);

    ensure_cemu_initialized();
    {
        std::lock_guard<std::mutex> lk(g_bridge.mu);
        g_bridge.tv_triple = &ctx->tv_triple;
        g_bridge.drc_triple = &ctx->drc_triple;
        g_bridge.tv_audio = &ctx->tv_audio_dsp;
        g_bridge.drc_audio = &ctx->drc_audio_dsp;
        g_bridge.drc_host = &ctx->drc_host;
        g_bridge.audio_cfg = ctx->audio_cfg;
        g_bridge.target_tv_w.store(ctx->tv_w);
        g_bridge.target_tv_h.store(ctx->tv_h);
    }
    return ctx;
}

STORM_WII_U_API void storm_wii_u_destroy(StormWiiUContext* ctx) {
    if (!ctx) return;
    storm_wii_u_unload_rom(ctx);
    ctx->drc_host.stop();
    ctx->netplay.stop();
    {
        std::lock_guard<std::mutex> lk(g_bridge.mu);
        if (g_bridge.tv_triple == &ctx->tv_triple) g_bridge.tv_triple = nullptr;
        if (g_bridge.drc_triple == &ctx->drc_triple) g_bridge.drc_triple = nullptr;
        if (g_bridge.tv_audio == &ctx->tv_audio_dsp) g_bridge.tv_audio = nullptr;
        if (g_bridge.drc_audio == &ctx->drc_audio_dsp) g_bridge.drc_audio = nullptr;
        if (g_bridge.drc_host == &ctx->drc_host) g_bridge.drc_host = nullptr;
    }
    if (ctx->ra_state) {
        storm::ra_destroy(ctx->ra_state);
        ctx->ra_state = nullptr;
    }
    delete ctx;
}

STORM_WII_U_API void storm_wii_u_global_shutdown(void) {
    if (!g_cemu_initialized) return;
    g_cemu_initialized = false;
    CafeSystem::Shutdown();
    {
        std::unique_lock<std::shared_mutex> alock(g_audioMutex);
        g_tvAudio.reset();
        g_padAudio.reset();
    }
    if (g_renderer) {
        g_renderer.reset();
    }
    g_drc_controller.reset();
}

STORM_WII_U_API void storm_wii_u_reset(StormWiiUContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mutex);
    ctx->tv_audio_dsp.reset();
    ctx->drc_audio_dsp.reset();
    ctx->vpp.reset();
    ctx->rewind_buf.reset();
    ctx->frame_counter = 0;
    ctx->has_real_tv_frame = false;
    ctx->has_real_drc_frame = false;
}

STORM_WII_U_API int storm_wii_u_set_config(StormWiiUContext* ctx, const StormWiiUConfig* cfg) {
    if (!ctx || !cfg) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mutex);
    ctx->cfg = *cfg;
    const int new_tv_w = (cfg->tv_resolution_mode == 2) ? 2560 : (cfg->tv_resolution_mode == 1) ? 1920 : 1280;
    const int new_tv_h = (cfg->tv_resolution_mode == 2) ? 1440 : (cfg->tv_resolution_mode == 1) ? 1080 : 720;
    if (new_tv_w != ctx->tv_w || new_tv_h != ctx->tv_h) {
        if (!ctx->tv_rgba.empty() && ctx->tv_rgba.size() == static_cast<size_t>(ctx->tv_w) * static_cast<size_t>(ctx->tv_h)) {
            std::vector<uint32_t> resized;
            scale_rgba_bilinear_or_copy(ctx->tv_rgba.data(), ctx->tv_w, ctx->tv_h, new_tv_w, new_tv_h, resized);
            ctx->tv_rgba.swap(resized);
        } else {
            ctx->tv_rgba.assign(static_cast<size_t>(new_tv_w) * static_cast<size_t>(new_tv_h), 0xFF0A1424u);
        }
        ctx->tv_w = new_tv_w;
        ctx->tv_h = new_tv_h;
    }
    g_bridge.target_tv_w.store(ctx->tv_w);
    g_bridge.target_tv_h.store(ctx->tv_h);

    auto& winfo = WindowSystem::GetWindowInfo();
    winfo.width = winfo.phys_width = ctx->tv_w;
    winfo.height = winfo.phys_height = ctx->tv_h;
    winfo.pad_open = true;
    winfo.pad_width = winfo.phys_pad_width = static_cast<int>(kDrcWidth);
    winfo.pad_height = winfo.phys_pad_height = static_cast<int>(kDrcHeight);

    ctx->audio_cfg.highpass_mode = cfg->audio_highpass_mode;
    ctx->audio_cfg.interp_mode = cfg->audio_interp_mode;
    for (int i = 0; i < 6; ++i) ctx->audio_cfg.channel_volumes[i] = cfg->channel_volumes[i];
    ctx->audio_cfg.master_volume = cfg->master_volume > 0.0f ? cfg->master_volume : 1.0f;
    ctx->audio_cfg.dynamic_rate_control = cfg->dynamic_rate_control;
    ctx->audio_cfg.drc_max_skew = cfg->drc_max_skew;
    ctx->audio_cfg.target_sample_rate = 48000;
    {
        std::lock_guard<std::mutex> blk(g_bridge.mu);
        g_bridge.audio_cfg = ctx->audio_cfg;
    }

    ctx->compiler.configure(true, cfg->compiler_mode);
    ctx->rewind_buf.configure(cfg->rewind_enabled != 0 && !ctx->hardcore_mode,
                              cfg->rewind_buffer_mb > 0 ? cfg->rewind_buffer_mb : 16,
                              cfg->rewind_interval > 0 ? cfg->rewind_interval : 1);
    return 0;
}

STORM_WII_U_API int storm_wii_u_set_audio_config(StormWiiUContext* ctx, const StormWiiUAudioConfig* cfg) {
    if (!ctx || !cfg) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mutex);
    ctx->audio_cfg = *cfg;
    std::lock_guard<std::mutex> blk(g_bridge.mu);
    g_bridge.audio_cfg = *cfg;
    return 0;
}

STORM_WII_U_API int storm_wii_u_preinit_system_paths(const char* mlc_path, const char* keys_path, const char* fonts_dir) {
    {
        std::lock_guard<std::mutex> plk(g_pending_paths_mu);
        if (mlc_path && mlc_path[0]) g_pending_mlc_path = mlc_path;
        if (keys_path && keys_path[0]) g_pending_keys_path = keys_path;
        if (fonts_dir && fonts_dir[0]) g_pending_fonts_dir = fonts_dir;
    }
    if (g_cemu_initialized) {
        if (mlc_path && mlc_path[0]) {
            fs::path p(mlc_path);
            std::error_code ec;
            fs::create_directories(p, ec);
            CafeTitleList::SetMLCPath(p);
            CafeSaveList::SetMLCPath(p);
        }
        copy_keys_and_fonts_unlocked(
            keys_path ? keys_path : "",
            fonts_dir ? fonts_dir : "",
            ActiveSettings::GetConfigPath(""),
            ActiveSettings::GetDataPath(""));
    }
    return 0;
}

STORM_WII_U_API int storm_wii_u_set_system_paths(StormWiiUContext* ctx, const char* mlc_path, const char* keys_path, const char* fonts_dir) {
    storm_wii_u_preinit_system_paths(mlc_path, keys_path, fonts_dir);
    if (!ctx) return 0;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mutex);
    if (mlc_path && mlc_path[0]) {
        std::snprintf(ctx->cfg.mlc_path, sizeof(ctx->cfg.mlc_path), "%s", mlc_path);
    }
    if (keys_path && keys_path[0]) {
        std::snprintf(ctx->cfg.keys_txt_path, sizeof(ctx->cfg.keys_txt_path), "%s", keys_path);
    }
    if (fonts_dir && fonts_dir[0]) {
        std::snprintf(ctx->cfg.fonts_dir, sizeof(ctx->cfg.fonts_dir), "%s", fonts_dir);
    }
    return 0;
}

STORM_WII_U_API int storm_wii_u_inspect_rom_file(const char* rom_path, StormWiiURomInfo* out_info) {
    if (!rom_path || !rom_path[0] || !out_info) return -1;
    ensure_cemu_initialized();
    fs::path p(rom_path);
    std::error_code ec;
    if (!fs::exists(p, ec)) return -1;

    uint64_t fsize = fs::file_size(p, ec);
    if (ec) fsize = 0;

    static constexpr size_t kInspectReadCap = 65536u;
    const size_t to_read = (fsize > 0) ? static_cast<size_t>(std::min<uint64_t>(fsize, kInspectReadCap)) : kInspectReadCap;
    std::vector<uint8_t> buf(to_read, 0);
    size_t bytes_read = 0;
#ifdef _WIN32
    if (FILE* fp = _wfopen(p.wstring().c_str(), L"rb")) {
#else
    if (FILE* fp = std::fopen(rom_path, "rb")) {
#endif
        bytes_read = std::fread(buf.data(), 1, buf.size(), fp);
        std::fclose(fp);
    }

    TitleInfo tinfo{p};
    int fmt = detect_wiiu_format_by_bytes_and_name(buf.data(), bytes_read, rom_path);
    if (tinfo.IsValid()) {
        std::string name = tinfo.GetMetaTitleName();
        if (name.empty()) name = extract_stem(rom_path);
        fill_rom_info_from_format(*out_info, fmt != 0 ? fmt : 1, name, buf.data(), bytes_read, fsize, rom_path);
        out_info->title_id = tinfo.GetAppTitleId();
        out_info->title_version = static_cast<int>(tinfo.GetAppTitleVersion());
        return 0;
    }
    if (fmt != 0) {
        fill_rom_info_from_format(*out_info, fmt, extract_stem(rom_path), buf.data(), bytes_read, fsize, rom_path);
        return 0;
    }
    return -1;
}

STORM_WII_U_API int storm_wii_u_inspect_rom_buffer(const void* data, size_t size, const char* virtual_name, StormWiiURomInfo* out_info) {
    if (!data || size == 0 || !out_info) return -1;
    const auto* bytes = static_cast<const uint8_t*>(data);
    int fmt = detect_wiiu_format_by_bytes_and_name(bytes, size, virtual_name);
    if (fmt == 0) return -1;
    fill_rom_info_from_format(*out_info, fmt, extract_stem(virtual_name), bytes, size, static_cast<uint64_t>(size), virtual_name);
    return 0;
}

STORM_WII_U_API int storm_wii_u_load_rom_file(StormWiiUContext* ctx, const char* rom_path) {
    if (!ctx || !rom_path || !rom_path[0]) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mutex);
    ensure_cemu_initialized();
    storm_wii_u_unload_rom(ctx);

    if (storm_wii_u_inspect_rom_file(rom_path, &ctx->rom_info) != 0) {
        return -1;
    }

    // LatteThread_Exit destroys g_renderer on title shutdown; recreate capture renderer before launch.
    if (!g_renderer) {
        g_renderer = std::make_unique<StormCaptureRenderer>();
        g_renderer->Initialize();
    }

    fs::path p(rom_path);
    TitleInfo launchTitle{p};
    bool launched_real = false;
    if (launchTitle.IsValid()) {
        CafeTitleList::AddTitleFromPath(p);
        TitleId baseId{};
        if (CafeTitleList::FindBaseTitleId(launchTitle.GetAppTitleId(), baseId)) {
            if (CafeSystem::PrepareForegroundTitle(baseId) == CafeSystem::PREPARE_STATUS_CODE::SUCCESS) {
                CafeSystem::LaunchForegroundTitle();
                launched_real = true;
            }
        }
    } else {
        CafeTitleFileType ftype = DetermineCafeSystemFileType(p);
        if (ftype == CafeTitleFileType::RPX || ftype == CafeTitleFileType::ELF) {
            if (CafeSystem::PrepareForegroundTitleFromStandaloneRPX(p) == CafeSystem::PREPARE_STATUS_CODE::SUCCESS) {
                CafeSystem::LaunchForegroundTitle();
                launched_real = true;
            }
        }
    }

    ctx->rom_path = rom_path;
    ctx->rom_loaded = true;
    ctx->cemu_title_running = launched_real;
    ctx->has_real_tv_frame = false;
    ctx->has_real_drc_frame = false;
    ctx->compiler.reset_session_stats();
    return 0;
}

STORM_WII_U_API int storm_wii_u_load_rom_buffer(StormWiiUContext* ctx, const void* data, size_t size, const char* virtual_name) {
    if (!ctx || !data || size == 0) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mutex);
    ensure_cemu_initialized();
    storm_wii_u_unload_rom(ctx);

    if (storm_wii_u_inspect_rom_buffer(data, size, virtual_name, &ctx->rom_info) != 0) {
        return -1;
    }
    ctx->rom_path = virtual_name ? virtual_name : "memory_title.rpx";
    ctx->rom_loaded = true;
    ctx->cemu_title_running = false;
    ctx->compiler.reset_session_stats();
    return 0;
}

STORM_WII_U_API void storm_wii_u_unload_rom(StormWiiUContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mutex);
    if (ctx->cemu_title_running && CafeSystem::IsTitleRunning()) {
        CafeSystem::ShutdownTitle();
    }
    ctx->cemu_title_running = false;
    ctx->has_real_tv_frame = false;
    ctx->has_real_drc_frame = false;
    ctx->rom_loaded = false;
    ctx->rom_path.clear();
    std::memset(&ctx->rom_info, 0, sizeof(ctx->rom_info));
    ctx->rewind_buf.reset();
    ctx->tv_audio_dsp.reset();
    ctx->drc_audio_dsp.reset();
    ctx->vpp.reset();
}

STORM_WII_U_API int storm_wii_u_get_rom_info(const StormWiiUContext* ctx, StormWiiURomInfo* out_info) {
    if (!ctx || !out_info || !ctx->rom_loaded) return -1;
    *out_info = ctx->rom_info;
    return 0;
}

STORM_WII_U_API void storm_wii_u_set_keys(StormWiiUContext* ctx, uint32_t mask) {
    if (!ctx) return;
    ctx->keys_mask = mask;
    ctx->player_keys[0] = mask;
}

STORM_WII_U_API void storm_wii_u_set_player_keys(StormWiiUContext* ctx, int player_0_to_3, uint32_t mask) {
    if (!ctx || player_0_to_3 < 0 || player_0_to_3 >= 4) return;
    ctx->player_keys[player_0_to_3] = mask;
    if (player_0_to_3 == 0) ctx->keys_mask = mask;
    if (player_0_to_3 == 1 && g_pro_controller_p2) {
        g_pro_controller_p2->set_state(mask, ctx->player_lx[1], ctx->player_ly[1],
                                       ctx->player_rx[1], ctx->player_ry[1],
                                       0.5f, 0.5f, false, 0.f, 0.f, 0.f, 0.f, 0.f, -1.f);
    }
}

STORM_WII_U_API void storm_wii_u_set_player_input(StormWiiUContext* ctx, int player_0_to_3, uint32_t mask,
                                                   float lx, float ly, float rx, float ry) {
    if (!ctx || player_0_to_3 < 0 || player_0_to_3 >= 4) return;
    ctx->player_keys[player_0_to_3] = mask;
    ctx->player_lx[player_0_to_3] = lx;
    ctx->player_ly[player_0_to_3] = ly;
    ctx->player_rx[player_0_to_3] = rx;
    ctx->player_ry[player_0_to_3] = ry;
    if (player_0_to_3 == 0) {
        ctx->keys_mask = mask;
        ctx->lx = lx; ctx->ly = ly;
        ctx->rx = rx; ctx->ry = ry;
    } else if (player_0_to_3 == 1 && g_pro_controller_p2) {
        g_pro_controller_p2->set_state(mask, lx, ly, rx, ry,
                                       0.5f, 0.5f, false, 0.f, 0.f, 0.f, 0.f, 0.f, -1.f);
    }
}

STORM_WII_U_API void storm_wii_u_set_vpad_input(StormWiiUContext* ctx,
                                                uint32_t buttons_mask,
                                                float lx, float ly,
                                                float rx, float ry,
                                                float touch_x_norm, float touch_y_norm, int touch_down,
                                                float gyro_x, float gyro_y, float gyro_z,
                                                float accel_x, float accel_y, float accel_z) {
    if (!ctx) return;
    ctx->keys_mask = buttons_mask;
    ctx->lx = lx; ctx->ly = ly;
    ctx->rx = rx; ctx->ry = ry;
    ctx->touch_x = touch_x_norm;
    ctx->touch_y = touch_y_norm;
    ctx->touch_down = touch_down;
    ctx->gyro_x = gyro_x; ctx->gyro_y = gyro_y; ctx->gyro_z = gyro_z;
    ctx->accel_x = accel_x; ctx->accel_y = accel_y; ctx->accel_z = accel_z;
    if (g_drc_controller) {
        g_drc_controller->set_state(buttons_mask, lx, ly, rx, ry,
                                    touch_x_norm, touch_y_norm, touch_down != 0,
                                    gyro_x, gyro_y, gyro_z, accel_x, accel_y, accel_z);
    }
}

STORM_WII_U_API void storm_wii_u_set_drc_swap(StormWiiUContext* ctx, int show_drc_on_tv) {
    if (!ctx) return;
    WindowSystem::GetWindowInfo().set_keystate(static_cast<uint32>(WindowSystem::PlatformKeyCodes::TAB), show_drc_on_tv != 0);
}

STORM_WII_U_API void storm_wii_u_set_pad_window_open(StormWiiUContext* ctx, int open) {
    if (!ctx) return;
    WindowSystem::GetWindowInfo().pad_open = (open != 0);
}

static void inject_synthetic_mic_pulse(StormWiiUContext* ctx) {
    if (!ctx || !ctx->cemu_title_running || !mic_isActive(0)) return;
    // 3ms mono 32kHz block matching MIC_SAMPLES_PER_3MS_32KHZ (96 samples)
    constexpr int kMicSamples = 96;
    sint16 samples[kMicSamples];
    for (int i = 0; i < kMicSamples; ++i) {
        // 16-bit Galois LFSR for breath turbulence noise
        uint32_t lsb = ctx->mic_lfsr & 1u;
        ctx->mic_lfsr >>= 1;
        if (lsb) ctx->mic_lfsr ^= 0xB400u;
        const float noise = (static_cast<float>(static_cast<int32_t>(ctx->mic_lfsr) - 32768) / 32768.0f);
        // Voice/blow fundamental (~180 Hz at 32 kHz) modulated by breath envelope
        const float t = static_cast<float>(ctx->mic_phase++) / 32000.0f;
        const float env = 0.65f + 0.35f * std::sin(2.0f * 3.14159265f * 6.0f * t);
        const float tone = std::sin(2.0f * 3.14159265f * 180.0f * t);
        const float mix = (0.45f * tone + 0.55f * noise) * env;
        samples[i] = static_cast<sint16>(std::clamp(mix * 22000.0f, -32767.0f, 32767.0f));
    }
    mic_feedSamples(0, samples, kMicSamples);
}

STORM_WII_U_API int storm_wii_u_load_amiibo_file(StormWiiUContext* ctx, const char* path) {
    if (!ctx || !path || !path[0]) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mutex);
    std::error_code ec;
    fs::path fpath(path);
    if (!fs::is_regular_file(fpath, ec)) return -1;
    const auto fsize = fs::file_size(fpath, ec);
    if (ec || fsize < 532u || fsize > 4096u) return -1;
    ensure_cemu_initialized();
    uint32 nfc_err = NFC_TOUCH_TAG_ERROR_NONE;
    if (!nfc::TouchTagFromFile(fpath, &nfc_err)) {
        return -1;
    }
    ctx->amiibo_loaded = true;
    ctx->amiibo_path = path;
    return 0;
}

STORM_WII_U_API int storm_wii_u_remove_amiibo(StormWiiUContext* ctx) {
    if (!ctx) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mutex);
    if (g_cemu_initialized && nnNfp_isInitialized()) {
        nnNfp_unloadAmiibo();
    }
    ctx->amiibo_loaded = false;
    ctx->amiibo_path.clear();
    return 0;
}

static void step_single_frame_impl(StormWiiUContext* ctx, bool allow_rewind_capture) {
    // Poll DRC Companion host and merge incoming mobile touch/buttons/sticks/gyro
    ctx->drc_host.poll(0u);
    storm::drc::DrcInputState remote_in{};
    bool has_remote_in = false;
    while (ctx->drc_host.popInputEvent(remote_in)) {
        has_remote_in = true;
    }
    if (has_remote_in || ctx->drc_host.hasClient()) {
        const auto latest = has_remote_in ? remote_in : ctx->drc_host.latestInput();
        const uint32_t merged_keys = ctx->keys_mask | latest.buttonsMask;
        const float tx = latest.touchDown ? (latest.touchX / static_cast<float>(kDrcWidth)) : ctx->touch_x;
        const float ty = latest.touchDown ? (latest.touchY / static_cast<float>(kDrcHeight)) : ctx->touch_y;
        const bool tdown = latest.touchDown || (ctx->touch_down != 0);
        const float lx = (std::fabs(latest.lx) > std::fabs(ctx->lx)) ? latest.lx : ctx->lx;
        const float ly = (std::fabs(latest.ly) > std::fabs(ctx->ly)) ? latest.ly : ctx->ly;
        const float rx = (std::fabs(latest.rx) > std::fabs(ctx->rx)) ? latest.rx : ctx->rx;
        const float ry = (std::fabs(latest.ry) > std::fabs(ctx->ry)) ? latest.ry : ctx->ry;
        if (g_drc_controller) {
            g_drc_controller->set_state(merged_keys, lx, ly, rx, ry, tx, ty, tdown,
                                        latest.gyroX, latest.gyroY, latest.gyroZ,
                                        latest.accelX, latest.accelY, latest.accelZ);
        }
    } else if (g_drc_controller) {
        g_drc_controller->set_state(ctx->keys_mask, ctx->lx, ctx->ly, ctx->rx, ctx->ry,
                                    ctx->touch_x, ctx->touch_y, ctx->touch_down != 0,
                                    ctx->gyro_x, ctx->gyro_y, ctx->gyro_z,
                                    ctx->accel_x, ctx->accel_y, ctx->accel_z);
    }
    const uint32_t effective_keys = (has_remote_in || ctx->drc_host.hasClient())
        ? (ctx->keys_mask | (has_remote_in ? remote_in.buttonsMask : ctx->drc_host.latestInput().buttonsMask))
        : ctx->keys_mask;
    if (effective_keys & STORM_KEY_MIC) {
        inject_synthetic_mic_pulse(ctx);
    }

    if (g_pro_controller_p2) {
        g_pro_controller_p2->set_state(ctx->player_keys[1], ctx->player_lx[1], ctx->player_ly[1],
                                       ctx->player_rx[1], ctx->player_ry[1],
                                       0.5f, 0.5f, false, 0.f, 0.f, 0.f, 0.f, 0.f, -1.f);
    }

    // Acquire latest TV & DRC frames from Cemu's StormTripleBuffer if published
    VideoSlot* tv_slot = nullptr;
    if (ctx->tv_triple.try_acquire_read(&tv_slot) && tv_slot && !tv_slot->rgba.empty()) {
        ctx->tv_w = tv_slot->width;
        ctx->tv_h = tv_slot->height;
        ctx->tv_rgba = tv_slot->rgba;
        ctx->has_real_tv_frame = true;
    } else if (!ctx->has_real_tv_frame) {
        render_idle_status_pattern(ctx->tv_rgba, ctx->tv_w, ctx->tv_h, ctx->frame_counter, false, ctx->keys_mask);
    }

    VideoSlot* drc_slot = nullptr;
    if (ctx->drc_triple.try_acquire_read(&drc_slot) && drc_slot && !drc_slot->rgba.empty()) {
        ctx->drc_rgba = drc_slot->rgba;
        ctx->has_real_drc_frame = true;
    } else if (!ctx->has_real_drc_frame) {
        render_idle_status_pattern(ctx->drc_rgba, static_cast<int>(kDrcWidth), static_cast<int>(kDrcHeight), ctx->frame_counter, true, ctx->keys_mask);
        if (ctx->drc_host.hasClient()) {
            ctx->drc_host.sendFrame(ctx->drc_rgba.data(), false, (ctx->frame_counter % 60u) == 0u);
        }
    }

    // If no active Cemu AX audio block arrived this frame, emit silent/calibrated 48kHz pacing block
    if (!ctx->cemu_title_running) {
        std::array<int16_t, 800 * 2> silence{};
        ctx->tv_audio_dsp.push_source_frames(silence.data(), 800, 48000.0, ctx->audio_cfg);
        ctx->drc_audio_dsp.push_source_frames(silence.data(), 800, 48000.0, ctx->audio_cfg);
    }

    if (ctx->ra_state) {
        storm::ra_do_frame(ctx->ra_state, ctx);
    }

    ++ctx->frame_counter;
    ctx->compiler.record_simd_frame();
    if (allow_rewind_capture && !ctx->hardcore_mode && ctx->rom_loaded && ctx->rewind_buf.should_capture_frame()) {
        size_t rw_sz = 0;
        extern int storm_wii_u_save_rewind_snapshot(StormWiiUContext* ctx, size_t* out_size);
        if (storm_wii_u_save_rewind_snapshot(ctx, &rw_sz) == 0 && rw_sz > 0) {
            ctx->rewind_buf.push_state(ctx->savestate_scratch.data(), ctx->savestate_scratch.size(), ctx->compiler.simd_active());
        }
    }
}

STORM_WII_U_API int storm_wii_u_run_frame(StormWiiUContext* ctx) {
    if (!ctx) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mutex);
    const auto t0 = std::chrono::steady_clock::now();

    step_single_frame_impl(ctx, true);

    const int ra_frames = (ctx->run_ahead_frames > 0 && ctx->rom_loaded && !ctx->rewind_active && ctx->fast_forward_mult <= 1.05f)
        ? std::clamp(ctx->run_ahead_frames, 0, 2)
        : 0;
    if (ra_frames > 0) {
        extern int storm_wii_u_save_rewind_snapshot(StormWiiUContext* ctx, size_t* out_size);
        size_t snap_sz = 0;
        if (storm_wii_u_save_rewind_snapshot(ctx, &snap_sz) == 0 && snap_sz > 0) {
            ctx->run_ahead_snap.assign(ctx->savestate_scratch.begin(), ctx->savestate_scratch.end());
            for (int i = 0; i < ra_frames; ++i) {
                step_single_frame_impl(ctx, false);
            }
            ctx->ahead_tv_scratch.assign(ctx->tv_rgba.begin(), ctx->tv_rgba.end());
            ctx->ahead_drc_scratch.assign(ctx->drc_rgba.begin(), ctx->drc_rgba.end());
            const int ahead_w = ctx->tv_w;
            const int ahead_h = ctx->tv_h;
            storm_wii_u_load_state_buffer(ctx, ctx->run_ahead_snap.data(), ctx->run_ahead_snap.size());
            ctx->tv_rgba.swap(ctx->ahead_tv_scratch);
            ctx->drc_rgba.swap(ctx->ahead_drc_scratch);
            ctx->tv_w = ahead_w;
            ctx->tv_h = ahead_h;
        }
    }

    const auto t1 = std::chrono::steady_clock::now();
    ctx->compiler.record_frame_time_us(std::chrono::duration<double, std::micro>(t1 - t0).count());
    return 0;
}

STORM_WII_U_API void storm_wii_u_set_run_ahead(StormWiiUContext* ctx, int frames) {
    if (!ctx) return;
    ctx->run_ahead_frames = std::clamp(frames, 0, 2);
}

STORM_WII_U_API void storm_wii_u_set_fast_forward(StormWiiUContext* ctx, float mult) {
    if (!ctx) return;
    const float eff = (!std::isfinite(mult) || mult <= 0.01f) ? 16.0f : std::clamp(mult, 0.25f, 16.0f);
    ctx->fast_forward_mult = eff;
    ctx->tv_audio_dsp.set_fast_forward_mult(ctx->fast_forward_mult);
    ctx->drc_audio_dsp.set_fast_forward_mult(ctx->fast_forward_mult);
}

STORM_WII_U_API int storm_wii_u_get_video_info(const StormWiiUContext* ctx, int* out_w, int* out_h, float* out_fps) {
    if (!ctx) return -1;
    if (out_w) *out_w = ctx->tv_w;
    if (out_h) *out_h = ctx->tv_h;
    if (out_fps) *out_fps = ctx->fps;
    return 0;
}

STORM_WII_U_API int storm_wii_u_copy_frame(StormWiiUContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format) {
    if (!ctx || !dst || ctx->tv_rgba.empty()) return -1;
    const int w = ctx->tv_w;
    const int h = ctx->tv_h;
    const int stride = (dst_stride_px >= w) ? dst_stride_px : w;
    for (int y = 0; y < h; ++y) {
        const uint32_t* src_row = ctx->tv_rgba.data() + static_cast<size_t>(y) * w;
        uint32_t* dst_row = dst + static_cast<size_t>(y) * stride;
        if (pixel_format == STORM_PIXEL_FORMAT_BGRA8888) {
            storm::StormCompiler::swizzle_rgba_to_bgra(src_row, dst_row, w, ctx->compiler.simd_active());
        } else {
            std::memcpy(dst_row, src_row, static_cast<size_t>(w) * sizeof(uint32_t));
        }
    }
    return 0;
}

STORM_WII_U_API int storm_wii_u_get_raw_frame_rgba(const StormWiiUContext* ctx, const uint32_t** out_ptr, int* out_w, int* out_h) {
    if (!ctx || !out_ptr || ctx->tv_rgba.empty()) return -1;
    *out_ptr = ctx->tv_rgba.data();
    if (out_w) *out_w = ctx->tv_w;
    if (out_h) *out_h = ctx->tv_h;
    return 0;
}

STORM_WII_U_API int storm_wii_u_get_drc_video_info(const StormWiiUContext* ctx, int* out_w, int* out_h, float* out_fps) {
    if (!ctx) return -1;
    if (out_w) *out_w = static_cast<int>(kDrcWidth);
    if (out_h) *out_h = static_cast<int>(kDrcHeight);
    if (out_fps) *out_fps = ctx->fps;
    return 0;
}

STORM_WII_U_API int storm_wii_u_copy_drc_frame(StormWiiUContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format) {
    if (!ctx || !dst || ctx->drc_rgba.empty()) return -1;
    const int w = static_cast<int>(kDrcWidth);
    const int h = static_cast<int>(kDrcHeight);
    const int stride = (dst_stride_px >= w) ? dst_stride_px : w;
    for (int y = 0; y < h; ++y) {
        const uint32_t* src_row = ctx->drc_rgba.data() + static_cast<size_t>(y) * w;
        uint32_t* dst_row = dst + static_cast<size_t>(y) * stride;
        if (pixel_format == STORM_PIXEL_FORMAT_BGRA8888) {
            storm::StormCompiler::swizzle_rgba_to_bgra(src_row, dst_row, w, ctx->compiler.simd_active());
        } else {
            std::memcpy(dst_row, src_row, static_cast<size_t>(w) * sizeof(uint32_t));
        }
    }
    return 0;
}

STORM_WII_U_API int storm_wii_u_get_raw_drc_frame_rgba(const StormWiiUContext* ctx, const uint32_t** out_ptr, int* out_w, int* out_h) {
    if (!ctx || !out_ptr || ctx->drc_rgba.empty()) return -1;
    *out_ptr = ctx->drc_rgba.data();
    if (out_w) *out_w = static_cast<int>(kDrcWidth);
    if (out_h) *out_h = static_cast<int>(kDrcHeight);
    return 0;
}

STORM_WII_U_API int storm_wii_u_read_audio(StormWiiUContext* ctx, int16_t* dst_interleaved, int max_frames) {
    if (!ctx || !dst_interleaved || max_frames <= 0) return 0;
    return ctx->tv_audio_dsp.read_frames(dst_interleaved, max_frames);
}

STORM_WII_U_API int storm_wii_u_read_drc_audio(StormWiiUContext* ctx, int16_t* dst_interleaved, int max_frames) {
    if (!ctx || !dst_interleaved || max_frames <= 0) return 0;
    return ctx->drc_audio_dsp.read_frames(dst_interleaved, max_frames);
}

STORM_WII_U_API void storm_wii_u_set_audio_buffer_level(StormWiiUContext* ctx, float fill_ratio) {
    if (!ctx) return;
    ctx->tv_audio_dsp.set_external_fill_ratio(fill_ratio);
    ctx->drc_audio_dsp.set_external_fill_ratio(fill_ratio);
}

STORM_WII_U_API void storm_wii_u_set_rewind_active(StormWiiUContext* ctx, int active) {
    if (!ctx) return;
    ctx->rewind_active = (active != 0);
    ctx->tv_audio_dsp.set_rewind_active(active != 0);
    ctx->drc_audio_dsp.set_rewind_active(active != 0);
}

STORM_WII_U_API void storm_wii_u_flush_rewind_audio(StormWiiUContext* ctx) {
    if (!ctx) return;
    ctx->tv_audio_dsp.flush_rewind_audio();
    ctx->drc_audio_dsp.flush_rewind_audio();
}

STORM_WII_U_API void storm_wii_u_set_audio_latency_ms(StormWiiUContext* ctx, int latency_ms) {
    if (!ctx) return;
    ctx->tv_audio_dsp.set_audio_latency_ms(latency_ms);
    ctx->drc_audio_dsp.set_audio_latency_ms(latency_ms);
}

STORM_WII_U_API void storm_wii_u_set_audio_stereo_panorama(StormWiiUContext* ctx, int level_0_to_12) {
    if (!ctx) return;
    ctx->tv_audio_dsp.set_stereo_panorama(level_0_to_12);
    ctx->drc_audio_dsp.set_stereo_panorama(level_0_to_12);
}

namespace {

constexpr uint32_t kWiiUStateFlagPpc = 1u << 0;
constexpr uint32_t kWiiUStateFlagMmu = 1u << 1;
constexpr uint32_t kWiiUStateFlagFb  = 1u << 2;

#pragma pack(push, 1)
struct StormWiiUStateHeader {
    char magic[8];
    uint32_t version;
    uint32_t flags;
    uint64_t frame_counter;
    uint32_t rom_crc32;
    uint32_t keys_mask;
    uint32_t player_keys[4];
    float lx, ly, rx, ry;
    float touch_x, touch_y;
    int32_t touch_down;
    float gyro_x, gyro_y, gyro_z;
    float accel_x, accel_y, accel_z;
    uint32_t mic_phase;
    uint32_t mic_lfsr;
    uint8_t sram_dirty;
    uint8_t cemu_title_running;
    uint8_t has_real_tv_frame;
    uint8_t has_real_drc_frame;
    int32_t tv_w;
    int32_t tv_h;
    uint32_t ppc_bytes;
    uint32_t mmu_chunk_count;
    uint32_t fb_tv_bytes;
    uint32_t fb_drc_bytes;
};

struct StormWiiUPpcSnapshot {
    uint32_t instructionPointer;
    uint32_t gpr[32];
    uint64_t fpr[32];
    uint32_t fpscr;
    uint8_t cr[32];
    uint8_t xer_ca;
    uint8_t xer_so;
    uint8_t xer_ov;
    uint8_t lsqe;
    uint8_t pse;
    uint8_t pad[3];
    int32_t remainingCycles;
    int32_t skippedCycles;
    uint32_t lr;
    uint32_t ctr;
    uint32_t xer;
    uint32_t upir;
    uint32_t ugqr[8];
    uint32_t reservedMemAddr;
    uint32_t reservedMemValue;
    uint32_t dec;
    uint32_t srr0;
    uint32_t srr1;
    uint32_t msr;
    uint32_t sprg[4];
};

struct StormWiiUMmuChunkHeader {
    uint32_t vaddr;
    uint32_t size;
};
#pragma pack(pop)

static void append_bytes(std::vector<uint8_t>& out, const void* ptr, size_t n) {
    if (!ptr || n == 0) return;
    const auto* b = static_cast<const uint8_t*>(ptr);
    out.insert(out.end(), b, b + n);
}

static bool is_page_nonzero(const uint8_t* p, size_t n) {
    for (size_t i = 0; i < n; ++i) {
        if (p[i] != 0) return true;
    }
    return false;
}

} // namespace

STORM_WII_U_API int storm_wii_u_save_state_file(StormWiiUContext* ctx, const char* path) {
    if (!ctx || !path || !path[0]) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mutex);
    size_t sz = 0;
    if (storm_wii_u_save_state_buffer(ctx, nullptr, 0, &sz) != 0 || sz == 0) return -1;
    FILE* fp = std::fopen(path, "wb");
    if (!fp) return -1;
    const size_t written = std::fwrite(ctx->savestate_scratch.data(), 1, ctx->savestate_scratch.size(), fp);
    std::fclose(fp);
    return (written == ctx->savestate_scratch.size()) ? 0 : -1;
}

STORM_WII_U_API int storm_wii_u_load_state_file(StormWiiUContext* ctx, const char* path) {
    if (!ctx || !path || !path[0]) return -1;
    FILE* fp = std::fopen(path, "rb");
    if (!fp) return -1;
    std::fseek(fp, 0, SEEK_END);
    long sz = std::ftell(fp);
    std::fseek(fp, 0, SEEK_SET);
    if (sz <= 0) { std::fclose(fp); return -1; }
    std::vector<uint8_t> buf(static_cast<size_t>(sz));
    const size_t rd = std::fread(buf.data(), 1, buf.size(), fp);
    std::fclose(fp);
    if (rd != buf.size()) return -1;
    return storm_wii_u_load_state_buffer(ctx, buf.data(), buf.size());
}

static int serialize_state_impl(StormWiiUContext* ctx, bool fixed_rewind, size_t* out_size) {
    if (!ctx || !out_size) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mutex);

    auto& buf = ctx->savestate_scratch;
    buf.clear();
    buf.resize(sizeof(StormWiiUStateHeader), 0);

    StormWiiUStateHeader hdr{};
    std::memcpy(hdr.magic, "SWUST002", 8);
    hdr.version = 2u;
    hdr.flags = kWiiUStateFlagFb;
    hdr.frame_counter = ctx->frame_counter;
    hdr.rom_crc32 = ctx->rom_info.crc32;
    hdr.keys_mask = ctx->keys_mask;
    for (int i = 0; i < 4; ++i) hdr.player_keys[i] = ctx->player_keys[i];
    hdr.lx = ctx->lx; hdr.ly = ctx->ly; hdr.rx = ctx->rx; hdr.ry = ctx->ry;
    hdr.touch_x = ctx->touch_x; hdr.touch_y = ctx->touch_y; hdr.touch_down = ctx->touch_down;
    hdr.gyro_x = ctx->gyro_x; hdr.gyro_y = ctx->gyro_y; hdr.gyro_z = ctx->gyro_z;
    hdr.accel_x = ctx->accel_x; hdr.accel_y = ctx->accel_y; hdr.accel_z = ctx->accel_z;
    hdr.mic_phase = ctx->mic_phase;
    hdr.mic_lfsr = ctx->mic_lfsr;
    hdr.sram_dirty = ctx->sram_dirty ? 1u : 0u;
    hdr.cemu_title_running = (ctx->cemu_title_running && CafeSystem::IsTitleRunning()) ? 1u : 0u;
    hdr.has_real_tv_frame = ctx->has_real_tv_frame ? 1u : 0u;
    hdr.has_real_drc_frame = ctx->has_real_drc_frame ? 1u : 0u;
    hdr.tv_w = ctx->tv_w;
    hdr.tv_h = ctx->tv_h;

    if (hdr.cemu_title_running) {
        if (PPCInterpreter_t* ppc = PPCInterpreter_getCurrentInstance()) {
            StormWiiUPpcSnapshot snap{};
            snap.instructionPointer = ppc->instructionPointer;
            std::memcpy(snap.gpr, ppc->gpr, sizeof(snap.gpr));
            for (int i = 0; i < 32; ++i) snap.fpr[i] = ppc->fpr[i].guint;
            snap.fpscr = ppc->fpscr;
            std::memcpy(snap.cr, ppc->cr, sizeof(snap.cr));
            snap.xer_ca = ppc->xer_ca;
            snap.xer_so = ppc->xer_so;
            snap.xer_ov = ppc->xer_ov;
            snap.lsqe = ppc->LSQE;
            snap.pse = ppc->PSE;
            snap.remainingCycles = ppc->remainingCycles;
            snap.skippedCycles = ppc->skippedCycles;
            snap.lr = ppc->spr.LR;
            snap.ctr = ppc->spr.CTR;
            snap.xer = ppc->spr.XER;
            snap.upir = ppc->spr.UPIR;
            std::memcpy(snap.ugqr, ppc->spr.UGQR, sizeof(snap.ugqr));
            snap.reservedMemAddr = ppc->reservedMemAddr;
            snap.reservedMemValue = ppc->reservedMemValue;
            snap.dec = ppc->sprExtended.DEC;
            snap.srr0 = ppc->sprExtended.srr0;
            snap.srr1 = ppc->sprExtended.srr1;
            snap.msr = ppc->sprExtended.msr;
            std::memcpy(snap.sprg, ppc->sprExtended.sprg, sizeof(snap.sprg));
            hdr.flags |= kWiiUStateFlagPpc;
            hdr.ppc_bytes = static_cast<uint32_t>(sizeof(snap));
            append_bytes(buf, &snap, sizeof(snap));
        }
        if (memory_base) {
            constexpr uint32_t kPageSz = 4096u;
            MMURange* fixed_ranges[] = {
                &mmuRange_CORE0_LC,
                &mmuRange_CORE1_LC,
                &mmuRange_CORE2_LC,
                &mmuRange_FGBUCKET,
                &mmuRange_MEM1,
            };
            uint32_t chunk_cnt = 0;
            for (MMURange* r : fixed_ranges) {
                if (!r || !r->isMapped() || r->getSize() == 0) continue;
                const uint32_t base = r->getBase();
                const uint32_t total = r->getSize();
                if (fixed_rewind) {
                    StormWiiUMmuChunkHeader ch{base, total};
                    append_bytes(buf, &ch, sizeof(ch));
                    append_bytes(buf, memory_base + base, total);
                    ++chunk_cnt;
                } else {
                    for (uint32_t off = 0; off < total; off += kPageSz) {
                        const uint32_t len = std::min(kPageSz, total - off);
                        const uint8_t* ptr = memory_base + base + off;
                        if (is_page_nonzero(ptr, len)) {
                            StormWiiUMmuChunkHeader ch{base + off, len};
                            append_bytes(buf, &ch, sizeof(ch));
                            append_bytes(buf, ptr, len);
                            ++chunk_cnt;
                        }
                    }
                }
            }
            if (chunk_cnt > 0) {
                hdr.flags |= kWiiUStateFlagMmu;
                hdr.mmu_chunk_count = chunk_cnt;
            }
        }
    }

    const size_t tv_bytes = ctx->tv_rgba.size() * sizeof(uint32_t);
    const size_t drc_bytes = ctx->drc_rgba.size() * sizeof(uint32_t);
    hdr.fb_tv_bytes = static_cast<uint32_t>(tv_bytes);
    hdr.fb_drc_bytes = static_cast<uint32_t>(drc_bytes);
    if (tv_bytes > 0) append_bytes(buf, ctx->tv_rgba.data(), tv_bytes);
    if (drc_bytes > 0) append_bytes(buf, ctx->drc_rgba.data(), drc_bytes);

    std::memcpy(buf.data(), &hdr, sizeof(hdr));
    *out_size = buf.size();
    return 0;
}

int storm_wii_u_save_rewind_snapshot(StormWiiUContext* ctx, size_t* out_size) {
    return serialize_state_impl(ctx, true, out_size);
}

STORM_WII_U_API int storm_wii_u_save_state_buffer(StormWiiUContext* ctx, void* dst, size_t capacity, size_t* out_size) {
    if (!ctx || !out_size) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mutex);
    if (serialize_state_impl(ctx, false, out_size) != 0) return -1;
    if (!dst) return 0;
    if (capacity < ctx->savestate_scratch.size()) return -1;
    std::memcpy(dst, ctx->savestate_scratch.data(), ctx->savestate_scratch.size());
    return 0;
}

STORM_WII_U_API int storm_wii_u_load_state_buffer(StormWiiUContext* ctx, const void* src, size_t size) {
    if (!ctx || !src || size < sizeof(StormWiiUStateHeader)) return -1;
    std::lock_guard<std::recursive_mutex> lk(ctx->core_mutex);
    const uint8_t* base = static_cast<const uint8_t*>(src);
    StormWiiUStateHeader hdr{};
    std::memcpy(&hdr, base, sizeof(hdr));
    if (std::memcmp(hdr.magic, "SWUST002", 8) != 0 || hdr.version != 2u) return -1;

    size_t pos = sizeof(hdr);
    if (pos + hdr.ppc_bytes > size) return -1;
    if ((hdr.flags & kWiiUStateFlagPpc) && hdr.ppc_bytes == sizeof(StormWiiUPpcSnapshot)) {
        if (ctx->cemu_title_running && CafeSystem::IsTitleRunning()) {
            if (PPCInterpreter_t* ppc = PPCInterpreter_getCurrentInstance()) {
                StormWiiUPpcSnapshot snap{};
                std::memcpy(&snap, base + pos, sizeof(snap));
                ppc->instructionPointer = snap.instructionPointer;
                std::memcpy(ppc->gpr, snap.gpr, sizeof(snap.gpr));
                for (int i = 0; i < 32; ++i) ppc->fpr[i].guint = snap.fpr[i];
                ppc->fpscr = snap.fpscr;
                std::memcpy(ppc->cr, snap.cr, sizeof(snap.cr));
                ppc->xer_ca = snap.xer_ca;
                ppc->xer_so = snap.xer_so;
                ppc->xer_ov = snap.xer_ov;
                ppc->LSQE = snap.lsqe;
                ppc->PSE = snap.pse;
                ppc->remainingCycles = snap.remainingCycles;
                ppc->skippedCycles = snap.skippedCycles;
                ppc->spr.LR = snap.lr;
                ppc->spr.CTR = snap.ctr;
                ppc->spr.XER = snap.xer;
                ppc->spr.UPIR = snap.upir;
                std::memcpy(ppc->spr.UGQR, snap.ugqr, sizeof(snap.ugqr));
                ppc->reservedMemAddr = snap.reservedMemAddr;
                ppc->reservedMemValue = snap.reservedMemValue;
                ppc->sprExtended.DEC = snap.dec;
                ppc->sprExtended.srr0 = snap.srr0;
                ppc->sprExtended.srr1 = snap.srr1;
                ppc->sprExtended.msr = snap.msr;
                std::memcpy(ppc->sprExtended.sprg, snap.sprg, sizeof(snap.sprg));
            }
        }
    }
    pos += hdr.ppc_bytes;

    if (hdr.flags & kWiiUStateFlagMmu) {
        for (uint32_t i = 0; i < hdr.mmu_chunk_count; ++i) {
            if (pos + sizeof(StormWiiUMmuChunkHeader) > size) return -1;
            StormWiiUMmuChunkHeader ch{};
            std::memcpy(&ch, base + pos, sizeof(ch));
            pos += sizeof(ch);
            if (pos + ch.size > size) return -1;
            if (memory_base && ctx->cemu_title_running && CafeSystem::IsTitleRunning()) {
                MMURange* range = memory_getMMURangeByAddress(ch.vaddr);
                if (range && range->isMapped() && static_cast<uint64_t>(ch.vaddr) + ch.size <= range->getEnd()) {
                    std::memcpy(memory_base + ch.vaddr, base + pos, ch.size);
                }
            }
            pos += ch.size;
        }
    }

    if (pos + hdr.fb_tv_bytes + hdr.fb_drc_bytes > size) return -1;
    if (hdr.fb_tv_bytes > 0 && (hdr.fb_tv_bytes % sizeof(uint32_t)) == 0) {
        ctx->tv_w = std::max(1, hdr.tv_w);
        ctx->tv_h = std::max(1, hdr.tv_h);
        ctx->tv_rgba.resize(hdr.fb_tv_bytes / sizeof(uint32_t));
        std::memcpy(ctx->tv_rgba.data(), base + pos, hdr.fb_tv_bytes);
    }
    pos += hdr.fb_tv_bytes;
    if (hdr.fb_drc_bytes > 0 && (hdr.fb_drc_bytes % sizeof(uint32_t)) == 0) {
        ctx->drc_rgba.resize(hdr.fb_drc_bytes / sizeof(uint32_t));
        std::memcpy(ctx->drc_rgba.data(), base + pos, hdr.fb_drc_bytes);
    }

    ctx->frame_counter = hdr.frame_counter;
    ctx->keys_mask = hdr.keys_mask;
    for (int i = 0; i < 4; ++i) ctx->player_keys[i] = hdr.player_keys[i];
    ctx->lx = hdr.lx; ctx->ly = hdr.ly; ctx->rx = hdr.rx; ctx->ry = hdr.ry;
    ctx->touch_x = hdr.touch_x; ctx->touch_y = hdr.touch_y; ctx->touch_down = hdr.touch_down;
    ctx->gyro_x = hdr.gyro_x; ctx->gyro_y = hdr.gyro_y; ctx->gyro_z = hdr.gyro_z;
    ctx->accel_x = hdr.accel_x; ctx->accel_y = hdr.accel_y; ctx->accel_z = hdr.accel_z;
    ctx->mic_phase = hdr.mic_phase;
    ctx->mic_lfsr = hdr.mic_lfsr;
    ctx->sram_dirty = (hdr.sram_dirty != 0);
    ctx->has_real_tv_frame = (hdr.has_real_tv_frame != 0);
    ctx->has_real_drc_frame = (hdr.has_real_drc_frame != 0);
    return 0;
}

STORM_WII_U_API int storm_wii_u_save_sram_file(StormWiiUContext* ctx, const char* /*path*/) {
    if (!ctx) return -1;
    ctx->sram_dirty = false;
    return 0;
}

STORM_WII_U_API int storm_wii_u_load_sram_file(StormWiiUContext* ctx, const char* /*path*/) {
    if (!ctx) return -1;
    return 0;
}

STORM_WII_U_API int storm_wii_u_is_sram_dirty(const StormWiiUContext* ctx) {
    return (ctx && ctx->sram_dirty) ? 1 : 0;
}

STORM_WII_U_API int storm_wii_u_rewind_step(StormWiiUContext* ctx) {
    if (!ctx || ctx->hardcore_mode) return -1;
    std::vector<uint8_t> st;
    if (!ctx->rewind_buf.pop_state(st, ctx->compiler.simd_active())) return -1;
    return storm_wii_u_load_state_buffer(ctx, st.data(), st.size());
}

STORM_WII_U_API int storm_wii_u_rewind_step_speed(StormWiiUContext* ctx, float speed_mult) {
    if (!ctx || ctx->hardcore_mode) return -1;
    ctx->rewind_speed_acc += std::clamp(speed_mult, 0.02f, 8.0f);
    const int steps = static_cast<int>(ctx->rewind_speed_acc);
    if (steps <= 0) return 0;
    ctx->rewind_speed_acc -= static_cast<float>(steps);
    int did = 0;
    for (int i = 0; i < steps; ++i) {
        if (storm_wii_u_rewind_step(ctx) != 0) break;
        ++did;
    }
    return did > 0 ? 0 : -1;
}

STORM_WII_U_API int storm_wii_u_rewind_available_frames(const StormWiiUContext* ctx) {
    return ctx ? ctx->rewind_buf.available_frames() : 0;
}

STORM_WII_U_API void storm_wii_u_cheats_clear(StormWiiUContext* ctx) { (void)ctx; }
STORM_WII_U_API int storm_wii_u_cheat_add(StormWiiUContext* ctx, const char*, const char*, int) {
    if (!ctx || ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    return 0;
}

STORM_WII_U_API size_t storm_wii_u_read_memory(const StormWiiUContext* ctx, int /*region*/, uint32_t addr, uint8_t* dst, size_t len) {
    if (!ctx || !dst || len == 0 || !memory_base) return 0;
    const uint64_t end = static_cast<uint64_t>(addr) + len;
    if (end > 0x90000000ull) return 0;
    std::memcpy(dst, memory_base + addr, len);
    return len;
}

STORM_WII_U_API int storm_wii_u_write_memory(StormWiiUContext* ctx, int /*region*/, uint32_t addr, const uint8_t* src, size_t len) {
    if (!ctx || !src || len == 0 || !memory_base) return -1;
    if (ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    const uint64_t end = static_cast<uint64_t>(addr) + len;
    if (end > 0x90000000ull) return -1;
    std::memcpy(memory_base + addr, src, len);
    return 0;
}

STORM_WII_U_API int storm_wii_u_compute_ra_hash(const char* rom_path, int /*platform*/, char* out_hash_33) {
    if (!rom_path || !out_hash_33) return -1;
    StormWiiURomInfo info{};
    if (storm_wii_u_inspect_rom_file(rom_path, &info) != 0) return -1;
    std::snprintf(out_hash_33, 33, "%s", info.md5);
    return 0;
}

STORM_WII_U_API int storm_wii_u_compute_ra_hash_buffer(const void* data, size_t size, int /*platform*/, char* out_hash_33) {
    if (!data || size == 0 || !out_hash_33) return -1;
    const uint32_t crc = storm::calc_crc32(static_cast<const uint8_t*>(data), size);
    std::snprintf(out_hash_33, 33, "%08x000000000000000000000000", crc);
    return 0;
}

STORM_WII_U_API int storm_wii_u_get_loaded_ra_hash(const StormWiiUContext* ctx, char* out_hash_33) {
    if (!ctx || !out_hash_33 || !ctx->rom_loaded) return -1;
    std::snprintf(out_hash_33, 33, "%s", ctx->rom_info.md5);
    return 0;
}

STORM_WII_U_API void storm_wii_u_set_upscale(StormWiiUContext* ctx, int scale_1_to_4, int upscale_mode) {
    if (!ctx) return;
    ctx->upscale_factor = std::clamp(scale_1_to_4, 1, 4);
    ctx->upscale_mode = upscale_mode;
}

STORM_WII_U_API int storm_wii_u_get_upscaled_size(const StormWiiUContext* ctx, int* out_w, int* out_h) {
    if (!ctx) return -1;
    const int s = std::clamp(ctx->upscale_factor, 1, 4);
    if (out_w) *out_w = ctx->tv_w * s;
    if (out_h) *out_h = ctx->tv_h * s;
    return 0;
}

STORM_WII_U_API int storm_wii_u_copy_upscaled_frame(StormWiiUContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format, int* out_w, int* out_h) {
    if (!ctx || !dst || ctx->tv_rgba.empty()) return -1;
    const int s = std::clamp(ctx->upscale_factor, 1, 4);
    const int uw = ctx->tv_w * s;
    const int uh = ctx->tv_h * s;
    if (out_w) *out_w = uw;
    if (out_h) *out_h = uh;
    const int stride = (dst_stride_px >= uw) ? dst_stride_px : uw;
    storm::upscale_rgba_frame_to(ctx->tv_rgba.data(), ctx->tv_w, ctx->tv_h, s, ctx->upscale_mode,
                                 dst, stride, pixel_format, ctx->compiler.simd_active(), ctx->upscale_scratch);
    return 0;
}

STORM_WII_U_API void storm_wii_u_set_performance(StormWiiUContext* ctx, int cpu_overclock_pct, int frame_skip) {
    if (!ctx) return;
    ctx->cpu_overclock_pct = std::clamp(cpu_overclock_pct, 50, 200);
    ctx->frame_skip = std::clamp(frame_skip, 0, 4);
}

STORM_WII_U_API int storm_wii_u_mem_search_reset(StormWiiUContext* ctx, int region, int value_size_bytes) {
    if (!ctx || !memory_base) return -1;
    ctx->mem_search.reset(region, value_size_bytes, memory_base, 16u * 1024u * 1024u);
    return 0;
}

STORM_WII_U_API int storm_wii_u_mem_search_filter(StormWiiUContext* ctx, int cmp_op, uint32_t target_value) {
    if (!ctx || !memory_base) return -1;
    return ctx->mem_search.filter(cmp_op, target_value, memory_base, 16u * 1024u * 1024u);
}

STORM_WII_U_API int storm_wii_u_mem_search_get_results(const StormWiiUContext* ctx, uint32_t* out_addrs, uint32_t* out_vals, int max_count) {
    if (!ctx || !memory_base) return 0;
    return ctx->mem_search.get_results(out_addrs, out_vals, max_count, memory_base, 16u * 1024u * 1024u);
}

STORM_WII_U_API void storm_wii_u_set_optimization_profile(StormWiiUContext* ctx, int profile) {
    if (!ctx) return;
    ctx->cfg.optimization_profile = std::clamp<int>(profile, static_cast<int>(STORM_OPT_LITE), static_cast<int>(STORM_OPT_HIGH_ACCURACY));
}

STORM_WII_U_API void storm_wii_u_set_compiler_config(StormWiiUContext* ctx, int enabled, int mode) {
    if (!ctx) return;
    ctx->compiler.configure(enabled != 0, mode);
    ctx->cfg.compiler_mode = ctx->compiler.mode();
}

STORM_WII_U_API int storm_wii_u_get_compiler_stats(const StormWiiUContext* ctx, StormWiiUCompilerStats* out_stats) {
    if (!ctx || !out_stats) return -1;
    ctx->compiler.fill_stats(out_stats, ctx->cfg.compiler_mode >= STORM_COMPILER_BALANCED);
    std::snprintf(out_stats->core_name, sizeof(out_stats->core_name), "%s", STORM_CORE_BRAND_NAME);
    return 0;
}

STORM_WII_U_API int storm_wii_u_resolve_compiler_mode(int mode) {
    if (mode == STORM_COMPILER_AUTO) {
        bool hw = false;
        storm::StormCompiler::detect_simd_backend(&hw);
        return hw ? STORM_COMPILER_MAXIMUM : STORM_COMPILER_BALANCED;
    }
    return std::clamp<int>(mode, STORM_COMPILER_LOW_LATENCY, STORM_COMPILER_ACCURACY);
}

STORM_WII_U_API int storm_wii_u_set_hardcore_mode(StormWiiUContext* ctx, int enabled) {
    if (!ctx) return -1;
    ctx->hardcore_mode = (enabled != 0);
    if (ctx->hardcore_mode) {
        ctx->rewind_buf.configure(false, 0, 1);
    }
    return 0;
}

STORM_WII_U_API int storm_wii_u_get_hardcore_mode(const StormWiiUContext* ctx) {
    return (ctx && ctx->hardcore_mode) ? 1 : 0;
}

// ============================================================================
// Netplay 4-Mode C API
// ============================================================================
STORM_WII_U_API int storm_wii_u_netplay_start_local(StormWiiUContext* ctx, const char* game_title) {
    if (!ctx) return -1;
    return ctx->netplay.start_local_loopback("STORM WII U", game_title ? game_title : "Wii U") ? 0 : -1;
}

STORM_WII_U_API int storm_wii_u_netplay_start_lan_host(StormWiiUContext* ctx, const char* game_title, const char* room_name, uint16_t tcp_port) {
    if (!ctx) return -1;
    return ctx->netplay.start_lan_host("STORM WII U", game_title ? game_title : "Wii U", room_name ? room_name : "STORM-WIIU", tcp_port) ? 0 : -1;
}

STORM_WII_U_API int storm_wii_u_netplay_start_lan_client(StormWiiUContext* ctx, const char* host_ip, uint16_t tcp_port) {
    if (!ctx || !host_ip) return -1;
    return ctx->netplay.start_lan_client(host_ip, tcp_port) ? 0 : -1;
}

STORM_WII_U_API int storm_wii_u_netplay_start_internet(StormWiiUContext* ctx, int mode, const char* room_code, int player_slot,
                                                        const char* game_title, StormNetplayRelaySendCallback relay_cb, void* user_data) {
    if (!ctx) return -1;
    ctx->mp_relay_cb = relay_cb;
    ctx->mp_relay_ud = user_data;
    storm::StormNetplayTransport::RelaySendFn fn;
    if (relay_cb) {
        fn = [ctx](const std::string& rc, const storm::StormMpPacket& pkt) -> bool {
            return ctx->mp_relay_cb(rc.c_str(), pkt.frame, pkt.channel, pkt.player_slot, pkt.flags,
                                    pkt.payload.empty() ? nullptr : pkt.payload.data(),
                                    static_cast<uint16_t>(pkt.payload.size()), ctx->mp_relay_ud) != 0;
        };
    }
    return ctx->netplay.start_internet_room(mode, room_code ? room_code : "", player_slot,
                                            "STORM WII U", game_title ? game_title : "Wii U", fn) ? 0 : -1;
}

STORM_WII_U_API int storm_wii_u_netplay_discover_lan(StormNetplayLanRoom* out_rooms, int max_rooms, int timeout_ms) {
    if (!out_rooms || max_rooms <= 0) return 0;
    auto found = storm::StormNetplayTransport::discover_lan_rooms(timeout_ms);
    int n = std::min<int>(max_rooms, static_cast<int>(found.size()));
    for (int i = 0; i < n; ++i) {
        std::memset(&out_rooms[i], 0, sizeof(StormNetplayLanRoom));
        std::snprintf(out_rooms[i].host_ip, sizeof(out_rooms[i].host_ip), "%s", found[i].host_ip.c_str());
        out_rooms[i].port = found[i].port;
        std::snprintf(out_rooms[i].room_name, sizeof(out_rooms[i].room_name), "%s", found[i].room_name.c_str());
        std::snprintf(out_rooms[i].emulator, sizeof(out_rooms[i].emulator), "%s", found[i].emulator.c_str());
        std::snprintf(out_rooms[i].game_title, sizeof(out_rooms[i].game_title), "%s", found[i].game_title.c_str());
        out_rooms[i].player_count = found[i].player_count;
    }
    return n;
}

STORM_WII_U_API int storm_wii_u_netplay_push_relay_packet(StormWiiUContext* ctx, uint32_t frame, uint16_t channel, uint8_t player_slot,
                                                           uint8_t flags, const uint8_t* payload, uint16_t payload_len) {
    if (!ctx) return -1;
    storm::StormMpPacket pkt{};
    pkt.frame = frame;
    pkt.channel = channel;
    pkt.player_slot = player_slot;
    pkt.flags = flags;
    if (payload && payload_len > 0) pkt.payload.assign(payload, payload + payload_len);
    ctx->netplay.push_incoming_relay_packet(pkt);
    return 0;
}

STORM_WII_U_API int storm_wii_u_netplay_get_status(const StormWiiUContext* ctx, StormNetplayStatus* out_status) {
    if (!ctx || !out_status) return -1;
    const auto st = ctx->netplay.get_status();
    std::memset(out_status, 0, sizeof(*out_status));
    out_status->mode = st.mode;
    out_status->active = st.active ? 1 : 0;
    out_status->connected = st.connected ? 1 : 0;
    out_status->player_slot = st.player_slot;
    out_status->player_count = st.player_count;
    out_status->ping_ms = st.ping_ms;
    out_status->tx_packets = st.tx_packets;
    out_status->rx_packets = st.rx_packets;
    std::snprintf(out_status->room_code, sizeof(out_status->room_code), "%s", st.room_code.c_str());
    std::snprintf(out_status->status_text, sizeof(out_status->status_text), "%s", st.status_text.c_str());
    return 0;
}

STORM_WII_U_API void storm_wii_u_netplay_stop(StormWiiUContext* ctx) {
    if (ctx) ctx->netplay.stop();
}

STORM_WII_U_API int storm_wii_u_netplay_send_input(StormWiiUContext* ctx, uint32_t frame, uint8_t player_slot, uint32_t pad_mask) {
    if (!ctx) return -1;
    return ctx->netplay.send_input_state(frame, player_slot, pad_mask) ? 0 : -1;
}

STORM_WII_U_API int storm_wii_u_netplay_poll_input(StormWiiUContext* ctx, uint32_t* out_frame, uint8_t* out_player_slot, uint32_t* out_pad_mask) {
    if (!ctx || !out_frame || !out_player_slot || !out_pad_mask) return 0;
    return ctx->netplay.poll_remote_input(*out_frame, *out_player_slot, *out_pad_mask) ? 1 : 0;
}

STORM_WII_U_API int storm_wii_u_netplay_set_relay_info(StormWiiUContext* ctx, int player_count, int ping_ms) {
    if (!ctx) return -1;
    ctx->netplay.set_relay_player_count(player_count, ping_ms);
    return 0;
}

STORM_WII_U_API const char* storm_wii_u_b2_detect_simd(int* out_hw_simd) {
    bool hw = false;
    const char* s = storm::StormCompiler::detect_simd_backend(&hw);
    if (out_hw_simd) *out_hw_simd = hw ? 1 : 0;
    return s;
}

STORM_WII_U_API void storm_wii_u_b2_swizzle_rgba_to_bgra(const uint32_t* src, uint32_t* dst, int count, int use_simd) {
    storm::StormCompiler::swizzle_rgba_to_bgra(src, dst, count, use_simd != 0);
}

STORM_WII_U_API void storm_wii_u_b2_upscale_nearest(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px, int use_simd) {
    std::vector<uint32_t> scratch;
    storm::upscale_rgba_frame_to(src, sw, sh, scale, STORM_UPSCALE_NONE, dst, dst_stride_px, STORM_PIXEL_FORMAT_RGBA8888, use_simd != 0, scratch);
}

// ============================================================================
// PC <-> Mobile STORM DRC Bridge Companion C API
// ============================================================================
STORM_WII_U_API int storm_wii_u_drc_host_start_lan(StormWiiUContext* ctx, uint16_t tcp_port, uint16_t discovery_port, const char* host_name) {
    if (!ctx) return -1;
    const uint16_t dport = (discovery_port == 0) ? storm::drc::kDefaultDiscoveryPort : discovery_port;
    return ctx->drc_host.startLan(tcp_port, dport, (host_name && host_name[0]) ? host_name : "STORM-WIIU-HOST") ? 0 : -1;
}

STORM_WII_U_API void storm_wii_u_drc_host_stop(StormWiiUContext* ctx) {
    if (ctx) ctx->drc_host.stop();
}

STORM_WII_U_API void storm_wii_u_drc_host_set_relay_sender(StormWiiUContext* ctx, StormDrcRelaySendCallback cb, void* user_data) {
    if (!ctx) return;
    ctx->drc_relay_cb = cb;
    ctx->drc_relay_ud = user_data;
    if (cb) {
        ctx->drc_host.setRelaySender([ctx](const uint8_t* data, size_t size) -> bool {
            return ctx->drc_relay_cb(data, size, ctx->drc_relay_ud) != 0;
        });
    } else {
        ctx->drc_host.setRelaySender(nullptr);
    }
}

STORM_WII_U_API int storm_wii_u_drc_host_push_relay_bytes(StormWiiUContext* ctx, const uint8_t* data, size_t size) {
    if (!ctx || !data || size == 0) return -1;
    return ctx->drc_host.pushRelayBytes(data, size) ? 0 : -1;
}

STORM_WII_U_API void storm_wii_u_drc_host_poll(StormWiiUContext* ctx, uint32_t timeout_ms) {
    if (ctx) ctx->drc_host.poll(timeout_ms);
}

STORM_WII_U_API int storm_wii_u_drc_host_send_frame(StormWiiUContext* ctx, const uint32_t* rgba854x480, int use_lz, int force_keyframe) {
    if (!ctx || !rgba854x480) return -1;
    return ctx->drc_host.sendFrame(rgba854x480, use_lz != 0, force_keyframe != 0) ? 0 : -1;
}

STORM_WII_U_API int storm_wii_u_drc_host_send_audio(StormWiiUContext* ctx, const int16_t* pcm, uint16_t frame_count, uint32_t sample_rate, uint16_t channels) {
    if (!ctx || !pcm || frame_count == 0) return -1;
    return ctx->drc_host.sendAudio(pcm, frame_count, sample_rate, channels) ? 0 : -1;
}

STORM_WII_U_API int storm_wii_u_drc_host_get_status(const StormWiiUContext* ctx, StormDrcBridgeStatus* out_status) {
    if (!ctx || !out_status) return -1;
    std::memset(out_status, 0, sizeof(*out_status));
    out_status->tcp_port = ctx->drc_host.boundTcpPort();
    out_status->discovery_port = ctx->drc_host.boundDiscoveryPort();
    out_status->active = (out_status->tcp_port != 0 || ctx->drc_relay_cb != nullptr) ? 1 : 0;
    out_status->client_connected = ctx->drc_host.hasClient() ? 1 : 0;
    out_status->frames_sent = ctx->drc_host.framesSent();
    out_status->input_packets_rx = ctx->drc_host.inputPacketsReceived();
    out_status->gyro_packets_rx = ctx->drc_host.gyroPacketsReceived();
    return 0;
}

STORM_WII_U_API StormDrcClientHandle* storm_drc_client_create(void) {
    return new StormDrcClientHandle();
}

STORM_WII_U_API void storm_drc_client_destroy(StormDrcClientHandle* client) {
    delete client;
}

STORM_WII_U_API int storm_drc_client_discover_hosts(StormDrcDiscoveredHost* out_hosts, int max_hosts, uint32_t timeout_ms, uint16_t discovery_port) {
    if (!out_hosts || max_hosts <= 0) return 0;
    const uint16_t dp = (discovery_port == 0) ? storm::drc::kDefaultDiscoveryPort : discovery_port;
    const auto list = storm::drc::DrcClient::discoverHosts(timeout_ms, dp, "255.255.255.255");
    int n = std::min<int>(max_hosts, static_cast<int>(list.size()));
    for (int i = 0; i < n; ++i) {
        std::memset(&out_hosts[i], 0, sizeof(StormDrcDiscoveredHost));
        std::snprintf(out_hosts[i].ip, sizeof(out_hosts[i].ip), "%s", list[i].ip.c_str());
        out_hosts[i].stream_port = list[i].streamPort;
        std::snprintf(out_hosts[i].host_name, sizeof(out_hosts[i].host_name), "%s", list[i].hostName.c_str());
    }
    return n;
}

STORM_WII_U_API int storm_drc_client_connect_tcp(StormDrcClientHandle* client, const char* host_ip, uint16_t port) {
    if (!client || !host_ip) return -1;
    return client->client.connectTcp(host_ip, port) ? 0 : -1;
}

STORM_WII_U_API void storm_drc_client_disconnect(StormDrcClientHandle* client) {
    if (client) client->client.disconnect();
}

STORM_WII_U_API int storm_drc_client_is_connected(const StormDrcClientHandle* client) {
    return (client && client->client.isConnected()) ? 1 : 0;
}

STORM_WII_U_API void storm_drc_client_set_relay_sender(StormDrcClientHandle* client, StormDrcRelaySendCallback cb, void* user_data) {
    if (!client) return;
    client->relay_cb = cb;
    client->relay_ud = user_data;
    if (cb) {
        client->client.setRelaySender([client](const uint8_t* data, size_t size) -> bool {
            return client->relay_cb(data, size, client->relay_ud) != 0;
        });
    } else {
        client->client.setRelaySender(nullptr);
    }
}

STORM_WII_U_API int storm_drc_client_push_relay_bytes(StormDrcClientHandle* client, const uint8_t* data, size_t size) {
    if (!client || !data || size == 0) return -1;
    return client->client.pushRelayBytes(data, size) ? 0 : -1;
}

STORM_WII_U_API void storm_drc_client_poll(StormDrcClientHandle* client, uint32_t timeout_ms) {
    if (client) client->client.poll(timeout_ms);
}

STORM_WII_U_API int storm_drc_client_send_input(StormDrcClientHandle* client,
                                                float touch_x, float touch_y, int touch_down,
                                                uint32_t buttons_mask,
                                                float lx, float ly, float rx, float ry) {
    if (!client) return -1;
    storm::drc::DrcInputState st{};
    st.touchX = touch_x;
    st.touchY = touch_y;
    st.touchDown = (touch_down != 0);
    st.buttonsMask = buttons_mask;
    st.lx = lx; st.ly = ly; st.rx = rx; st.ry = ry;
    return client->client.sendInput(st) ? 0 : -1;
}

STORM_WII_U_API int storm_drc_client_send_gyro_accel(StormDrcClientHandle* client,
                                                     float gx, float gy, float gz,
                                                     float ax, float ay, float az) {
    if (!client) return -1;
    return client->client.sendGyroAccel(gx, gy, gz, ax, ay, az) ? 0 : -1;
}

STORM_WII_U_API int storm_drc_client_copy_frame(const StormDrcClientHandle* client, uint32_t* dst_rgba854x480, uint64_t* out_frames_rx) {
    if (!client || !dst_rgba854x480) return -1;
    const auto& fb = client->client.framebuffer();
    if (fb.size() < static_cast<size_t>(kDrcWidth) * kDrcHeight) return -1;
    std::memcpy(dst_rgba854x480, fb.data(), static_cast<size_t>(kDrcWidth) * kDrcHeight * sizeof(uint32_t));
    if (out_frames_rx) *out_frames_rx = client->client.framesReceived();
    return 0;
}

STORM_WII_U_API int storm_drc_client_pop_audio(StormDrcClientHandle* client, int16_t* dst_pcm, int max_frames, uint32_t* out_sample_rate, uint16_t* out_channels) {
    if (!client || !dst_pcm || max_frames <= 0) return 0;
    storm::drc::DrcAudioChunk chunk;
    if (!client->client.popAudioChunk(chunk)) return 0;
    const uint16_t ch = std::max<uint16_t>(1u, chunk.channels);
    const int avail_frames = static_cast<int>(chunk.samples.size() / ch);
    const int copy_frames = std::min(avail_frames, max_frames);
    if (copy_frames > 0) {
        std::memcpy(dst_pcm, chunk.samples.data(), static_cast<size_t>(copy_frames) * ch * sizeof(int16_t));
    }
    if (out_sample_rate) *out_sample_rate = chunk.sampleRate;
    if (out_channels) *out_channels = ch;
    return copy_frames;
}

} // extern "C"
