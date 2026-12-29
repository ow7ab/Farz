# FARZ (فرز) — Native Android Application

**Package ID:** `com.farz.smartorganizer` (frozen permanently for seamless in-place updates)  
**Current Version:** `1.1.0` (`versionCode = 2`)  
**Language:** Kotlin 2.0.21 + Jetpack Compose (Material 3)  
**Architecture:** MVVM + Hilt + Room (v3) + WorkManager + DataStore  
**Localization:** Arabic default (`ar`, RTL) + English (`en`, LTR) with live runtime switching (`LocaleHelper` + Android 13+ `locales_config.xml`)  
**Brand Palette:** Unified with Web Master — Primary `#1D4ED8`, Surface Slate Light / Deep Slate Dark  
**Privacy:** 100% Offline (NO `INTERNET` permission, NO `MANAGE_EXTERNAL_STORAGE`, `allowBackup="false"`)

---

## Project Structure

- `gradle/libs.versions.toml` — Pinned dependency versions (AGP 8.7.3, Compose BOM 2024.12.01, Room 2.6.1, Hilt 2.53.1, WorkManager 2.10.0, ML Kit Text Recognition 16.0.1, Coil 2.7.0).
- `app/src/main/AndroidManifest.xml` — Least-privilege media permissions (`READ_MEDIA_IMAGES`, `READ_MEDIA_VISUAL_USER_SELECTED`, `READ_EXTERNAL_STORAGE` ≤ SDK 32), `android:localeConfig="@xml/locales_config"`, `allowBackup="false"`, `FileProvider`, and `HiltWorkerFactory` startup override.
- `app/src/main/res/values/strings.xml` — Complete Arabic default string catalog.
- `app/src/main/res/values-en/strings.xml` — Complete English string catalog (1:1 key & format-arg parity).
- `app/src/main/res/xml/locales_config.xml` — Android 13+ per-app language selector support (`ar`, `en`).
- `app/src/main/java/com/farz/smartorganizer/util/LocaleHelper.kt` — Runtime `Configuration` + `LocaleList` + RTL wrapping synced via `SharedPreferences` across Activity, Worker, Export, and Error helpers.
- `app/src/main/java/com/farz/smartorganizer/data/local/` — Room v3 database (`FarzDatabase`, non-destructive `MIGRATION_1_2` & `MIGRATION_2_3`, no `fallbackToDestructiveMigration()`), entities, and DAOs.
- `app/src/main/java/com/farz/smartorganizer/engine/` — On-device receipt recognition (`ReceiptOcrExtractor`, `ImageRecognitionEngine`), `MediaDeleteHelper`, and localized `ReportExporter` (UTF-8 BOM CSV, brand-blue RTL PDF, pure-Kotlin RTL OOXML XLSX).
- `app/src/main/java/com/farz/smartorganizer/worker/ReceiptScanWorker.kt` — Background `WorkManager` gallery scanner with localized progress/completion notifications and stop action.
- `app/src/main/java/com/farz/smartorganizer/ui/` — Material 3 `FarzTheme`, `FarzViewModel`, unified navigation, `DashboardScreen`, `ReceiptsScreen`, `TemplatesScreen`, `AddTemplateScreen`, `ReportsScreen`, `GlobalSearchScreen`, `ScanHistoryScreen`, `PermissionsScreen`, and `SettingsScreen` (with Default Currency selector & About/Update info card).
- `app/src/test/java/com/farz/smartorganizer/` — JUnit tests including Bankak/mBOK & Cashi receipt OCR extraction regression tests.
- `scripts/generate-release-keystore.sh` — Local helper script to create a permanent RSA-4096 PKCS12 signing keystore (never committed to Git).

---

## Preventing Forced Uninstall on Update (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`)

Android refuses to install an update over an installed app (forcing you to uninstall and lose local data) if **any** of these change:
1. **Signing certificate (SHA-256)** — Fresh GitHub Actions runners generate a brand-new random `debug.keystore` on every run unless you supply your own permanent keystore via GitHub Secrets.
2. **Application ID** — `debug` builds use `com.farz.smartorganizer.debug`, while official `release` builds use `com.farz.smartorganizer`.
3. **Version Code** — Every new build must have a higher `versionCode` than the installed APK.

### One-Time Setup for Permanent Official Releases

> **Security:** Never commit or push `.jks`, `.b64`, or passwords to Git. Both root `.gitignore` and `android/.gitignore` block them automatically.

1. Generate a permanent keystore **once** on your own device:
   - **Linux / macOS:**
     ```bash
     bash android/scripts/generate-release-keystore.sh
     ```
   - **Android Phone (Termux):**
     ```bash
     pkg install openjdk-17 gh
     bash android/scripts/generate-release-keystore.sh --upload-github
     ```
   - **Windows (PowerShell):**
     ```powershell
     .\android\scripts\generate-release-keystore.ps1 -UploadGitHub
     ```
   Back up `farz-release.jks` and its password safely offline. **Never commit it to Git.**
2. If you did not use `--upload-github` (`gh` CLI), add these 4 secrets manually in **GitHub → Settings → Secrets and variables → Actions**:
   - `FARZ_KEYSTORE_BASE64` (single-line contents of `farz-release.jks.b64`, then delete the `.b64` file)
   - `FARZ_KEYSTORE_PASSWORD`
   - `FARZ_KEY_ALIAS` (default: `farz_release`)
   - `FARZ_KEY_PASSWORD`
3. Trigger **Release FARZ Android APK** via:
   - Pushing a version tag (e.g., `git tag v1.1.0 && git push origin v1.1.0`), **or**
   - Running it manually from **Actions → Release FARZ Android APK → Run workflow**.
4. **Migration note**: Moving once from an old ephemeral debug APK to your first permanently signed official release requires one final clean install. Every official release after that updates directly **in-place** while preserving all local receipts, templates, settings, and history.
   - When the 4 secrets are configured, `Build FARZ Android APK` also reuses the same certificate for debug builds so consecutive CI debug builds update in-place without uninstalling!

---

## Local Build & Test Instructions

> Note: This repository was updated in a sandbox without JDK/Gradle/Android SDK. Run compilation and tests via GitHub Actions or Android Studio (JDK 17 + Android SDK Platform 35).

```bash
cd android
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease   # requires FARZ_KEYSTORE_* env vars for signing
```

---

## Privacy & Security

- Zero network access (`INTERNET` permission is intentionally absent).
- `android:allowBackup="false"` and `data_extraction_rules.xml` keep local financial records off cloud backups.
- In-app deletion hides receipts strictly inside FARZ unless the user explicitly invokes Android's system `MediaStore` delete confirmation dialog.
- Cached report exports older than 24 hours are automatically pruned from `cacheDir/exports/`.
