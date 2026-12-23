<p align="center"><img src="logo.png" width="220" alt="STORM WII U Logo" /></p>
<h1 align="center">STORM WII U</h1>
<img src="https://img.shields.io/badge/Platform-Nintendo%20Wii%20U-00E5FF?style=flat-square" alt="Platform Nintendo Wii U" />
<img src="https://img.shields.io/badge/Core-Cemu%20%7C%20STORM%20DRC%20Bridge-7C3AED?style=flat-square" alt="Core Cemu STORM DRC Bridge" />
<img src="https://img.shields.io/badge/Android-Kotlin%20%7C%20Jetpack%20Compose%20%7C%20ARM64-3DDC84?style=flat-square" alt="Android Kotlin Jetpack Compose ARM64" />
<img src="https://img.shields.io/badge/Desktop-.NET%2010%20%7C%20Avalonia%20UI%20%7C%20SkiaSharp-8B5CF6?style=flat-square" alt="Desktop .NET 10 Avalonia UI SkiaSharp" />
<img src="https://img.shields.io/badge/Graphics-Vulkan%20%7C%20GLES%203%20%7C%20AMD%20FSR%203.1-F97316?style=flat-square" alt="Graphics Vulkan GLES 3 AMD FSR 3.1" />
<img src="https://img.shields.io/badge/License-MPL--2.0-22C55E?style=flat-square" alt="License MPL-2.0" />

> Флагманский кроссплатформенный эмулятор Nintendo Wii U для Android и Windows x64 на базе STORM CORE (Cemu) с однооконным и двухоконным режимами, беспроводным вторым экраном STORM DRC Bridge, AMD FSR 3.1 и 4 режимами мультиплеера.

**Версия:** `1.3.11` | **GitHub:** [STORM_WII_U](https://github.com/ReiKatari/STORM_WII_U) | **Релизы:** [Релиз 1.3.11](https://github.com/ReiKatari/STORM_WII_U/releases/tag/1.3.11) | **STORM GAMES WORLD:** [Страница программы](https://stormgamesworld.ru/programs?repo=STORM_WII_U) | **Конфиденциальность:** [PRIVACY_POLICY.md](PRIVACY_POLICY.md) | **Лицензии:** [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)

## О проекте

**STORM WII U** - это современный 100% бесплатный эмулятор с открытым исходным кодом (**MPL-2.0**, без рекламы, подписок и телеметрии) для **Nintendo Wii U** на **Android 8.0+ (API 26+)** и **Windows 10/11 (x64)**.

Приложение открывается в полноэкранном режиме без системных панелей, работает на архитектуре **STORM CORE** на базе **Cemu** с ускорителем **STORM COMPILER**, поддерживает однооконный (`TV <-> GamePad DRC`, PiP, split-screen) и двухоконный режимы, беспроводной второй экран **STORM DRC Bridge** (ПК <-> Android), **6-уровневый AMD FSR 3.1**, 4 режима мультиплеера и 12 языков.

## Технологический стек

- **Ядро и компилятор**: C/C++20, Cemu, ZArchive (.wua), STORM COMPILER (AVX2, SSE2, ARM64 NEON), glslang
- **Android**: Kotlin, Jetpack Compose, Android NDK 28, Google Oboe, Coil
- **Windows x64**: .NET 10, Avalonia UI, SkiaSharp, cubeb, STORM INSTALLER
- **Графика и шейдеры**: Vulkan, OpenGL / GLES 3, Vulkan-Headers, AMD FSR 3.1 (RCAS), librashader (.slangp)
- **Онлайн и архивы**: STORM DRC Bridge (UDP 34810 / SGW Room), RetroAchievements (rcheevos), 4-Mode Netplay, Apache Commons Compress, zlib, zstd
- **Сборка и качество**: CMake, Ninja, Gradle, MSVC, 317 правил EQ8 Ultra (E001-E317)

## Поддерживаемые платформы и форматы

| Компонент / режим | Форматы и возможности |
| --- | --- |
| **Образы и архивы Nintendo Wii U** | `.wud`, `.wux`, `.wua` (`ZArchive`), `.wuhb`, `.rpx`, `.elf`, а также архивы `.zip` и `.7z` |
| **Однооконный режим (Android и Windows)** | ТВ 16:9 (`1280x720` / `1920x1080` / `2560x1440`), переключение `TV <-> GamePad (DRC)`, PiP, split-screen, сенсорный ввод DRC |
| **Двухоконный режим (Windows)** | Основное ТВ-окно Avalonia и открепляемое окно `GamePad (DRC)` (`854x480`) |
| **STORM DRC Bridge (ПК <-> Android)** | Беспроводной второй экран GamePad по LAN (UDP `34810`) или интернету по 6-символьному коду комнаты SGW (`mode=drc_companion`): видео `854x480`, звук `48 кГц` стерео PCM, мультитач, стики, гироскоп и акселерометр |

| Файл релиза | Платформа | Описание |
| --- | --- | --- |
| `STORM_WII_U_1.3.11.apk` | Android 8.0+ (`arm64-v8a`) | Подписанный APK с ядром Cemu, клиентом STORM DRC Bridge, `/storage/emulated/0/STORM WII U/` и 12 языками |
| `STORM_WII_U_1.3.11_Windows.zip` | Windows 10/11 (x64) | Портативная сборка `STORM WII U.exe` + `storm_wii_u_core.dll` и 2-Window Desktop Mode |
| `STORM_WII_U_1.3.11_Setup.exe` | Windows 10/11 (x64) | Установщик `STORM INSTALLER` с подписью `STORM TEAM` и чистым удалением |

## Ключевые возможности

- **Ядро STORM CORE на базе Cemu**: оптимизация SIMD (AVX2 / SSE2 / ARM64 NEON), тройная буферизация, выравнивание `alignas(64)`, отсутствие атомарной конкуренции в `FastMemCache`, асинхронная компиляция шейдеров и флаги `-O3` / `/O2 /Gy /OPT:REF /OPT:ICF`.
- **Графика, AMD FSR 3.1 и шейдеры**: Vulkan и OpenGL / GLES 3, **6-уровневый AMD FSR 3.1** (Super Quality 80% по умолчанию) с резкостью RCAS, шейдеры RetroArch `.slangp` (`librashader`) и 7 калибровочных ТВ-таблиц с живым фоном.
- **STORM DRC Bridge и управление**: одновременный вывод TV + GamePad (`854x480`) на одном или двух окнах либо по беспроводной сети на Android-устройство, поддержка кнопок `ZL`/`ZR`, сенсорного ввода и датчиков движения.
- **Быстрое сохранение/загрузка и перемотка**: мгновенные слоты (`F5` / `F8`), автосохранение, перемотка времени назад (Rewind) и ограничения режима RetroAchievements **Hardcore**.
- **Аудио DSP, мультиплеер и RA**: cubeb (ISC) и Google Oboe (Apache-2.0), двухступенчатая стереопанорама Dual-Stage (якорь баса 140 Гц, псевдостерео >220 Гц, лимитер 0.85, кэш `std::exp`), 4 режима мультиплеера и достижения RetroAchievements (`rcheevos`).
- **Единая папка хранения `/storage/emulated/0/STORM WII U/` (E317)**: при наличии разрешения доступа к файлам создаются все 13 стандартных подпапок (`bios`, `saves`, `states`, `cheats`, `covers`, `screenshots`, `shaders`, `bezels`, `roms`, `logs`, `settings`, `drivers`, `cache`) с безопасным односторонним копированием существующих данных и откатом к Scoped Storage; драйверы Vulkan `.so` остаются в `filesDir/vulkan_drivers`.
- **Каталог SGW и 12 языков**: проверка `md5`, `crc`, `fileSizeBytes` и `chdSha1`, приоритет `/dl/<releaseId>`, безопасный диалог разрешений Android 13+, адаптивные `FlowRow`-раскладки (выпадающий список платформ сохранён) и 100% локализация на 12 языков (`ru`, `en`, `de`, `fr`, `es`, `it`, `pt`, `ja`, `zh`, `ko`, `hi`, `id`).

## Инструкция по использованию и горячие клавиши

### Быстрый старт (Android и Windows)
1. Запустите **STORM WII U** и добавьте папки с играми (`.wud`, `.wux`, `.wua`, `.wuhb`, `.rpx`, `.elf`, `.zip`, `.7z`) в **«Настройки -> Библиотека, обложки и бейджи -> Папки с ROM»** или загрузите проект через **STORM GAMES WORLD**.
2. Для подключения второго экрана **STORM DRC Bridge** откройте раздел DRC Bridge на ПК и Android в одной сети LAN (UDP `34810`) или введите 6-символьный код комнаты SGW.
3. Настройте рендерер (**Vulkan** / **OpenGL**), уровень **AMD FSR 3.1**, режим `1-Window / 2-Window`, раскладку управления и стереопанораму Dual-Stage.

### Горячие клавиши (Windows)
- **Управление**: Стрелки / `WASD` (D-Pad / стик), `Z` / `J` (B), `X` / `K` (A), `C` / `L` (Y), `V` / `I` (X), `A` / `Q` (L/ZL), `S` / `E` (R/ZR), `Enter` (Plus), `Backspace` (Minus), геймпады **XInput** и мышь для сенсорного экрана DRC.
- **`Ctrl+K`** - Быстрый поиск и запуск игры
- **`Esc`** - Открыть / закрыть меню паузы
- **`F5` / `F8`** - Быстрое сохранение / Быстрая загрузка
- **`Space`** - Ускорение эмуляции (Fast-Forward)
- **`F11`** - Полноэкранный режим
- **`F12`** - Сохранить скриншот в PNG (`%APPDATA%\STORM_WII_U\screenshots`)

## Сборка из исходного кода

### Требования
- **Android**: JDK 21, Android SDK Platform 36 (`compileSdk = 36`, `minSdk = 26`), Android NDK `28.0.13004108`, CMake `3.22.1+`, Ninja.
- **Windows x64**: Visual Studio 2022 / Insiders (MSVC), CMake, Ninja, Windows SDK 10.0, .NET 10 SDK (`10.0+`).

### Команды сборки
```bash
git clone https://github.com/ReiKatari/STORM_WII_U.git
cd STORM_WII_U

# 1. Нативное ядро (Windows x64, низконагруженная сборка)
cmake -S core -B core/build_win -G Ninja -DCMAKE_BUILD_TYPE=Release
cmake --build core/build_win --parallel 4
./core/build_win/core_smoke_test.exe

# 2. Клиент Windows x64 (.NET 10 + Avalonia)
dotnet publish windows/src/StormWiiU.Desktop/StormWiiU.Desktop.csproj -c Release -r win-x64 --self-contained true -m:2

# 3. Релизная сборка Android APK (низконагруженная сборка)
./gradlew :app:assembleRelease --max-workers=2 -Dorg.gradle.priority=low
```

## Благодарности и открытые проекты (Credits)

Проект **STORM WII U** создан благодаря ценному вкладу тестировщиков и выдающейся работе авторов открытых проектов:

- **[master1274 (4PDA)](https://4pda.to/forum/index.php?showuser=5042804)** - особая благодарность за тестирование, подробные отчёты об ошибках и предложения по улучшению интерфейса и производительности.
- **[Cemu](https://github.com/cemu-project/Cemu)** (**Exzap**, **Petergov** и участники проекта) - основная архитектура эмуляции Nintendo Wii U (лицензия MPL-2.0).
- **[ZArchive](https://github.com/Exzap/ZArchive)** (**Exzap**) - библиотека сжатых архивов `.wua` для Wii U (MIT).
- **[cubeb](https://github.com/mozilla/cubeb)** (ISC), **[glslang](https://github.com/KhronosGroup/glslang)** (BSD-3-Clause / Apache-2.0) и **[Vulkan-Headers](https://github.com/KhronosGroup/Vulkan-Headers)** (Apache-2.0) - низколатентное аудио, компиляция SPIR-V и заголовки Vulkan.
- **[AMD FidelityFX Super Resolution 3.1 (FSR 3.1)](https://github.com/GPUOpen-Effects/FidelityFX-SDK)** - масштабирование и резкость RCAS (MIT).
- **[librashader](https://github.com/SnowflakePowered/librashader)** (**Ronny Chan / SnowflakePowered**) - движок шейдеров RetroArch `.slangp` (MPL-2.0 / GPL-3.0).
- **[RetroAchievements / rcheevos](https://github.com/RetroAchievements/rcheevos)** (**Jamiras** и сообщество RetroAchievements) - официальная C-библиотека достижений, таблиц лидеров, Rich Presence и режима **Hardcore** (MIT).
- **[Google Oboe](https://github.com/google/oboe)** - библиотека низколатентного вывода аудио AAudio / OpenSL ES для Android (Apache-2.0).
- **[WatermelonDS](https://github.com/SapphireRhodonite/WatermelonDS)** (**SapphireRhodonite**) - референс визуальной дизайн-системы, структуры настроек, меню паузы, процедурных 3D-скинов и двойного зеркала обновлений.
- **[Avalonia UI](https://avaloniaui.net/)**, **[SkiaSharp](https://github.com/mono/SkiaSharp)**, **Jetpack Compose**, **Coil**, **Apache Commons Compress**, **OpenSSL / libcurl / zlib / zstd / pugixml / glm** и **[Libretro Thumbnails](https://github.com/libretro-thumbnails)**.

## Лицензия, конфиденциальность и информация о бесплатности

**STORM WII U** полностью бесплатен и распространяется с открытым исходным кодом (**MPL-2.0**): **0** рекламы, **0** платных версий и подписок, **0** встроенных покупок и **0** телеметрии. Подробные условия и перечень компонентов доступны в файлах [PRIVACY_POLICY.md](PRIVACY_POLICY.md), [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) и на портале [stormgamesworld.ru](https://stormgamesworld.ru/programs?repo=STORM_WII_U).
