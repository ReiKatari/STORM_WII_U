<p align="center">
  <img src="logo.png" width="220" alt="STORM WII U Logo" />
</p>

<h1 align="center">STORM WII U</h1>

<p align="center">
  <strong>Флагманский кроссплатформенный эмулятор Nintendo Wii U для Android и Windows x64 (единое оптимизированное ядро STORM CORE на базе Cemu + STORM COMPILER + Vulkan / OpenGL ES 3 + AMD FSR 3.1 + 1-Window и 2-Window режимы + беспроводной второй экран STORM DRC Bridge + 4 режима мультиплеера + RetroAchievements + интерфейс Watermelon / AuroraFluid)</strong><br />
  Версия <code>1.3.9</code> | Платформы: <code>Android (arm64-v8a)</code> и <code>Windows x64</code>
</p>

<p align="center">
  <a href="https://github.com/ReiKatari/STORM_WII_U">GitHub Repository</a> -
  <a href="https://github.com/ReiKatari/STORM_WII_U/releases/tag/1.3.9">Релиз STORM WII U 1.3.9</a> -
  <a href="https://stormgamesworld.ru/programs?repo=STORM_WII_U">Страница на STORM GAMES WORLD</a> -
  <a href="PRIVACY_POLICY.md">Политика конфиденциальности (Privacy Policy)</a> -
  <a href="THIRD_PARTY_LICENSES.md">Лицензии и компоненты (Third-Party Licenses)</a>
</p>

---

## О проекте

**STORM WII U** - это современный 100% бесплатный эмулятор с открытым исходным кодом (**MPL-2.0**, без рекламы, без платных подписок и без телеметрии) для **Nintendo Wii U** на **Android 8.0+ (API 26+)** и **Windows 10/11 (x64)**.

Проект выполнен в фирменном визуальном стиле экосистемы **STORM** (единая дизайн-система **Watermelon** на Android и **AuroraFluid** на Windows), открывается мгновенно в полноэкранном режиме без системных панелей и работает на архитектуре **STORM CORE** на базе **Cemu** с ускорителем **STORM COMPILER**, поддержкой **Vulkan / OpenGL ES 3**, асинхронной компиляции шейдеров, **6-уровневого апскейлинга AMD FSR 3.1**, **однооконного (TV <-> GamePad DRC swap, PiP, split-screen) и двухоконного режимов**, уникального моста **STORM DRC Bridge** (телефон или планшет Android как беспроводной Wii U GamePad), **7 калибровочных ТВ-таблиц**, **двухступенчатой стереопанорамы DSP** и полной 12-язычной локализации.

---

## Что нового в версии 1.3.9

- **Единый канонический интерфейс и ноль сокращений (E309, E310):** устранены сокращения (`Выключено` вместо сокращений) и лишние слова в локалях Android и Windows, добавлена тёмная тема модальных диалогов.
- **Ноль горизонтальных скроллов и наложений (E311, E312):** горизонтальные ленты чипов и кнопок заменены на `FlowRow` (с сохранением выпадающего списка платформ), убран горизонтальный скролл в компактных настройках Windows, добавлен детерминированный тест геометрии `OverlayGeometryBoundsTest`.
- **Оптимизация STORM COMPILER и STORM CORE (E313-E315):** выравнивание `alignas(64)` и устранение атомарной конкуренции `FastMemCache`, флаги `/Gy /OPT:REF /OPT:ICF` и `--gc-sections`, кэширование `std::exp` в стереопанораме Dual-Stage и тест паритета `StormCompilerParityTest`.

## Что нового в версии 1.3.8

- **Безопасный диалог доступа к хранилищу на Android 13+ (E301):** запуск разрешения всех файлов переведён из синхронного старта в отложенный диалог на 12 языках с сохранением `.commit()` и `FLAG_ACTIVITY_NO_HISTORY`.
- **Аутентичные калибровочные ТВ-таблицы и живой фон (E302, E307):** обновлены таблицы UEIT-0167, TIT-0249 bis, Philips PM5544, EBU, Telefunken FuBK и RCA Indian Head, добавлен живой фон и полноэкранный просмотр на Windows.
- **Защита сканирования библиотеки, каталог SGW и DSP (E304, E305, E308):** сохранение `md5`, `crc`, `fileSizeBytes` и `chdSha1` с приоритетом `/dl/<releaseId>`, двухступенчатая стереопанорама Dual-Stage (`0..12`, якорь баса 140 Гц, декоррелятор >220 Гц, мягкий лимитер 0.85).

---

## Поддерживаемые форматы и режимы экрана

| Режим / компонент | Возможности и форматы |
| --- | --- |
| **Образы и архивы Wii U** | `.wud`, `.wux`, `.wua` (`ZArchive`), `.wuhb`, `.rpx`, `.elf`, а также архивы `.zip` и `.7z` |
| **Однооконный режим (Android и Windows)** | Полноэкранный ТВ 16:9 (`1280x720` / `1920x1080` / `2560x1440`), мгновенное переключение `TV <-> GamePad (DRC)`, картинка-в-картинке (PiP), разделённый экран и сенсорный ввод DRC |
| **Двухоконный режим (Windows)** | Основное ТВ-окно Avalonia и отдельное открепляемое окно `GamePad (DRC)` (`854x480`) с полным вводом кликов и перетаскивания |
| **STORM DRC Bridge (ПК <-> Android)** | Использование телефона или планшета Android как беспроводного второго экрана GamePad по LAN (UDP-автопоиск, порт `34810`) или через интернет по 6-символьному коду комнаты SGW (`mode=drc_companion`): поток видео `854x480`, звук `48 кГц` стерео PCM, мультитач, кнопки, стики, гироскоп и акселерометр |

---

## Ключевые особенности и архитектура

### 1. Нативное ядро `storm_wiiu_core` на базе Cemu
- **Графика и производительность**: Vulkan и OpenGL / GLES 3, асинхронная компиляция шейдеров, **6-уровневый AMD FSR 3.1** (по умолчанию Super Quality 80%) с резкостью RCAS, ускорение SIMD (AVX2 / SSE2 / ARM64 NEON) и тройная буферизация.
- **Шейдеры, звук и память**: поддержка пресетов RetroArch `.slangp` (`librashader`), **cubeb** (ISC) и **Google Oboe** (Apache-2.0), двухступенчатая стереопанорама Dual-Stage с кэшированием `std::exp`, выравнивание `alignas(64)` и флаги `-O3` / `/O2 /Gy /OPT:REF /OPT:ICF`.

### 2. Экосистема, мультиплеер и 12 языков
- **4 режима мультиплеера**: локальная игра, LAN, интернет-ретранслятор и Local-over-Internet.
- **RetroAchievements, каталог и локализация**: официальная библиотека **rcheevos** (Softcore / Hardcore), каталог **STORM GAMES WORLD** и 100% перевод на 12 языков (`ru`, `en`, `de`, `fr`, `es`, `it`, `pt`, `ja`, `zh`, `ko`, `hi`, `id`).

---

## Релиз 1.3.9

| Файл релиза | Назначение | Ключевые возможности |
| --- | --- | --- |
| `STORM_WII_U_1.3.9.apk` | Подписанная сборка для Android 8.0+ (`arm64-v8a`) | Ядро Cemu, однооконный режим и клиент **STORM DRC Bridge**, AMD FSR 3.1, 4 режима мультиплеера, RetroAchievements, Block 24 (316 правил EQ8 Ultra) и 12 языков |
| `STORM_WII_U_1.3.9_Windows.zip` | Портативная сборка для Windows 10/11 (x64) | Автономный `STORM WII U.exe` + `storm_wiiu_core.dll`, 2-Window Desktop Mode, хост **STORM DRC Bridge**, настройки графики/Dual-Stage DSP, ТВ-калибровка и живой фон |
| `STORM_WII_U_1.3.9_Setup.exe` | Установщик для Windows 10/11 (x64) | Эталонный `STORM INSTALLER` (12 языков, 9 тем, 13 акцентов, Standard/Portable, Drag-and-Drop, подпись `STORM TEAM`) и чистое удаление |

---

## Инструкция по использованию и горячие клавиши

### Быстрый старт (Android и Windows)
1. Запустите **STORM WII U** и добавьте папки с играми (`.wud`, `.wux`, `.wua`, `.wuhb`, `.rpx`, `.elf`, `.zip`, `.7z`) в **«Настройки -> Библиотека, обложки и бейджи -> Папки с ROM»** или загрузите проект через каталог **STORM GAMES WORLD**.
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

---

## Сборка из исходного кода

### Требования (Android)
- **JDK**: 21
- **Android SDK**: Platform 36 (`compileSdk = 36`, `minSdk = 26`)
- **Android NDK**: `28.0.13004108`
- **CMake**: `3.22.1+` + **Ninja**

### Требования (Windows x64)
- **Visual Studio 2022 / Insiders (MSVC)** + **CMake** + **Ninja** + **Windows SDK 10.0** (для `storm_wiiu_core.dll`)
- **.NET 10 SDK** (`10.0+`) (для клиента Avalonia UI и установщика)

### Команды сборки
```bash
git clone https://github.com/ReiKatari/STORM_WII_U.git
cd STORM_WII_U

# 1. Нативное ядро (Windows x64, низконагруженная сборка)
cmake -S core -B core/build_win -G Ninja -DCMAKE_BUILD_TYPE=Release
cmake --build core/build_win --parallel 4
./core/build_win/core_smoke_test.exe

# 2. Клиент Windows x64 (.NET 10 + Avalonia)
dotnet publish windows/src/StormWiiU.Desktop/StormWiiU.Desktop.csproj -c Release -r win-x64 --self-contained true -m:4

# 3. Релизная сборка Android APK (низконагруженная сборка)
./gradlew :app:assembleRelease --max-workers=3 -Dorg.gradle.priority=low
```
Готовые артефакты релиза сохраняются в папку `releases/`:
- `releases/STORM_WII_U_1.3.9.apk`
- `releases/STORM_WII_U_1.3.9_Windows.zip`
- `releases/STORM_WII_U_1.3.9_Setup.exe`

---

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

---

## Лицензия, конфиденциальность и раскрытие монетизации

- **Монетизация:** STORM WII U полностью бесплатен и распространяется с открытым исходным кодом (**MPL-2.0**) без платных версий, встроенных покупок, подписок, рекламы и телеметрии.
- **Политика конфиденциальности:** [PRIVACY_POLICY.md](PRIVACY_POLICY.md) (ноль телеметрии, хранение только локальных файлов и токена RetroAchievements при явном входе).
- **Сторонние лицензии:** [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) (полный перечень лицензий Cemu, ZArchive, cubeb, glslang, Vulkan-Headers, rcheevos, Google Oboe, librashader, AMD FSR 3.1, Avalonia UI, SkiaSharp и зависимостей Android).
