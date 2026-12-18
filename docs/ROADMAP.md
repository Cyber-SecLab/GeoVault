# GeoVault Development Roadmap

## Phase 0: Baseline Verification (Current)
- [x] Inspect Git repository, branches (`develop` / `main`), and remotes.
- [x] Analyze original Qarib source architecture and dependencies.
- [x] Verify JDK 17, Android SDK, and third-party dependency licenses.
- [x] Restore complete Gradle 8.11.1 Wrapper (`gradlew`, `gradlew.bat`, `gradle-wrapper.jar`).
- [x] Complete clean baseline build (`./gradlew assembleDebug`).
- [x] Initialize cross-session documentation (`AGENTS.md`, `docs/ROADMAP.md`, `docs/ARCHITECTURE.md`, `docs/PROGRESS.md`).

## Phase 1: Brand Refactoring & Feature Pruning (Completed)
- [x] Rebrand application identity to **GeoVault** (app name, `applicationId` = `io.github.cyberseclab.geovault`, package structure, launcher icon, README with Qarib attribution & GPL-3.0-or-later preservation).
- [x] Remove non-aligned modules and permissions:
  - Geofencing (`geofence/*`, `GeofenceBroadcastReceiver`, `BootCompletedReceiver`, `GeofenceActionReceiver`, `NotificationHelper`).
  - Proprietary `com.google.android.gms:play-services-location` dependency.
  - `ACCESS_BACKGROUND_LOCATION`, `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`, `INTERNET`, `ACCESS_NETWORK_STATE`.
  - Mandatory Nextcloud login flow (`LoginScreen`, `AuthRepository`, `NextcloudWebDavClient`, `SyncScheduler`) and `OkHttp` / `NominatimClient`.
  - Embedded `osmdroid` map view.
  - `android:usesCleartextTraffic="true"` -> set to `false`; `android:allowBackup="false"`.
- [x] Add bilingual localization: English (`values/strings.xml`) and Simplified Chinese (`values-zh/strings.xml`).
- [x] Simplify startup navigation: `AppLock` (if enabled) -> `Places` directly (no mandatory login or background permission gate).
- [x] Verify existing CRUD, photo storage, GPX import, and biometric app lock compile cleanly and pass unit tests.

## Phase 2: Core Geolocation Database & Offline Capture (Completed)
- [x] Evolve Room database schema (`MIGRATION_6_7` with schema export `7.json`, non-destructive):
  - Extended `places` table with: `altitude`, `accuracyMeters`, `coordinateSystem` (default `WGS-84`), `originalLatitude`, `originalLongitude`, `city`, `source`, `privacyLevel`, `capturedAt`.
  - Added normalized `categories`, `tags`, and `place_tags` tables with built-in category seeding and custom category CRUD.
- [x] Implement **One-Tap GPS Capture** using standard Android `LocationManager` (no Play Services):
  - Enforces fix freshness (`<= 60s`), records timestamp, horizontal accuracy (`accuracyMeters`), and altitude.
  - Prominent one-tap capture card on Home screen; 100% offline.
- [x] Implement **Offline Manual Coordinate Entry** (WGS-84 / GCJ-02 / BD-09, altitude, city, country, tags, privacy level, notes, photos).
- [x] Implement **Share Intent Receiver** (`ACTION_SEND` text + `ACTION_VIEW` `geo:` URI) parsing Google Maps, Amap (auto-tagged `GCJ-02`), `geo:`, and raw coordinates.
- [x] Enhance **Place Management**:
  - Keyword search across name, address, city, country, notes, and tags.
  - Category, tag, and visited filters.
  - Dedicated Categories & Tags management screen.
  - Real-time Haversine + name-similarity duplicate detection with warning banner.
  - Long-press multi-select batch operations (select all, batch tag, batch delete).

## Phase 3: Open Data Exchange & Map Adapters (Completed)
- [x] Implement decoupled **Import / Export Engine** (`data/exchange/`):
  - **CSV**: RFC-4180 bidirectional import & export (UTF-8 BOM, Google My Maps & spreadsheet compatible).
  - **KML**: KML 2.2 bidirectional import & export (category `<Folder>` grouping for Google My Maps / Google Earth, `<ExtendedData>`, XXE-hardened parser).
  - **GPX**: GPX 1.1 bidirectional import & export (`<wpt>`, `<ele>`, `<time>`, `<name>`, `<desc>`, `<cmt>`, `<type>`, XXE-hardened parser).
  - **JSON**: Full-fidelity GeoVault v7 JSON export & import (all metadata & tags).
  - **Safe Import Workflow**: Preview parsed records, detect duplicates via `DuplicateDetector`, require explicit user confirmation (`Skip` / `Keep Both` / `Overwrite`), display format field-loss notices, and exclude private/sensitive places by default on export.
- [x] Implement isolated **External Map Adapter** (`domain/map/ExternalMapAdapter.kt`):
  - Google Maps (native app intent + web URL fallback).
  - Amap / 高德地图 (`androidamap://` with CRS-aware `dev=1`/`dev=0` + web URL fallback).
  - Generic Android `geo:` URI chooser.
- [x] Wire batch export from Home multi-select toolbar and full Data Exchange screen from Settings / Home.

## Phase 4: Security, Backup/Restore & Release (Completed)
- [x] Implement **Local Backup & Restore** (`data/backup/BackupManager.kt`, `BackupRestoreScreen.kt`):
  - Versioned backup archive (`.geovault` ZIP) containing `manifest.json`, full Room snapshot (`data.json`), and all place & visit photos (`photos/*`).
  - Password-based **Encrypted Backup** (`.geovault.enc` using AES-256-GCM + PBKDF2-HMAC-SHA256 210,000 iterations in `security/BackupCrypto.kt`).
  - Zip-Slip path validation and manifest preview confirmation before restore.
  - Privacy-level export filtering (private & sensitive places excluded by default on export).
- [x] Security & Privacy Audit:
  - Verified zero `INTERNET`, zero `ACCESS_BACKGROUND_LOCATION`, zero proprietary SDKs, `usesCleartextTraffic="false"`, `allowBackup="false"`, XXE-hardened XML parsing.
- [x] Automated Testing:
  - 24 JUnit 4 unit tests covering domain models, link parsing, duplicate detection, CSV/KML/GPX/JSON codecs, external map URIs, AES-256-GCM crypto, and backup ZIP archives.
- [x] Generated installable Debug APK (`app/build/outputs/apk/debug/app-debug.apk`).
- [x] Finalized `README.md`, `CHANGELOG.md`, and `docs/*` with GPL-3.0-or-later & Qarib attribution.
