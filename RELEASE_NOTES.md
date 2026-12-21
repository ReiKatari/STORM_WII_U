# STORM WII U 1.3.8

## 1.3.9

### Русский (ru)
- Единая папка в памяти устройства `/storage/emulated/0/STORM WII U/` (E317, 317 правил): все стандартные подпапки, безопасное одностороннее копирование, откат к Scoped Storage и асинхронный запуск в `Dispatchers.IO`.
- Единый канонический интерфейс и ноль сокращений (E309, E310): устранены сокращения (`Выкл` -> `Выключено`) и лишние слова в локалях Android и Windows, добавлена темная тема модальных диалогов.
- Ноль горизонтальных скроллов и наложений (E311, E312): заменены горизонтальные ленты чипов/кнопок на `FlowRow`, убран горизонтальный скролл в компактных настройках Windows, добавлен детерминированный тест геометрии `OverlayGeometryBoundsTest`.
- Оптимизация STORM COMPILER и STORM CORE (E313-E315): выравнивание `alignas(64)` и устранение атомарной конкуренции `FastMemCache`, флаги `/Gy /OPT:REF /OPT:ICF` и `--gc-sections`, кэширование `std::exp` в Dual-Stage Stereo Panorama, тест паритета `StormCompilerParityTest`.

### English (en)
- Unified internal storage folder `/storage/emulated/0/STORM WII U/` (E317, 317 rules): standard subfolders, safe one-way migration, Scoped Storage fallback, and async `Dispatchers.IO` startup.
- Canonical UI & zero abbreviations (E309, E310): cleaned RU clutter/abbreviations across Android and Windows locales and applied dark modal dialog theming.
- Zero horizontal scrolls & overlap safety (E311, E312): converted horizontal chip/action strips to `FlowRow`, disabled horizontal scrollbars in Windows compact settings, and added `OverlayGeometryBoundsTest`.
- STORM COMPILER & STORM CORE optimization (E313-E315): added `alignas(64)` and non-atomic `FastMemCache` hot counters, `/Gy /OPT:REF /OPT:ICF` and `--gc-sections`, cached `std::exp` coefficients in Dual-Stage Stereo Panorama, and added `StormCompilerParityTest`.

### Deutsch (de) / Français (fr) / Español (es) / Italiano (it) / Português (pt) / 日本語 (ja) / 中文 (zh) / 한국어 (ko) / हिन्दी (hi) / Bahasa Indonesia (id)
- Block 24 (E309-E316, 316 rules): unified 12-locale UI without abbreviations, FlowRow layouts replacing horizontal scroll strips, verified zero-overlap geometry, and deep STORM COMPILER / STORM CORE optimizations.

## Русский (RU)
- **Безопасный диалог доступа к хранилищу на Android 13+ (E301):** запуск разрешения всех файлов переведён из синхронного старта в отложенный диалог на 12 языках с надёжным сохранением флага `.commit()` и флагом `FLAG_ACTIVITY_NO_HISTORY`, системный полноэкранный режим отложен после первого кадра.
- **Аутентичные калибровочные ТВ-таблицы и живой фон (E302, E307):** обновлены таблицы UEIT-0167, TIT-0249 bis, Philips PM5544, EBU, Telefunken FuBK и RCA Indian Head без выдуманных надписей, добавлена прозрачность поверхностей (0.52 тёмная / 0.38 светлая) и полная поддержка живого фона и полноэкранного просмотра на Windows.
- **Защита экрана пустой библиотеки и точный подбор версий SGW (E304, E305):** во время сканирования и при настроенных папках больше не показывается экран первичной настройки, объединённый каталог SGW сохраняет `md5`, `crc`, `fileSizeBytes` и `chdSha1` с приоритетом `/dl/<releaseId>`, очисткой устаревших `.part` и проверкой размера файла.
- **Двухступенчатая стереопанорама DSP (E308):** обновлено ядро `StormAudioStereoPanorama.hpp` (якорь баса 140 Гц, псевдостерео-декоррелятор >220 Гц и мягкий лимитер 0.85) и добавлен идентичный алгоритм и ползунок `0..12` (`Выключено` - 0) на Windows.

## English (EN)
- **Safe Android 13+ Storage Access Dialog (E301):** moved all-files permission prompt out of synchronous startup into a post-frame dismissible 12-locale dialog with `.commit()` persistence and `FLAG_ACTIVITY_NO_HISTORY`, and deferred immersive fullscreen until after the first frame.
- **Authentic TV Calibration Test Cards & Live Background (E302, E307):** updated UEIT-0167, TIT-0249 bis, Philips PM5544, EBU, Telefunken FuBK, and RCA Indian Head with zero invented branding, removed double shrouds (0.52 dark / 0.38 light), and added live TV background + fullscreen viewer on Windows.
- **Empty Library Scan Guard & Accurate SGW Version Matching (E304, E305):** guarded onboarding strictly behind `!isScanning && !hasConfiguredFolders`, preserved `md5`, `crc`, `fileSizeBytes`, and `chdSha1` across merged SGW feeds with `/dl/<releaseId>` download priority, stale `.part` invalidation, and size verification.
- **Dual-Stage Stereo Panorama DSP (E308):** upgraded `StormAudioStereoPanorama.hpp` (140 Hz mono-bass anchor, >220 Hz mono-compatible pseudo-stereo decorrelator, and 0.85 soft-knee limiter) and added matching Windows DSP plus a `0..12` slider.

## Español (ES)
- **STORM WII U 1.3.8:** Dialogo seguro de almacenamiento en Android 13+ (E301), tablas de calibracion de TV autenticas y fondo en vivo en Android y Windows (E302, E307), proteccion de escaneo de biblioteca y hashes SGW con prioridad `/dl/<releaseId>` (E304, E305), y panorama estereo DSP de doble etapa (E308).

## Français (FR)
- **STORM WII U 1.3.8:** Dialogue de stockage securise Android 13+ (E301), mires TV authentiques et arriere-plan actif sur Android et Windows (E302, E307), garde d'analyse de bibliotheque vide et fusion SGW avec priorite `/dl/<releaseId>` (E304, E305), et panorama stereo DSP double etage (E308).

## Deutsch (DE)
- **STORM WII U 1.3.8:** Sicherer Android-13+-Speicherdialog (E301), authentische TV-Testbilder und Live-Hintergrund auf Android und Windows (E302, E307), Bibliotheks-Scan-Schutz und SGW-Hash-Abgleich mit `/dl/<releaseId>`-Prioritaet (E304, E305) sowie zweistufiges Stereo-Panorama-DSP (E308).

## Italiano (IT)
- **STORM WII U 1.3.8:** Finestra di archiviazione sicura Android 13+ (E301), monoscopi TV autentici e sfondo animato su Android e Windows (E302, E307), protezione scansione libreria e fusione SGW con priorita `/dl/<releaseId>` (E304, E305) e panorama stereo DSP a doppio stadio (E308).

## Português (PT-BR)
- **STORM WII U 1.3.8:** Dialogo seguro de armazenamento no Android 13+ (E301), cartoes de calibracao de TV autenticos e fundo ao vivo no Android e Windows (E302, E307), protecao durante a verificacao da biblioteca e fusao SGW com prioridade `/dl/<releaseId>` (E304, E305), e panorama estereo DSP de estagio duplo (E308).

## Bahasa Indonesia (ID)
- **STORM WII U 1.3.8:** Dialog penyimpanan aman Android 13+ (E301), kartu kalibrasi TV autentik dan latar aktif di Android serta Windows (E302, E307), penjagaan pemindaian pustaka kosong dan penggabungan hash SGW prioritas `/dl/<releaseId>` (E304, E305), serta panorama stereo DSP dua tahap (E308).

## 日本語 (JA)
- **STORM WII U 1.3.8:** Android 13+の安全なストレージ許可ダイアログ(E301)、純正TVテストカードとAndroid/Windowsライブ背景(E302, E307)、スキャン中の空ライブラリ保護および`/dl/<releaseId>`優先のSGWハッシュ統合(E304, E305)、2段ステレオパノラマDSP(E308)に対応しました。

## 한국어 (KO)
- **STORM WII U 1.3.8:** Android 13+ 안전 저장소 권한 대화상자(E301), 정통 TV 교정 테스트 카드 및 Android/Windows 라이브 배경(E302, E307), 스캔 중 빈 라이브러리 보호 및 `/dl/<releaseId>` 우선 SGW 해시 병합(E304, E305), 듀얼 스테이지 스테레오 파노라마 DSP(E308)를 적용했습니다.

## 简体中文 (ZH-Hans)
- **STORM WII U 1.3.8:** 修复 Android 13+ 存储权限安全弹窗(E301)，更新真实电视校准测试卡并支持 Android/Windows 实时背景(E302, E307)，增加扫描期间空库保护并完善 `/dl/<releaseId>` 优先的 SGW 哈希合并与校验(E304, E305)，升级双级立体声全景声场 DSP(E308)。

## हिन्दी (HI)
- **STORM WII U 1.3.8:** Android 13+ सुरक्षित स्टोरेज अनुमति डायलॉग (E301), प्रामाणिक TV कैलिब्रेशन टेस्ट कार्ड व Android/Windows लाइव बैकग्राउंड (E302, E307), स्कैन के दौरान खाली लाइब्रेरी सुरक्षा तथा `/dl/<releaseId>` प्राथमिकता के साथ SGW हैश मर्ज (E304, E305), और डुअल-स्टेज स्टीरियो पैनोरमा DSP (E308) जोड़ा गया।

# STORM WII U 1.3.5

## Русский (RU)
- **Компактная панель фильтров в одну строку:** фильтры категории, платформы и MOD объединены в одну строку в виде компактных иконок (без текста на закрытой кнопке, с полными названиями и иконками в раскрытом списке), при этом блок "Продолжить игру" и сортировка остались без изменений.
- **Платформа по умолчанию:** первым пунктом фильтра платформ всегда отображается "Платформа: Все", а при запуске библиотеки фильтр всегда сбрасывается в "Все игры".
- **Полноразмерный ландшафтный экран и боковые элементы у краев:** снято искусственное ограничение высоты 78% без 3D-скина в альбомной ориентации, а сенсорные кнопки и крылья горячих клавиш 2x2 подтянуты ближе к левому и правому краям экрана без перекрытий.

## English (EN)
- **Single-Row Icon-Only Filter Dropdowns:** category, platform, and MOD filters are combined into a single compact row with icon-only triggers (full localized labels and icons remain inside each opened dropdown), keeping Continue Playing and Sort untouched.
- **Default Platform Filter on Launch:** "Platform: All" is always the first option in the platform dropdown, and the library always launches with `RomFilter.ALL`.
- **Full-Height Landscape Viewport & Edge-Hugging Controls:** removed the 78% height cap in landscape no-skin mode and pulled default landscape touch controls and 2x2 hotkey wings closer to the outer screen edges with zero overlap.

## Español (ES)
- **STORM WII U 1.3.5:** Filtros compactos de solo icono en una fila (categoria, plataforma y MOD), filtro inicial siempre en "Plataforma: Todos" al iniciar y pantalla horizontal sin limite de altura del 78% con controles y atajos 2x2 pegados a los bordes.

## Français (FR)
- **STORM WII U 1.3.5:** Filtres compacts a icones uniquement sur une ligne (categorie, plateforme et MOD), reinitialisation systematique sur "Plateforme : Tous" au demarrage et affichage paysage sans plafond de 78% avec controles et raccourcis 2x2 rapproches des bords.

## Deutsch (DE)
- **STORM WII U 1.3.5:** Einzeilige Symbol-Filter (Kategorie, Plattform, MOD) mit vollstaendigen Beschriftungen im geoeffneten Menue, Standardfilter "Plattform: Alle" beim Start sowie Landscape-Vollbildhoehe ohne 78%-Deckelung und randnahe Steuerung.

## Italiano (IT)
- **STORM WII U 1.3.5:** Filtri compatti a sola icona su una riga (categoria, piattaforma e MOD), filtro iniziale sempre su "Piattaforma: Tutti" all'avvio e schermo orizzontale senza limite del 78% con controlli e scorciatoie 2x2 vicini ai bordi.

## Português (PT-BR)
- **STORM WII U 1.3.5:** Filtros compactos apenas com icones em uma linha (categoria, plataforma e MOD), filtro inicial sempre em "Plataforma: Todos" ao abrir e tela horizontal sem limite de 78% com controles e atalhos 2x2 proximos as bordas.

## Bahasa Indonesia (ID)
- **STORM WII U 1.3.5:** Dropdown filter satu baris khusus ikon (kategori, platform, MOD), filter awal selalu "Platform: Semua" saat aplikasi dibuka, serta layar lanskap tanpa batas tinggi 78% dengan kontrol sentuh dan tombol cepat 2x2 lebih rapat ke tepi.

## 日本語 (JA)
- **STORM WII U 1.3.5:** カテゴリ・プラットフォーム・MODフィルタを1行のアイコンボタンに統合し、起動時は常に「プラットフォーム: すべて」に設定。横画面スキン無し時の78%高さ制限を撤廃し、タッチ操作と2x2ホットキーを画面端へ最適化しました。

## 한국어 (KO)
- **STORM WII U 1.3.5:** 카테고리·플랫폼·MOD 필터를 한 줄 아이콘 드롭다운으로 통합하고 실행 시 항상 "플랫폼: 전체"로 초기화합니다. 가로 모드 무스킨 78% 높이 제한을 제거하고 터치 컨트롤 및 2x2 단축키를 화면 가장자리로 밀착했습니다.

## 简体中文 (ZH-Hans)
- **STORM WII U 1.3.5:** 将分类、平台与 MOD 筛选整合为单行纯图标下拉框，启动时默认始终为"平台: 全部"；移除横屏无皮肤 78% 高度限制，并将触控按键与 2x2 快捷区贴近屏幕两侧边缘。

## हिन्दी (HI)
- **STORM WII U 1.3.5:** श्रेणी, प्लेटफ़ॉर्म और MOD फ़िल्टर को एक पंक्ति के आइकन-केवल ड्रॉपडाउन में समेटा गया, लॉन्च पर फ़िल्टर हमेशा "प्लेटफ़ॉर्म: सभी" पर सेट होता है, और लैंडस्केप बिना-स्किन मोड में 78% ऊँचाई सीमा हटाकर नियंत्रण व 2x2 शॉर्टकट किनारों के पास लाए गए हैं।
