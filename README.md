# GanitSetu (গণিতসেতু) 🧮

GanitSetu is an interactive, bilingual (English & Bengali) Android application for STEM & Mathematics learning (Android 8.0 Oreo / API 26 through Android 17 / API 37), built with modern Jetpack Compose, Material 3 Expressive UI, Room Database, and Kotlin Coroutines.

---

## 📥 Download & Installation

Everyone can download and install the app directly on their Android device:

- **Latest Release (v1.3.0):** [Download app-release.apk (2.52 MiB / 2.64 MB)](https://github.com/bijoykumarmistri/GanitSetu/releases/download/v1.3.0/app-release.apk)
- **Releases Page:** [https://github.com/bijoykumarmistri/GanitSetu/releases](https://github.com/bijoykumarmistri/GanitSetu/releases)

### How to Install on Android
1. Download **`app-release.apk`** from the link above on your Android phone (Android 8.0 Oreo or newer).
2. Open the downloaded `.apk` file.
3. If prompted, allow **"Install from Unknown Sources"** for your browser/file manager.
4. Tap **Install** and open **GanitSetu**!

> **Upgrading from v1.0.0 / v1.1.0?** Because **v1.2.0+** uses a dedicated release signing certificate (replacing the earlier debug-signed test releases), uninstall any v1.0.0/v1.1.0 build once before installing. Upgrades from v1.2.0 → v1.3.0 install cleanly in place.

---

## ⚡ Size Optimization & Compression Details

To ensure the app is lightweight and quick to download without compromising functionality or quality:
- **R8 Code Shrinking & Minification (`isMinifyEnabled = true`):** Unused Kotlin, Java, and Compose classes are stripped out while preserving `@Serializable` Navigation routes, Room entities/DAOs, and curriculum deserializers.
- **Resource Shrinking (`isShrinkResources = true`):** Unused drawables, vectors, and layouts are removed during release packaging.
- **Locale Filtering (`androidResources.localeFilters`):** Only required language resources (`en` and `bn`) are included, stripping unused library translations.
- **Metadata Exclusions & 16 KB Page Alignment:** Suppressed redundant build/license metadata files while keeping native libraries and `resources.arsc` properly aligned (`zipalign -P 16`).
- **Final APK Size:** **2.52 MiB** (`2,642,035` bytes, signed release APK) — compressed ~89% vs unoptimized debug builds.

---

## 🛠️ Features
- **GatiGanit (গতিগণিত):** 2.5D highway mental-math racing game with 48 Gate-Runner levels, Route-Accumulator toll challenges, Endless Highway, vehicle garage unlocks, Focus Brake, procedural PCM audio, and Room streak/misconception sync.
- **Sankhya Pop (সংখ্যা পপ):** Interactive math bubble-shooter arcade with 48 campaign levels, Endless Adaptive Elo mode, 60-second Blitz mode, procedural PCM audio, daily streak/XP sync, and misconception logging.
- **Primary Curriculum & Question Bank (Classes 1–5):** 4 rich Foundational courses (`Number Sense & Place Value`, `Addition & Subtraction`, `Multiplication & Division`, `Fractions, Time & Measurement`) plus a deterministic 540-question **Primary Skill Practice Bank** (`প্রাথমিক অনুশীলন ভাণ্ডার`) across 6 domains.
- **Interactive STEM Widgets:** Function graph explorer, 2D vector/matrix transform, and interactive number line with magnetic detent snapping.
- **Bilingual Support:** Full English & Bengali (বাংলা) localization with per-app language support from Android 8.0 to Android 17.
- **Offline Diagnostics:** Built-in Logcat bug report export & share option in Settings.

---

## 🏗️ Build & Setup

To build locally from source:
```bash
./gradlew app:assembleRelease
```
The optimized APK will be generated at `app/build/outputs/apk/release/app-release.apk`.
