# Third-Party Notices - STORM WII U

**STORM WII U** incorporates or interacts with open-source software, emulation cores, libraries, standards, and utilities developed by their respective authors. All trademarks and copyrights belong to their respective owners.

## Attributed Components and Upstream Projects

### Ядра эмуляции и референсы

- **[Cemu](https://github.com/cemu-project/Cemu)** (**Exzap**, **Petergov** и участники проекта) - основная архитектура эмуляции Nintendo Wii U.

### Форматы, архивы, аудио и образы

- **[ZArchive](https://github.com/Exzap/ZArchive)** (**Exzap**) - библиотека сжатых архивов `.wua` для Wii U.
- **[Google Oboe](https://github.com/google/oboe)** - библиотека низколатентного вывода аудио AAudio / OpenSL ES для Android.

### Шейдеры, графика и масштабирование

- **[cubeb](https://github.com/mozilla/cubeb)**, **[glslang](https://github.com/KhronosGroup/glslang)** и **[Vulkan-Headers](https://github.com/KhronosGroup/Vulkan-Headers)** - низколатентное аудио, компиляция SPIR-V и заголовки Vulkan.
- **[AMD FidelityFX Super Resolution (FSR )](https://github.com/GPUOpen-Effects/FidelityFX-SDK)** - масштабирование и резкость RCAS.
- **[librashader](https://github.com/SnowflakePowered/librashader)** (**Ronny Chan / SnowflakePowered**) - движок шейдеров RetroArch `.slangp`.
- **Jetpack Compose**, **Coil**, **Apache Commons Compress**, **OpenSSL / libcurl / zlib / zstd / pugixml / glm** и **[Libretro Thumbnails](https://github.com/libretro-thumbnails)**.

### Библиотеки, интерфейсные фреймворки и рантаймы

- **[WatermelonDS](https://github.com/SapphireRhodonite/WatermelonDS)** (**SapphireRhodonite**) - референс визуальной дизайн-системы, структуры настроек, меню паузы, процедурных 3D-скинов и двойного зеркала обновлений.
- **Rust, Tao, Wry, Axum, Tokio, WebView2, WASAPI, XInput, WebGL2:** авторы и сообщества соответствующих открытых проектов - основа нового настольного клиента Windows.

### Драйверы GPU

- **libadrenotools и драйверы Vulkan / Turnip для устройств Qualcomm Adreno на Android.**

### Инструменты, сервисы и тестирование

- **[master1274 (4PDA)](https://4pda.to/forum/index.php?showuser=5042804)** - особая благодарность за тестирование, подробные отчёты об ошибках и предложения по улучшению интерфейса и производительности.
- **[RetroAchievements / rcheevos](https://github.com/RetroAchievements/rcheevos)** (**Jamiras** и сообщество RetroAchievements) - официальная C-библиотека достижений, таблиц лидеров, Rich Presence и режима **Hardcore**.

## Prebuilt Native Libraries (Android `jniLibs`)

The repository includes prebuilt native shared libraries required for reproducible Android APK packaging:

- `app/src/main/jniLibs/arm64-v8a/liblibrashader.so`
- `app/src/main/jniLibs/armeabi-v7a/liblibrashader.so`
- `app/src/main/jniLibs/x86_64/liblibrashader.so`

## License Compliance

Upstream third-party components retain their original licenses (MIT, Apache-2.0, BSD, MPL-2.0, LGPL, or GPL as specified in their respective source trees and upstream repositories).
