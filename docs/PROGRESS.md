# GeoVault Development Progress Log

## Session 1 — Phase 0: Baseline Verification (Completed)

### Summary
Completed full repository audit, development environment verification, Qarib source architecture analysis, third-party license review, Gradle Wrapper restoration, and clean baseline compilation without modifying any original Qarib business code.

### Environment & Toolchain
- **OS**: Omarchy (Arch Linux, Linux 7.3.8-1-omarchy x86_64)
- **JDK**: Temurin OpenJDK `17.0.21.1+2` (via `mise`)
- **Gradle**: Wrapper `8.11.1` (restored `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` via local Gradle `8.10.2`)
- **Android SDK**: `~/Android/Sdk` (configured via gitignored `local.properties`)
  - Installed platforms: `android-35`, `android-36` (auto-installed during baseline build)
  - Build tools: `34.0.0`, `35.0.0`
  - Platform tools: `adb` available at `~/Android/Sdk/platform-tools/adb`
- **Git**:
  - Branch: `develop` (at commit `08a369d`, identical to `main` and `upstream/main`)
  - Remotes: `origin` (`Cyber-SecLab/GeoVault`), `upstream` (`andreibarburas/qarib-android`)

### Issues Discovered & Resolved
1. **Incomplete Gradle Wrapper**: Repository contained `gradle/wrapper/gradle-wrapper.properties` (targeting `8.11.1`) but was missing `gradlew`, `gradlew.bat`, and `gradle/wrapper/gradle-wrapper.jar`. Resolved by generating the official Gradle 8.11.1 wrapper files.
2. **Missing `ANDROID_HOME` / `local.properties`**: Created gitignored `local.properties` pointing to `~/Android/Sdk`.
3. **Missing Android SDK Platform 36**: `compileSdk = 36` required `platforms;android-36`, which was automatically downloaded and installed by Gradle into `~/Android/Sdk/platforms/android-36`.
4. **Transient Maven Central Download Timeout**: First build timed out downloading `kotlin-compiler-embeddable-2.1.0.jar`; retry succeeded cleanly.

### Build & Test Results
- **Command**: `./gradlew assembleDebug testDebugUnitTest --console=plain`
- **Result**: `BUILD SUCCESSFUL` (4m 17s on warm cache)
- **Artifacts**:
  - Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (67 MB)
  - Room Schema Export: `app/schemas/com.brbrs.qarib.data.local.QaribDatabase/6.json`
- **Unit Tests**: `NO-SOURCE` (original Qarib repo has no unit or instrumented tests; GeoVault will add comprehensive unit tests starting in Phase 1/2).
- **Compiler Warnings**: 3 minor deprecation warnings (`OsmMapView.kt` x2, `PlaceCategory.kt` x1).

### Open Items / Risks for Next Phase
- **Proprietary Dependency**: `com.google.android.gms:play-services-location:21.3.0` is present in `app/build.gradle.kts` (used solely by `geofence/*`) — must be removed in Phase 1.
- **Security / Privacy Gaps in Baseline**:
  - `AndroidManifest.xml` has `android:usesCleartextTraffic="true"` and requests `ACCESS_BACKGROUND_LOCATION`, `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`.
  - Mandatory Nextcloud login blocks offline startup.
- **Next Step**: Await user confirmation of Phase 0 report and target `applicationId` / package name before starting Phase 1 (Brand Refactoring & Feature Pruning).

---

## Session 1 (cont.) — Phase 1: Brand Refactoring & Feature Pruning (Completed)

### Summary
Completed GeoVault brand refactoring (`io.github.cyberseclab.geovault`), removed all non-aligned modules and proprietary dependencies, added English & Simplified Chinese localization, added custom adaptive vector icon, enabled 100% offline startup and manual place creation, and added the initial unit test suite.

### Changes Made
- **Package & Brand**: Migrated `com.brbrs.qarib` -> `io.github.cyberseclab.geovault`; renamed `GeoVaultApp`, `GeoVaultDatabase` (`geovault.db`, Room v6 preserved), `GeoVaultRoute`, `GeoVaultTheme`; added GeoVault adaptive launcher icon.
- **Pruned Modules & Dependencies**: Removed `geofence/*`, `auth/*`, `data/sync/*`, `NextcloudWebDavClient`, `NominatimClient`, `OsmMapView`, `LoginScreen`, `PermissionsScreen`, `RadiusOptionRow`, `PlaceDetailSheet`; removed `play-services-location`, `osmdroid-android`, and `okhttp` from `app/build.gradle.kts`.
- **Privacy & Manifest**: Removed `ACCESS_BACKGROUND_LOCATION`, `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`, `INTERNET`, `ACCESS_NETWORK_STATE`; set `usesCleartextTraffic="false"` and `allowBackup="false"`.
- **Localization**: Rewrote `values/strings.xml` and created `values-zh/strings.xml`.
- **Offline UX**: `AppLock` -> `Places` directly; `AddPlaceScreen` & `EditPlaceScreen` support offline manual WGS-84 coordinate input with range validation; `SettingsScreen` retains Biometric App Lock, Theme/Text Size/Custom Font, GPX Import, and GPL-3.0 / Qarib attribution.
- **Documentation**: Updated `README.md`, `CHANGELOG.md`, `docs/ROADMAP.md`, `docs/PROGRESS.md`.

### Build & Test Results
- **Command**: `./gradlew assembleDebug testDebugUnitTest --console=plain`
- **Result**: `BUILD SUCCESSFUL` in `12s`, **0 errors, 0 compiler warnings**.
- **Unit Tests**: Passed (`PlaceDomainTest`, `PlacesJsonSerializerTest`).
- **Next Step**: Proceed to **Phase 2** (Core Geolocation Database v7 migration, One-Tap Offline GPS Capture, Custom Categories & Tags, Duplicate Detection, Batch Selection, Share Link Receiver).

---

## Session 1 (cont.) — Phase 2: Core Geolocation Database & Offline Capture (Completed)

### Summary
Upgraded Room database to v7 (`MIGRATION_6_7`, non-destructive), built Play-Services-free offline one-tap GPS capture, added Share Intent location link parsing (Google Maps / Amap / `geo:` / plain coordinates), implemented Haversine duplicate detection, added Categories & Tags management, and added multi-select batch operations.

### Build & Test Results
- **Command**: `./gradlew assembleDebug testDebugUnitTest --console=plain`
- **Result**: `BUILD SUCCESSFUL` (0 errors, 0 warnings).
- **Schema Export**: `app/schemas/io.github.cyberseclab.geovault.data.local.GeoVaultDatabase/7.json`.
- **Unit Tests**: Passed (`PlaceDomainTest`, `PlacesJsonSerializerTest`, `LocationLinkParserTest`, `DuplicateDetectorTest`).
- **Next Step**: Proceed to **Phase 3** (Open Data Exchange — bidirectional CSV / KML / GPX / JSON with safe preview & conflict detection, plus isolated External Map Adapter for Google Maps, Amap, and generic `geo:`).

---

## Session 1 (cont.) — Phase 3: Open Data Exchange & Map Adapters (Completed)

### Summary
Implemented bidirectional CSV, KML 2.2, GPX 1.1, and JSON v7 import/export engine with XXE-hardened XML parsing, preview-first conflict resolution, format field-loss notices, privacy-level export guards, batch export support, and an isolated External Map Adapter supporting Google Maps, Amap (CRS-aware `dev=1`/`dev=0`), and generic `geo:` URIs.

### Build & Test Results
- **Command**: `./gradlew assembleDebug testDebugUnitTest --console=plain`
- **Result**: `BUILD SUCCESSFUL` in `1s` (0 errors, 0 warnings).
- **Unit Tests**: All 18 tests passed (`CsvExchangeCodecTest`, `KmlExchangeCodecTest`, `GpxExchangeCodecTest`, `ExternalMapAdapterTest`, `LocationLinkParserTest`, `DuplicateDetectorTest`, `PlaceDomainTest`, `PlacesJsonSerializerTest`).
- **Next Step**: Proceed to **Phase 4** (Full Local Backup & Restore with photos, AES-256-GCM Encrypted Backup, Security & Privacy Audit, Release APK & Documentation).

---

## Session 1 (cont.) — Phase 4: Backup/Restore, Encryption, Security Audit & MVP Release (Completed)

### Summary
Implemented full local & AES-256-GCM encrypted backup/restore bundling the entire Room database snapshot plus all place & visit photos, added Zip-Slip protection and manifest preview confirmation, completed security/privacy audit, verified all 24 unit tests, and produced the installable MVP Debug APK.

### Build & Test Results
- **Command**: `./gradlew assembleDebug testDebugUnitTest --console=plain`
- **Result**: `BUILD SUCCESSFUL` in `6s` (**0 errors, 0 warnings**).
- **Unit Tests**: All 24 unit tests passed across 10 test suites.
- **Installable APK**: `app/build/outputs/apk/debug/app-debug.apk` (`66 MB`).
- **Security Audit**: Clean — only `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `CAMERA` requested; zero `INTERNET`, zero `ACCESS_BACKGROUND_LOCATION`, zero proprietary SDKs, `usesCleartextTraffic="false"`, `allowBackup="false"`.

---

## Session 2 — User Feedback Fixes: Dynamic Custom Categories, Sorting & Manual OSM Reverse Geocoding

### Changes Made
1. **Dynamic Custom Categories Everywhere**: Updated `CategoryPicker`, `AddPlaceScreen`, `EditPlaceScreen`, `PlacesScreen` (filter bar + More Filters sheet), `PlaceListItem`, and `PlaceDetailScreen` to load categories dynamically from Room `categories` table ordered by `sortOrder`.
2. **Category Sorting & New-on-Top**: New custom categories default to `minSortOrder - 1` (front of list). Added Move to Top / Move Up / Move Down controls in `CategoriesTagsScreen` persisted to Room without schema bump.
3. **On-Demand OpenStreetMap Reverse Geocoding (Option B)**: Added `OsmReverseGeocoder` (HTTPS-only `nominatim.openstreetmap.org/reverse`, manual trigger button in Add/Edit screens) filling Chinese country/city (`zh-CN`) and native local-language address, with explicit privacy confirmation dialog for `private` / `sensitive` places.

### Build & Test Results
- **Command**: `./gradlew assembleDebug testDebugUnitTest --console=plain`
- **Result**: `BUILD SUCCESSFUL` in `7s` (0 errors, 0 warnings, 26 unit tests passed).

---

## Session 3 — Independent Folders & Default Folder View (Room v8)

### Changes Made
- **Database v8 (`MIGRATION_7_8`, non-destructive)**: Added `folders` table (`FolderEntity`, `FolderDao`) and nullable `places.folderId` column; exported schema `8.json`.
- **Home Folder View**: Home screen defaults to Folder View with top one-tap toggle (`Folders` / `All Places`), `+ New Folder`, folder cards with place counts & Rename / Move Up / Move Down / Safe Delete menu (deleting a folder moves places to "Unfiled" without data loss), plus automatic "Unfiled" folder card.
- **Folder-Aware Capture & Editing**: Opening a folder and tapping One-Tap GPS Capture or `+` saves directly into that folder; added `FolderPicker` to `AddPlaceScreen` & `EditPlaceScreen`, folder badge to `PlaceDetailScreen`, and **Move to Folder** to Batch Selection Mode.
- **Backup & Serialization**: Updated `PlacesJsonSerializer` and `BackupManager` (schema v8) to preserve `folders` and `folderId`.

### Build & Test Results
- **Command**: `./gradlew assembleDebug testDebugUnitTest --console=plain`
- **Result**: `BUILD SUCCESSFUL` in `27s` (0 errors, 0 warnings, 26 unit tests passed, `8.json` exported).
