#ifdef ANDROID

#include <oboe/Oboe.h>
#include "storm_wii_u_core.h"
#include "StormAudioStereoPanorama.hpp"
#include <algorithm>
#include <atomic>
#include <cctype>
#include <cstring>
#include <mutex>
#include <string>
#include <sys/system_properties.h>
#include <thread>
#include <vector>

namespace storm {

namespace {

inline bool prop_contains_ci(const char* name, const char* needle) {
    char buf[PROP_VALUE_MAX] = {};
    if (__system_property_get(name, buf) <= 0) return false;
    std::string val(buf);
    for (char& ch : val) ch = static_cast<char>(std::tolower(static_cast<unsigned char>(ch)));
    return val.find(needle) != std::string::npos;
}

inline void detect_device_audio_profile(bool& is_low_end_or_mali, bool& is_mtk) {
    static const bool cached_mali =
        prop_contains_ci("ro.hardware.egl", "mali") ||
        prop_contains_ci("ro.hardware", "mali") ||
        prop_contains_ci("ro.board.platform", "mt");
    static const bool cached_mtk =
        prop_contains_ci("ro.hardware", "mt") ||
        prop_contains_ci("ro.board.platform", "mt") ||
        prop_contains_ci("ro.soc.manufacturer", "mediatek");
    is_low_end_or_mali = cached_mali;
    is_mtk = cached_mtk;
}

} // namespace

class OboeAudioEngine : public oboe::AudioStreamDataCallback, public oboe::AudioStreamErrorCallback {
public:
    bool start(StormWiiUContext* ctx, int sample_rate = 48000) {
        std::lock_guard<std::mutex> lock(mu_);
        stop_locked();
        ctx_.store(ctx, std::memory_order_release);
        sample_rate_ = sample_rate;
        return open_and_start_locked();
    }

    void stop() {
        std::lock_guard<std::mutex> lock(mu_);
        stop_locked();
    }

    void set_paused(bool paused) {
        paused_.store(paused, std::memory_order_release);
    }

    void set_audio_latency_ms(int latency_ms) {
        const int clamped = std::clamp(latency_ms, 6, 96);
        latency_ms_.store(clamped, std::memory_order_relaxed);
        std::lock_guard<std::mutex> lock(mu_);
        if (stream_) {
            const int32_t burst = stream_->getFramesPerBurst();
            const int32_t cap = stream_->getBufferCapacityInFrames();
            if (burst > 0 && cap > 0) {
                const int32_t safe_frames = storm::audio::storm_compute_safe_oboe_buffer_frames(
                    clamped, sample_rate_, burst, is_low_end_or_mali_, 0
                );
                const int32_t target = std::clamp(safe_frames, std::min(burst * 2, cap), cap);
                stream_->setBufferSizeInFrames(target);
            }
        }
    }

    void set_stereo_panorama(int level_0_to_12) {
        stereo_panorama_level_.store(std::clamp(level_0_to_12, 0, 12), std::memory_order_relaxed);
    }

    std::atomic<int32_t> pending_buf_frames_{0};

    void apply_pending_buffer_size_non_rt() {
        const int32_t req = pending_buf_frames_.exchange(0, std::memory_order_acq_rel);
        if (req <= 0) return;
        std::unique_lock<std::mutex> lock(mu_, std::try_to_lock);
        if (lock.owns_lock() && stream_) {
            stream_->setBufferSizeInFrames(req);
        }
    }

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream* stream, void* audioData, int32_t numFrames) override {
        auto* dst = static_cast<int16_t*>(audioData);
        StormWiiUContext* ctx = ctx_.load(std::memory_order_acquire);
        if (!running_.load(std::memory_order_acquire) || paused_.load(std::memory_order_acquire) || !ctx) {
            emit_fade_tail_and_zero(dst, 0, numFrames);
            return oboe::DataCallbackResult::Continue;
        }
        int got = storm_wii_u_read_audio(ctx, dst, numFrames);
        if (got > 0) {
            last_out_l_ = dst[(got - 1) * 2];
            last_out_r_ = dst[(got - 1) * 2 + 1];
        }
        if (got < numFrames) {
            // Core audio ring already applies click-free fade-out on underrun; avoid double fade-out.
            std::fill_n(dst + got * 2, (numFrames - got) * 2, int16_t(0));
            last_out_l_ = 0;
            last_out_r_ = 0;
        }
        if (stream) {
            const auto xrun_res = stream->getXRunCount();
            if (xrun_res) {
                const int32_t xruns = xrun_res.value();
                const int32_t burst = stream->getFramesPerBurst();
                const int32_t cap = stream->getBufferCapacityInFrames();
                const int32_t desired = underrun_guard_.update_and_compute_frames(
                    latency_ms_.load(std::memory_order_relaxed),
                    sample_rate_,
                    burst,
                    is_low_end_or_mali_,
                    xruns
                );
                if (burst > 0 && cap > 0 && desired != stream->getBufferSizeInFrames()) {
                    pending_buf_frames_.store(std::clamp(desired, std::min(burst * 2, cap), cap), std::memory_order_release);
                }
            }
        }
        return oboe::DataCallbackResult::Continue;
    }

    void onErrorAfterClose(oboe::AudioStream* stream, oboe::Result error) override {
        (void)stream;
        (void)error;
        std::lock_guard<std::mutex> lock(mu_);
        if (!running_.load(std::memory_order_acquire) || !ctx_.load(std::memory_order_acquire)) {
            return;
        }
        stream_.reset();
        open_and_start_locked();
    }

private:
    bool open_and_start_locked() {
        detect_device_audio_profile(is_low_end_or_mali_, is_mtk_);
        if (is_mtk_) {
            // Disable unstable MTK AAudio MMAP path before opening stream
            oboe::OboeExtensions::setMMapEnabled(false);
        }

        oboe::AudioStreamBuilder builder;
        builder.setDirection(oboe::Direction::Output)
               ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
               ->setSharingMode(oboe::SharingMode::Shared)
               ->setFormat(oboe::AudioFormat::I16)
               ->setChannelCount(oboe::ChannelCount::Stereo)
               ->setSampleRate(sample_rate_)
               ->setDataCallback(this)
               ->setErrorCallback(this);

        oboe::Result res = builder.openStream(stream_);
        if (res != oboe::Result::OK || !stream_) {
            // AAudio -> OpenSLES fallback
            builder.setAudioApi(oboe::AudioApi::OpenSLES);
            res = builder.openStream(stream_);
        }
        if (res != oboe::Result::OK || !stream_) {
            builder.setPerformanceMode(oboe::PerformanceMode::None);
            res = builder.openStream(stream_);
            if (res != oboe::Result::OK || !stream_) return false;
        }
        {
            underrun_guard_ = storm::audio::StormOboeUnderrunGuard{};
            const int32_t burst = stream_->getFramesPerBurst();
            const int32_t cap = stream_->getBufferCapacityInFrames();
            if (burst > 0 && cap > 0) {
                const int32_t safe_frames = storm::audio::storm_compute_safe_oboe_buffer_frames(
                    latency_ms_.load(std::memory_order_relaxed),
                    sample_rate_,
                    burst,
                    is_low_end_or_mali_,
                    0
                );
                const int32_t target = std::clamp(safe_frames, std::min(burst * 2, cap), cap);
                stream_->setBufferSizeInFrames(target);
            }
        }
        res = stream_->requestStart();
        if (res != oboe::Result::OK) {
            stream_->close();
            stream_.reset();
            return false;
        }
        paused_.store(false, std::memory_order_release);
        running_.store(true, std::memory_order_release);
        return true;
    }

    void stop_locked() {
        running_.store(false, std::memory_order_release);
        ctx_.store(nullptr, std::memory_order_release);
        if (stream_) {
            stream_->stop();
            stream_->close();
            stream_.reset();
        }
    }

    std::mutex mu_;
    std::shared_ptr<oboe::AudioStream> stream_;
    std::atomic<StormWiiUContext*> ctx_{nullptr};
    int sample_rate_ = 48000;
    std::atomic<int> latency_ms_{48};
    std::atomic<int> stereo_panorama_level_{0};
    bool is_low_end_or_mali_ = false;
    bool is_mtk_ = false;
    storm::audio::StormOboeUnderrunGuard underrun_guard_;
    std::atomic<bool> running_{false};
    std::atomic<bool> paused_{false};
    int16_t last_out_l_ = 0;
    int16_t last_out_r_ = 0;

    void emit_fade_tail_and_zero(int16_t* dst, int32_t offset_frames, int32_t total_frames) {
        const int32_t remain = total_frames - offset_frames;
        if (remain <= 0) return;
        int16_t* out = dst + offset_frames * 2;
        if (last_out_l_ != 0 || last_out_r_ != 0) {
            const int32_t ramp = std::min<int32_t>(remain, 128);
            for (int32_t i = 0; i < ramp; ++i) {
                const float g = static_cast<float>(ramp - 1 - i) / static_cast<float>(ramp);
                out[i * 2 + 0] = static_cast<int16_t>(last_out_l_ * g);
                out[i * 2 + 1] = static_cast<int16_t>(last_out_r_ * g);
            }
            if (remain > ramp) {
                std::fill(out + ramp * 2, out + remain * 2, int16_t(0));
            }
            last_out_l_ = 0;
            last_out_r_ = 0;
        } else {
            std::fill_n(out, remain * 2, int16_t(0));
        }
    }
};

static OboeAudioEngine g_oboe;

bool android_audio_start(StormWiiUContext* ctx) { return g_oboe.start(ctx, 48000); }
void android_audio_stop() { g_oboe.stop(); }
void android_audio_pause(bool paused) { g_oboe.set_paused(paused); }
void android_audio_set_latency_ms(int latency_ms) { g_oboe.set_audio_latency_ms(latency_ms); }
void android_audio_set_stereo_panorama(int level_0_to_12) { g_oboe.set_stereo_panorama(level_0_to_12); }
void android_audio_poll_xrun() { g_oboe.apply_pending_buffer_size_non_rt(); }

} // namespace storm

#endif // ANDROID
