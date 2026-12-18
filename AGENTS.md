# AGENTS.md — GeoVault Android Development Guidelines

## 1. Project Mission & Positioning

**GeoVault** is a **Local-First, Open-Data, Open-Source, Map-Independent, Privacy-First** personal geolocation database manager for Android, forked from [Qarib](https://github.com/andreibarburas/qarib-android) (`GPL-3.0-or-later`).

- **What GeoVault IS**: A personal vault for capturing, organizing, tagging, searching, backing up, and migrating personal geolocation records over the long term.
- **What GeoVault IS NOT**: A turn-by-turn navigation app, a background location tracker, a geofence notification app, or a cloud-locked service.
- **Map Independence**: GeoVault manages the data; external map apps (Google Maps, Amap / 高德地图, OSM apps, etc.) handle map display, exploration, and navigation via `geo:` URIs, Android `Intent`s, or exported KML/CSV files (e.g., Google My Maps).

## 2. Core Design Principles

1. **Local First**: All core features (GPS capture, manual coordinate entry, search, edit, organize, export/import, local backup/restore) must work 100% offline. Never require online geocoding or account login.
2. **Open Data**: Bidirectional CSV, KML, GPX, and JSON support (GeoJSON planned). Preserve metadata; warn users clearly when a target format cannot represent certain fields.
3. **Open Source**: Strictly preserve `GPL-3.0-or-later`, original copyright notices (`Copyright (C) 2024 BARBURAS`), and third-party license compliance. Never relicense to MIT or Apache-2.0.
4. **Map Independent**: No commercial map SDKs. Map platform adapters (Google Maps, Amap, generic `geo:`) live in an isolated adapter module decoupled from the core Room database.
5. **Privacy First**:
   - No account registration or login required.
   - No ads, analytics, or telemetry SDKs.
   - No `ACCESS_BACKGROUND_LOCATION` permission by default.
   - No proprietary Google Play Services dependencies (`play-services-location` must be removed).
   - No unnecessary cleartext HTTP (`android:usesCleartextTraffic="false"`).
   - App Lock (Biometric / Device Credential) is **not** a substitute for encrypted storage / encrypted backups.
   - Sensitive places (`privacyLevel`) must support export restrictions.
   - Never hardcode secrets, tokens, or API keys; never commit real user databases or sensitive test coordinates.

## 3. Technical Stack & Conventions

- **Language**: Kotlin 2.1.0, Coroutines + Flow
- **UI**: Jetpack Compose + Material 3 (Light/Dark theme, English + Chinese `values-zh`)
- **DI**: Hilt (`com.google.dagger:hilt-android`)
- **Database**: Room (`androidx.room`) + SQLite, schema export enabled (`app/schemas/`), explicit `Migration` for every schema version bump. **Never use `fallbackToDestructiveMigration()`**.
- **Coordinates**:
  - Stored as `Double`.
  - Canonical internal CRS: `WGS-84`.
  - If imported from another CRS (e.g., `GCJ-02` / `BD-09`), retain original coordinates, CRS label, and source metadata to avoid repeated lossy conversions.
- **Build**: Gradle 8.11.1 Wrapper (`./gradlew`), JDK 17 (Temurin), Android SDK (`compileSdk = 36`, `minSdk = 28`).
- **Testing**: Every independent feature must compile cleanly and pass unit tests (`./gradlew testDebugUnitTest`) before moving on. Never disable tests, lint, or security checks to force a green build.

## 4. Human Confirmation Required

Must obtain explicit user confirmation **before** executing any of the following:
- Major architectural changes.
- Replacing the core database technology (Room / SQLite).
- Modifying the open-source license (`GPL-3.0-or-later`).
- Deleting existing user data or destructive migrations.
- Introducing paid services or commercial SDKs.
- Pushing to GitHub (`git push`) or publishing a release.

## 5. Maintained Project Documents

Keep these files updated across sessions:
- `AGENTS.md` — Project mission, rules, and constraints (this file).
- `docs/ROADMAP.md` — Phased development roadmap and task checklist.
- `docs/ARCHITECTURE.md` — Technical architecture, module boundaries, and Room database schema.
- `docs/PROGRESS.md` — Session-by-session progress log, build/test results, and open issues.
- `CHANGELOG.md` — Release and notable change history.
