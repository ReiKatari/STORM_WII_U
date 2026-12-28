<p align="center"><img src="logo.png" alt="STORM WII U" width="128" height="128" /></p>

<h1 align="center">STORM WII U</h1>

<p align="center">
<img src="https://img.shields.io/badge/Rust-Native_Desktop-8b5cf6?style=for-the-badge&logo=rust&logoColor=white" alt="Rust" />
<img src="https://img.shields.io/badge/WebView2-Tao_%2F_Wry-06b6d4?style=for-the-badge" alt="WebView2" />
<img src="https://img.shields.io/badge/Android-Jetpack_Compose-10b981?style=for-the-badge&logo=android&logoColor=white" alt="Android Jetpack Compose" />
<img src="https://img.shields.io/badge/Core-Native_C%2B%2B-3b82f6?style=for-the-badge" alt="Native C++ Core" />
<img src="https://img.shields.io/badge/Graphics-Vulkan_%2F_GLES_%2F_WebGL2-f59e0b?style=for-the-badge" alt="Vulkan / GLES / WebGL2" />
<img src="https://img.shields.io/badge/Languages-16-ec4899?style=for-the-badge" alt="16 Languages" />
</p>

## Описание

**STORM WII U** - полностью бесплатный эмулятор без рекламы, без платных подписок и без телеметрии для систем **Nintendo Wii U (дисковые образы, сжатые архивы WUA и цифровые релизы eShop / homebrew)** на **Windows** и **Android**.

Новый настольный клиент Windows перенесен на единую высокопроизводительную архитектуру **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) в фирменной дизайн-системе **STORM AURORA FLUID**. Клиент Android построен на **Jetpack Compose** с хранением пользовательских данных в открытой папке `/storage/emulated/0/STORM WII U/` и поддержкой полноэкранного режима без системных панелей.

Полезные документы и ссылки: [Политика конфиденциальности](PRIVACY_POLICY.md) | [Сторонние компоненты](THIRD_PARTY_LICENSES.md) | [Страница на STORM GAMES WORLD](https://stormgamesworld.ru/programs?repo=STORM_WII_U) | [Репозиторий GitHub](https://github.com/ReiKatari/STORM_WII_U).

<details>
<summary><strong>Скриншоты интерфейса</strong></summary>

<p align="center"><img src="assets/screenshots/01_library.png" alt="Библиотека игр STORM WII U" width="900" /></p>
<p align="center"><img src="assets/screenshots/02_settings.png" alt="Настройки STORM WII U" width="900" /></p>
<p align="center"><img src="assets/screenshots/03_gameplay.png" alt="Игровой процесс STORM WII U" width="900" /></p>
<p align="center"><img src="assets/screenshots/04_sgw.png" alt="Каталог STORM GAMES WORLD в STORM WII U" width="900" /></p>
<p align="center"><img src="assets/screenshots/05_guide.png" alt="Интерактивная инструкция STORM WII U" width="900" /></p>

</details>

## Происхождение и форки

Оригинальная оболочка **STORM TEAM** на базе архитектуры **Cemu** и библиотеки сжатых архивов **ZArchive** с беспроводным мостом второго экрана **STORM DRC Bridge**.

В рамках экосистемы **STORM** проект STORM WII U использует единую архитектуру настольной оболочки на Rust, общий установщик Windows, унифицированное окно обновлений с зеркалами **GitHub** и **STORM GAMES WORLD**, а также общий стандарт локализации на 16 языков.

## Описание технологического стека
- **Настольный клиент Windows (Rust)**: `Rust`, `Tao`, `Wry/WebView2`, `Axum`, `Tokio`, локальный loopback-сервер с сессионным токеном, кастомное окно без системных рамок, системный трей и дизайн-система **STORM AURORA FLUID**.
- **Аудио и ввод Windows**: низколатентный вывод звука **WASAPI**, нативная поддержка геймпадов **XInput**, прямой проброс клавиатуры и мыши.
- **Графика Windows**: аппаратный рендеринг **WebGL2**, многопроходная постобработка **librashader** и масштабирование **AMD FidelityFX FSR**.
- **Клиент Android**: `Kotlin`, `Jetpack Compose`, `Material 3`, `Android NDK`, низколатентный звук **Google Oboe** (AAudio / OpenSL ES), `Coil` и загрузка пользовательских драйверов GPU через `libadrenotools`.
- **Нативные ядра эмуляции (C/C++)**: Cemu, ZArchive внутри оптимизированной среды **STORM COMPILER** (SIMD AVX2 / SSE2 / ARM64 NEON, выровненные структуры памяти и быстрые кэши).
- **Онлайн, архивы и обложки**: `rcheevos` (RetroAchievements), поддержка архивов ZIP/7Z и сжатых образов, база обложек **Libretro Thumbnails**.
- **Установщик Windows**: единый однофайловый установщик на **.NET Windows Forms** со сжатием, чистым путем `C:\Program Files\STORM WII U`, тихим режимом `/S` и безопасным удалением.

## Ключевые возможности

- **Точная эмуляция и производительность**: нативные ядра C++ (Cemu, ZArchive) с ускорителем **STORM COMPILER** (SIMD AVX2 / SSE2 / ARM64 NEON, выравнивание структур по кэш-линиям, быстрые неблокирующие счетчики).
- **Профильные возможности платформ**: Два экрана (TV и сенсорный GamePad DRC), режимы переключения TV/DRC, PiP и split-screen, открепляемое окно GamePad на ПК, беспроводной второй экран STORM DRC Bridge (ПК и Android), микрофон, гироскоп и NFC.
- **Современный интерфейс STORM AURORA FLUID**: единая дизайн-система для Windows (`Rust` + `WebView2`) и Android (`Jetpack Compose`), 9 тем оформления, 13 акцентов, плавная анимация, кастомные выпадающие списки, переносимые вкладки и системный трей на Windows.
- **Библиотека игр и быстрый поиск**: сетка обложек, компактный список, автоматическое сканирование каталогов и архивов (ZIP, 7Z и поддерживаемые форматы образов), фильтрация по платформам и моментальный поиск.
- **Графика, шейдеры и безели**: аппаратный вывод **Vulkan**, **OpenGL ES** и **WebGL2**, многопроходной конвейер шейдеров **librashader** (`.slangp` / `.glslp`), пространственное масштабирование **AMD FidelityFX FSR**, библиотека аутентичных 3D-скинов и безелей.
- **Низколатентный звук**: вывод звука через **WASAPI** на Windows и **Google Oboe** (AAudio / OpenSL ES) на Android со стереообработкой без щелчков и рассинхронизации.
- **Управление и периферия**: полная поддержка геймпадов **XInput** и Android HID, гибкое переназначение клавиш, горячие клавиши, профили управления и экранный оверлей с настройкой прозрачности и масштаба.
- **Удобство игры**: быстрые сохранения и загрузка, ускорение времени, перемотка назад, пауза с единым меню, скриншоты, локальные патчи и читы.
- **Онлайн-функции**: интеграция **RetroAchievements (`rcheevos`)** (достижения, таблицы лидеров, Rich Presence, режим Hardcore), загрузка обложек **Libretro Thumbnails** и единое окно обновлений с выбором зеркал (`GitHub` / `STORM GAMES WORLD`).
- **16 языков и интерактивная инструкция (`F1`)**: полная локализация интерфейса, установщика, трея и руководства с алфавитным списком языков на родном языке и поддержкой RTL (`ar` / `ur`).

## Поддерживаемые платформы и форматы

| Компонент / режим | Форматы и возможности |
| --- | --- |
| **Образы и архивы Nintendo Wii U** | `.wud`, `.wux`, `.wua` (`ZArchive`), `.wuhb`, `.rpx`, `.elf`, а также архивы `.zip` и `.7z` |
| **Однооконный режим (Android и Windows)** | ТВ 16:9 (`1280x720` / `1920x1080` / `2560x1440`), переключение `TV <-> GamePad (DRC)`, PiP, split-screen, сенсорный ввод DRC |
| **Двухоконный режим (Windows)** | Основное ТВ-окно Rust / WebView2 и открепляемое окно `GamePad (DRC)` (`854x480`) |
| **STORM DRC Bridge (ПК <-> Android)** | Беспроводной второй экран GamePad по LAN (UDP `34810`) или интернету по 6-символьному коду комнаты SGW (`mode=drc_companion`): видео `854x480`, звук `48 кГц` стерео PCM, мультитач, стики, гироскоп и акселерометр |

**Примечание по BIOS:** Ключи и системные данные Wii U при необходимости подключаются пользователем локально внутри рабочей папки эмулятора.

## Установка и запуск

- **Windows (Установщик)**: скачайте файл `Setup.exe` со страницы релизов [GitHub](https://github.com/ReiKatari/STORM_WII_U/releases) или [STORM GAMES WORLD](https://stormgamesworld.ru/programs?repo=STORM_WII_U) и запустите мастер установки. Путь по умолчанию: `C:\Program Files\STORM WII U`. Поддерживается тихая установка с ключом `/S`.
- **Windows (Портативный режим)**: скачайте архив `Portable.zip`, распакуйте в любую папку и запустите `STORM WII U.exe`. Рядом создается маркер `.portable` и каталог `data/`, без записей в реестр.
- **Android (APK)**: скачайте файл `.apk` со страницы релизов [GitHub](https://github.com/ReiKatari/STORM_WII_U/releases) или [STORM GAMES WORLD](https://stormgamesworld.ru/programs?repo=STORM_WII_U) и установите на смартфон или планшет (единая подпись позволяет обновлять поверх без удаления сохранений). Рабочий каталог: `/storage/emulated/0/STORM WII U/`.
- **Горячие клавиши и инструкция**: нажмите `F1` для открытия встроенной интерактивной инструкции на вашем языке, `Ctrl+O` для запуска образа, `F11` для полноэкранного режима и `Esc` для меню паузы.
- **Обновления**: встроенное окно обновлений проверяет свежие релизы через зеркала **STORM GAMES WORLD** и **GitHub** и поддерживает установку прямо из приложения.

## Благодарности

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

## Локализация и описание на 16 языках

<details>
<summary><strong>Deutsch</strong></summary>

<div>

**STORM WII U** - Kostenloser Emulator ohne Werbung, Abonnements und Telemetrie für **Wii U, Wii U eShop**.

- Neue Windows-Desktop-App auf **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) im Design **STORM AURORA FLUID**, Android-App mit **Jetpack Compose** und native C++-Kerne (**Kerne:** Cemu, ZArchive).
- Bibliothek mit Covern, Shader-Pipeline (`librashader`), Rahmen- und Bezel-Bibliothek, Speicherstände, Zeitraffer, Rücklauf, RetroAchievements, Gamepad-Unterstützung und interaktive Anleitung (F1).
- Windows: `Setup.exe` (`C:\Program Files\STORM WII U`, silent `/S`) oder `Portable.zip` (`.portable` + `data/`). Android: `.apk`-Datei installieren (einheitliche Signatur für direkte Updates).

</div>

</details>

<details>
<summary><strong>English</strong></summary>

<div>

**STORM WII U** - Free emulator with no ads, no subscriptions, and no telemetry for **Wii U, Wii U eShop**.

- Built on a new **Rust** Windows desktop shell (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) with **STORM AURORA FLUID**, **Android Jetpack Compose**, and native C++ emulation cores (**Cores:** Cemu, ZArchive).
- Cover-art library, `librashader` shader pipeline, bezels and skins, save states, fast forward, rewind, RetroAchievements, full controller mapping, and an interactive built-in guide (F1).
- Windows: run `Setup.exe` (`C:\Program Files\STORM WII U`, silent `/S`) or extract `Portable.zip` (`.portable` + `data/`). Android: install the `.apk` package (unified signature supports in-place updates).

</div>

</details>

<details>
<summary><strong>Español</strong></summary>

<div>

**STORM WII U** - Emulador gratuito, sin anuncios, sin suscripciones y sin telemetría para **Wii U, Wii U eShop**.

- Nueva aplicación de escritorio en Windows con **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) y **STORM AURORA FLUID**, cliente **Android Jetpack Compose** y núcleos nativos en C++ (**Núcleos:** Cemu, ZArchive).
- Biblioteca con carátulas, shaders (`librashader`), marcos y biseles, estados guardados, avance rápido, rebobinado, RetroAchievements, soporte completo de mandos y guía interactiva (F1).
- Windows: ejecuta `Setup.exe` (`C:\Program Files\STORM WII U`, silencioso `/S`) o descomprime `Portable.zip` (`.portable` + `data/`). Android: instala el archivo `.apk`.

</div>

</details>

<details>
<summary><strong>Français</strong></summary>

<div>

**STORM WII U** - Émulateur gratuit, sans publicité, sans abonnement et sans télémétrie pour **Wii U, Wii U eShop**.

- Nouvelle application Windows en **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) avec **STORM AURORA FLUID**, client **Android Jetpack Compose** et cœurs natifs C++ (**Cœurs:** Cemu, ZArchive).
- Bibliothèque avec jaquettes, shaders (`librashader`), habillages et bordures, sauvegardes instantanées, avance rapide, rembobinage, RetroAchievements, prise en charge complète des manettes et guide interactif (F1).
- Windows : lancez `Setup.exe` (`C:\Program Files\STORM WII U`, silencieux `/S`) ou extrayez `Portable.zip` (`.portable` + `data/`). Android : installez le fichier `.apk`.

</div>

</details>

<details>
<summary><strong>Italiano</strong></summary>

<div>

**STORM WII U** - Emulatore gratuito, senza pubblicità, senza abbonamenti e senza telemetria per **Wii U, Wii U eShop**.

- Nuova app desktop Windows in **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) con **STORM AURORA FLUID**, client **Android Jetpack Compose** e core nativi C++ (**Core:** Cemu, ZArchive).
- Libreria con copertine, pipeline shader (`librashader`), cornici e skin, salvataggi rapidi, avanzamento veloce, riavvolgimento, RetroAchievements, supporto controller completo e guida interattiva (F1).
- Windows: avvia `Setup.exe` (`C:\Program Files\STORM WII U`, silenzioso `/S`) o estrai `Portable.zip` (`.portable` + `data/`). Android: installa il pacchetto `.apk`.

</div>

</details>

<details>
<summary><strong>Português (Brasil)</strong></summary>

<div>

**STORM WII U** - Emulador gratuito, sem anúncios, sem assinaturas e sem telemetria para **Wii U, Wii U eShop**.

- Novo cliente desktop Windows em **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) com **STORM AURORA FLUID**, cliente **Android Jetpack Compose** e núcleos nativos em C++ (**Núcleos:** Cemu, ZArchive).
- Biblioteca com capas, shaders (`librashader`), molduras e skins, estados salvos, avanço rápido, retrocesso, RetroAchievements, suporte completo a controles e guia interativo (F1).
- Windows: execute `Setup.exe` (`C:\Program Files\STORM WII U`, silencioso `/S`) ou extraia `Portable.zip` (`.portable` + `data/`). Android: instale o arquivo `.apk`.

</div>

</details>

<details>
<summary><strong>Tiếng Việt</strong></summary>

<div>

**STORM WII U** - Trình giả lập miễn phí, không quảng cáo, không đăng ký trả phí và không thu thập dữ liệu cho **Wii U, Wii U eShop**.

- Ứng dụng Windows mới viết bằng **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) với giao diện **STORM AURORA FLUID**, ứng dụng **Android Jetpack Compose** và lõi C++ gốc (**Lõi:** Cemu, ZArchive).
- Thư viện ảnh bìa, bộ đổ bóng `librashader`, khung viền, lưu trạng thái tức thì, tua nhanh, tua lại, RetroAchievements, hỗ trợ tay cầm đầy đủ và hướng dẫn tương tác (F1).
- Windows: chạy `Setup.exe` (`C:\Program Files\STORM WII U`, cài đặt im lặng `/S`) hoặc giải nén `Portable.zip` (`.portable` + `data/`). Android: cài đặt tệp `.apk`.

</div>

</details>

<details>
<summary><strong>Беларуская</strong></summary>

<div>

**STORM WII U** - Бясплатны эмулятар без рэкламы, падпісак і тэлеметрыі для **Wii U, Wii U eShop**.

- Новае настольнае прыкладанне Windows на **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) у сістэме **STORM AURORA FLUID**, кліент **Android Jetpack Compose** і натыўныя ядры C++ (**Ядры:** Cemu, ZArchive).
- Бібліятэка з вокладкамі, шэйдары `librashader`, безэлі і скіны, хуткія захаванні, паскарэнне, перамотка назад, RetroAchievements, поўная падтрымка геймпадаў і інтэрактыўная інструкцыя (F1).
- Windows: запусціце `Setup.exe` (`C:\Program Files\STORM WII U`, ціхі рэжым `/S`) або распакуйце `Portable.zip` (`.portable` + `data/`). Android: усталюйце файл `.apk`.

</div>

</details>

<details>
<summary><strong>Русский</strong></summary>

<div>

**STORM WII U** - Бесплатный эмулятор без рекламы, подписок и телеметрии для **Wii U, Wii U eShop**.

- Новый клиент Windows на **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) в дизайн-системе **STORM AURORA FLUID**, клиент **Android Jetpack Compose** и нативные ядра C++ (**Ядра:** Cemu, ZArchive).
- Библиотека с обложками, шейдеры `librashader`, безели и скины, быстрые сохранения, ускорение, перемотка назад, RetroAchievements, полная поддержка геймпадов и интерактивная инструкция (F1).
- Windows: запустите `Setup.exe` (`C:\Program Files\STORM WII U`, тихий режим `/S`) или распакуйте `Portable.zip` (`.portable` + `data/`). Android: установите файл `.apk` (единая подпись для обновления поверх).

</div>

</details>

<details>
<summary><strong>Українська</strong></summary>

<div>

**STORM WII U** - Безкоштовний емулятор без реклами, підписок і телеметрії для **Wii U, Wii U eShop**.

- Новий клієнт Windows на **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) у системі **STORM AURORA FLUID**, клієнт **Android Jetpack Compose** та нативні ядра C++ (**Ядра:** Cemu, ZArchive).
- Бібліотека з обкладинками, шейдери `librashader`, безелі та скіни, швидкі збереження, прискорення, перемотування назад, RetroAchievements, повна підтримка геймпадів та інтерактивна інструкція (F1).
- Windows: запустіть `Setup.exe` (`C:\Program Files\STORM WII U`, тихий режим `/S`) або розпакуйте `Portable.zip` (`.portable` + `data/`). Android: встановіть файл `.apk`.

</div>

</details>

<details>
<summary><strong>اردو</strong></summary>

<div dir="rtl">

**STORM WII U** - اشتہارات، سبسکرپشن اور ٹیلی میٹری کے بغیر مفت ایمولیٹر: **Wii U, Wii U eShop**.

- **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) پر مبنی نیا Windows کلائنٹ اور **STORM AURORA FLUID** ڈیزائن، **Android Jetpack Compose** ایپ اور نیٹو C++ کورز (**کورز:** Cemu, ZArchive).
- کور آرٹ لائبریری، `librashader` شیڈرز، فریم اور اسکنز، فوری سیو اسٹیٹس، فاسٹ فارورڈ، ریوائنڈ، RetroAchievements، مکمل گیم پیڈ سپورٹ اور انٹرایکٹو گائیڈ (F1)۔
- Windows: `Setup.exe` (`C:\Program Files\STORM WII U`, خاموش انسٹال `/S`) چلائیں یا `Portable.zip` نکالیں۔ Android: `.apk` فائل انسٹال کریں۔

</div>

</details>

<details>
<summary><strong>العربية</strong></summary>

<div dir="rtl">

**STORM WII U** - محاكي مجاني بدون إعلانات وبدون اشتراكات وبدون تتبع لـ **Wii U, Wii U eShop**.

- تطبيق سطح مكتب جديد لنظام Windows بلغة **Rust** (`Tao` و`Wry/WebView2` و`Axum` و`Tokio` و`WASAPI` و`XInput` و`WebGL2`) بتصميم **STORM AURORA FLUID** وتطبيق **Android Jetpack Compose** وأنوية C++ أصلية (**الأنوية:** Cemu, ZArchive).
- مكتبة أغلفة ألعاب، مظللات `librashader`، إطارات ومظاهر، حفظ فوري، تسريع وإرجاع، RetroAchievements، دعم كامل لأذرع التحكم ودليل تفاعلي (F1).
- Windows: شغّل `Setup.exe` (`C:\Program Files\STORM WII U`، وضع صامت `/S`) أو فك ضغط `Portable.zip`. Android: ثبّت ملف `.apk`.

</div>

</details>

<details>
<summary><strong>हिन्दी</strong></summary>

<div>

**STORM WII U** - बिना विज्ञापन, बिना सदस्यता और बिना टेलीमेट्री के नि:शुल्क एमुलेटर: **Wii U, Wii U eShop**.

- **STORM AURORA FLUID** के साथ **Rust** Windows डेस्कटॉप क्लाइंट (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`), **Android Jetpack Compose** और नेटिव C++ कोर (**कोर:** Cemu, ZArchive).
- कवर आर्ट लाइब्रेरी, `librashader` शेडर पाइपलाइन, फ्रेम और स्किन, सेव स्टेट्स, फास्ट फॉरवर्ड, रिवाइंड, RetroAchievements, पूर्ण कंट्रोलर समर्थन और इंटरैक्टिव गाइड (F1)।
- Windows: `Setup.exe` (`C:\Program Files\STORM WII U`, साइलेंट `/S`) चलाएं या `Portable.zip` अनज़िप करें। Android: `.apk` पैकेज इंस्टॉल करें।

</div>

</details>

<details>
<summary><strong>বাংলা</strong></summary>

<div>

**STORM WII U** - বিজ্ঞাপন, সাবস্ক্রিপশন ও টেলিমেট্রি ছাড়া বিনামূল্যের এমুলেটর: **Wii U, Wii U eShop**.

- **STORM AURORA FLUID** ডিজাইনে **Rust** Windows ক্লায়েন্ট (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`), **Android Jetpack Compose** ও নেটিভ C++ কোর (**কোর:** Cemu, ZArchive).
- কভার আর্ট লাইব্রেরি, `librashader` শেডার পাইপলাইন, ফ্রেম ও স্কিন, সেভ স্টেট, ফাস্ট ফরোয়ার্ড, রিওয়াইন্ড, RetroAchievements, পূর্ণ কন্ট্রোলার সাপোর্ট ও ইন্টারঅ্যাকটিভ গাইড (F1)।
- Windows: `Setup.exe` (`C:\Program Files\STORM WII U`, সাইলেন্ট `/S`) চালান অথবা `Portable.zip` এক্সট্র্যাক্ট করুন। Android: `.apk` ফাইল ইনস্টল করুন।

</div>

</details>

<details>
<summary><strong>日本語</strong></summary>

<div>

**STORM WII U** - 広告・サブスクリプション・テレメトリなしの無料エミュレーター: **Wii U, Wii U eShop**.

- **STORM AURORA FLUID** デザインの **Rust** 製 Windows クライアント (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`)、**Android Jetpack Compose** アプリ、ネイティブ C++ コアを搭載 (**コア:** Cemu, ZArchive).
- カバーアート付きライブラリ、`librashader` シェーダー、ベゼルとスキン、ステートセーブ、早送り・巻き戻し、RetroAchievements、コントローラー対応、対話型ガイド (F1)。
- Windows: `Setup.exe` (`C:\Program Files\STORM WII U`、サイレント `/S`) を実行するか `Portable.zip` を展開。Android: `.apk` をインストール。

</div>

</details>

<details>
<summary><strong>简体中文</strong></summary>

<div>

**STORM WII U** - 无广告、无订阅、无遥测的免费模拟器: **Wii U, Wii U eShop**.

- 采用 **STORM AURORA FLUID** 设计的全新 **Rust** Windows 桌面端 (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`)、**Android Jetpack Compose** 客户端与原生 C++ 核心 (**核心:** Cemu, ZArchive).
- 封面库、`librashader` 着色器管线、边框与皮肤、即时存档、快进与倒带、RetroAchievements 成就、完整手柄映射和交互式指南 (F1)。
- Windows: 运行 `Setup.exe` (`C:\Program Files\STORM WII U`，静默参数 `/S`) 或解压 `Portable.zip`。Android: 安装 `.apk` 安装包。

</div>

</details>
