# STORM WII U 1.0.1

## English (en)
- Fixed immediate ROM launch crash (SIGSEGV / out-of-bounds CRC32 read in `storm_wii_u_inspect_rom_file`) and hardened Android ROM inspection paths.
- Upgraded `StormCaptureRenderer` with bilinear scaling, 1440p (`2560x1440`) TV resolution support, Latte renderer re-creation across multiple launches, and frame persistence between flips.
- Enabled automatic startup extraction and wiring of embedded `keys.txt`, `mlc01`, and `Cafe{Cn,Kr,Std,Tw}.ttf` shared fonts on both Windows and Android before ROM scan/boot.
- Exposed full Wii U GamePad touch overlays on Android and Windows (Left/Right analog sticks with live normalized float output, D-Pad, A/B/X/Y, L/R, ZL/ZR, L3/R3, -, +, HOME, and TV/DRC screen swap) plus DRC touchscreen coordinate forwarding.
- Replaced legacy boxart index assets with bundled `wiiu.txt` (Nintendo_-_Wii_U), added SGW `coverUrl` fallbacks, added the "All" tab first by default in SGW catalogs, compacted achievement badges to "RA", and scrubbed leftover non-Wii U copy-paste labels.

## Русский (ru)
- Исправлен немедленный вылет при запуске ROM (выход за границы буфера в `storm_wii_u_inspect_rom_file`), усилена валидация путей в `RomRepository`.
- Улучшен `StormCaptureRenderer`: билинейное масштабирование, поддержка режима 1440p (`2560x1440`), пересоздание рендерера при повторном запуске и удержание реального кадра между переключениями буферов.
- Настроено автоматическое извлечение и подключение встроенных `keys.txt`, `mlc01` и шрифтов `Cafe{Cn,Kr,Std,Tw}.ttf` при старте на Windows и Android до сканирования и загрузки ROM.
- Добавлена полная сенсорная раскладка Wii U GamePad на Android и Windows (левый и правый стики с передачей аналоговых осей, крестовина, A/B/X/Y, L/R, ZL/ZR, L3/R3, -, +, HOME и переключение экранов TV/DRC) и корректный ввод с тачскрина GamePad.
- Индекс обложек обновлен на `wiiu.txt` (`Nintendo_-_Wii_U`), добавлен резервный фоллбэк обложек SGW, добавлена вкладка «Все» первой и по умолчанию в каталоге SGW, бейдж достижений сокращен до «RA», удалены остаточные строки от других платформ.

## Deutsch (de)
- Sofortiger Absturz beim ROM-Start in `storm_wii_u_inspect_rom_file` behoben und Android-ROM-Pfade abgesichert.
- `StormCaptureRenderer` um bilineare Skalierung, 1440p-TV-Ausgabe (`2560x1440`) und stabile Bildausgabe bei Mehrfachstarts erweitert.
- Automatisches Kopieren und Verknuepfen von `keys.txt`, `mlc01` und `Cafe*.ttf` unter Windows und Android aktiviert.
- Vollstaendiges Wii U GamePad Overlay mit beiden Analogsticks, D-Pad, A/B/X/Y, L/R, ZL/ZR, L3/R3, -, +, HOME und TV/DRC-Umschaltung umgesetzt.
- Boxart-Index auf `wiiu.txt` umgestellt, Tab „Alle“ als Standard im SGW-Katalog eingefuehrt und Abzeichen auf „RA“ vereinheitlicht.

## Francais (fr)
- Correction du crash immediat au lancement des ROM dans `storm_wii_u_inspect_rom_file` et securisation des chemins Android.
- Amelioration de `StormCaptureRenderer` avec mise a l'echelle bilineaire, resolution TV 1440p (`2560x1440`) et reinitialisation fiable entre lancements.
- Copie et configuration automatiques de `keys.txt`, `mlc01` et des polices `Cafe*.ttf` au demarrage sur Windows et Android.
- Overlay Wii U GamePad complet (sticks gauche/droit, croix directionnelle, A/B/X/Y, L/R, ZL/ZR, L3/R3, -, +, HOME, bascule TV/DRC) et saisie tactile GamePad.
- Index `wiiu.txt` ajoute, onglet « Tous » defini par defaut dans SGW et badge compact « RA ».

## Espanol (es)
- Corregido el cierre inmediato al abrir ROM en `storm_wii_u_inspect_rom_file` y reforzada la validacion de rutas en Android.
- Mejorado `StormCaptureRenderer` con escalado bilineal, resolucion 1440p (`2560x1440`) y persistencia de cuadro real.
- Copia y vinculacion automaticas de `keys.txt`, `mlc01` y fuentes `Cafe*.ttf` al inicio en Windows y Android.
- Overlay completo de Wii U GamePad en Android y Windows (sticks analogicos reales, cruceta, A/B/X/Y, L/R, ZL/ZR, L3/R3, -, +, HOME y cambio TV/DRC).
- Indice de caratulas `wiiu.txt`, pestana "Todos" por defecto en SGW e insignia compacta "RA".

## Italiano (it)
- Risolto il crash immediato all'avvio delle ROM in `storm_wii_u_inspect_rom_file` e rafforzata la gestione percorsi Android.
- Aggiornato `StormCaptureRenderer` con scaling bilineare, supporto TV 1440p (`2560x1440`) e riavvii stabili.
- Copia e configurazione automatiche di `keys.txt`, `mlc01` e font `Cafe*.ttf` all'avvio su Windows e Android.
- Overlay completo del Wii U GamePad (stick analogici sinistro/destro, D-Pad, A/B/X/Y, L/R, ZL/ZR, L3/R3, -, +, HOME e scambio TV/DRC).
- Indice copertine `wiiu.txt`, filtro "Tutti" predefinito nel catalogo SGW e badge compatto "RA".

## Portugues (pt)
- Corrigido o travamento imediato ao iniciar ROMs em `storm_wii_u_inspect_rom_file` e validacao reforcada no Android.
- `StormCaptureRenderer` atualizado com escala bilinear, suporte 1440p (`2560x1440`) e reinicializacao segura entre jogos.
- Extracao e configuracao automaticas de `keys.txt`, `mlc01` e fontes `Cafe*.ttf` ao iniciar no Windows e Android.
- Overlay completo do Wii U GamePad no Android e Windows (analogicos reais, D-Pad, A/B/X/Y, L/R, ZL/ZR, L3/R3, -, +, HOME e troca TV/DRC).
- Indice `wiiu.txt`, aba "Todos" como padrao no catalogo SGW e selo compacto "RA".

## 日本語 (ja)
- `storm_wii_u_inspect_rom_file` における ROM 起動時の即時クラッシュ (境界外読み取り) を修正しました。
- `StormCaptureRenderer` のバイリニアスケーリング、1440p (`2560x1440`) 出力、再起動時のレンダラー再生成に対応しました。
- Windows / Android 起動時に内蔵 `keys.txt`、`mlc01`、`Cafe*.ttf` フォントを自動コピーして関連付けるようにしました。
- Android / Windows 向けにフル Wii U GamePad オーバーレイ (左右アナログスティック、十字キー、A/B/X/Y、L/R、ZL/ZR、L3/R3、-、+、HOME、TV/DRC 切替) を実装しました。
- ボックスアート索引を `wiiu.txt` に更新し、SGW カタログの先頭デフォルトタブに「すべて」を追加、実績バッジを「RA」に統一しました。

## 简体中文 (zh)
- 修复 `storm_wii_u_inspect_rom_file` 读取大文件越界导致的启动崩溃，并加固 Android ROM 路径校验。
- 升级 `StormCaptureRenderer`：支持双线性缩放、1440p (`2560x1440`) 输出与多次启动重建。
- Windows 与 Android 启动时自动释放并关联内置 `keys.txt`、`mlc01` 与 `Cafe*.ttf` 字体。
- 完善 Android 与 Windows 的完整 Wii U GamePad 触控布局（双摇杆浮点输入、十字键、A/B/X/Y、L/R、ZL/ZR、L3/R3、-、+、HOME 与 TV/DRC 切换）。
- 封面索引替换为 `wiiu.txt`，SGW 目录默认首位新增“全部”筛选，成就徽章统一精简为“RA”。

## 한국어 (ko)
- `storm_wii_u_inspect_rom_file`의 ROM 실행 시 즉시 충돌(범위 초과 읽기) 문제를 수정했습니다.
- `StormCaptureRenderer`에 쌍선형 스케일링, 1440p (`2560x1440`) 출력 및 재실행 시 렌더러 복구 기능을 추가했습니다.
- Windows 및 Android 시작 시 내장 `keys.txt`, `mlc01`, `Cafe*.ttf` 폰트를 자동 복사 및 연결합니다.
- Android / Windows용 전체 Wii U GamePad 오버레이(좌우 아날로그 스틱, 방향패드, A/B/X/Y, L/R, ZL/ZR, L3/R3, -, +, HOME, TV/DRC 전환)를 구현했습니다.
- 표지 인덱스를 `wiiu.txt`로 교체하고 SGW 기본 필터에 ‘전체’를 추가했으며 업적 배지를 ‘RA’로 통일했습니다.

## हिन्दी (hi)
- `storm_wii_u_inspect_rom_file` में ROM लॉन्च क्रैश (आउट-ऑफ-बाउंड्स रीड) को ठीक किया गया और Android ROM पथ सुरक्षित किए गए।
- `StormCaptureRenderer` को बाइलिनियर स्केलिंग, 1440p (`2560x1440`) सपोर्ट और री-लॉन्च स्थिरता के साथ अपग्रेड किया गया।
- Windows और Android स्टार्टअप पर एम्बेडेड `keys.txt`, `mlc01` और `Cafe*.ttf` फ़ॉन्ट्स ऑटो-कॉपी और वायर किए गए।
- Android और Windows पर पूर्ण Wii U GamePad ओवरले (बायां/दायां एनालॉग स्टिक, D-Pad, A/B/X/Y, L/R, ZL/ZR, L3/R3, -, +, HOME, TV/DRC स्वैप) जोड़ा गया।
- कवर इंडेक्स को `wiiu.txt` से बदला गया, SGW में "सभी" टैब डिफ़ॉल्ट बनाया गया और बैज को "RA" किया गया।

## Bahasa Indonesia (id)
- Memperbaiki crash langsung saat membuka ROM di `storm_wii_u_inspect_rom_file` dan memperkuat validasi path ROM di Android.
- Meningkatkan `StormCaptureRenderer` dengan penskalaan bilinear, dukungan 1440p (`2560x1440`), dan pemulihan renderer saat memuat ulang ROM.
- Mengaktifkan penyalinan otomatis `keys.txt`, `mlc01`, dan font `Cafe*.ttf` bawaan saat aplikasi dimulai di Windows dan Android.
- Menghadirkan overlay Wii U GamePad lengkap di Android dan Windows (analog kiri/kanan dengan input float presisi, D-Pad, A/B/X/Y, L/R, ZL/ZR, L3/R3, -, +, HOME, serta tukar layar TV/DRC).
- Memperbarui indeks sampul ke `wiiu.txt`, menambahkan filter default "Semua" di SGW, dan menyingkat lencana pencapaian menjadi "RA".
