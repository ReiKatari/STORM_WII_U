#ifdef ANDROID

#include <jni.h>
#include <android/native_window_jni.h>
#include "storm_wii_u_core.h"
#include "storm_postprocess.hpp"
#include "storm_adpf.hpp"
#include "storm_cpu_policy.hpp"
#include "storm_slang_previewer.hpp"
#include <algorithm>
#include <atomic>
#include <cstdio>
#include <cstring>
#include <string>
#include <vector>

namespace storm { std::string vk_last_driver_info(); }

namespace storm {
bool android_audio_start(StormWiiUContext* ctx);
void android_audio_stop();
void android_audio_pause(bool paused);
void android_audio_set_latency_ms(int latency_ms);
void android_audio_set_stereo_panorama(int level_0_to_12);
void android_audio_poll_xrun();

bool gles_init(const std::string& shader_source);
void gles_resize(int w, int h);
void gles_set_rotation(int deg);
void gles_render(const uint32_t* rgba, int w, int h, int vp_x, int vp_y, int vp_w, int vp_h,
                 int display_mode, float ghosting, float cc_strength, bool is_grayscale, bool integer_scaling);
void gles_destroy();
std::string gles_get_version_string();
void gles_set_cache_dir(const std::string& cache_dir);

bool librashader_is_available();
std::string librashader_status();
void librashader_set_preset(const std::string& path);

bool vk_probe_info(std::string& out_device_name,
                   std::string& out_device_api_ver,
                   std::string& out_instance_api_ver,
                   const std::string& custom_driver_path = "",
                   const std::string& native_lib_dir = "",
                   const std::string& tmp_dir = "");
bool vk_probe_support(std::string& device_name);
bool vk_init(ANativeWindow* window,
             const std::string& custom_driver_path,
             const std::string& native_lib_dir,
             const std::string& tmp_dir);
void vk_resize(int w, int h);
bool vk_render(const uint32_t* rgba, int w, int h, int vp_x, int vp_y, int vp_w, int vp_h,
               int display_mode, int rotation_deg,
               float ghosting = 0.0f, float cc_strength = 0.0f,
               bool is_grayscale = false, bool integer_scaling = false);
void vk_destroy();
std::string vk_device_name();
void vk_set_cache_dir(const std::string& cache_dir);
}

static std::string jstring_to_std(JNIEnv* env, jstring s) {
    if (!s) return {};
    const char* c = env->GetStringUTFChars(s, nullptr);
    if (!c) return {};
    std::string out(c);
    env->ReleaseStringUTFChars(s, c);
    return out;
}

static jstring safe_utf(JNIEnv* env, const char* s) {
    return env->NewStringUTF(s ? s : "");
}

static jstring format_rom_info(JNIEnv* env, const StormWiiURomInfo& info) {
    char buf[512];
    std::snprintf(buf, sizeof(buf),
                  "%d\t%s\t%s\t%s\t%s\t%u\t%s\t%u\t%u\t%s\t%d\t%llu\t%d",
                  info.platform, info.title, info.game_code, info.maker, info.region,
                  info.crc32, info.md5, info.rom_size, info.hw_flags, info.active_core,
                  info.title_version, static_cast<unsigned long long>(info.title_id), info.format_type);
    return safe_utf(env, buf);
}

extern "C" {

JNIEXPORT jstring JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeVersion(JNIEnv* env, jclass) {
    return safe_utf(env, storm_wii_u_version());
}

JNIEXPORT jlong JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeCreate(JNIEnv*, jclass) {
    return reinterpret_cast<jlong>(storm_wii_u_create());
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeDestroy(JNIEnv*, jclass, jlong handle) {
    storm_wii_u_destroy(reinterpret_cast<StormWiiUContext*>(handle));
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeReset(JNIEnv*, jclass, jlong handle) {
    storm_wii_u_reset(reinterpret_cast<StormWiiUContext*>(handle));
    storm::pp_bump_frame_seq();
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeLoadRomFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    int rc = storm_wii_u_load_rom_file(reinterpret_cast<StormWiiUContext*>(handle), jstring_to_std(env, path).c_str());
    if (rc == 0) storm::pp_bump_frame_seq();
    return rc;
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeLoadRomBuffer(JNIEnv* env, jclass, jlong handle, jbyteArray data, jstring name) {
    if (!data) return -1;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return -1;
    jbyte* ptr = env->GetByteArrayElements(data, nullptr);
    if (!ptr) return -1;
    int rc = storm_wii_u_load_rom_buffer(reinterpret_cast<StormWiiUContext*>(handle), ptr, static_cast<size_t>(len), jstring_to_std(env, name).c_str());
    env->ReleaseByteArrayElements(data, ptr, JNI_ABORT);
    if (rc == 0) storm::pp_bump_frame_seq();
    return rc;
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeUnloadRom(JNIEnv*, jclass, jlong handle) {
    storm_wii_u_unload_rom(reinterpret_cast<StormWiiUContext*>(handle));
}

JNIEXPORT jstring JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeInspectRomFile(JNIEnv* env, jclass, jstring path) {
    StormWiiURomInfo info{};
    if (storm_wii_u_inspect_rom_file(jstring_to_std(env, path).c_str(), &info) != 0) return nullptr;
    return format_rom_info(env, info);
}

JNIEXPORT jstring JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeInspectRomBuffer(JNIEnv* env, jclass, jbyteArray data, jstring name) {
    if (!data) return nullptr;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return nullptr;
    jbyte* ptr = env->GetByteArrayElements(data, nullptr);
    if (!ptr) return nullptr;
    StormWiiURomInfo info{};
    int rc = storm_wii_u_inspect_rom_buffer(ptr, static_cast<size_t>(len), jstring_to_std(env, name).c_str(), &info);
    env->ReleaseByteArrayElements(data, ptr, JNI_ABORT);
    if (rc != 0) return nullptr;
    return format_rom_info(env, info);
}

JNIEXPORT jstring JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeGetRomInfo(JNIEnv* env, jclass, jlong handle) {
    StormWiiURomInfo info{};
    if (storm_wii_u_get_rom_info(reinterpret_cast<const StormWiiUContext*>(handle), &info) != 0) return nullptr;
    return format_rom_info(env, info);
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetSystemPaths(JNIEnv* env, jclass, jlong handle, jstring mlc, jstring keys, jstring fonts) {
    return storm_wii_u_set_system_paths(reinterpret_cast<StormWiiUContext*>(handle),
                                        jstring_to_std(env, mlc).c_str(),
                                        jstring_to_std(env, keys).c_str(),
                                        jstring_to_std(env, fonts).c_str());
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativePreinitSystemPaths(JNIEnv* env, jclass, jstring mlc, jstring keys, jstring fonts) {
    return storm_wii_u_preinit_system_paths(jstring_to_std(env, mlc).c_str(),
                                            jstring_to_std(env, keys).c_str(),
                                            jstring_to_std(env, fonts).c_str());
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetConfig(
    JNIEnv*, jclass, jlong handle,
    jint compilerMode, jint regionMode, jint tvResMode, jint displayMode, jint fsr31Tier, jboolean asyncCompile,
    jint colorCorrectionMode, jint videoFilter, jint audioHighpass, jint audioInterp, jfloat masterVolume,
    jboolean rewindEnabled, jint rewindBufferMb, jint rewindInterval, jboolean drcEnabled, jfloat drcMaxSkew, jint optProfile) {
    StormWiiUConfig cfg{};
    storm_wii_u_get_default_config(&cfg);
    cfg.compiler_mode = compilerMode;
    cfg.region_mode = regionMode;
    cfg.tv_resolution_mode = tvResMode;
    cfg.display_mode = displayMode;
    cfg.fsr31_quality_tier = fsr31Tier;
    cfg.async_shader_compile = asyncCompile ? 1 : 0;
    cfg.color_correction_mode = colorCorrectionMode;
    cfg.video_filter = videoFilter;
    cfg.audio_highpass_mode = audioHighpass;
    cfg.audio_interp_mode = audioInterp;
    cfg.master_volume = masterVolume;
    cfg.rewind_enabled = rewindEnabled ? 1 : 0;
    cfg.rewind_buffer_mb = rewindBufferMb;
    cfg.rewind_interval = rewindInterval;
    cfg.dynamic_rate_control = drcEnabled ? 1 : 0;
    cfg.drc_max_skew = drcMaxSkew;
    cfg.optimization_profile = optProfile;
    return storm_wii_u_set_config(reinterpret_cast<StormWiiUContext*>(handle), &cfg);
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetKeys(JNIEnv*, jclass, jlong handle, jint mask) {
    storm_wii_u_set_keys(reinterpret_cast<StormWiiUContext*>(handle), static_cast<uint32_t>(mask));
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetPlayerKeys(JNIEnv*, jclass, jlong handle, jint player, jint mask) {
    storm_wii_u_set_player_keys(reinterpret_cast<StormWiiUContext*>(handle), player, static_cast<uint32_t>(mask));
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetPlayerInput(JNIEnv*, jclass, jlong handle, jint player, jint mask, jfloat lx, jfloat ly, jfloat rx, jfloat ry) {
    storm_wii_u_set_player_input(reinterpret_cast<StormWiiUContext*>(handle), player, static_cast<uint32_t>(mask), lx, ly, rx, ry);
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetVpadInput(
    JNIEnv*, jclass, jlong handle, jint buttons,
    jfloat lx, jfloat ly, jfloat rx, jfloat ry,
    jfloat tx, jfloat ty, jboolean tdown,
    jfloat gx, jfloat gy, jfloat gz, jfloat ax, jfloat ay, jfloat az) {
    storm_wii_u_set_vpad_input(reinterpret_cast<StormWiiUContext*>(handle),
                               static_cast<uint32_t>(buttons), lx, ly, rx, ry,
                               tx, ty, tdown ? 1 : 0, gx, gy, gz, ax, ay, az);
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetDrcSwap(JNIEnv*, jclass, jlong handle, jboolean showDrc) {
    storm_wii_u_set_drc_swap(reinterpret_cast<StormWiiUContext*>(handle), showDrc ? 1 : 0);
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeRunFrame(JNIEnv*, jclass, jlong handle) {
    storm::android_audio_poll_xrun();
    int rc = storm_wii_u_run_frame(reinterpret_cast<StormWiiUContext*>(handle));
    if (rc == 0) storm::pp_bump_frame_seq();
    return rc;
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetFastForward(JNIEnv*, jclass, jlong handle, jfloat mult) {
    storm_wii_u_set_fast_forward(reinterpret_cast<StormWiiUContext*>(handle), mult);
}

JNIEXPORT jfloat JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeGetVideoInfo(JNIEnv* env, jclass, jlong handle, jintArray outWH) {
    int w = 0, h = 0; float fps = 60.0f;
    storm_wii_u_get_video_info(reinterpret_cast<const StormWiiUContext*>(handle), &w, &h, &fps);
    if (outWH && env->GetArrayLength(outWH) >= 2) {
        jint vals[2] = {w, h};
        env->SetIntArrayRegion(outWH, 0, 2, vals);
    }
    return fps;
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeCopyFrame(JNIEnv* env, jclass, jlong handle, jintArray dstPixels, jint stride, jint fmt) {
    if (!dstPixels) return -1;
    jint* ptr = env->GetIntArrayElements(dstPixels, nullptr);
    if (!ptr) return -1;
    int rc = storm_wii_u_copy_frame(reinterpret_cast<StormWiiUContext*>(handle), reinterpret_cast<uint32_t*>(ptr), stride, fmt);
    env->ReleaseIntArrayElements(dstPixels, ptr, 0);
    return rc;
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeCopyDrcFrame(JNIEnv* env, jclass, jlong handle, jintArray dstPixels, jint stride, jint fmt) {
    if (!dstPixels) return -1;
    jint* ptr = env->GetIntArrayElements(dstPixels, nullptr);
    if (!ptr) return -1;
    int rc = storm_wii_u_copy_drc_frame(reinterpret_cast<StormWiiUContext*>(handle), reinterpret_cast<uint32_t*>(ptr), stride, fmt);
    env->ReleaseIntArrayElements(dstPixels, ptr, 0);
    return rc;
}

JNIEXPORT jboolean JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeAudioStart(JNIEnv*, jclass, jlong handle) {
    return storm::android_audio_start(reinterpret_cast<StormWiiUContext*>(handle)) ? JNI_TRUE : JNI_FALSE;
}
JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeAudioStop(JNIEnv*, jclass) { storm::android_audio_stop(); }
JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeAudioPause(JNIEnv*, jclass, jboolean paused) { storm::android_audio_pause(paused != JNI_FALSE); }
JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetRewindActive(JNIEnv*, jclass, jlong handle, jboolean active) {
    storm_wii_u_set_rewind_active(reinterpret_cast<StormWiiUContext*>(handle), active ? 1 : 0);
}
JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetRunAheadFrames(JNIEnv*, jclass, jlong handle, jint frames) {
    storm_wii_u_set_run_ahead(reinterpret_cast<StormWiiUContext*>(handle), static_cast<int>(frames));
}
JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeFlushRewindAudio(JNIEnv*, jclass, jlong handle) {
    storm_wii_u_flush_rewind_audio(reinterpret_cast<StormWiiUContext*>(handle));
}

JNIEXPORT void JNICALL
Java_ru_stormgames_wiiu_NativeCore_nativeSetAudioLatencyMs(JNIEnv*, jclass, jlong handle, jint latencyMs) {
    storm::android_audio_set_latency_ms(static_cast<int>(latencyMs));
    if (handle != 0) {
        storm_wii_u_set_audio_latency_ms(reinterpret_cast<StormWiiUContext*>(handle), static_cast<int>(latencyMs));
    }
}

JNIEXPORT void JNICALL
Java_ru_stormgames_wiiu_NativeCore_nativeSetAudioStereoPanorama(JNIEnv*, jclass, jlong handle, jint level) {
    storm::android_audio_set_stereo_panorama(static_cast<int>(level));
    if (handle != 0) {
        storm_wii_u_set_audio_stereo_panorama(reinterpret_cast<StormWiiUContext*>(handle), static_cast<int>(level));
    }
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeRewindStep(JNIEnv*, jclass, jlong handle) {
    int rc = storm_wii_u_rewind_step(reinterpret_cast<StormWiiUContext*>(handle));
    if (rc == 0) storm::pp_bump_frame_seq();
    return rc;
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeRewindStepSpeed(JNIEnv*, jclass, jlong handle, jfloat speedMult) {
    int rc = storm_wii_u_rewind_step_speed(reinterpret_cast<StormWiiUContext*>(handle), speedMult);
    if (rc == 0) storm::pp_bump_frame_seq();
    return rc;
}
JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeRewindAvailableFrames(JNIEnv*, jclass, jlong handle) {
    return storm_wii_u_rewind_available_frames(reinterpret_cast<const StormWiiUContext*>(handle));
}
JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSaveStateFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    return storm_wii_u_save_state_file(reinterpret_cast<StormWiiUContext*>(handle), jstring_to_std(env, path).c_str());
}
JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeLoadStateFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    int rc = storm_wii_u_load_state_file(reinterpret_cast<StormWiiUContext*>(handle), jstring_to_std(env, path).c_str());
    if (rc == 0) storm::pp_bump_frame_seq();
    return rc;
}
JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSaveSramFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    return storm_wii_u_save_sram_file(reinterpret_cast<StormWiiUContext*>(handle), jstring_to_std(env, path).c_str());
}
JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeLoadSramFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    return storm_wii_u_load_sram_file(reinterpret_cast<StormWiiUContext*>(handle), jstring_to_std(env, path).c_str());
}
JNIEXPORT jboolean JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeIsSramDirty(JNIEnv*, jclass, jlong handle) {
    return storm_wii_u_is_sram_dirty(reinterpret_cast<const StormWiiUContext*>(handle)) != 0 ? JNI_TRUE : JNI_FALSE;
}
JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeCheatsClear(JNIEnv*, jclass, jlong handle) {
    storm_wii_u_cheats_clear(reinterpret_cast<StormWiiUContext*>(handle));
}
JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeCheatAdd(JNIEnv* env, jclass, jlong handle, jstring name, jstring code, jboolean enabled) {
    return storm_wii_u_cheat_add(reinterpret_cast<StormWiiUContext*>(handle), jstring_to_std(env, name).c_str(), jstring_to_std(env, code).c_str(), enabled ? 1 : 0);
}
JNIEXPORT jstring JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeComputeRaHash(JNIEnv* env, jclass, jstring path, jint plat) {
    char hash[33]{};
    if (storm_wii_u_compute_ra_hash(jstring_to_std(env, path).c_str(), plat, hash) != 0) return nullptr;
    return safe_utf(env, hash);
}

JNIEXPORT jboolean JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeGlesInit(JNIEnv* env, jclass, jstring src) {
    return storm::gles_init(jstring_to_std(env, src)) ? JNI_TRUE : JNI_FALSE;
}
JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeGlesResize(JNIEnv*, jclass, jint w, jint h) { storm::gles_resize(w, h); }
JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeGlesSetRotation(JNIEnv*, jclass, jint deg) { storm::gles_set_rotation(deg); }
JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeGlesRender(
    JNIEnv*, jclass, jlong handle, jint vpX, jint vpY, jint vpW, jint vpH,
    jint displayMode, jfloat ghosting, jfloat ccStrength, jboolean isGrayscale, jboolean intScale) {
    const uint32_t* ptr = nullptr; int w = 0, h = 0;
    if (storm_wii_u_get_raw_frame_rgba(reinterpret_cast<const StormWiiUContext*>(handle), &ptr, &w, &h) == 0 && ptr) {
        storm::gles_render(ptr, w, h, vpX, vpY, vpW, vpH, displayMode, ghosting, ccStrength, isGrayscale != JNI_FALSE, intScale != JNI_FALSE);
    }
}
JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeGlesDestroy(JNIEnv*, jclass) { storm::gles_destroy(); }

JNIEXPORT jboolean JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeIsVulkanSupported(JNIEnv*, jclass) {
    std::string dev;
    return storm::vk_probe_support(dev) ? JNI_TRUE : JNI_FALSE;
}
JNIEXPORT jstring JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeGetVulkanDeviceName(JNIEnv* env, jclass) {
    return safe_utf(env, storm::vk_device_name().c_str());
}
JNIEXPORT jstring JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeGetVulkanInfo(JNIEnv* env, jclass) {
    std::string dev, dver, iver;
    storm::vk_probe_info(dev, dver, iver);
    std::string res = dev + "|" + dver + "|" + iver + "|" + storm::vk_last_driver_info();
    return safe_utf(env, res.c_str());
}
JNIEXPORT jboolean JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeVkInit(JNIEnv* env, jclass, jobject surface, jstring driver, jstring libDir, jstring tmpDir) {
    ANativeWindow* win = surface ? ANativeWindow_fromSurface(env, surface) : nullptr;
    if (!win) return JNI_FALSE;
    bool ok = storm::vk_init(win, jstring_to_std(env, driver), jstring_to_std(env, libDir), jstring_to_std(env, tmpDir));
    if (!ok) ANativeWindow_release(win);
    return ok ? JNI_TRUE : JNI_FALSE;
}
JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeVkResize(JNIEnv*, jclass, jint w, jint h) { storm::vk_resize(w, h); }
JNIEXPORT jboolean JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeVkRender(
    JNIEnv*, jclass, jlong handle, jint vpX, jint vpY, jint vpW, jint vpH,
    jint displayMode, jint rotDeg, jfloat ghosting, jfloat ccStrength, jboolean isGrayscale, jboolean intScale) {
    const uint32_t* ptr = nullptr; int w = 0, h = 0;
    if (storm_wii_u_get_raw_frame_rgba(reinterpret_cast<const StormWiiUContext*>(handle), &ptr, &w, &h) != 0 || !ptr) return JNI_FALSE;
    return storm::vk_render(ptr, w, h, vpX, vpY, vpW, vpH, displayMode, rotDeg, ghosting, ccStrength, isGrayscale != JNI_FALSE, intScale != JNI_FALSE) ? JNI_TRUE : JNI_FALSE;
}
JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeVkDestroy(JNIEnv*, jclass) { storm::vk_destroy(); }

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetPostProcess(JNIEnv*, jclass, jint fsrMode, jfloat rcasSharpness, jint fsrQuality, jboolean frameGen) {
    auto& st = storm::post_process_state();
    st.fsr_mode.store(fsrMode, std::memory_order_relaxed);
    st.rcas_sharpness.store(rcasSharpness, std::memory_order_relaxed);
    st.fsr_quality.store(fsrQuality, std::memory_order_relaxed);
    st.frame_gen_enabled.store(frameGen != JNI_FALSE, std::memory_order_relaxed);
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetCacheDir(JNIEnv* env, jclass, jstring dir) {
    std::string d = jstring_to_std(env, dir);
    storm::gles_set_cache_dir(d);
    storm::vk_set_cache_dir(d);
}

// ============================================================================
// DRC Companion Client JNI (Android Mobile 2nd Screen -> PC Host)
// ============================================================================
JNIEXPORT jlong JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeDrcClientCreate(JNIEnv*, jclass) {
    return reinterpret_cast<jlong>(storm_drc_client_create());
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeDrcClientDestroy(JNIEnv*, jclass, jlong client) {
    storm_drc_client_destroy(reinterpret_cast<StormDrcClientHandle*>(client));
}

JNIEXPORT jobjectArray JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeDrcClientDiscover(JNIEnv* env, jclass, jint timeoutMs, jint discoveryPort) {
    StormDrcDiscoveredHost hosts[16]{};
    int n = storm_drc_client_discover_hosts(hosts, 16, static_cast<uint32_t>(timeoutMs), static_cast<uint16_t>(discoveryPort));
    if (n < 0) n = 0;
    jclass strCls = env->FindClass("java/lang/String");
    if (!strCls || env->ExceptionCheck()) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        return nullptr;
    }
    jobjectArray arr = env->NewObjectArray(n, strCls, nullptr);
    if (!arr || env->ExceptionCheck()) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        return nullptr;
    }
    for (int i = 0; i < n; ++i) {
        char line[192];
        std::snprintf(line, sizeof(line), "%s|%u|%s", hosts[i].ip, hosts[i].stream_port, hosts[i].host_name);
        jstring js = env->NewStringUTF(line);
        if (js) {
            env->SetObjectArrayElement(arr, i, js);
            env->DeleteLocalRef(js);
        }
    }
    return arr;
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeDrcClientConnectTcp(JNIEnv* env, jclass, jlong client, jstring hostIp, jint port) {
    return storm_drc_client_connect_tcp(reinterpret_cast<StormDrcClientHandle*>(client), jstring_to_std(env, hostIp).c_str(), static_cast<uint16_t>(port));
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeDrcClientDisconnect(JNIEnv*, jclass, jlong client) {
    storm_drc_client_disconnect(reinterpret_cast<StormDrcClientHandle*>(client));
}

JNIEXPORT jboolean JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeDrcClientIsConnected(JNIEnv*, jclass, jlong client) {
    return storm_drc_client_is_connected(reinterpret_cast<const StormDrcClientHandle*>(client)) != 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeDrcClientPushRelayBytes(JNIEnv* env, jclass, jlong client, jbyteArray bytes) {
    if (!bytes) return -1;
    jsize len = env->GetArrayLength(bytes);
    if (len <= 0) return -1;
    jbyte* ptr = env->GetByteArrayElements(bytes, nullptr);
    if (!ptr) return -1;
    int rc = storm_drc_client_push_relay_bytes(reinterpret_cast<StormDrcClientHandle*>(client), reinterpret_cast<const uint8_t*>(ptr), static_cast<size_t>(len));
    env->ReleaseByteArrayElements(bytes, ptr, JNI_ABORT);
    return rc;
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeDrcClientPoll(JNIEnv*, jclass, jlong client, jint timeoutMs) {
    storm_drc_client_poll(reinterpret_cast<StormDrcClientHandle*>(client), static_cast<uint32_t>(timeoutMs));
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeDrcClientSendInput(
    JNIEnv*, jclass, jlong client, jfloat tx, jfloat ty, jboolean tdown, jint buttons,
    jfloat lx, jfloat ly, jfloat rx, jfloat ry) {
    return storm_drc_client_send_input(reinterpret_cast<StormDrcClientHandle*>(client),
                                       tx, ty, tdown ? 1 : 0, static_cast<uint32_t>(buttons),
                                       lx, ly, rx, ry);
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeDrcClientSendGyroAccel(
    JNIEnv*, jclass, jlong client, jfloat gx, jfloat gy, jfloat gz, jfloat ax, jfloat ay, jfloat az) {
    return storm_drc_client_send_gyro_accel(reinterpret_cast<StormDrcClientHandle*>(client), gx, gy, gz, ax, ay, az);
}

JNIEXPORT jlong JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeDrcClientCopyFrame(JNIEnv* env, jclass, jlong client, jintArray dstRgba854x480) {
    if (!dstRgba854x480 || env->GetArrayLength(dstRgba854x480) < 854 * 480) return -1;
    jint* ptr = env->GetIntArrayElements(dstRgba854x480, nullptr);
    if (!ptr) return -1;
    uint64_t frames = 0;
    int rc = storm_drc_client_copy_frame(reinterpret_cast<const StormDrcClientHandle*>(client), reinterpret_cast<uint32_t*>(ptr), &frames);
    env->ReleaseIntArrayElements(dstRgba854x480, ptr, 0);
    return (rc == 0) ? static_cast<jlong>(frames) : -1L;
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeDrcClientPopAudio(JNIEnv* env, jclass, jlong client, jshortArray dstPcm, jint maxFrames) {
    if (!dstPcm || maxFrames <= 0) return 0;
    jshort* ptr = env->GetShortArrayElements(dstPcm, nullptr);
    if (!ptr) return 0;
    uint32_t sr = 0; uint16_t ch = 0;
    int frames = storm_drc_client_pop_audio(reinterpret_cast<StormDrcClientHandle*>(client), reinterpret_cast<int16_t*>(ptr), maxFrames, &sr, &ch);
    env->ReleaseShortArrayElements(dstPcm, ptr, 0);
    return frames;
}

// ============================================================================
// Memory, RAM Search, Upscale, Performance, PostProcess, ADPF & Librashader
// ============================================================================
JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeReadMemory(JNIEnv* env, jclass, jlong handle, jint region, jint addr, jbyteArray dst) {
    if (!dst) return 0;
    jsize len = env->GetArrayLength(dst);
    if (len <= 0) return 0;
    std::vector<uint8_t> buf(static_cast<size_t>(len), 0);
    size_t readBytes = storm_wii_u_read_memory(reinterpret_cast<const StormWiiUContext*>(handle), region, static_cast<uint32_t>(addr), buf.data(), buf.size());
    if (readBytes > 0) {
        env->SetByteArrayRegion(dst, 0, static_cast<jsize>(readBytes), reinterpret_cast<const jbyte*>(buf.data()));
    }
    return static_cast<jint>(readBytes);
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeWriteMemory(JNIEnv*, jclass, jlong handle, jint region, jint addr, jint value, jint sizeBytes) {
    if (sizeBytes != 1 && sizeBytes != 2 && sizeBytes != 4) return -1;
    uint8_t bytes[4]{};
    const uint32_t u = static_cast<uint32_t>(value);
    bytes[0] = static_cast<uint8_t>(u & 0xFFu);
    bytes[1] = static_cast<uint8_t>((u >> 8) & 0xFFu);
    bytes[2] = static_cast<uint8_t>((u >> 16) & 0xFFu);
    bytes[3] = static_cast<uint8_t>((u >> 24) & 0xFFu);
    return storm_wii_u_write_memory(reinterpret_cast<StormWiiUContext*>(handle), region, static_cast<uint32_t>(addr), bytes, static_cast<size_t>(sizeBytes));
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeMemSearchReset(JNIEnv*, jclass, jlong handle, jint region, jint valueSize) {
    return storm_wii_u_mem_search_reset(reinterpret_cast<StormWiiUContext*>(handle), region, valueSize);
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeMemSearchFilter(JNIEnv*, jclass, jlong handle, jint cmpOp, jint targetValue) {
    return storm_wii_u_mem_search_filter(reinterpret_cast<StormWiiUContext*>(handle), cmpOp, static_cast<uint32_t>(targetValue));
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeMemSearchGetResults(JNIEnv* env, jclass, jlong handle, jintArray outAddrs, jintArray outVals) {
    if (!outAddrs || !outVals) return 0;
    const int cap = std::min(env->GetArrayLength(outAddrs), env->GetArrayLength(outVals));
    if (cap <= 0) return 0;
    std::vector<uint32_t> addrs(static_cast<size_t>(cap), 0);
    std::vector<uint32_t> vals(static_cast<size_t>(cap), 0);
    int n = storm_wii_u_mem_search_get_results(reinterpret_cast<const StormWiiUContext*>(handle), addrs.data(), vals.data(), cap);
    if (n > 0) {
        env->SetIntArrayRegion(outAddrs, 0, n, reinterpret_cast<const jint*>(addrs.data()));
        env->SetIntArrayRegion(outVals, 0, n, reinterpret_cast<const jint*>(vals.data()));
    }
    return n;
}

JNIEXPORT jstring JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeComputeRaHashBuffer(JNIEnv* env, jclass, jbyteArray data, jint plat) {
    if (!data) return nullptr;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return nullptr;
    jbyte* ptr = env->GetByteArrayElements(data, nullptr);
    if (!ptr) return nullptr;
    char hash[33]{};
    int rc = storm_wii_u_compute_ra_hash_buffer(ptr, static_cast<size_t>(len), plat, hash);
    env->ReleaseByteArrayElements(data, ptr, JNI_ABORT);
    return (rc == 0) ? safe_utf(env, hash) : nullptr;
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetUpscale(JNIEnv*, jclass, jlong handle, jint scale, jint mode) {
    storm_wii_u_set_upscale(reinterpret_cast<StormWiiUContext*>(handle), scale, mode);
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetPerformance(JNIEnv*, jclass, jlong handle, jint cpuOverclockPct, jint frameSkip) {
    storm_wii_u_set_performance(reinterpret_cast<StormWiiUContext*>(handle), cpuOverclockPct, frameSkip);
}

JNIEXPORT jboolean JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeIsLibrashaderAvailable(JNIEnv*, jclass) {
    return storm::librashader_is_available() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeGetLibrashaderStatus(JNIEnv* env, jclass) {
    return safe_utf(env, storm::librashader_status().c_str());
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetRetroArchShader(JNIEnv* env, jclass, jstring presetPath) {
    storm::librashader_set_preset(jstring_to_std(env, presetPath));
}

JNIEXPORT jboolean JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeRenderSlangPresetPreview(
    JNIEnv* env, jclass,
    jintArray srcArgb, jint srcW, jint srcH,
    jstring presetPath,
    jintArray dstArgb, jint dstW, jint dstH,
    jint colorCorrectionMode) {
    if (!srcArgb || !dstArgb || srcW <= 0 || srcH <= 0 || dstW <= 0 || dstH <= 0) return JNI_FALSE;
    const jsize srcLen = env->GetArrayLength(srcArgb);
    const jsize dstLen = env->GetArrayLength(dstArgb);
    if (srcLen < srcW * srcH || dstLen < dstW * dstH) return JNI_FALSE;
    jint* srcPtr = env->GetIntArrayElements(srcArgb, nullptr);
    jint* dstPtr = env->GetIntArrayElements(dstArgb, nullptr);
    bool ok = false;
    if (srcPtr && dstPtr) {
        ok = storm::StormOffscreenSlangPreviewer::instance().render(
            srcPtr, srcW, srcH,
            jstring_to_std(env, presetPath),
            dstPtr, dstW, dstH,
            colorCorrectionMode);
    }
    if (srcPtr) env->ReleaseIntArrayElements(srcArgb, srcPtr, JNI_ABORT);
    if (dstPtr) env->ReleaseIntArrayElements(dstArgb, dstPtr, ok ? 0 : JNI_ABORT);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeReleaseSlangPreviewer(JNIEnv*, jclass) {
    storm::StormOffscreenSlangPreviewer::instance().release();
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetEmulationThreadTuning(JNIEnv*, jclass, jboolean pinBigCores, jboolean adpfEnabled) {
    storm::pin_current_thread_to_big_cores(pinBigCores != JNI_FALSE);
    static storm::AdpfHintSession s_adpf;
    if (adpfEnabled != JNI_FALSE) {
        s_adpf.begin_session(0, 16666667LL);
    } else {
        s_adpf.close_session();
    }
}

JNIEXPORT jstring JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeGetVulkanInfoWithDriver(
    JNIEnv* env, jclass, jstring customDriverPath, jstring nativeLibDir, jstring tmpDir) {
    std::string dev, dver, iver;
    storm::vk_probe_info(dev, dver, iver, jstring_to_std(env, customDriverPath), jstring_to_std(env, nativeLibDir), jstring_to_std(env, tmpDir));
    std::string res = dev + "|" + dver + "|" + iver + "|" + storm::vk_last_driver_info();
    return safe_utf(env, res.c_str());
}

JNIEXPORT jstring JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeGetGlesVersion(JNIEnv* env, jclass) {
    return safe_utf(env, storm::gles_get_version_string().c_str());
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetFrameGenAlpha(JNIEnv*, jclass, jfloat alpha) {
    storm::post_process_state().frame_gen_alpha.store(std::clamp(alpha, 0.0f, 1.0f), std::memory_order_relaxed);
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetDepth3d(JNIEnv*, jclass, jint mode, jfloat strength) {
    auto& st = storm::post_process_state();
    st.depth_3d_mode.store(std::clamp(mode, 0, 3), std::memory_order_relaxed);
    st.depth_3d_strength.store(std::clamp(strength, 0.0f, 1.0f), std::memory_order_relaxed);
}

JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeSetDepth3dTilt(JNIEnv*, jclass, jfloat tiltX, jfloat tiltY) {
    auto& st = storm::post_process_state();
    st.depth_tilt_x.store(std::clamp(tiltX, -1.0f, 1.0f), std::memory_order_relaxed);
    st.depth_tilt_y.store(std::clamp(tiltY, -1.0f, 1.0f), std::memory_order_relaxed);
}

// ============================================================================
// RetroAchievements Runtime JNI
// ============================================================================
static jobjectArray make_url_post_pair(JNIEnv* env, const char* url, const char* post) {
    jclass strCls = env->FindClass("java/lang/String");
    if (!strCls || env->ExceptionCheck()) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        return nullptr;
    }
    jobjectArray arr = env->NewObjectArray(2, strCls, nullptr);
    if (!arr || env->ExceptionCheck()) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        return nullptr;
    }
    jstring jUrl = safe_utf(env, url);
    jstring jPost = safe_utf(env, post);
    if (jUrl) { env->SetObjectArrayElement(arr, 0, jUrl); env->DeleteLocalRef(jUrl); }
    if (jPost) { env->SetObjectArrayElement(arr, 1, jPost); env->DeleteLocalRef(jPost); }
    return arr;
}

JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_setHardcoreMode(JNIEnv*, jclass, jlong ctx, jboolean enabled) {
    return storm_wii_u_set_hardcore_mode(reinterpret_cast<StormWiiUContext*>(ctx), enabled ? 1 : 0);
}
JNIEXPORT jboolean JNICALL Java_ru_stormgames_wiiu_NativeCore_isHardcoreMode(JNIEnv*, jclass, jlong ctx) {
    return storm_wii_u_get_hardcore_mode(reinterpret_cast<const StormWiiUContext*>(ctx)) != 0 ? JNI_TRUE : JNI_FALSE;
}
JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_raReset(JNIEnv*, jclass, jlong ctx) {
    storm_wii_u_ra_reset(reinterpret_cast<StormWiiUContext*>(ctx));
}
JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_raClearAll(JNIEnv*, jclass, jlong ctx) {
    storm_wii_u_ra_clear_all(reinterpret_cast<StormWiiUContext*>(ctx));
}
JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_raActivateAchievement(JNIEnv* env, jclass, jlong ctx, jint id, jstring memAddr) {
    return storm_wii_u_ra_activate_achievement(reinterpret_cast<StormWiiUContext*>(ctx), static_cast<uint32_t>(id), jstring_to_std(env, memAddr).c_str());
}
JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_raDeactivateAchievement(JNIEnv*, jclass, jlong ctx, jint id) {
    storm_wii_u_ra_deactivate_achievement(reinterpret_cast<StormWiiUContext*>(ctx), static_cast<uint32_t>(id));
}
JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_raActivateLeaderboard(JNIEnv* env, jclass, jlong ctx, jint id, jstring memAddr, jstring format) {
    return storm_wii_u_ra_activate_leaderboard(reinterpret_cast<StormWiiUContext*>(ctx), static_cast<uint32_t>(id),
                                               jstring_to_std(env, memAddr).c_str(), jstring_to_std(env, format).c_str());
}
JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_raDeactivateLeaderboard(JNIEnv*, jclass, jlong ctx, jint id) {
    storm_wii_u_ra_deactivate_leaderboard(reinterpret_cast<StormWiiUContext*>(ctx), static_cast<uint32_t>(id));
}
JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_raActivateRichPresence(JNIEnv* env, jclass, jlong ctx, jstring script) {
    return storm_wii_u_ra_activate_rich_presence(reinterpret_cast<StormWiiUContext*>(ctx), jstring_to_std(env, script).c_str());
}
JNIEXPORT jstring JNICALL Java_ru_stormgames_wiiu_NativeCore_raPollEvent(JNIEnv* env, jclass, jlong ctx) {
    StormWiiURaEvent ev{};
    if (storm_wii_u_ra_poll_event(reinterpret_cast<StormWiiUContext*>(ctx), &ev) <= 0) return nullptr;
    char line[192];
    std::snprintf(line, sizeof(line), "%d|%u|%d|%d|%s", ev.type, ev.id, ev.value, ev.target, ev.formatted);
    return safe_utf(env, line);
}
JNIEXPORT jstring JNICALL Java_ru_stormgames_wiiu_NativeCore_raGetRichPresence(JNIEnv* env, jclass, jlong ctx) {
    char buf[512]{};
    if (storm_wii_u_ra_get_rich_presence(reinterpret_cast<StormWiiUContext*>(ctx), buf, sizeof(buf)) <= 0) return nullptr;
    return safe_utf(env, buf);
}
JNIEXPORT jlong JNICALL Java_ru_stormgames_wiiu_NativeCore_raGetAchievementMeasured(JNIEnv*, jclass, jlong ctx, jint id) {
    uint32_t val = 0, target = 0;
    if (storm_wii_u_ra_get_achievement_measured(reinterpret_cast<const StormWiiUContext*>(ctx), static_cast<uint32_t>(id), &val, &target) != 0) return 0L;
    return (static_cast<jlong>(val) << 32) | static_cast<jlong>(target);
}
JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_raGetAchievementState(JNIEnv*, jclass, jlong ctx, jint id) {
    return storm_wii_u_ra_get_achievement_state(reinterpret_cast<const StormWiiUContext*>(ctx), static_cast<uint32_t>(id));
}
JNIEXPORT jbyteArray JNICALL Java_ru_stormgames_wiiu_NativeCore_raSerializeProgress(JNIEnv* env, jclass, jlong ctx) {
    std::vector<uint8_t> buf(65536u, 0);
    int written = storm_wii_u_ra_serialize_progress(reinterpret_cast<const StormWiiUContext*>(ctx), buf.data(), static_cast<int>(buf.size()));
    if (written <= 0) return nullptr;
    jbyteArray arr = env->NewByteArray(written);
    if (!arr) return nullptr;
    env->SetByteArrayRegion(arr, 0, written, reinterpret_cast<const jbyte*>(buf.data()));
    return arr;
}
JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_raDeserializeProgress(JNIEnv* env, jclass, jlong ctx, jbyteArray data) {
    if (!data) return -1;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return -1;
    jbyte* ptr = env->GetByteArrayElements(data, nullptr);
    if (!ptr) return -1;
    int rc = storm_wii_u_ra_deserialize_progress(reinterpret_cast<StormWiiUContext*>(ctx), reinterpret_cast<const uint8_t*>(ptr), len);
    env->ReleaseByteArrayElements(data, ptr, JNI_ABORT);
    return rc;
}
JNIEXPORT jobjectArray JNICALL Java_ru_stormgames_wiiu_NativeCore_raBuildLoginRequest(JNIEnv* env, jclass, jstring u, jstring p, jstring tok) {
    char url[512]{}, post[1024]{};
    if (storm_wii_u_ra_build_login_request(jstring_to_std(env, u).c_str(), jstring_to_std(env, p).c_str(), jstring_to_std(env, tok).c_str(),
                                           url, sizeof(url), post, sizeof(post)) != 0) return nullptr;
    return make_url_post_pair(env, url, post);
}
JNIEXPORT jobjectArray JNICALL Java_ru_stormgames_wiiu_NativeCore_raBuildStartSessionRequest(JNIEnv* env, jclass, jstring u, jstring tok, jint gid, jstring hash, jboolean hc) {
    char url[512]{}, post[1024]{};
    if (storm_wii_u_ra_build_start_session_request(jstring_to_std(env, u).c_str(), jstring_to_std(env, tok).c_str(),
                                                   static_cast<uint32_t>(gid), jstring_to_std(env, hash).c_str(), hc ? 1 : 0,
                                                   url, sizeof(url), post, sizeof(post)) != 0) return nullptr;
    return make_url_post_pair(env, url, post);
}
JNIEXPORT jobjectArray JNICALL Java_ru_stormgames_wiiu_NativeCore_raBuildAwardRequest(JNIEnv* env, jclass, jstring u, jstring tok, jint aid, jboolean hc, jstring hash) {
    char url[512]{}, post[1024]{};
    if (storm_wii_u_ra_build_award_request(jstring_to_std(env, u).c_str(), jstring_to_std(env, tok).c_str(),
                                           static_cast<uint32_t>(aid), hc ? 1 : 0, jstring_to_std(env, hash).c_str(),
                                           url, sizeof(url), post, sizeof(post)) != 0) return nullptr;
    return make_url_post_pair(env, url, post);
}
JNIEXPORT jobjectArray JNICALL Java_ru_stormgames_wiiu_NativeCore_raBuildLboardRequest(JNIEnv* env, jclass, jstring u, jstring tok, jint lbid, jint score, jstring hash) {
    char url[512]{}, post[1024]{};
    if (storm_wii_u_ra_build_lboard_request(jstring_to_std(env, u).c_str(), jstring_to_std(env, tok).c_str(),
                                            static_cast<uint32_t>(lbid), score, jstring_to_std(env, hash).c_str(),
                                            url, sizeof(url), post, sizeof(post)) != 0) return nullptr;
    return make_url_post_pair(env, url, post);
}
JNIEXPORT jobjectArray JNICALL Java_ru_stormgames_wiiu_NativeCore_raBuildPingRequest(JNIEnv* env, jclass, jstring u, jstring tok, jint gid, jstring rp, jstring hash, jboolean hc) {
    char url[512]{}, post[2048]{};
    if (storm_wii_u_ra_build_ping_request(jstring_to_std(env, u).c_str(), jstring_to_std(env, tok).c_str(),
                                          static_cast<uint32_t>(gid), jstring_to_std(env, rp).c_str(),
                                          jstring_to_std(env, hash).c_str(), hc ? 1 : 0,
                                          url, sizeof(url), post, sizeof(post)) != 0) return nullptr;
    return make_url_post_pair(env, url, post);
}
JNIEXPORT jstring JNICALL Java_ru_stormgames_wiiu_NativeCore_raGetLoadedRomHash(JNIEnv* env, jclass, jlong ctx) {
    char hash[33]{};
    if (storm_wii_u_get_loaded_ra_hash(reinterpret_cast<const StormWiiUContext*>(ctx), hash) != 0) return nullptr;
    return safe_utf(env, hash);
}

// ============================================================================
// Unified 4-Mode Netplay JNI
// ============================================================================
JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeNetplayStartLocal(JNIEnv* env, jclass, jlong handle, jstring title) {
    return storm_wii_u_netplay_start_local(reinterpret_cast<StormWiiUContext*>(handle), jstring_to_std(env, title).c_str());
}
JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeNetplayStartLanHost(JNIEnv* env, jclass, jlong handle, jstring title, jstring room, jint port) {
    return storm_wii_u_netplay_start_lan_host(reinterpret_cast<StormWiiUContext*>(handle), jstring_to_std(env, title).c_str(), jstring_to_std(env, room).c_str(), static_cast<uint16_t>(port));
}
JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeNetplayStartLanClient(JNIEnv* env, jclass, jlong handle, jstring ip, jint port) {
    return storm_wii_u_netplay_start_lan_client(reinterpret_cast<StormWiiUContext*>(handle), jstring_to_std(env, ip).c_str(), static_cast<uint16_t>(port));
}
JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeNetplayStartInternet(JNIEnv* env, jclass, jlong handle, jint mode, jstring roomCode, jint playerSlot, jstring gameTitle) {
    return storm_wii_u_netplay_start_internet(reinterpret_cast<StormWiiUContext*>(handle), mode, jstring_to_std(env, roomCode).c_str(),
                                              playerSlot, jstring_to_std(env, gameTitle).c_str(), nullptr, nullptr);
}
JNIEXPORT jobjectArray JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeNetplayDiscoverLan(JNIEnv* env, jclass, jint timeoutMs) {
    StormNetplayLanRoom rooms[16]{};
    int n = storm_wii_u_netplay_discover_lan(rooms, 16, timeoutMs);
    if (n < 0) n = 0;
    jclass strCls = env->FindClass("java/lang/String");
    if (!strCls || env->ExceptionCheck()) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        return nullptr;
    }
    jobjectArray arr = env->NewObjectArray(n, strCls, nullptr);
    if (!arr || env->ExceptionCheck()) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        return nullptr;
    }
    for (int i = 0; i < n; ++i) {
        char line[320];
        std::snprintf(line, sizeof(line), "%s|%u|%s|%s|%s|%d",
                      rooms[i].host_ip, rooms[i].port, rooms[i].room_name,
                      rooms[i].emulator, rooms[i].game_title, rooms[i].player_count);
        jstring js = env->NewStringUTF(line);
        if (js) {
            env->SetObjectArrayElement(arr, i, js);
            env->DeleteLocalRef(js);
        }
    }
    return arr;
}
JNIEXPORT jint JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeNetplayPushRelayPacket(
    JNIEnv* env, jclass, jlong handle, jint frame, jint channel, jint playerSlot, jint flags, jbyteArray payload) {
    const uint8_t* ptr = nullptr;
    jsize len = 0;
    jbyte* elems = nullptr;
    if (payload) {
        len = env->GetArrayLength(payload);
        if (len > 0) {
            elems = env->GetByteArrayElements(payload, nullptr);
            if (!elems) return -1;
            ptr = reinterpret_cast<const uint8_t*>(elems);
        }
    }
    int rc = storm_wii_u_netplay_push_relay_packet(reinterpret_cast<StormWiiUContext*>(handle),
                                                   static_cast<uint32_t>(frame), static_cast<uint16_t>(channel),
                                                   static_cast<uint8_t>(playerSlot), static_cast<uint8_t>(flags),
                                                   ptr, static_cast<uint16_t>(len));
    if (elems) env->ReleaseByteArrayElements(payload, elems, JNI_ABORT);
    return rc;
}
JNIEXPORT jstring JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeNetplayGetStatus(JNIEnv* env, jclass, jlong handle) {
    StormNetplayStatus st{};
    if (storm_wii_u_netplay_get_status(reinterpret_cast<const StormWiiUContext*>(handle), &st) != 0) return nullptr;
    char line[256];
    std::snprintf(line, sizeof(line), "%d|%d|%d|%d|%d|%d|%llu|%llu|%s|%s",
                  st.mode, st.active, st.connected, st.player_slot, st.player_count, st.ping_ms,
                  static_cast<unsigned long long>(st.tx_packets), static_cast<unsigned long long>(st.rx_packets),
                  st.room_code, st.status_text);
    return safe_utf(env, line);
}
JNIEXPORT void JNICALL Java_ru_stormgames_wiiu_NativeCore_nativeNetplayStop(JNIEnv*, jclass, jlong handle) {
    storm_wii_u_netplay_stop(reinterpret_cast<StormWiiUContext*>(handle));
}

} // extern "C"
#endif
