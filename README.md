# GeoVault

**GeoVault** is a **local-first, open-data, open-source, map-independent, privacy-first** personal geolocation database manager for Android.

GeoVault helps you capture, organize, tag, search, back up, and migrate your personal geolocation records over the long term. External map apps (**Google Maps**, **Amap / 高德地图**, OsmAnd, Organic Maps, etc.) handle map display and navigation via standard `geo:` URIs, Android `Intent`s, or exported KML/CSV files (e.g. Google My Maps).

---

## Features (v0.1.0 MVP)

### Offline Location Capture
- **One-Tap Offline GPS Capture**: Uses standard Android `LocationManager` (zero Google Play Services), enforces fix freshness (`<= 60s`), and records coordinates (WGS-84), timestamp, horizontal accuracy, and altitude.
- **Offline Manual Entry**: Add or edit places with latitude/longitude validation, altitude, CRS (`WGS-84`, `GCJ-02`, `BD-09` with original coordinate preservation), country, city, address, category, tags, privacy level, notes, and photos.
- **On-Demand OpenStreetMap Address Lookup**: Optional, strictly manual button in Add/Edit screens to fill **Chinese country/region & city** and **local-language street address** via OpenStreetMap Nominatim (HTTPS only; never runs automatically; shows privacy confirmation for Private/Sensitive places).
- **Share Link Receiver**: Share locations from Google Maps, Amap (auto-detected `GCJ-02`), or `geo:` links directly into GeoVault.

### Personal Geolocation Database
- **Room / SQLite v8** with explicit non-destructive migrations (`MIGRATION_1_2` through `MIGRATION_7_8`) and exported schemas.
- **Folders & Organization**: Independent **Folders** (default Home Folder View + one-tap toggle to All Places by Country, create/rename/reorder/safe-delete, batch Move to Folder, folder-aware GPS & manual capture), built-in + custom categories with custom sort order, normalized tags, keyword search, multi-filter, visit history with photos, Haversine duplicate detection, and long-press multi-select batch operations.

### Open Data Exchange
- **Bidirectional CSV, KML 2.2, GPX 1.1, and JSON v7** import & export.
- **Google My Maps Ready**: KML exports grouped by category `<Folder>` and UTF-8 BOM CSV exports.
- **Safe Import & Privacy Guard**: Preview-first import with duplicate detection and explicit conflict resolution (`Skip` / `Keep Both` / `Overwrite`), format field-loss notices, and automatic exclusion of `private`/`sensitive` places on export unless explicitly opted in.

### Isolated External Map Adapter
- Launch **Google Maps**, **Amap (高德地图)** (CRS-aware `dev=1` for WGS-84, `dev=0` for GCJ-02), or any installed `geo:` map app with automatic web fallback.

### Full Local & Encrypted Backup (Including Photos)
- Versioned `.geovault` (ZIP) / `.geovault.enc` (**AES-256-GCM** + PBKDF2-HMAC-SHA256 210,000 iterations) archives containing `manifest.json`, full database snapshot (`data.json`), and **all place photos & visit photos** for seamless cross-device migration.
- Optional **Biometric / Device Credential App Lock** (separate from backup encryption).

---

## Security & Privacy Summary

- **No background network requests**: `INTERNET` is declared strictly for user-triggered, HTTPS-only OpenStreetMap Nominatim address lookups (with privacy confirmation for Private/Sensitive places). All core capture, CRUD, search, exchange, and backup features work 100% offline.
- **Zero background tracking** (`ACCESS_BACKGROUND_LOCATION` is not requested).
- **Zero proprietary SDKs** (`play-services-location` removed; no ads, analytics, or telemetry).
- `android:usesCleartextTraffic="false"` and `android:allowBackup="false"`.
- XXE-hardened XML parsers (KML/GPX) and Zip-Slip path validation on backup restore.

---

## Upstream Attribution

GeoVault is a secondary development (fork) based on [**Qarib**](https://github.com/andreibarburas/qarib-android) (`Copyright (C) 2024 BARBURAS`, licensed under `GPL-3.0-or-later`).

---

## Build & Test

Requirements: JDK 17, Android SDK (`compileSdk = 36`, `minSdk = 28`).

```bash
./gradlew assembleDebug testDebugUnitTest
```

Output APK: `app/build/outputs/apk/debug/app-debug.apk`

---

## License

This program is free software: you can redistribute it and/or modify it under the terms of the **GNU General Public License** as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.

See [LICENSE](LICENSE) for details. Original copyright: `Copyright (C) 2024 BARBURAS`.
