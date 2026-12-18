# STORM WII U 1.3.4

## Русский (RU)
- **Строгая классификация Homebrew и полная поддержка форматов Wii U:** файлы `.wuhb`, `.elf` и отдельные `.rpx` снова строго относятся к категории `Nintendo Wii U (Homebrew)` независимо от родительской папки (даже внутри `Nintendo Wii U`), а все розничные форматы Wii U (`.wua`, `.wux`, `.wud`, `.iso`, NUS `title.tmd` и Loadiine `code/*.rpx` с `meta/` и `content/`, включая запуск через Android SAF `content://`) полностью поддерживаются и корректно запускаются.
- **Полная поддержка драйверов MaliSX2 / MediaTek и Adrenotools:** снята блокировка SELinux при проверке `/dev/mali0` на Android 11+, добавлен резервный поиск PanVK/Panfrost (`libvulkan_panfrost.so`, `vulkan.panfrost.so`, `vulkan.panvk.so`, `libvulkan_mali.so`) и включено определение `STORM_HAS_ADRENOTOOLS=1` в CMake для ARM64 Android.

## English (EN)
- **Strict Homebrew Classification & Full Retail Wii U Formats:** `.wuhb`, `.elf`, and standalone `.rpx` titles are strictly classified under `Nintendo Wii U (Homebrew)` regardless of parent folder, while all retail Wii U formats (`.wua`, `.wux`, `.wud`, `.iso`, NUS `title.tmd`, and Loadiine `code/*.rpx` with `meta/` and `content/`, including Android SAF `content://` staging) are fully supported.
- **Full MaliSX2 / MediaTek & Adrenotools Driver Support:** removed the Android 11+ SELinux `/dev/mali0` detection blocker for MaliSX2, added PanVK/Panfrost library fallback (`libvulkan_panfrost.so`, `vulkan.panfrost.so`, `vulkan.panvk.so`, `libvulkan_mali.so`), and enabled `STORM_HAS_ADRENOTOOLS=1` in Android ARM64 CMake builds.

## Español (ES)
- **STORM WII U 1.3.4:** Clasificacion estricta de `.wuhb`, `.elf` y `.rpx` independientes en `Nintendo Wii U (Homebrew)`, soporte completo de formatos comerciales (`.wua`, `.wux`, `.wud`, `.iso`, NUS `title.tmd` y Loadiine por SAF), desbloqueo de MaliSX2 en Android 11+ y `STORM_HAS_ADRENOTOOLS=1`.

## Français (FR)
- **STORM WII U 1.3.4:** Classification stricte des titres `.wuhb`, `.elf` et `.rpx` autonomes dans `Nintendo Wii U (Homebrew)`, prise en charge complete des formats commerciaux (`.wua`, `.wux`, `.wud`, `.iso`, NUS `title.tmd` et Loadiine via SAF), support MaliSX2 debloque sous Android 11+ et `STORM_HAS_ADRENOTOOLS=1`.

## Deutsch (DE)
- **STORM WII U 1.3.4:** Strikte Einordnung von `.wuhb`, `.elf` und eigenstaendigen `.rpx` in `Nintendo Wii U (Homebrew)`, volle Unterstuetzung aller Retail-Formate (`.wua`, `.wux`, `.wud`, `.iso`, NUS `title.tmd` und Loadiine per SAF), MaliSX2-Unterstuetzung ohne Android-11+-SELinux-Blockade und `STORM_HAS_ADRENOTOOLS=1`.

## Italiano (IT)
- **STORM WII U 1.3.4:** Classificazione rigorosa di `.wuhb`, `.elf` e `.rpx` standalone in `Nintendo Wii U (Homebrew)`, supporto completo per tutti i formati retail (`.wua`, `.wux`, `.wud`, `.iso`, NUS `title.tmd` e Loadiine via SAF), sblocco MaliSX2 su Android 11+ e `STORM_HAS_ADRENOTOOLS=1`.

## Português (PT-BR)
- **STORM WII U 1.3.4:** Classificacao estrita de `.wuhb`, `.elf` e `.rpx` isolados em `Nintendo Wii U (Homebrew)`, suporte completo aos formatos comerciais (`.wua`, `.wux`, `.wud`, `.iso`, NUS `title.tmd` e Loadiine via SAF), suporte MaliSX2 desbloqueado no Android 11+ e `STORM_HAS_ADRENOTOOLS=1`.

## Bahasa Indonesia (ID)
- **STORM WII U 1.3.4:** Klasifikasi ketat `.wuhb`, `.elf`, dan `.rpx` mandiri ke `Nintendo Wii U (Homebrew)`, dukungan penuh format ritel Wii U (`.wua`, `.wux`, `.wud`, `.iso`, NUS `title.tmd`, dan Loadiine lewat SAF), dukungan MaliSX2 tanpa blokir SELinux Android 11+, serta `STORM_HAS_ADRENOTOOLS=1`.

## 日本語 (JA)
- **STORM WII U 1.3.4:** `.wuhb`・`.elf`・単体`.rpx`をフォルダに関わらず厳格に`Nintendo Wii U (Homebrew)`へ分類し、`.wua`/`.wux`/`.wud`/`.iso`/NUS `title.tmd`/SAF経由Loadiineの全形式に対応、Android 11+のSELinux制限を回避したMaliSX2対応と`STORM_HAS_ADRENOTOOLS=1`を有効化しました。

## 한국어 (KO)
- **STORM WII U 1.3.4:** `.wuhb`, `.elf` 및 단독 `.rpx` 파일을 상위 폴더와 무관하게 `Nintendo Wii U (Homebrew)`로 엄격 분류하고 `.wua`/`.wux`/`.wud`/`.iso`/NUS `title.tmd`/SAF Loadiine 전체 포맷을 지원하며, Android 11+ SELinux 차단을 해제한 MaliSX2 및 `STORM_HAS_ADRENOTOOLS=1`을 적용했습니다.

## 简体中文 (ZH-Hans)
- **STORM WII U 1.3.4:** 无论位于何种目录，`.wuhb`、`.elf` 与独立 `.rpx` 均严格归类至 `Nintendo Wii U (Homebrew)`；完整支持 `.wua`/`.wux`/`.wud`/`.iso`/NUS `title.tmd` 与 SAF Loadiine 目录；解除 Android 11+ SELinux 对 MaliSX2 的限制并启用 `STORM_HAS_ADRENOTOOLS=1`。

## हिन्दी (HI)
- **STORM WII U 1.3.4:** `.wuhb`, `.elf` और स्टैंडअलोन `.rpx` को पैरेंट फ़ोल्डर की परवाह किए बिना `Nintendo Wii U (Homebrew)` में सख्ती से वर्गीकृत किया गया, `.wua`/`.wux`/`.wud`/`.iso`/NUS `title.tmd` और SAF Loadiine का पूर्ण समर्थन जोड़ा गया, Android 11+ SELinux MaliSX2 अवरोध हटाया गया और `STORM_HAS_ADRENOTOOLS=1` सक्षम किया गया।
