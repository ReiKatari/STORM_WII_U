#include "Common/precompiled.h"
#include "WindowSystem.h"

namespace WindowSystem {

static WindowInfo g_window_info{};
static std::atomic_bool g_initialized{false};

static void ensure_defaults() {
    bool expected = false;
    if (g_initialized.compare_exchange_strong(expected, true)) {
        g_window_info.app_active = true;
        g_window_info.width = 1280;
        g_window_info.height = 720;
        g_window_info.phys_width = 1280;
        g_window_info.phys_height = 720;
        g_window_info.dpi_scale = 1.0;

        g_window_info.pad_open = true;
        g_window_info.pad_width = 854;
        g_window_info.pad_height = 480;
        g_window_info.phys_pad_width = 854;
        g_window_info.phys_pad_height = 480;
        g_window_info.pad_dpi_scale = 1.0;

        g_window_info.is_fullscreen = false;
        g_window_info.debugger_focused = false;
#if BOOST_OS_WINDOWS
        g_window_info.window_main.backend = WindowHandleInfo::Backend::Windows;
        g_window_info.window_pad.backend = WindowHandleInfo::Backend::Windows;
        g_window_info.canvas_main.backend = WindowHandleInfo::Backend::Windows;
        g_window_info.canvas_pad.backend = WindowHandleInfo::Backend::Windows;
#elif BOOST_PLAT_ANDROID
        g_window_info.window_main.backend = WindowHandleInfo::Backend::Android;
        g_window_info.window_pad.backend = WindowHandleInfo::Backend::Android;
        g_window_info.canvas_main.backend = WindowHandleInfo::Backend::Android;
        g_window_info.canvas_pad.backend = WindowHandleInfo::Backend::Android;
#endif
    }
}

void Create() {
    ensure_defaults();
}

void ShowErrorDialog(std::string_view /*message*/, std::string_view /*title*/, std::optional<ErrorCategory> /*errorCategory*/) {
}

WindowInfo& GetWindowInfo() {
    ensure_defaults();
    return g_window_info;
}

void UpdateWindowTitles(bool /*isIdle*/, bool /*isLoading*/, double /*fps*/) {
}

void GetWindowSize(int& w, int& h) {
    ensure_defaults();
    w = g_window_info.width.load();
    h = g_window_info.height.load();
}

void GetPadWindowSize(int& w, int& h) {
    ensure_defaults();
    if (g_window_info.pad_open.load()) {
        w = g_window_info.pad_width.load();
        h = g_window_info.pad_height.load();
    } else {
        w = 0;
        h = 0;
    }
}

void GetWindowPhysSize(int& w, int& h) {
    ensure_defaults();
    w = g_window_info.phys_width.load();
    h = g_window_info.phys_height.load();
}

void GetPadWindowPhysSize(int& w, int& h) {
    ensure_defaults();
    if (g_window_info.pad_open.load()) {
        w = g_window_info.phys_pad_width.load();
        h = g_window_info.phys_pad_height.load();
    } else {
        w = 0;
        h = 0;
    }
}

double GetWindowDPIScale() {
    ensure_defaults();
    return g_window_info.dpi_scale.load();
}

double GetPadDPIScale() {
    ensure_defaults();
    return g_window_info.pad_open.load() ? g_window_info.pad_dpi_scale.load() : 1.0;
}

bool IsPadWindowOpen() {
    ensure_defaults();
    return g_window_info.pad_open.load();
}

bool IsKeyDown(uint32 key) {
    ensure_defaults();
    return g_window_info.get_keystate(key);
}

bool IsKeyDown(PlatformKeyCodes key) {
    ensure_defaults();
    return g_window_info.get_keystate(static_cast<uint32>(key));
}

std::string GetKeyCodeName(uint32 key) {
    return fmt::format("key_{}", key);
}

bool InputConfigWindowHasFocus() {
    return false;
}

void NotifyGameLoaded() {
}

void NotifyGameExited() {
}

void RefreshGameList() {
}

bool IsFullScreen() {
    ensure_defaults();
    return g_window_info.is_fullscreen.load();
}

void CaptureInput(const ControllerState& /*currentState*/, const ControllerState& /*lastState*/) {
}

} // namespace WindowSystem

std::atomic_bool g_isGPUInitFinished = false;
