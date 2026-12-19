# GeoVault Technical Architecture

## 1. Baseline Architecture (Original Qarib v1.4.0)

Original Qarib is a single-module Android application (`:app`) written in Kotlin using Jetpack Compose, Hilt, Room, DataStore, and OkHttp.

### Package Structure (`com.brbrs.qarib`)

| Package | Responsibility | GeoVault Disposition |
|---|---|---|
| `data/local/` | `QaribDatabase` (Room v6), `PlaceEntity`, `VisitEntity`, `PlaceDao`, `VisitDao`, `PhotoStorage` | **Reuse & Extend** — Core persistence layer |
| `data/remote/` | `GpxParser`, `PlacesJsonSerializer`, `NominatimClient`, `NextcloudWebDavClient` | **Split** — Reuse/extend `GpxParser` & `PlacesJsonSerializer`; remove/isolate `NextcloudWebDavClient`; make `NominatimClient` strictly optional or remove |
| `data/repository/` | `PlacesRepository`, `SettingsRepository` | **Reuse & Refactor** — Decouple from Nextcloud sync |
| `data/sync/` | `SyncScheduler` | **Remove** — No automatic cloud sync in MVP |
| `auth/` | `AuthRepository` (Nextcloud Login Flow v2) | **Remove** — No mandatory login |
| `biometric/` | `BiometricHelper` | **Reuse** — Biometric / Device Credential app lock |
| `geofence/` | `GeofenceManager`, `GeofenceBroadcastReceiver`, `BootCompletedReceiver`, `GeofenceActionReceiver`, `NotificationHelper` | **Remove** — Out of scope (no geofencing / background tracking) |
| `di/` | `AppModule`, `DataStoreQualifiers` | **Reuse & Refactor** |
| `domain/model/` | `Place`, `Visit`, `GeocodeResult` | **Reuse & Extend** |
| `ui/theme/` | Material 3 theme, `Color`, `Type`, `DisplayPreferencesRepository`, `PlaceCategory`, `GlassModifiers` | **Reuse & Extend** (dynamic categories, GeoVault branding) |
| `ui/navigation/` | `QaribRoute` | **Refactor** — Remove Login/Permissions gates, add Import/Export, Backup, Categories/Tags routes |
| `ui/screens/list/` | `PlacesScreen`, `PlacesViewModel` | **Refactor** — Home + quick GPS capture + search/filter/batch select |
| `ui/screens/add/` | `AddPlaceScreen`, `AddPlaceViewModel` | **Refactor** — Offline GPS capture + manual coordinates + shared link parsing |
| `ui/screens/detail/` | `PlaceDetailScreen`, `PlaceDetailViewModel` | **Reuse & Extend** — Full metadata, external map adapter actions |
| `ui/screens/edit/` | `EditPlaceScreen`, `EditPlaceViewModel` | **Reuse & Extend** — Tags, CRS, privacy level, coordinates |
| `ui/screens/applock/` | `AppLockScreen`, `AppLockViewModel` | **Reuse** |
| `ui/screens/settings/` | `SettingsScreen`, `SettingsViewModel` | **Refactor** — Remove Nextcloud/geofence/author promo links; add Backup/Restore, Data Exchange, Language |
| `ui/screens/login/` | `LoginScreen`, `LoginViewModel` | **Remove** |
| `ui/screens/permissions/` | `PermissionsScreen`, `PermissionsViewModel` | **Remove** (request fine location just-in-time on GPS capture) |
| `ui/screens/map/` | `OsmMapView` (`osmdroid`) | **Remove** — Map-independent design; external maps handle viewing |

### Third-Party Dependencies & License Audit (Baseline)

| Dependency | Version | License | Status for GeoVault |
|---|---|---|---|
| AndroidX Core, Lifecycle, Activity, Navigation, Biometric, Room, DataStore, ExifInterface | Various | Apache-2.0 | **Keep** (GPL-3.0 compatible) |
| Jetpack Compose BOM + Material 3 | 2025.05.00 | Apache-2.0 | **Keep** |
| Dagger Hilt | 2.55 | Apache-2.0 | **Keep** |
| Kotlin Coroutines | 1.10.2 | Apache-2.0 | **Keep** |
| Coil Compose | 2.7.0 | Apache-2.0 | **Keep** |
| OkHttp | 4.12.0 | Apache-2.0 | **Evaluate / Remove** if no network client is needed in MVP |
| osmdroid | 6.1.18 | Apache-2.0 | **Remove** in Phase 1 (map-independent) |
| `com.google.android.gms:play-services-location` | 21.3.0 | **Proprietary (Google)** | **Must Remove** in Phase 1 (conflicts with Privacy-First & F-Droid / FOSS principles) |
| JUnit 4 / AndroidX Test / Espresso | 4.13.2 / 1.2.1 / 3.6.1 | EPL-1.0 / Apache-2.0 | **Keep** (test-only) |

## 2. Implemented GeoVault Architecture (`io.github.cyberseclab.geovault`)

```
app/src/main/java/io/github/cyberseclab/geovault/
├── biometric/           # BiometricHelper (BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
├── data/
│   ├── backup/          # BackupManager, BackupArchiveCodec (ZIP + manifest + place/visit photos)
│   ├── exchange/        # CsvExchangeCodec, KmlExchangeCodec, GpxExchangeCodec, JsonExchangeCodec, DataExchangeManager
│   ├── local/           # GeoVaultDatabase (Room v7), PlaceEntity, VisitEntity, CategoryEntity, TagEntity, DAOs, PhotoStorage
│   ├── location/        # OfflineLocationProvider (Android LocationManager, freshness & accuracy checks)
│   ├── remote/          # OsmReverseGeocoder (manual HTTPS-only Nominatim), PlacesJsonSerializer, GpxParser
│   └── repository/      # PlacesRepository (CRUD, categories/sorting, tags, visits), SettingsRepository
├── di/                  # AppModule, DataStoreQualifiers
├── domain/
│   ├── map/             # Isolated ExternalMapAdapter (Google Maps, Amap CRS-aware, generic geo:)
│   ├── model/           # Place, Visit, Category, Tag, CoordinateSystem, PrivacyLevel, PlaceSource
│   └── util/            # DuplicateDetector (Haversine + name similarity), LocationLinkParser
├── security/            # BackupCrypto (AES-256-GCM + PBKDF2-HMAC-SHA256)
└── ui/
    ├── components/      # Dynamic CategoryPicker, PhotoPicker, PlaceListItem
    ├── navigation/      # GeoVaultRoute
    ├── screens/         # list (Home + GPS), add, edit, detail, taxonomy (Categories/Tags + sort), exchange, backup, settings, applock
    └── theme/           # Material 3 Theme (Light/Dark, EN/ZH, text scaling)
```

## 3. Target Database Schema Evolution (Planned for Phase 2)

Current Qarib Room DB is **v6** (`places`, `visits`). GeoVault will migrate forward (`MIGRATION_6_7`) without losing any existing rows:

- **`places`** (extended columns):
  - Existing: `id` (UUID PK), `name`, `category`, `latitude` (Double), `longitude` (Double), `address`, `note`, `country`, `visited`, `photoPath`, `createdAt`, `updatedAt`, `deleted`
  - New: `altitude` (Double?), `accuracyMeters` (Float?), `coordinateSystem` (String, default `"WGS-84"`), `originalLatitude` (Double?), `originalLongitude` (Double?), `city` (String, default `""`), `source` (String, default `"manual"`), `privacyLevel` (String, default `"normal"`), `capturedAt` (Long?)
  - Deprecated geofence columns (`notificationsMuted`, `geofenceRadiusMeters`, `snoozedUntil`, `snoozedUntilExit`) retained or cleanly migrated during table rebuild without data loss.
- **`categories`**: `id`, `key`, `name`, `iconName`, `isBuiltIn`, `sortOrder`, `createdAt`
- **`tags`**: `id`, `name`, `createdAt`
- **`place_tags`**: `placeId` (FK), `tagId` (FK), composite PK `(placeId, tagId)`
- **`visits`**: Preserved from v6 for optional visit logs and multi-photo attachments.
