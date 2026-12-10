# STORM WII U 1.0.0

High-accuracy cross-platform Nintendo Wii U emulator for **Windows (x64)** and **Android (ARM64)** powered by the native **Cemu** core architecture, featuring **1-Window Mode**, **2-Window Desktop Mode**, and the **STORM DRC Bridge** PC-to-Mobile Wii U GamePad 2nd Screen companion.

## Highlights

- **Supported Formats**: `.wud`, `.wux`, `.wua`, `.wuhb`, `.rpx`, `.elf` (plus `.zip` and `.7z` archives).
- **1-Window Mode (Windows & Android)**: Fullscreen TV 16:9 display (`1280x720` / `1920x1080` / `2560x1440`) with instant TV <-> GamePad (DRC) swap toggle, Picture-in-Picture, split-screen, and mapped DRC touchscreen input.
- **2-Window Desktop Mode (Windows)**: Main TV Avalonia window alongside a detachable `GamePad (DRC)` window rendering the live `854x480` DRC stream with full click/drag touch input.
- **PC <-> Mobile STORM DRC Bridge**: Use an Android phone or tablet as a wireless Wii U GamePad 2nd screen over LAN (UDP auto-discovery on port 34810) or Internet via a 6-character SGW room code (`mode=drc_companion`), streaming `854x480` DRC video, 48 kHz stereo PCM audio, multi-touch coordinates, controller buttons/sticks, and live gyroscope + accelerometer telemetry back to the PC Cemu core.
- **Graphics & Performance**: Vulkan + OpenGL / GLES3 renderers, async shader compilation, 6-tier **AMD FSR 3.1** (Super Quality 80% default) with RCAS sharpening, and SIMD (AVX2 / SSE2 / ARM NEON) acceleration with triple buffering.
- **Ecosystem**: 4-mode multiplayer (Local / LAN / Internet / Local-over-Internet), RetroAchievements with Hardcore gatekeeper, 12-language UI localization, and integrated catalog/updater at `https://stormgamesworld.ru/programs?repo=STORM_WII_U`.

## Links

- GitHub: https://github.com/ReiKatari/STORM_WII_U
- Portal: https://stormgamesworld.ru/programs?repo=STORM_WII_U
