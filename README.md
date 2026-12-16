# GanitSetu (গণিতসেতু) 🧮

GanitSetu is an interactive, bilingual (English & Bengali) Android application for STEM & Mathematics learning (Android 8.0 Oreo / API 26 through Android 17 / API 37), built with modern Jetpack Compose, Material 3 Expressive UI, Room Database, and Kotlin Coroutines.

---

## 📥 Download & Installation

Everyone can download and install the app directly on their Android device:

- **Latest Release (v1.2.0):** [Download app-release.apk (2.35 MiB / 2.46 MB)](https://github.com/bijoykumarmistri/GanitSetu/releases/download/v1.2.0/app-release.apk)
- **Releases Page:** [https://github.com/bijoykumarmistri/GanitSetu/releases](https://github.com/bijoykumarmistri/GanitSetu/releases)

### How to Install on Android
1. Download **`app-release.apk`** from the link above on your Android phone (Android 8.0 Oreo or newer).
2. Open the downloaded `.apk` file.
3. If prompted, allow **"Install from Unknown Sources"** for your browser/file manager.
4. Tap **Install** and open **GanitSetu**!

> **Upgrading from v1.0.0 / v1.1.0?** Because **v1.2.0** introduces a dedicated release signing certificate (replacing the earlier debug-signed test releases), please uninstall any previous v1.0.0/v1.1.0 install once before installing v1.2.0. Future releases will update cleanly in place.

---

## ⚡ Size Optimization & Compression Details

To ensure the app is lightweight and quick to download without compromising functionality or quality:
- **R8 Code Shrinking & Minification (`isMinifyEnabled = true`):** Unused Kotlin, Java, and Compose classes are stripped out while preserving `@Serializable` Navigation routes, Room entities/DAOs, and curriculum deserializers.
- **Resource Shrinking (`isShrinkResources = true`):** Unused drawables, vectors, and layouts are removed during release packaging.
- **Locale Filtering (`androidResources.localeFilters`):** Only required language resources (`en` and `bn`) are included, stripping unused library translations.
- **Metadata Exclusions & 16 KB Page Alignment:** Suppressed redundant build/license metadata files while keeping native libraries and `resources.arsc` properly aligned (`zipalign -P 16`).
- **Final APK Size:** Reduced from **21.39 MiB** (debug) down to **2.35 MiB** (`2,462,567` bytes, signed release APK) — **~89% size reduction**.

---

## 🛠️ Features
- **Sankhya Pop (সংখ্যা পপ):** Interactive math bubble-shooter arcade with 48 campaign levels, Endless Adaptive Elo mode, 60-second Blitz mode, procedural PCM audio, daily streak/XP sync, and misconception logging.
- **Interactive STEM Widgets:** Function graph explorer, 2D vector/matrix transform, and interactive number line with magnetic detent snapping.
- **Bilingual Support:** Full English & Bengali (বাংলা) localization with per-app language support from Android 8.0 to Android 17.
- **Offline Diagnostics:** Built-in Logcat bug report export & share option in Settings.
- **Offline Progress Tracking:** Room database & DataStore preferences for offline learning & streaks.

---

## 🏗️ Build & Setup

To build locally from source:
```bash
./gradlew app:assembleRelease
```
The optimized APK will be generated at `app/build/outputs/apk/release/app-release.apk`.
