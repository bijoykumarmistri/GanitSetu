# GanitSetu (গণিতসেতু) 🧮

GanitSetu is an interactive, bilingual (English & Bengali) Android application for STEM & Mathematics learning, built with modern Jetpack Compose, Material 3 Expressive UI, Room Database, and Kotlin Coroutines.

---

## 📥 Download & Installation

Everyone can download and install the app directly on their Android device:

- **Latest Release (v1.1.0):** [Download app-release.apk (2.46 MB)](https://github.com/bijoykumarmistri/GanitSetu/releases/download/v1.1.0/app-release.apk)
- **Releases Page:** [https://github.com/bijoykumarmistri/GanitSetu/releases](https://github.com/bijoykumarmistri/GanitSetu/releases)

### How to Install on Android
1. Download **`app-release.apk`** from the link above on your Android phone.
2. Open the downloaded `.apk` file.
3. If prompted, allow "Install from Unknown Sources" for your browser/file manager.
4. Tap **Install** and open **GanitSetu**!

---

## ⚡ Size Optimization & Compression Details

To ensure the app is lightweight and quick to download without compromising functionality or quality:
- **R8 Code Shrinking & Minification (`isMinifyEnabled = true`):** Unused Kotlin, Java, and Compose classes are stripped out.
- **Resource Shrinking (`isShrinkResources = true`):** Unused drawables, vectors, and layouts are removed during release packaging.
- **Locale Filtering (`androidResources.localeFilters`):** Only required language resources (`en` and `bn`) are included, stripping unused library translations.
- **Metadata Exclusions:** Suppressed unnecessary build/license metadata files in APK packaging.
- **Final APK Size:** Reduced from **22.4 MB** (debug) down to **~2.46 MB** (signed release APK) — **~89% size reduction**.

---

## 🛠️ Features
- **Sankhya Pop (সংখ্যা পপ):** Interactive math bubble shooter game with audio synthesis, streak dynamics, dynamic difficulty, and campaign progress saving.
- **Interactive STEM Widgets:** Function graph explorer, vector/matrix transform, interactive number line.
- **Bilingual Support:** Full English & Bengali (বাংলা) localization for all curriculum & UI elements.
- **Adaptive UI:** Material 3 Expressive UI supporting phone, tablet, and foldable devices.
- **Offline Progress Tracking:** Room database & DataStore preferences for offline learning & streaks.

---

## 🏗️ Build & Setup

To build locally from source:
```bash
./gradlew app:assembleRelease
```
The optimized APK will be generated at `app/build/outputs/apk/release/app-release.apk`.
