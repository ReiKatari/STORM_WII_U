# STORM WII U 1.3.8

## 1.3.10

### Русский (ru)
- **Единый фильтр платформ в SGW (E323):** в первом выпадающем списке платформ указано «Все платформы» со счётчиком справа без сокращения до «Все».
- **Унифицированное меню паузы (E330):** убран лишний баннер фильтра видео из меню паузы, увеличена высота сетки кнопок с нижним отступом, чтобы нижняя строка не обрезалась.
- **Многострочные чит-коды (E331):** поле ввода чита переведено в многострочный режим с моноширинным шрифтом и кнопкой «Добавить к коду» рядом с «Добавить» (Android и Windows); многострочные коды построчно применяются в ядре.
- **Ограниченное окно обновлений без коллапса (E318):** проверена и гарантирована ограниченная высота `StormUpdateDialogCardShell` без внешнего `verticalScroll` поверх внутренних блоков `weight(1f)`.
- **Агрессивная стереопанорама Dual-Tap Haas без клиппинга (E319):** обновлены C++ `StormAudioStereoPanorama.hpp` и Windows C# `StormStereoPanoramaDsp.cs` (кривая `pow(t, 0.68)`, ширина `1.52x..3.80x`, `pseudo_gain 0.177..0.960`, моно-бас `125 Гц`, двухточечный Haas `86/211` семплов, двухкаскадный all-pass, лимитер `0.85`, кэш коэффициентов и тесты монотонности `L0 < L1 < L3 < L6 < L12`).
- **Диалог доступа к хранилищу при первом запуске (E320):** добавлен локализованный `StoragePermissionPromptDialog` с ветками для Android 11+ (`API >= 30`) и Android 8-10 (`API < 30`), отложенным показом после первого кадра и автосканированием при выдаче разрешения.
- **Чистый ввод и единое расположение настроек скорости (E321, E322):** подтверждено отсутствие перехвата `START + SELECT`, а настройка скорости перемотки перенесена из раздела системы в раздел управления.
- **Унификация Block 26 (E323-E329):** диалог доступа к хранилищу переведён на `StormModalDialog` (`StoragePermissionPromptDialog.kt`), унифицировано окно обновлений с `UnifiedBackButton`, улучшена потоковая обработка и сохранение ROM из SGW (`.part`, `mkdirs()`, `onNewIntent` для `ACTION_VIEW`).

### English (en)
- **Unified SGW platform filter (E323):** Row 1 platform dropdown now reads 'All platforms' with count badge on the right.
- **Unified Pause Menu (E330):** removed the inline video filter banner from Pause Menu and expanded the portrait tile grid height with bottom padding so the bottom row never clips.
- **Multi-line cheat codes (E331):** cheat input is now multi-line with monospace typography and an 'Add to code' button alongside 'Add' (Android and Windows); cores apply multi-line codes line by line.
- **Bounded Update Dialog Layout (E318):** verified `StormUpdateDialogCardShell` keeps bounded height with zero outer `verticalScroll` collapsing inner `weight(1f)` blocks.
- **Aggressive Clip-Free Dual-Tap Haas Stereo Panorama DSP (E319):** upgraded C++ `StormAudioStereoPanorama.hpp` and Windows C# `StormStereoPanoramaDsp.cs` (`pow(t, 0.68)`, `1.52x..3.80x` width, `pseudo_gain 0.177..0.960`, `125 Hz` mono-bass anchor, `86/211`-sample dual-tap Haas decorrelator, 2-stage all-pass, `0.85` soft-knee limiter, cached coefficients, and monotonic `L0 < L1 < L3 < L6 < L12` smoke test).
- **First-Launch Storage Permission Prompt (E320):** added localized post-frame `StoragePermissionPromptDialog` supporting both Android 11+ (`API >= 30`) and Android 8-10 (`API < 30`) with auto-migration and library rescan on grant.
- **Clean Input & Deduplicated Speed Setting (E321, E322):** confirmed zero `START + SELECT` quick-menu intercepts and moved rewind speed exclusively to Controls & Gamepads.
- **Block 26 Unification (E323-E329):** migrated `StoragePermissionPromptDialog.kt` to `StormModalDialog`, unified update dialog shell with `UnifiedBackButton`, and hardened zero-OOM ROM streaming and SGW saves (`.part` staging, `mkdirs()`, `onNewIntent` for `ACTION_VIEW`).

### Español (es)
- **Filtro de plataformas SGW unificado (E323):** el primer desplegable muestra 'Todas las plataformas' con el contador a la derecha.
- **Menú de pausa unificado (E330):** se eliminó el banner de filtro de vídeo y se amplió la altura de la cuadrícula con relleno inferior.
- **Códigos de trucos multilínea (E331):** campo multilínea monoespaciado con botón 'Añadir al código' junto a 'Añadir'.
- **STORM WII U 1.3.10:** Correcciones Block 25 (E318-E322, 322 reglas EQ8 Ultra): dialogo de actualizaciones acotado, panorama estereo Dual-Tap Haas agresivo sin clipping, aviso inicial de almacenamiento (API >=30 y <30) y velocidad de rebobinado solo en Controles.
- **Block 26 (E323-E329):** `StoragePermissionPromptDialog` en `StormModalDialog`, dialogo de actualizacion unificado con `UnifiedBackButton` y mejoras de descarga/guardado SGW sin OOM.

### Français (fr)
- **Filtre de plateformes SGW unifié (E323) :** le menu principal affiche 'Toutes les plateformes' avec le compteur à droite.
- **Menu pause unifié (E330) :** bannière de filtre vidéo retirée du menu pause et hauteur de la grille augmentée avec marge inférieure.
- **Codes de triche multilignes (E331) :** champ multiligne à chasse fixe avec le bouton 'Ajouter au code' à côté de 'Ajouter'.
- **STORM WII U 1.3.10 :** Correctifs Block 25 (E318-E322, 322 regles EQ8 Ultra) : dialogue de mise a jour borne, panorama stereo Dual-Tap Haas sans ecretage, dialogue initial de stockage (API >=30 et <30) et vitesse de rembobinage deplacee dans Commandes.
- **Block 26 (E323-E329) :** `StoragePermissionPromptDialog` via `StormModalDialog`, dialogue de mise a jour unifie avec `UnifiedBackButton` et telechargements SGW securises.

### Deutsch (de)
- **Einheitlicher SGW-Plattformfilter (E323):** Das erste Plattform-Menü zeigt 'Alle Plattformen' mit Zähler rechts.
- **Einheitliches Pausenmenü (E330):** Der Video-Filterbanner wurde entfernt und das Hochformat-Raster mit unterem Abstand vergrößert.
- **Mehrzeilige Cheat-Codes (E331):** Das Eingabefeld ist mehrzeilig mit Monospace-Schrift und der Schaltfläche 'Zum Code hinzufügen' neben 'Hinzufügen'.
- **STORM WII U 1.3.10:** Block-25-Updates (E318-E322, 322 Regeln EQ8 Ultra): begrenzter Update-Dialog, aggressives Dual-Tap-Haas-Stereopanorama ohne Clipping, Speicherhinweis beim ersten Start (API >=30 und <30) und Rueckspulgeschwindigkeit nur unter Steuerung.
- **Block 26 (E323-E329):** `StoragePermissionPromptDialog` mit `StormModalDialog`, einheitlicher Update-Dialog mit `UnifiedBackButton` und verbessertes SGW-ROM-Streaming.

### Italiano (it)
- **Filtro piattaforme SGW unificato (E323):** il primo menu a discesa mostra 'Tutte le piattaforme' con il contatore a destra.
- **Menu pausa unificato (E330):** rimosso il banner del filtro video e aumentata l'altezza della griglia verticale con spazio inferiore.
- **Codici trucco multilinea (E331):** campo multilinea monospazio con il pulsante 'Aggiungi al codice' accanto ad 'Aggiungi'.
- **STORM WII U 1.3.10:** Correzioni Block 25 (E318-E322, 322 regole EQ8 Ultra): finestra aggiornamenti delimitata, panorama stereo Dual-Tap Haas senza clipping, richiesta iniziale di archiviazione (API >=30 e <30) e velocita riavvolgimento solo in Controlli.
- **Block 26 (E323-E329):** `StoragePermissionPromptDialog` su `StormModalDialog`, finestra aggiornamenti unificata con `UnifiedBackButton` e salvataggi SGW sicuri.

### Português (pt)
- **STORM WII U 1.3.10:** Correcoes Block 25 (E318-E322, 322 regras EQ8 Ultra): dialogo de atualizacao limitado, panorama estereo Dual-Tap Haas sem clipping, aviso inicial de armazenamento (API >=30 e <30) e velocidade de retrocesso apenas em Controles.
- **Block 26 (E323-E329):** `StoragePermissionPromptDialog` em `StormModalDialog`, dialogo de atualizacao unificado com `UnifiedBackButton` e streaming SGW seguro.

### Bahasa Indonesia (id)
- **Filter platform SGW terpadu (E323):** dropdown platform baris pertama menampilkan 'Semua Platform' dengan lencana jumlah di kanan.
- **Menu jeda terpadu (E330):** spanduk filter video dihapus dari menu jeda dan tinggi kisi potret diperbesar dengan bantalan bawah.
- **Kode cheat multi-baris (E331):** input cheat mendukung multi-baris dengan font monospace dan tombol 'Tambah ke kode' di samping 'Tambah'.
- **STORM WII U 1.3.10:** Perbaikan Block 25 (E318-E322, 322 aturan EQ8 Ultra): dialog pembaruan terbatas, panorama stereo Dual-Tap Haas tanpa kliping, dialog izin penyimpanan awal (API >=30 dan <30), dan kecepatan mundur hanya di Kontrol.
- **Block 26 (E323-E329):** `StoragePermissionPromptDialog` pada `StormModalDialog`, dialog pembaruan terpadu dengan `UnifiedBackButton`, dan penyimpanan SGW lebih aman.

### 日本語 (ja)
- **SGWプラットフォーム絞り込み統一 (E323):** 最初のドロップダウン表記を「すべてのプラットフォーム」にし、件数を右側に表示しました。
- **ポーズメニュー統一 (E330):** ポーズメニュー内のビデオフィルタバナーを削除し、縦画面グリッドの高さと下部余白を拡張しました。
- **複数行チートコード (E331):** 等幅フォントの複数行入力と「コードに追加」ボタンをAndroidおよびWindowsに追加し、行ごとに適用するよう対応しました。
- **STORM WII U 1.3.10:** Block 25修正（E318-E322、322ルールEQ8 Ultra）：更新ダイアログ高さ制限、クリップフリーDual-Tap Haasステレオパノラマ、初回ストレージ許可ダイアログ（API >=30 / <30）、巻き戻し速度の操作設定への統合。
- **Block 26 (E323-E329):** `StormModalDialog`版`StoragePermissionPromptDialog`、`UnifiedBackButton`付き更新ダイアログ、SGW保存とストリーミング処理を強化しました。

### 한국어 (ko)
- **SGW 플랫폼 필터 통일 (E323):** 첫 번째 플랫폼 드롭다운에 '모든 플랫폼'과 우측 개수 배지를 표시합니다.
- **일시정지 메뉴 통일 (E330):** 일시정지 메뉴에서 비디오 필터 배너를 제거하고 세로 그리드 높이와 하단 여백을 확장했습니다.
- **여러 줄 치트 코드 (E331):** 고정폭 여러 줄 입력과 '코드에 추가' 버튼을 Android 및 Windows에 추가하고 줄 단위로 적용합니다.
- **STORM WII U 1.3.10:** Block 25 수정(E318-E322, 322개 규칙 EQ8 Ultra): 업데이트 대화상자 높이 제한, 클리핑 없는 Dual-Tap Haas 스테레오 파노라마, 최초 실행 저장소 권한 안내(API >=30 / <30), 되감기 속도 제어 설정으로 이동.
- **Block 26 (E323-E329):** `StormModalDialog` 기반 `StoragePermissionPromptDialog`, `UnifiedBackButton` 통합 업데이트 대화상자, SGW 저장 및 스트리밍 안정화.

### 中文 (zh)
- **STORM WII U 1.3.10：** Block 25 修复（E318-E322，322 条规则 EQ8 Ultra）：更新弹窗高度约束、无削波 Dual-Tap Haas 立体声声场、首次启动存储权限弹窗（API >=30 与 <30）以及将回退速度统一移至控制设置。
- **Block 26 (E323-E329)：** 迁移 `StoragePermissionPromptDialog` 至 `StormModalDialog`，统一带 `UnifiedBackButton` 的更新弹窗，并增强 SGW 下载保存与流式读取。

### हिन्दी (hi)
- **एकीकृत SGW प्लेटफ़ॉर्म फ़िल्टर (E323):** पहले ड्रॉपडाउन में दाईं ओर गिनती बैज के साथ 'सभी प्लेटफॉर्म' दिखता है।
- **एकीकृत पॉज़ मेनू (E330):** पॉज़ मेनू से वीडियो फ़िल्टर बैनर हटाया गया और नीचे पैडिंग के साथ पोर्ट्रेट ग्रिड की ऊँचाई बढ़ाई गई।
- **मल्टी-लाइन चीट कोड (E331):** मोनोस्पेस मल्टी-लाइन इनपुट और 'कोड में जोड़ें' बटन Android और Windows में जोड़ा गया; कोड पंक्ति-दर-पंक्ति लागू होते हैं।
- **STORM WII U 1.3.10:** Block 25 सुधार (E318-E322, 322 नियम EQ8 Ultra): सीमित अपडेट डायलॉग, क्लिप-मुक्त Dual-Tap Haas स्टीरियो पैनोरमा, प्रथम लॉन्च संग्रहण अनुमति संवाद (API >=30 व <30), और रिवाइंड गति केवल नियंत्रण सेटिंग्स में।
- **Block 26 (E323-E329):** `StormModalDialog` आधारित `StoragePermissionPromptDialog`, `UnifiedBackButton` युक्त एकीकृत अपडेट डायलॉग और सुरक्षित SGW स्ट्रीमिंग।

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
