# FARZ (فرز) — Native Android Project

**Package:** `com.farz.smartorganizer`  
**Language:** Kotlin 2.0.21 + Jetpack Compose (Material 3)  
**Architecture:** MVVM + Clean Architecture + Hilt + Room + WorkManager + DataStore  
**Default Locale:** Arabic (`ar`, RTL) with English (`en`, LTR) support  
**Brand Palette:** Primary `#CA2851`, Secondary `#FF6766`, Accent `#FFB173`, Warm `#FFE3B3`, Pearl White Light / Deep Charcoal Dark

## Project Structure

- `gradle/libs.versions.toml` — Pinned, compatible dependency versions (AGP 8.7.3, Compose BOM 2024.12.01, Room 2.6.1, Hilt 2.53.1, WorkManager 2.10.0, ML Kit Text Recognition 16.0.1, Coil 2.7.0).
- `app/src/main/AndroidManifest.xml` — Least-privilege permissions, `allowBackup="false"`, `BankNotificationListenerService`, `FileProvider`, and `HiltWorkerFactory` startup override.
- `app/src/main/java/com/farz/smartorganizer/data/local/` — Normalized Room entities (`RecognitionCategory`, `RecognitionTemplate`, `IndexedImage`, `RecognitionResult`, `BankApplication`, `BankingNotification`, `TransactionRecord`, `ScanHistory`, `DeletedItem`, `SavedSearch`, `UserPreferences`), DAOs, `FarzDatabase`, and non-destructive `MIGRATION_1_2`.
- `app/src/main/java/com/farz/smartorganizer/engine/ImageRecognitionEngine.kt` — Memory-safe downsampling, spatial RGB + mini-HOG embeddings, 64-bit `dHash`, SHA-256 deduplication, and on-device ML Kit OCR.
- `app/src/main/java/com/farz/smartorganizer/engine/BankingNotificationParser.kt` — Bilingual Arabic/English transaction parser with Eastern Arabic-Indic digit normalization, OTP/PIN/CVV privacy shield, and CSV formula neutralization.
- `app/src/main/java/com/farz/smartorganizer/worker/MediaScanWorker.kt` — Incremental `MediaStore` scanner via `WorkManager`.
- `app/src/main/java/com/farz/smartorganizer/service/BankNotificationListenerService.kt` — Explicit opt-in listener storing records strictly locally.
- `app/src/main/java/com/farz/smartorganizer/ui/` — Material 3 `FarzTheme`, `FarzViewModel`, floating 5-tab bottom bar, and Compose screens.
- `app/src/test/java/com/farz/smartorganizer/` — JUnit tests for notification parsing, similarity math, and bulk selection.

## Build & Run Instructions (Android Studio / Local Machine)

> Note: This project was authored inside a web-only sandbox container without Java/Gradle/Android SDK, so APKs must be compiled on a machine with Android Studio (JDK 17 + Android SDK 35).

1. Copy/download the `/android` folder to your local machine.
2. Open `/android` in **Android Studio Ladybug (2024.2+)** or newer.
3. Let Gradle sync (ensure JDK 17 and Android SDK Platform 35 are installed).
4. Run unit tests:
   ```bash
   ./gradlew testDebugUnitTest
   ```
5. Build the Debug APK:
   ```bash
   ./gradlew assembleDebug
   ```
   Output: `app/build/outputs/apk/debug/app-debug.apk`
6. Install on a connected device/emulator:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
7. For a signed Release APK, configure your own keystore in local `gradle.properties` (never commit keystores or passwords) and run `./gradlew assembleRelease`.

## Privacy Notes

- Core functionality runs 100% offline; no personal images or banking alerts are uploaded externally.
- `android:allowBackup="false"` and `data_extraction_rules.xml` exclude local banking records from cloud backups.
- `BankNotificationListenerService` ignores packages not explicitly enabled and drops OTP/PIN/CVV/password alerts before persistence.
