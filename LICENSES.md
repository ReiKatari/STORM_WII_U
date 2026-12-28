# Open-Source Cores, Libraries and Licenses - STORM WII U

**STORM WII U** is free, open-source cross-platform software. All original wrapper, frontend, and UI sources (Kotlin/Jetpack Compose, Rust/WebView2, C++ JNI/ABI bridge) are licensed under the **Mozilla Public License 2.0 (MPL-2.0)** unless otherwise noted, while bundled and linked third-party engines remain governed by their respective licenses. When distributed as an aggregate binary combining **MPL-2.0**, **GPL-2.0+ / GPL-3.0**, **MIT**, **ISC**, **BSD-3-Clause**, and **Apache-2.0** components, source availability and distribution terms are honored in full across all constituent licenses (see [LICENSE](LICENSE) and [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)). All original STORM WII U sources are publicly available at `https://github.com/ReiKatari/STORM_WII_U`.

## 1. Emulation Architecture, Archives & Shaders (`core/`)

| Component | Purpose | License | Upstream Repository |
| :--- | :--- | :--- | :--- |
| **Cemu** | Wii U emulation system architecture | MPL-2.0 | `https://github.com/cemu-project/Cemu` |
| **ZArchive** | Wii U `.wua` compressed archive reader/writer | MIT | `https://github.com/Exzap/ZArchive` |
| **librashader** | RetroArch `.slangp` multi-pass GPU shader pipeline | MPL-2.0 / GPL-3.0 | `https://github.com/SnowflakePowered/librashader` |
| **rcheevos** | RetroAchievements hashing, memory evaluation & leaderboards | MIT | `https://github.com/RetroAchievements/rcheevos` |
| **AMD FidelityFX Super Resolution 3.1** | Spatial/temporal upscaling & RCAS sharpening | MIT | `https://github.com/GPUOpen-Effects/FidelityFX-SDK` |
| **libchdr / zstd / zlib** | Compressed optical disc & archive decompression | BSD-3-Clause / GPL-2.0 / zlib | `https://github.com/rtissera/libchdr` |

## 2. Audio, Graphics & GPU Drivers

| Component | Purpose | License | Upstream Repository |
| :--- | :--- | :--- | :--- |
| **Google Oboe** | Low-latency Android `AAudio` / `OpenSL ES` audio output | Apache-2.0 | `https://github.com/google/oboe` |
| **cubeb** | Cross-platform low-latency audio library | ISC | `https://github.com/mozilla/cubeb` |
| **glslang** | OpenGL / SPIR-V reference shader compiler | BSD-3-Clause / Apache-2.0 | `https://github.com/KhronosGroup/glslang` |
| **Vulkan-Headers** | Khronos Vulkan API headers | Apache-2.0 | `https://github.com/KhronosGroup/Vulkan-Headers` |
| **libadrenotools** | Custom Vulkan driver loader for Adreno & Arm Mali (`PanVK` / `malisx2`) | BSD-3-Clause / MIT | `https://github.com/bylaws/libadrenotools` |

## 3. UI Frameworks & Supporting Libraries

| Component | Purpose | License | Upstream Repository |
| :--- | :--- | :--- | :--- |
| **AndroidX, Jetpack Compose & Material** | Android UI framework (`STORM` design system) | Apache-2.0 | `https://github.com/androidx/androidx` |
| **OkHttp, Coil & Markwon** | HTTP client, image loading & Markdown rendering | Apache-2.0 | `https://github.com/square/okhttp` |
| **Apache Commons Compress & XZ for Java** | Archive extraction (`.zip`, `.7z`, `.tar.*`, `.gz`, `.bz2`, `.xz`) | Apache-2.0 / 0BSD | `https://github.com/apache/commons-compress` |
| **OpenSSL / libcurl / pugixml / glm** | TLS, HTTP, XML parsing & vector math utilities | Apache-2.0 / MIT / curl | `https://www.openssl.org/` |
| **Avalonia UI & SkiaSharp** | Cross-platform desktop UI & 2D rendering references | MIT | `https://github.com/AvaloniaUI/Avalonia` |
