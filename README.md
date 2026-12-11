# NOTO — برنامه‌ریز شخصی | Personal Organizer

**About this app**  
**Idea Creator, UI/UX Designer & Builder: Nima Vaziri**  
**ایده، طراحی و ساخت: Nima Vaziri**

---

## 1. Overview & Product Goal

**NOTO** is a completely free-for-the-user, offline-first personal organizer for Android (with an accompanying interactive web preview & artifact download portal in this repository). It combines the practical everyday value—without the complexity—of:

- **TickTick**: fast task capture (title is the only required field), a calm **Today** view, optional due dates, local reminders, and simple recurrence.
- **Notion**: optional lightweight **Projects** and helpful note starting points instead of an intimidating blank page.
- **Obsidian**: local data ownership (Room/SQLite + JSON/Markdown export), explicit links between tasks and notes, and fast normalized search.

Central user flow:

> **Quickly capture something → optionally organize it → act on it today → find it later.**

Users never need to learn technical concepts such as *vault*, *block editor*, *relational database*, *plugin*, *graph view*, *Markdown syntax*, or *sync conflict*.

---

## 2. Supplied Logo Inspection & Visual Identity

Both attached logo files were inspected directly:

1. **Square Brand Mark**: A deep charcoal/black rounded-square container featuring a white 180°-symmetric geometric **“N” wave ribbon** flanked by two circular dots tucked into concentric concave cutouts (bottom-left and top-right).
2. **Horizontal Lockup**: The same N-wave-and-two-dots symbol paired with the bold geometric uppercase wordmark **`NOTO`**.

Adaptation decisions:
- Because the horizontal lockup clearly specifies the name **`NOTO`**, the app uses **`NOTO`** (`@string/app_name`) with localized subtitle **`برنامه‌ریز شخصی`** / **`Personal Organizer`** (`@string/app_subtitle`).
- For Android launcher icons (`mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml`), only the legible symbol mark is placed inside Android’s 66dp safe zone (`drawable/ic_launcher_foreground.xml` over `#141D19` `ic_launcher_background.xml`), paired with an Android 13+ Material You themed icon (`drawable/ic_launcher_monochrome.xml`) and density PNG mipmaps (`mdpi` through `xxxhdpi`).
- The full horizontal **`NOTO`** lockup (`drawable/ic_noto_lockup.xml` and `branding/noto_lockup_source.png`) is preserved for spacious in-app headers and the **About** screen.
- Interface tokens follow the **Warm Paper + Forest Teal** Material 3 palette (`#F7F8F5` / `#286B5D` / `#8F4E32` light; `#101714` / `#91D6BA` / `#E8B391` dark), harmonizing with the monochrome brand mark while maintaining WCAG AA/AAA text contrast.

---

## 3. Competitor Review Research & Scope Limitations

Public Google Play listings and visible store review excerpts were inspected via live web search/fetch on **2026-12-10**:

| App | Package ID | Listing / Version Observed | Observed Patterns in Public Listing & Visible Reviews |
| --- | --- | --- | --- |
| **TickTick** | `com.ticktick.task` | Listing updated Nov 27, 2026 (v8.0.2.0 snapshot also indexed Feb 28, 2026) | **Observed**: Praised for fast capture, reminders, and widgets; recurring complaints mention battery drain, confusion/frustration around premium gating (calendar views, list/task limits, multiple reminders), and feature density. |
| **Notion** | `notion.id` | Listing updated Jul 1, 2026 | **Observed**: Praised for flexible templates and docs; visible top-voted reviews report feeling overwhelmed at first, mobile line/typing quirks, frustration with intrusive AI upsells/rebranding, and confusion over free vs. paid boundaries. |
| **Obsidian** | `md.obsidian` | Listing updated Nov 10–20, 2026 (up to v1.15.1) | **Observed**: Praised for local file speed and ownership; visible reviews from non-technical users note difficulty with Markdown syntax (wishing for a simple button to insert checkboxes), initial vault folder setup errors, plugin conflicts, and paid cross-device sync friction. |

**Important methodological limitation**: Google Play web pages only expose a small, region/language-filtered subset of reviews publicly without authenticated scraping. These excerpts are **not** a statistically representative sample. We treat them strictly alongside our usability hypotheses to motivate NOTO’s calm progressive disclosure, plain-text formatting buttons, zero accounts/paywalls, and honest battery/reminder guidance.

---

## 4. Architecture, Privacy & Open-Source Licenses

### Native Android Stack (`android-noto/`)
- **Language & Toolchain**: Kotlin `2.0.21`, OpenJDK `17.0.21`, Gradle `8.11.1`, Android Gradle Plugin `8.7.3`
- **SDK Levels**: `minSdk = 26` (Android 8.0), `compileSdk = 35`, `targetSdk = 35`
- **UI**: Jetpack Compose + Material 3 (`2024.10.01` BOM), locally bundled **Vazirmatn v33.003** (`res/font/vazirmatn_*.ttf`), genuine RTL (`LayoutDirection.Rtl`), Jalali presentation over canonical ISO/UTC dates, `>= 48dp` touch targets
- **Persistence & Search**: Room `2.6.1` (`projects`, `notes`, `notes_fts`, `tasks`, `tasks_fts`, plus optional `podcast_feeds` / `podcast_episodes`), explicit `MIGRATION_1_2` scaffold, FTS4 + `PersianNormalizer` (`ي/ى/ئ → ی`, `ك → ک`, `۰-۹/٠-٩ → 0-9`, diacritics, ZWNJ)
- **Preferences**: AndroidX DataStore Preferences `1.1.1`
- **Reminders**: `AlarmManager` (`TaskReminderScheduler`) with lazy notification channel creation on first reminder, `canScheduleExactAlarms()` check + `setAndAllowWhileIdle` inexact fallback, and `ReminderRescheduleReceiver` (`BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`)
- **Backup & Restore**: Android Storage Access Framework (`CreateDocument` / `OpenDocument`) — zero `READ_EXTERNAL_STORAGE` or `WRITE_EXTERNAL_STORAGE` permissions
- **Online-Flavor-Only Modules (`onlineImplementation`)**:
  - `androidx.media3:media3-exoplayer:1.5.0` for explicit user-initiated public RSS podcast streaming and local file playback
  - `androidx.browser:browser:1.8.0` (Android Custom Tabs) for official Castbox discovery (`https://castbox.fm`) and ChatGPT (`https://chatgpt.com/`) — **never** `WebView`, **never** HTML scraping, **never** API keys or credential capture

### Privacy Guarantees
- **Zero network requests at startup** in both flavors.
- **Zero analytics, telemetry, crash-reporting SDKs, ads, paywalls, or accounts.**
- **`offline` product flavor** physically excludes Media3/Browser dependencies and enforces `tools:node="remove"` on `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE` (verified via `aapt2 dump permissions`).

### Bundled Font & Library Licenses
- **Vazirmatn Font (`v33.003`)** — SIL Open Font License 1.1 (`android-noto/app/src/main/assets/licenses/Vazirmatn-OFL.txt`)
- **AndroidX / Jetpack Libraries (Compose, Room, DataStore, WorkManager, Media3, Browser, AppCompat, Core)** — Apache License 2.0
- **Kotlin Standard Library, Coroutines, Kotlinx Serialization** — Apache License 2.0
- **JUnit 4 (test-only)** — Eclipse Public License 1.0

---

## 5. Exact Build & Verification Commands

Run from `android-noto/` with JDK 17 and Android SDK Platform 35 installed:

```bash
cd android-noto

# 1. Run JVM unit tests for both flavors
./gradlew testOfflineDebugUnitTest testOnlineDebugUnitTest --no-daemon

# 2. Build debug-signed installable ABI-split (arm64-v8a, armeabi-v7a, x86, x86_64) + universal APKs
./gradlew assembleOfflineDebug assembleOnlineDebug --no-daemon

# 3. Build R8-minified release Android App Bundles (.aab) for both flavors
./gradlew bundleOfflineRelease --no-daemon
./gradlew bundleOnlineRelease --no-daemon
```

### Inspecting Merged Permissions & Native ABIs

```bash
# Verify offline APK contains ZERO android.permission.INTERNET:
aapt2 dump permissions app/build/outputs/apk/offline/debug/app-offline-universal-debug.apk

# Compare with online APK (declares INTERNET for user-triggered RSS/Custom Tabs):
aapt2 dump permissions app/build/outputs/apk/online/debug/app-online-universal-debug.apk

# Verify 64-bit (arm64-v8a) and 32-bit (armeabi-v7a) native .so libraries in APKs and AABs:
unzip -l app/build/outputs/apk/online/debug/app-online-arm64-v8a-debug.apk | grep "\.so$"
unzip -l app/build/outputs/apk/online/debug/app-online-armeabi-v7a-debug.apk | grep "\.so$"
unzip -l app/build/outputs/bundle/onlineRelease/app-online-release.aab | grep "\.so$"
```

---

## 6. Compiled Flavor-by-ABI Artifact Matrix

All 8 required Android binary deliverables were compiled in this environment and staged in `android-noto/dist/` (and are also downloadable from **More → Android APK / AAB Outputs** in the web preview):

| Artifact File (`android-noto/dist/`) | Flavor | ABI | Format | `INTERNET` Permission | Signing Status | SHA-256 (first 16 hex) |
| --- | --- | --- | --- | --- | --- | --- |
| `noto-v1.0.0-online-arm64-v8a-debug.apk` | `online` | `arm64-v8a` (64-bit) | APK | Yes (user-triggered only) | Debug-signed (installable) | `5e4558cef8ccf7df…` |
| `noto-v1.0.0-online-armeabi-v7a-debug.apk` | `online` | `armeabi-v7a` (32-bit) | APK | Yes (user-triggered only) | Debug-signed (installable) | `ae7f369f1c6993f1…` |
| `noto-v1.0.0-online-universal-debug.apk` | `online` | `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` | Universal APK | Yes (user-triggered only) | Debug-signed (installable) | `2347310015ef511f…` |
| `noto-v1.0.0-online-release-unsigned.aab` | `online` | `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` | AAB | Yes (user-triggered only) | Unsigned R8 Release | `73f8bb66e8158948…` |
| `noto-v1.0.0-offline-arm64-v8a-debug.apk` | `offline` | `arm64-v8a` (64-bit) | APK | **None (Verified `aapt2`)** | Debug-signed (installable) | `f1830f6f42b77cf0…` |
| `noto-v1.0.0-offline-armeabi-v7a-debug.apk` | `offline` | `armeabi-v7a` (32-bit) | APK | **None (Verified `aapt2`)** | Debug-signed (installable) | `ca5a23b7adb109fc…` |
| `noto-v1.0.0-offline-universal-debug.apk` | `offline` | `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` | Universal APK | **None (Verified `aapt2`)** | Debug-signed (installable) | `c53ac1216118bf23…` |
| `noto-v1.0.0-offline-release-unsigned.aab` | `offline` | `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` | AAB | **None (Verified)** | Unsigned R8 Release | `6efb79a8146ec673…` |

Native `.so` libraries verified inside both flavors across `arm64-v8a` and `armeabi-v7a`:
- `libandroidx.graphics.path.so`
- `libdatastore_shared_counter.so`

---

## 7. Installing, Testing & Manual Release Signing

### Installing on a Device or Emulator
*(Honest environment note: This build container does not attach hardware KVM or a physical Android phone over USB. All Gradle compilations, JUnit unit tests, and `aapt2`/ZIP binary inspections were executed directly here; run the `adb` commands below on your workstation with an Android device or Android Studio AVD attached.)*

```bash
# Check connected device ABI (e.g., arm64-v8a or armeabi-v7a)
adb shell getprop ro.product.cpu.abi

# Install the matching debug-signed APK (online or offline can coexist side-by-side!)
adb install -r android-noto/dist/noto-v1.0.0-online-arm64-v8a-debug.apk
adb install -r android-noto/dist/noto-v1.0.0-offline-arm64-v8a-debug.apk

# Test reboot reminder rescheduling on emulator/device
adb shell am broadcast -a android.intent.action.BOOT_COMPLETED -p com.nimavaziri.noto
```

### Signing Release APKs / AABs Securely (Never Commit Keystores!)
No production signing key is embedded in this repository. To sign release builds securely:

```bash
# 1. Generate a private release keystore OUTSIDE the git repository
keytool -genkeypair -v \
  -keystore ~/secure-keys/noto-release.jks \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -alias noto_upload

# 2. Build signed Release APKs or AABs via environment variables (never saved in files):
export NOTO_KEYSTORE_PATH="$HOME/secure-keys/noto-release.jks"
export NOTO_KEYSTORE_PASSWORD="<your-keystore-password>"
export NOTO_KEY_ALIAS="noto_upload"
export NOTO_KEY_PASSWORD="<your-key-password>"

cd android-noto
./gradlew assembleOnlineRelease assembleOfflineRelease bundleOnlineRelease bundleOfflineRelease --no-daemon

# 3. Verify APK signature with apksigner
apksigner verify --verbose app/build/outputs/apk/online/release/app-online-universal-release.apk
```

---

## 8. Date, Time-Zone, Reminder & Backup Safety Notes

- **Canonical Storage**: All-day task dates are stored as ISO-8601 Gregorian strings (`YYYY-MM-DD`) and formatted in the **Jalali (Shamsi)** calendar when Persian is selected. Timed reminders store UTC epoch milliseconds (`reminderInstantUtcMillis`) alongside the IANA `timeZoneId`.
- **Time-Zone & DST Behavior**:
  - **One-time reminders** retain their exact UTC instant when the device time zone changes (preventing silent drift of fixed appointments).
  - **Recurring reminders** (`DAILY`, `WEEKDAYS`, `WEEKLY`, `MONTHLY`) preserve the user’s intended local wall-clock hour/minute (`reminderLocalHour`, `reminderLocalMinute`) across DST changes and `ACTION_TIMEZONE_CHANGED`.
- **Android/OEM Reminder Honesty**: Aggressive OEM battery managers (e.g., Xiaomi MIUI/HyperOS, Samsung, Huawei) can delay or suppress background alarms even when scheduled with `AlarmManager`. NOTO includes a plain-language guide in **More → Settings** showing how to mark the app **Unrestricted** in system battery settings, and seamlessly falls back to `setAndAllowWhileIdle` when `SCHEDULE_EXACT_ALARM` is denied.
- **Local Backup & Data Loss Warning**: Because NOTO has no cloud server or account system, **uninstalling the app or losing/resetting your phone will permanently erase local data unless you export a backup** via **More → Backup & Restore** (`JSON v1` for full lossless restore with preview + Merge/Replace confirmation, or `.md` Markdown for human-readable archives).

---

## 9. Honest Cost & Mobile-Data Notes

- **Free for End Users**: NOTO contains zero ads, subscriptions, in-app purchases, or paywalls.
- **Maintainer Realities**: While the app is free for users, ongoing engineering maintenance requires time, and publishing on Google Play requires a one-time Google Play Console developer registration fee (typically USD $25, depending on region and Google policy at registration time). Distribution via direct signed APK or F-Droid requires no store fee.
- **Mobile Data**: Core tasks, notes, projects, search, reminders, and backups use **zero** mobile data. In the `online` flavor, tapping **Fetch RSS Feed**, **Stream**, **Download**, or opening **Castbox / ChatGPT** uses your internet connection and may consume mobile data if not on Wi-Fi.

---

## 10. Non-Technical Usability Validation Plan (5–8 Participants)

Run with 5–8 everyday smartphone users who do **not** use Markdown or developer tools. Note: A 5–8 person qualitative study surfaces major usability blockers; **do not present its timings as statistically representative.**

| Scenario | Prompt Given to Participant | Target Success Criteria | Metrics to Record |
| --- | --- | --- | --- |
| **1. Capture & Reminder** | *“Add a task for tomorrow with a 09:00 reminder.”* | Completed without hints using `+ → New Task` | Time (sec), mis-taps, permission dialog confusion, requests for help |
| **2. Note & Search** | *“Write a short shopping note and find it again from Today using Persian search.”* | Creates note, returns to Today, finds it via top Search icon (including `ي/ک` or ZWNJ variations) | Time (sec), whether Save/Done button was immediately obvious, errors |
| **3. Castbox & Return** | *“Open Castbox from More → Podcast, then return to NOTO.”* | Understands browser Custom Tab transition and returns with local app state intact | Time (sec), any confusion about browser vs. in-app playback |

---

## 11. Known V1 Limitations & Future Roadmap

Intentionally out of scope for V1 (kept out of the app to preserve simplicity):
- Optional user-controlled WebDAV / Syncthing folder export helper (without mandatory accounts)
- Optional home-screen Glance widget for Today’s tasks
- Custom time picker minute granularity and custom N-day recurrence intervals
- Optional local encrypted backuppassphrase (AES-GCM wrapper around Backup Schema v2)

---

## Credits

**About this app**  
**Idea Creator, UI/UX Designer & Builder: Nima Vaziri**  
**ایده، طراحی و ساخت: Nima Vaziri**
