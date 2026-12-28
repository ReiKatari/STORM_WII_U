#ifndef STORM_WII_U_CORE_H
#define STORM_WII_U_CORE_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#if defined(_WIN32)
  #if defined(STORM_WII_U_STATIC)
    #define STORM_WII_U_API
  #elif defined(STORM_WII_U_EXPORTS)
    #define STORM_WII_U_API __declspec(dllexport)
  #else
    #define STORM_WII_U_API __declspec(dllimport)
  #endif
#else
  #define STORM_WII_U_API __attribute__((visibility("default")))
#endif

#define STORM_WII_U_VERSION_STRING "1.3.16"
#define STORM_CORE_BRAND_NAME      "STORM CORE"
#define STORM_COMPILER_BRAND_NAME  "STORM COMPILER"

#define STORM_WII_U_TV_DEFAULT_W   1280
#define STORM_WII_U_TV_DEFAULT_H   720
#define STORM_WII_U_DRC_WIDTH      854
#define STORM_WII_U_DRC_HEIGHT     480

/* Wii U VPAD / GamePad Key bitmask */
enum {
    STORM_KEY_A          = 1u << 0,
    STORM_KEY_B          = 1u << 1,
    STORM_KEY_X          = 1u << 2,
    STORM_KEY_Y          = 1u << 3,
    STORM_KEY_L          = 1u << 4,
    STORM_KEY_R          = 1u << 5,
    STORM_KEY_ZL         = 1u << 6,
    STORM_KEY_ZR         = 1u << 7,
    STORM_KEY_PLUS       = 1u << 8,
    STORM_KEY_MINUS      = 1u << 9,
    STORM_KEY_HOME       = 1u << 10,
    STORM_KEY_UP         = 1u << 11,
    STORM_KEY_DOWN       = 1u << 12,
    STORM_KEY_LEFT       = 1u << 13,
    STORM_KEY_RIGHT      = 1u << 14,
    STORM_KEY_L3         = 1u << 15,
    STORM_KEY_R3         = 1u << 16,
    STORM_KEY_TV         = 1u << 17,
    STORM_KEY_MIC        = 1u << 18,
    STORM_KEY_POWER      = 1u << 19,
};

/* Wii U Platform identifiers */
enum {
    STORM_PLATFORM_NONE           = 0,
    STORM_PLATFORM_WII_U          = 1, /* Nintendo Wii U Disc/Archive (.wud/.wux/.wua) */
    STORM_PLATFORM_WII_U_ESHOP    = 2, /* Nintendo Wii U eShop / Title (.wua/.rpx) */
    STORM_PLATFORM_WII_U_HOMEBREW = 3, /* Nintendo Wii U Homebrew (.wuhb/.rpx/.elf) */
};

/* Internal engine routing (reported publicly as STORM CORE) */
enum {
    STORM_CORE_AUTO = 0,
    STORM_CORE_CEMU = 1,
};

/* 5-profile STORM COMPILER execution modes */
enum {
    STORM_COMPILER_LOW_LATENCY   = 0,
    STORM_COMPILER_BALANCED      = 1,
    STORM_COMPILER_PERFORMANCE   = 2,
    STORM_COMPILER_MAXIMUM       = 3,
    STORM_COMPILER_ACCURACY      = 4,
    STORM_COMPILER_AUTO          = 5,
    STORM_COMPILER_OFF           = 0,
    STORM_COMPILER_COMPATIBILITY = 0,
    STORM_COMPILER_ULTRA         = 3,
};

/* Device Optimization Profiles */
enum {
    STORM_OPT_LITE          = 0,
    STORM_OPT_BALANCED      = 1,
    STORM_OPT_PERFORMANCE   = 2,
    STORM_OPT_HIGH_ACCURACY = 3,
};

/* Region timing override */
enum {
    STORM_REGION_AUTO = 0,
    STORM_REGION_USA  = 1,
    STORM_REGION_EUR  = 2,
    STORM_REGION_JPN  = 3,
};

/* Pixel output formats */
enum {
    STORM_PIXEL_FORMAT_RGBA8888 = 0,
    STORM_PIXEL_FORMAT_BGRA8888 = 1,
};

/* Color correction modes */
enum {
    STORM_COLOR_CORRECTION_DISABLED        = 0,
    STORM_COLOR_CORRECTION_CORRECT_CURVES  = 1,
    STORM_COLOR_CORRECTION_MODERN_BALANCED = 2,
    STORM_COLOR_CORRECTION_MODERN_BOOST    = 3,
    STORM_COLOR_CORRECTION_REDUCE_CONTRAST = 4,
    STORM_COLOR_CORRECTION_LOW_CONTRAST    = 5,
    STORM_COLOR_CORRECTION_MODERN_ACCURATE = 6,
};

/* Video filter modes (includes 6-tier AMD FSR 3.1) */
enum {
    STORM_VIDEO_FILTER_NEAREST        = 0,
    STORM_VIDEO_FILTER_BILINEAR       = 1,
    STORM_VIDEO_FILTER_LCD_GRID       = 2,
    STORM_VIDEO_FILTER_RGB_SUBPIXEL   = 3,
    STORM_VIDEO_FILTER_XBRZ_LITE      = 4,
    STORM_VIDEO_FILTER_CRT_SCANLINES  = 5,
    STORM_VIDEO_FILTER_SHARP_BILINEAR = 6,
    STORM_VIDEO_FILTER_FSR1           = 7,
    STORM_VIDEO_FILTER_FSR3           = 8,
};

/* AMD FSR 3.1 6-tier quality presets (Super Quality 80% default) */
enum {
    STORM_FSR31_OFF             = 0,
    STORM_FSR31_ULTRA_PERF      = 1, /* 33% */
    STORM_FSR31_PERFORMANCE     = 2, /* 50% */
    STORM_FSR31_BALANCED        = 3, /* 59% */
    STORM_FSR31_QUALITY         = 4, /* 67% */
    STORM_FSR31_SUPER_QUALITY   = 5, /* 80% (default) */
    STORM_FSR31_NATIVE_AA       = 6, /* 100% */
};

/* Audio high-pass & interpolation modes */
enum {
    STORM_AUDIO_HIGHPASS_OFF       = 0,
    STORM_AUDIO_HIGHPASS_ACCURATE  = 1,
    STORM_AUDIO_HIGHPASS_REMOVE_DC = 2,
};

enum {
    STORM_AUDIO_INTERP_NEAREST = 0,
    STORM_AUDIO_INTERP_LINEAR  = 1,
    STORM_AUDIO_INTERP_HERMITE = 2,
};

/* Hardware capability flags */
enum {
    STORM_HW_BATTERY     = 1u << 0,
    STORM_HW_GAMEPAD_DRC = 1u << 1,
    STORM_HW_GYRO_ACCEL  = 1u << 2,
    STORM_HW_TOUCHSCREEN = 1u << 3,
    STORM_HW_WUP_PRO     = 1u << 4,
    STORM_HW_WIIMOTE     = 1u << 5,
    STORM_HW_PAL_TIMING  = 1u << 6,
};

/* Memory regions */
enum {
    STORM_MEM_SYSTEM_RAM = 0, /* Cafe Main MEM2 / MEM1 */
    STORM_MEM_SAVE_RAM   = 1, /* MLC Save Storage */
    STORM_MEM_CART_ROM   = 2, /* RPX / Disc Image */
    STORM_MEM_SYSTEM_BUS = 3, /* Virtual address space */
};

/* Resolution upscale algorithms */
enum {
    STORM_UPSCALE_NONE      = 0,
    STORM_UPSCALE_XBRZ      = 1,
    STORM_UPSCALE_SCALE_EPX = 2,
    STORM_UPSCALE_MMPX      = 3,
    STORM_UPSCALE_LCD_HD    = 4,
    STORM_UPSCALE_CRT_HD    = 5,
};

/* RAM Cheat Finder comparison operators */
enum {
    STORM_SEARCH_EQ        = 0,
    STORM_SEARCH_NEQ       = 1,
    STORM_SEARCH_GT        = 2,
    STORM_SEARCH_LT        = 3,
    STORM_SEARCH_CHANGED   = 4,
    STORM_SEARCH_UNCHANGED = 5,
    STORM_SEARCH_INCREASED = 6,
    STORM_SEARCH_DECREASED = 7,
};

/* Wii U Screen Display Modes (1-Window vs 2-Window Desktop vs DRC Companion) */
enum {
    STORM_WIIU_DISPLAY_TV_ONLY     = 0, /* 1-Window: TV primary, instant DRC toggle */
    STORM_WIIU_DISPLAY_DRC_ONLY    = 1, /* 1-Window: DRC GamePad fullscreen */
    STORM_WIIU_DISPLAY_PIP         = 2, /* 1-Window: TV + Picture-in-Picture DRC */
    STORM_WIIU_DISPLAY_SPLIT       = 3, /* 1-Window: Side-by-side / Top-bottom TV + DRC */
    STORM_WIIU_DISPLAY_DUAL_WINDOW = 4, /* 2-Window Desktop: TV main + GamePadDrcWindow */
};

typedef struct StormWiiUContext StormWiiUContext;

typedef struct StormWiiURomInfo {
    int      platform;
    char     title[64];
    char     game_code[16];
    char     maker[8];
    char     region[16];
    uint32_t crc32;
    char     md5[33];
    uint32_t rom_size;
    uint32_t hw_flags;
    int      title_version;
    uint64_t title_id;
    int      format_type; /* 0=unknown, 1=WUD, 2=WUX, 3=WUA, 4=WUHB, 5=RPX, 6=ELF */
    char     active_core[16];
} StormWiiURomInfo;

typedef struct StormWiiUAudioConfig {
    int   highpass_mode;
    int   interp_mode;
    float channel_volumes[6];
    float master_volume;
    int   dynamic_rate_control;
    float drc_max_skew;
    int   target_sample_rate; /* default 48000 */
} StormWiiUAudioConfig;

typedef struct StormWiiUConfig {
    int      compiler_mode;          /* STORM_COMPILER_* */
    int      region_mode;            /* STORM_REGION_* */
    int      tv_resolution_mode;     /* 0=720p (1280x720), 1=1080p (1920x1080) */
    int      display_mode;           /* STORM_WIIU_DISPLAY_* */
    int      fsr31_quality_tier;     /* STORM_FSR31_* (default 5 = Super Quality 80%) */
    int      async_shader_compile;   /* 0 or 1 */
    int      color_correction_mode;  /* STORM_COLOR_CORRECTION_* */
    int      video_filter;           /* STORM_VIDEO_FILTER_* */
    int      audio_highpass_mode;    /* 0..2 */
    int      audio_interp_mode;      /* 0..2 */
    float    channel_volumes[6];
    float    master_volume;          /* 0.0..2.0 */
    int      rewind_enabled;         /* 0 or 1 */
    int      rewind_buffer_mb;       /* default 16 */
    int      rewind_interval;        /* default 1 */
    int      dynamic_rate_control;   /* 0 or 1 */
    float    drc_max_skew;           /* default 0.005f */
    int      optimization_profile;   /* STORM_OPT_* */
    char     mlc_path[512];          /* Optional mlc01 path */
    char     keys_txt_path[512];     /* Optional keys.txt path */
    char     fonts_dir[512];         /* Optional sharedFonts dir */
} StormWiiUConfig;

typedef struct StormWiiUCompilerStats {
    int      enabled;
    int      mode;
    int      idle_opt_active;
    int      simd_enabled;
    uint64_t fastmem_hits;
    uint64_t fastmem_misses;
    uint64_t simd_frames_processed;
    uint64_t simd_rewind_blocks_scanned;
    uint64_t zero_copy_frames;
    double   avg_frame_time_us;
    char     compiler_name[32];
    char     core_name[32];
    char     simd_backend[32];
} StormWiiUCompilerStats;

/* Lifecycle */
STORM_WII_U_API const char* storm_wii_u_version(void);
STORM_WII_U_API StormWiiUContext* storm_wii_u_create(void);
STORM_WII_U_API void storm_wii_u_destroy(StormWiiUContext* ctx);
STORM_WII_U_API void storm_wii_u_reset(StormWiiUContext* ctx);

/* Configuration */
STORM_WII_U_API void storm_wii_u_get_default_config(StormWiiUConfig* out_cfg);
STORM_WII_U_API int storm_wii_u_set_config(StormWiiUContext* ctx, const StormWiiUConfig* cfg);
STORM_WII_U_API int storm_wii_u_set_audio_config(StormWiiUContext* ctx, const StormWiiUAudioConfig* cfg);
STORM_WII_U_API int storm_wii_u_set_system_paths(StormWiiUContext* ctx, const char* mlc_path, const char* keys_path, const char* fonts_dir);
STORM_WII_U_API int storm_wii_u_preinit_system_paths(const char* mlc_path, const char* keys_path, const char* fonts_dir);

/* Title loading & inspection (.wud, .wux, .wua, .wuhb, .rpx, .elf) */
STORM_WII_U_API int storm_wii_u_load_rom_file(StormWiiUContext* ctx, const char* rom_path);
STORM_WII_U_API int storm_wii_u_load_rom_buffer(StormWiiUContext* ctx, const void* data, size_t size, const char* virtual_name);
STORM_WII_U_API void storm_wii_u_unload_rom(StormWiiUContext* ctx);
STORM_WII_U_API int storm_wii_u_inspect_rom_file(const char* rom_path, StormWiiURomInfo* out_info);
STORM_WII_U_API int storm_wii_u_inspect_rom_buffer(const void* data, size_t size, const char* virtual_name, StormWiiURomInfo* out_info);
STORM_WII_U_API int storm_wii_u_get_rom_info(const StormWiiUContext* ctx, StormWiiURomInfo* out_info);

/* Execution & VPAD / GamePad Input */
STORM_WII_U_API void storm_wii_u_set_keys(StormWiiUContext* ctx, uint32_t mask);
STORM_WII_U_API void storm_wii_u_set_player_keys(StormWiiUContext* ctx, int player_0_to_3, uint32_t mask);
STORM_WII_U_API void storm_wii_u_set_player_input(StormWiiUContext* ctx, int player_0_to_3, uint32_t mask,
                                                   float lx, float ly, float rx, float ry);
STORM_WII_U_API void storm_wii_u_set_vpad_input(StormWiiUContext* ctx,
                                                uint32_t buttons_mask,
                                                float lx, float ly,
                                                float rx, float ry,
                                                float touch_x_norm, float touch_y_norm, int touch_down,
                                                float gyro_x, float gyro_y, float gyro_z,
                                                float accel_x, float accel_y, float accel_z);
STORM_WII_U_API void storm_wii_u_set_drc_swap(StormWiiUContext* ctx, int show_drc_on_tv);
STORM_WII_U_API void storm_wii_u_set_pad_window_open(StormWiiUContext* ctx, int open);
STORM_WII_U_API int  storm_wii_u_load_amiibo_file(StormWiiUContext* ctx, const char* path);
STORM_WII_U_API int  storm_wii_u_remove_amiibo(StormWiiUContext* ctx);
STORM_WII_U_API int  storm_wii_u_run_frame(StormWiiUContext* ctx);
STORM_WII_U_API void storm_wii_u_set_fast_forward(StormWiiUContext* ctx, float mult);

/* Video: TV (1280x720 / 1920x1080) & GamePad DRC (854x480) */
STORM_WII_U_API int storm_wii_u_get_video_info(const StormWiiUContext* ctx, int* out_w, int* out_h, float* out_fps);
STORM_WII_U_API int storm_wii_u_copy_frame(StormWiiUContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format);
STORM_WII_U_API int storm_wii_u_get_raw_frame_rgba(const StormWiiUContext* ctx, const uint32_t** out_ptr, int* out_w, int* out_h);

STORM_WII_U_API int storm_wii_u_get_drc_video_info(const StormWiiUContext* ctx, int* out_w, int* out_h, float* out_fps);
STORM_WII_U_API int storm_wii_u_copy_drc_frame(StormWiiUContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format);
STORM_WII_U_API int storm_wii_u_get_raw_drc_frame_rgba(const StormWiiUContext* ctx, const uint32_t** out_ptr, int* out_w, int* out_h);

/* Audio: TV AX & GamePad DRC AX (48kHz stereo PCM) */
STORM_WII_U_API int  storm_wii_u_read_audio(StormWiiUContext* ctx, int16_t* dst_interleaved, int max_frames);
STORM_WII_U_API int  storm_wii_u_read_drc_audio(StormWiiUContext* ctx, int16_t* dst_interleaved, int max_frames);
STORM_WII_U_API void storm_wii_u_set_audio_buffer_level(StormWiiUContext* ctx, float fill_ratio);
STORM_WII_U_API void storm_wii_u_set_rewind_active(StormWiiUContext* ctx, int active);
STORM_WII_U_API void storm_wii_u_flush_rewind_audio(StormWiiUContext* ctx);
STORM_WII_U_API void storm_wii_u_set_audio_latency_ms(StormWiiUContext* ctx, int latency_ms);
STORM_WII_U_API void storm_wii_u_set_audio_stereo_panorama(StormWiiUContext* ctx, int level_0_to_12);

/* Savestates & MLC Saves */
STORM_WII_U_API int storm_wii_u_save_state_file(StormWiiUContext* ctx, const char* path);
STORM_WII_U_API int storm_wii_u_load_state_file(StormWiiUContext* ctx, const char* path);
STORM_WII_U_API int storm_wii_u_save_state_buffer(StormWiiUContext* ctx, void* dst, size_t capacity, size_t* out_size);
STORM_WII_U_API int storm_wii_u_load_state_buffer(StormWiiUContext* ctx, const void* src, size_t size);
STORM_WII_U_API int storm_wii_u_save_sram_file(StormWiiUContext* ctx, const char* path);
STORM_WII_U_API int storm_wii_u_load_sram_file(StormWiiUContext* ctx, const char* path);
STORM_WII_U_API int storm_wii_u_is_sram_dirty(const StormWiiUContext* ctx);

/* Rewind */
STORM_WII_U_API int storm_wii_u_rewind_step(StormWiiUContext* ctx);
STORM_WII_U_API int storm_wii_u_rewind_step_speed(StormWiiUContext* ctx, float speed_mult);
STORM_WII_U_API int storm_wii_u_rewind_available_frames(const StormWiiUContext* ctx);

/* Cheats */
STORM_WII_U_API void storm_wii_u_cheats_clear(StormWiiUContext* ctx);
STORM_WII_U_API int  storm_wii_u_cheat_add(StormWiiUContext* ctx, const char* name, const char* code, int enabled);

/* Memory & RetroAchievements */
STORM_WII_U_API size_t storm_wii_u_read_memory(const StormWiiUContext* ctx, int region, uint32_t addr, uint8_t* dst, size_t len);
STORM_WII_U_API int    storm_wii_u_write_memory(StormWiiUContext* ctx, int region, uint32_t addr, const uint8_t* src, size_t len);
STORM_WII_U_API int    storm_wii_u_compute_ra_hash(const char* rom_path, int platform, char* out_hash_33);
STORM_WII_U_API int    storm_wii_u_compute_ra_hash_buffer(const void* data, size_t size, int platform, char* out_hash_33);
STORM_WII_U_API int    storm_wii_u_get_loaded_ra_hash(const StormWiiUContext* ctx, char* out_hash_33);

/* Resolution Upscaling & Performance */
STORM_WII_U_API void storm_wii_u_set_upscale(StormWiiUContext* ctx, int scale_1_to_4, int upscale_mode);
STORM_WII_U_API int  storm_wii_u_get_upscaled_size(const StormWiiUContext* ctx, int* out_w, int* out_h);
STORM_WII_U_API int  storm_wii_u_copy_upscaled_frame(StormWiiUContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format, int* out_w, int* out_h);
STORM_WII_U_API void storm_wii_u_set_performance(StormWiiUContext* ctx, int cpu_overclock_pct, int frame_skip);
STORM_WII_U_API void storm_wii_u_set_run_ahead(StormWiiUContext* ctx, int frames);

/* RAM Cheat Finder */
STORM_WII_U_API int storm_wii_u_mem_search_reset(StormWiiUContext* ctx, int region, int value_size_bytes);
STORM_WII_U_API int storm_wii_u_mem_search_filter(StormWiiUContext* ctx, int cmp_op, uint32_t target_value);
STORM_WII_U_API int storm_wii_u_mem_search_get_results(const StormWiiUContext* ctx, uint32_t* out_addrs, uint32_t* out_vals, int max_count);

/* Optimization & STORM COMPILER Telemetry */
STORM_WII_U_API void storm_wii_u_set_optimization_profile(StormWiiUContext* ctx, int profile);
STORM_WII_U_API void storm_wii_u_set_compiler_config(StormWiiUContext* ctx, int enabled, int mode);
STORM_WII_U_API int  storm_wii_u_get_compiler_stats(const StormWiiUContext* ctx, StormWiiUCompilerStats* out_stats);
STORM_WII_U_API int  storm_wii_u_resolve_compiler_mode(int mode);

/* RetroAchievements Hardcore Gatekeeper & Live Runtime */
#define STORM_ERR_HARDCORE_BLOCKED (-10)

enum {
    STORM_RA_EVENT_NONE              = 0,
    STORM_RA_EVENT_ACH_TRIGGERED     = 1,
    STORM_RA_EVENT_ACH_PRIMED        = 2,
    STORM_RA_EVENT_ACH_UNPRIMED      = 3,
    STORM_RA_EVENT_ACH_MEASURED      = 4,
    STORM_RA_EVENT_LBOARD_STARTED    = 5,
    STORM_RA_EVENT_LBOARD_UPDATED    = 6,
    STORM_RA_EVENT_LBOARD_CANCELED   = 7,
    STORM_RA_EVENT_LBOARD_TRIGGERED  = 8,
    STORM_RA_EVENT_ACH_RESET         = 9,
};

typedef struct StormWiiURaEvent {
    int      type;
    uint32_t id;
    int32_t  value;
    int32_t  target;
    char     formatted[64];
} StormWiiURaEvent;

STORM_WII_U_API int  storm_wii_u_set_hardcore_mode(StormWiiUContext* ctx, int enabled);
STORM_WII_U_API int  storm_wii_u_get_hardcore_mode(const StormWiiUContext* ctx);
STORM_WII_U_API void storm_wii_u_ra_reset(StormWiiUContext* ctx);
STORM_WII_U_API void storm_wii_u_ra_clear_all(StormWiiUContext* ctx);
STORM_WII_U_API int  storm_wii_u_ra_activate_achievement(StormWiiUContext* ctx, uint32_t id, const char* memaddr);
STORM_WII_U_API void storm_wii_u_ra_deactivate_achievement(StormWiiUContext* ctx, uint32_t id);
STORM_WII_U_API int  storm_wii_u_ra_activate_leaderboard(StormWiiUContext* ctx, uint32_t id, const char* memaddr, const char* format);
STORM_WII_U_API void storm_wii_u_ra_deactivate_leaderboard(StormWiiUContext* ctx, uint32_t id);
STORM_WII_U_API int  storm_wii_u_ra_activate_rich_presence(StormWiiUContext* ctx, const char* script);
STORM_WII_U_API int  storm_wii_u_ra_poll_event(StormWiiUContext* ctx, StormWiiURaEvent* out_event);
STORM_WII_U_API int  storm_wii_u_ra_get_rich_presence(StormWiiUContext* ctx, char* out_buf, int buf_size);
STORM_WII_U_API int  storm_wii_u_ra_get_achievement_measured(const StormWiiUContext* ctx, uint32_t id, uint32_t* out_val, uint32_t* out_target);
STORM_WII_U_API int  storm_wii_u_ra_get_achievement_state(const StormWiiUContext* ctx, uint32_t id);
STORM_WII_U_API int  storm_wii_u_ra_serialize_progress(const StormWiiUContext* ctx, uint8_t* dst, int capacity);
STORM_WII_U_API int  storm_wii_u_ra_deserialize_progress(StormWiiUContext* ctx, const uint8_t* src, int size);
STORM_WII_U_API int  storm_wii_u_ra_build_login_request(const char* username, const char* password, const char* api_token,
                                                        char* out_url, int url_cap, char* out_post, int post_cap);
STORM_WII_U_API int  storm_wii_u_ra_build_start_session_request(const char* username, const char* api_token, uint32_t game_id,
                                                                const char* game_hash, int hardcore,
                                                                char* out_url, int url_cap, char* out_post, int post_cap);
STORM_WII_U_API int  storm_wii_u_ra_build_award_request(const char* username, const char* api_token, uint32_t achievement_id,
                                                        int hardcore, const char* game_hash,
                                                        char* out_url, int url_cap, char* out_post, int post_cap);
STORM_WII_U_API int  storm_wii_u_ra_build_lboard_request(const char* username, const char* api_token, uint32_t lboard_id,
                                                         int32_t score, const char* game_hash,
                                                         char* out_url, int url_cap, char* out_post, int post_cap);
STORM_WII_U_API int  storm_wii_u_ra_build_ping_request(const char* username, const char* api_token, uint32_t game_id,
                                                       const char* rich_presence, const char* game_hash, int hardcore,
                                                       char* out_url, int url_cap, char* out_post, int post_cap);

/* Unified 4-Mode Netplay + SIMD */
enum {
    STORM_NETPLAY_MODE_NONE             = 0,
    STORM_NETPLAY_MODE_LOCAL            = 1,
    STORM_NETPLAY_MODE_LAN_HOST         = 2,
    STORM_NETPLAY_MODE_LAN_CLIENT       = 3,
    STORM_NETPLAY_MODE_INTERNET_HOST    = 4,
    STORM_NETPLAY_MODE_INTERNET_CLIENT  = 5,
    STORM_NETPLAY_MODE_LOCAL_NET_HOST   = 6,
    STORM_NETPLAY_MODE_LOCAL_NET_CLIENT = 7,
};

typedef struct StormNetplayStatus {
    int32_t  mode;
    int32_t  active;
    int32_t  connected;
    int32_t  player_slot;
    int32_t  player_count;
    int32_t  ping_ms;
    uint64_t tx_packets;
    uint64_t rx_packets;
    char     room_code[64];
    char     status_text[64];
} StormNetplayStatus;

typedef struct StormNetplayLanRoom {
    char     host_ip[64];
    uint16_t port;
    char     room_name[64];
    char     emulator[32];
    char     game_title[128];
    int32_t  player_count;
} StormNetplayLanRoom;

typedef int (*StormNetplayRelaySendCallback)(const char* room_code,
                                             uint32_t frame,
                                             uint16_t channel,
                                             uint8_t player_slot,
                                             uint8_t flags,
                                             const uint8_t* payload,
                                             uint16_t payload_len,
                                             void* user_data);

STORM_WII_U_API int  storm_wii_u_netplay_start_local(StormWiiUContext* ctx, const char* game_title);
STORM_WII_U_API int  storm_wii_u_netplay_start_lan_host(StormWiiUContext* ctx, const char* game_title, const char* room_name, uint16_t tcp_port);
STORM_WII_U_API int  storm_wii_u_netplay_start_lan_client(StormWiiUContext* ctx, const char* host_ip, uint16_t tcp_port);
STORM_WII_U_API int  storm_wii_u_netplay_start_internet(StormWiiUContext* ctx, int mode, const char* room_code, int player_slot,
                                                        const char* game_title, StormNetplayRelaySendCallback relay_cb, void* user_data);
STORM_WII_U_API int  storm_wii_u_netplay_discover_lan(StormNetplayLanRoom* out_rooms, int max_rooms, int timeout_ms);
STORM_WII_U_API int  storm_wii_u_netplay_push_relay_packet(StormWiiUContext* ctx, uint32_t frame, uint16_t channel, uint8_t player_slot,
                                                           uint8_t flags, const uint8_t* payload, uint16_t payload_len);
STORM_WII_U_API int  storm_wii_u_netplay_get_status(const StormWiiUContext* ctx, StormNetplayStatus* out_status);
STORM_WII_U_API void storm_wii_u_netplay_stop(StormWiiUContext* ctx);
STORM_WII_U_API int  storm_wii_u_netplay_send_input(StormWiiUContext* ctx, uint32_t frame, uint8_t player_slot, uint32_t pad_mask);
STORM_WII_U_API int  storm_wii_u_netplay_poll_input(StormWiiUContext* ctx, uint32_t* out_frame, uint8_t* out_player_slot, uint32_t* out_pad_mask);
STORM_WII_U_API int  storm_wii_u_netplay_set_relay_info(StormWiiUContext* ctx, int player_count, int ping_ms);

STORM_WII_U_API const char* storm_wii_u_b2_detect_simd(int* out_hw_simd);
STORM_WII_U_API void storm_wii_u_b2_swizzle_rgba_to_bgra(const uint32_t* src, uint32_t* dst, int count, int use_simd);
STORM_WII_U_API void storm_wii_u_b2_upscale_nearest(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px, int use_simd);

/* PC <-> Mobile STORM DRC Bridge Companion C API */
typedef struct StormDrcBridgeStatus {
    int32_t  active;
    int32_t  client_connected;
    uint16_t tcp_port;
    uint16_t discovery_port;
    uint64_t frames_sent;
    uint64_t input_packets_rx;
    uint64_t gyro_packets_rx;
} StormDrcBridgeStatus;

typedef int (*StormDrcRelaySendCallback)(const uint8_t* data, size_t size, void* user_data);

STORM_WII_U_API int  storm_wii_u_drc_host_start_lan(StormWiiUContext* ctx, uint16_t tcp_port, uint16_t discovery_port, const char* host_name);
STORM_WII_U_API void storm_wii_u_drc_host_stop(StormWiiUContext* ctx);
STORM_WII_U_API void storm_wii_u_drc_host_set_relay_sender(StormWiiUContext* ctx, StormDrcRelaySendCallback cb, void* user_data);
STORM_WII_U_API int  storm_wii_u_drc_host_push_relay_bytes(StormWiiUContext* ctx, const uint8_t* data, size_t size);
STORM_WII_U_API void storm_wii_u_drc_host_poll(StormWiiUContext* ctx, uint32_t timeout_ms);
STORM_WII_U_API int  storm_wii_u_drc_host_send_frame(StormWiiUContext* ctx, const uint32_t* rgba854x480, int use_lz, int force_keyframe);
STORM_WII_U_API int  storm_wii_u_drc_host_send_audio(StormWiiUContext* ctx, const int16_t* pcm, uint16_t frame_count, uint32_t sample_rate, uint16_t channels);
STORM_WII_U_API int  storm_wii_u_drc_host_get_status(const StormWiiUContext* ctx, StormDrcBridgeStatus* out_status);

/* Standalone DRC Companion Client handle (for Mobile / Android 2nd Screen & Tests) */
typedef struct StormDrcClientHandle StormDrcClientHandle;
typedef struct StormDrcDiscoveredHost {
    char     ip[64];
    uint16_t stream_port;
    char     host_name[64];
} StormDrcDiscoveredHost;

STORM_WII_U_API StormDrcClientHandle* storm_drc_client_create(void);
STORM_WII_U_API void storm_drc_client_destroy(StormDrcClientHandle* client);
STORM_WII_U_API int  storm_drc_client_discover_hosts(StormDrcDiscoveredHost* out_hosts, int max_hosts, uint32_t timeout_ms, uint16_t discovery_port);
STORM_WII_U_API int  storm_drc_client_connect_tcp(StormDrcClientHandle* client, const char* host_ip, uint16_t port);
STORM_WII_U_API void storm_drc_client_disconnect(StormDrcClientHandle* client);
STORM_WII_U_API int  storm_drc_client_is_connected(const StormDrcClientHandle* client);
STORM_WII_U_API void storm_drc_client_set_relay_sender(StormDrcClientHandle* client, StormDrcRelaySendCallback cb, void* user_data);
STORM_WII_U_API int  storm_drc_client_push_relay_bytes(StormDrcClientHandle* client, const uint8_t* data, size_t size);
STORM_WII_U_API void storm_drc_client_poll(StormDrcClientHandle* client, uint32_t timeout_ms);
STORM_WII_U_API int  storm_drc_client_send_input(StormDrcClientHandle* client,
                                                 float touch_x, float touch_y, int touch_down,
                                                 uint32_t buttons_mask,
                                                 float lx, float ly, float rx, float ry);
STORM_WII_U_API int  storm_drc_client_send_gyro_accel(StormDrcClientHandle* client,
                                                      float gx, float gy, float gz,
                                                      float ax, float ay, float az);
STORM_WII_U_API int  storm_drc_client_copy_frame(const StormDrcClientHandle* client, uint32_t* dst_rgba854x480, uint64_t* out_frames_rx);
STORM_WII_U_API int  storm_drc_client_pop_audio(StormDrcClientHandle* client, int16_t* dst_pcm, int max_frames, uint32_t* out_sample_rate, uint16_t* out_channels);
STORM_WII_U_API void storm_wii_u_global_shutdown(void);

#ifdef __cplusplus
}
#endif

#endif /* STORM_WII_U_CORE_H */
