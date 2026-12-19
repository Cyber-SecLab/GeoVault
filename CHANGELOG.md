# Changelog

## [0.2.0] - 2026-12-19

### Added
- **Independent Folders (`Room v8 / MIGRATION_7_8`, non-destructive)**: organize saved places by trip, project, or theme alongside place categories.
- **Folder View as Default Home**: Home screen now defaults to Folder View with a top one-tap toggle to switch between **Folders** and **All Places (by Country)**.
- **Folder Management**: create, rename, reorder (Move Up / Move Down), and safely delete folders (member places are preserved in "Unfiled", never deleted).
- **Folder-Aware Capture & Batch Move**: tapping One-Tap GPS Capture or `+` inside a folder saves directly into that folder; long-press batch toolbar adds **Move to Folder**; Add/Edit screens include a Folder Picker; Detail screen shows the folder badge.
- **Backup & JSON Support**: full `.geovault` / `.geovault.enc` backups and JSON exports preserve `folders` and each place's `folderId`.

## [0.1.1] - 2026-12-18

### Added
- Full support for custom categories across Add/Edit screens, Home filter chips, More Filters sheet, list items, and detail screen.
- Category reordering controls (Pin to Top / Move Up / Move Down) in Categories & Tags management; newly created categories default to the top of the list.
- On-demand, manual-trigger OpenStreetMap Nominatim reverse geocoding button in Add/Edit place screens to fill Chinese country/city and native local-language street address (with privacy confirmation for Private/Sensitive places, HTTPS only).

## [0.1.0] - 2026-12-18 (GeoVault MVP — Phases 1–4)

### Added
- **Offline One-Tap GPS Capture** via standard Android `LocationManager` (freshness check, accuracy, altitude, timestamp).
- **Room Database v7 (`MIGRATION_6_7`)**: extended `places` with altitude, accuracy, CRS (`WGS-84`/`GCJ-02`/`BD-09`), original coordinates, city, source, privacy level, capture timestamp; added `categories`, `tags`, and `place_tags` tables.
- **Share Intent Receiver** for Google Maps, Amap (auto `GCJ-02`), `geo:` URIs, and plain coordinates.
- **Categories & Tags Management**, real-time **Haversine Duplicate Detection**, and **Batch Selection** (select all, batch tag, batch export, batch delete).
- **Open Data Exchange**: bidirectional RFC-4180 CSV, KML 2.2 (Google My Maps `<Folder>`), GPX 1.1, and JSON v7 with preview-first conflict resolution, field-loss notices, and privacy export guard.
- **Isolated External Map Adapter** for Google Maps, Amap / 高德地图 (CRS-aware `dev=1`/`dev=0`), and generic `geo:` chooser.
- **Full Local & Encrypted Backup/Restore**: `.geovault` (ZIP) and `.geovault.enc` (AES-256-GCM + PBKDF2-HMAC-SHA256) archives bundling database snapshot plus all place & visit photos.
- **Bilingual UI**: English (`values`) and Simplified Chinese (`values-zh`).
- **Automated Unit Tests**: 24 JUnit 4 unit tests covering domain models, coordinate validation, link parsing, duplicate detection, CSV/KML/GPX/JSON codecs, external map URIs, AES-256-GCM crypto, and ZIP archive security.

### Changed
- Rebranded application from Qarib to **GeoVault** (`io.github.cyberseclab.geovault`) with custom adaptive vector icon.
- Tightened `AndroidManifest.xml`: `usesCleartextTraffic="false"`, `allowBackup="false"`, foreground location & optional camera only.

### Removed
- Removed proprietary `com.google.android.gms:play-services-location`, geofencing receivers, `ACCESS_BACKGROUND_LOCATION`, `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`, `INTERNET`, `osmdroid`, `okhttp`, and mandatory Nextcloud login/sync.

---

### Upstream History (Qarib)

## [1.4.0] - 2026-08-30

🐛 Fixed:
- Map tiles now load correctly; switched from Carto (which started requiring an API key) to OpenStreetMap MAPNIK

## [1.3.0] - 2026-07-15

✨ Added:
- Each place now has a dedicated detail screen (replacing the bottom sheet) with full place info, actions, and visit history
- Visit history: log visits to a place with a date, notes, and photos
- Edit and delete individual visits
- Visit history syncs across devices via Nextcloud

## [1.2.0] - 2026-07-13

🐛 Fixed:
- Qarib folder was not editable; the field in Settings > Nextcloud is now tappable and opens an edit dialog
- Qarib folder can now also be set during onboarding, before connecting to Nextcloud

## [1.1.1] - 2026-07-12

✨ New:
- Added link to r/BarburasLab — the community hub for all BARBURAS apps

## [1.1.0] - 2026-07-08

✨ New:
- Optional font pairing in Settings > Display — DM Serif Display for place names and headings, Inter Tight for all UI text

## [1.0.0] - 2026-06-23

### Initial release

- Save places you want to visit, with name, category, photo, and personal note
- Search places via OpenStreetMap / Nominatim (no Google API key required)
- Interactive map view using osmdroid
- List view sorted by country
- Geofence notifications when entering the radius of a saved place
- Configurable notification radius: 100 m, 250 m, 500 m, 1 km, 2 km, 5 km
- Nextcloud WebDAV sync (Login Flow v2)
- Import places from GPX files
- Directions handed off to external maps apps via intent
- Biometric app lock
- Dark and light theme with in-app text size control
- Privacy-first: all location processing is on-device only
