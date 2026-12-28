# GroundTruth AI – Phase 7 India-Wide Expansion & Scalability Architecture

## 1. Multi-City Architecture & Configuration
- **Data Model (`City`, `Ward`, `Department`)**: Every civic record (`users`, `wards`, `departments`, `reports`, `incidents`, `evidence`, `incident_updates`, `ai_analyses`, `duplicate_suggestions`, `incident_reviews`, `notifications`, `audit_logs`, `community_feedback`, `privacy_requests`) carries `cityId`.
- **Pre-Seeded Indian Metros (`CityBootstrapRunner`)**:
  - `hyd-in` — Hyderabad, Telangana (`en`, `te`, `hi`, pilot active)
  - `blr-in` — Bengaluru, Karnataka (`en`, `kn`, `hi`)
  - `che-in` — Chennai, Tamil Nadu (`en`, `ta`)
  - `mum-in` — Mumbai, Maharashtra (`en`, `mr`, `hi`)
  - `del-in` — Delhi, Delhi NCR (`en`, `hi`)
  - `pun-in` — Pune, Maharashtra (`en`, `mr`, `hi`)
- **Dynamic Onboarding**: `PLATFORM_ADMIN` can onboard additional cities at runtime (`POST /api/v1/cities/onboard`) with custom `boundingBox`, `retentionDays`, `supportedLanguages`, wards (`boundaryGeoJson` for verified boundaries), and civic departments without code edits.

## 2. Backend City-Level Isolation
Enforced centrally on the backend in `CityAccessValidator`:
- `CITIZEN`, `REVIEWER`, and `CITY_ADMIN` accounts are restricted to their assigned `cityId` via JWT identity validation.
- Cross-city access attempts throw Spring Security `AccessDeniedException` (HTTP 403).
- `PLATFORM_ADMIN` accounts retain cross-city administrative scope for national onboarding and governance.

## 3. Multilingual Readiness (8 Indian Languages)
- Supported language codes: `en`, `te`, `hi`, `ta`, `kn`, `mr`, `bn`, `ml`.
- Frontend resource matrix (`frontend/src/i18n/translations.js`) + localized `Intl.DateTimeFormat` and `Intl.NumberFormat` utilities (`frontend/src/utils/formatters.js`).
- Backend `AuthService` language normalization, `NotificationService` localized submission titles in all 8 languages, and `ConfigurableVisionAiClient` regional prompt language configuration (`AI_DEFAULT_PROMPT_LANGUAGE`).

## 4. Database, Caching & Modular Monolith Scaling
- **Architecture**: Modular monolith separated cleanly into domain packages (`controller`, `service`, `repository`, `model`, `security`, `integration`, `config`).
- **PostgreSQL Indexes (`supabase_schema.sql`)**: `PostgreSQL bounding-box & Haversine` geospatial indexes on `Report.location`, `Incident.location`, and `Ward.center`; compound `(cityId, status, createdAt DESC)` indexes on `incidents` and `reports`; indexed `cityId` across collections.
- **Caching (`ScalabilityConfig`)**: `@EnableCaching` with `ConcurrentMapCacheManager` caching `cities`, `cityWards`, and `publicCityStats`, evicted cleanly on city/ward updates and feedback mutations.
- **India-Wide Map & Geocoding**: Configurable OSM-compatible tile URL (`VITE_MAP_TILE_URL`), GeoJSON verified `Ward.boundaryGeoJson` rendering, marker clustering, approximate public location rounding, and backend configurable geocoding (`GET /api/v1/maps/geocode`, returning HTTP 503 until `MAP_GEOCODING_PROVIDER` & `MAP_GEOCODING_URL` are configured).

## 5. AI Scalability & Controls
- **Async Execution**: `POST /api/v1/reports/{id}/analyze-async` dispatches to `aiTaskExecutor` (`ThreadPoolTaskExecutor`, 4 core / 16 max / 200 queue) returning `202 Accepted`.
- **Retries & Quotas**: Exponential retry backoff on transient errors (`app.ai.max-retries`), daily per-city quota (`AIUsagePolicyService`), and per-call cost + latency persistence (`AIAnalysis.estimatedCostUsd`, `latencyMs`) exposed via `GET /api/v1/admin/ai/analytics`.
- **Safety Invariant**: AI remains strictly advisory; it never marks incidents verified or automatically merges reports.

## 6. Public Transparency & Privacy Rights
- `GET /api/v1/public/cities/{cityId}/stats`: Anonymized city metrics, transparent status definitions, data retention window, and platform-independence disclaimer.
- `POST /api/v1/public/incidents/{id}/feedback` & `GET /api/v1/public/incidents/{id}/feedback`: Community resolution feedback without exposing citizen PII.
- `POST /api/v1/privacy/requests` & `GET /api/v1/privacy/requests/my`: Authenticated citizen `CORRECTION` and `DELETION` workflows backed by audit logging.

## 7. Phased India Expansion Roadmap
1. **Stage 1 (Current — Hyderabad Pilot)**: Verify evidence-fusion reviewer workflows, Telugu/English citizen onboarding, EXIF privacy pipeline, and Supabase PostgreSQL production monitoring in `hyd-in`.
2. **Stage 2 (Metro Rollout — BLR, CHE, MUM, DEL, PUN)**: Assign city-scoped `CITY_ADMIN` & `REVIEWER` teams, upload verified ward GeoJSON boundaries, configure city-specific departments, and configure compliant tile/geocoding providers per regional volume.
3. **Stage 3 (Tier-2 Expansion & Authorized Integrations)**: Onboard Tier-2/3 cities via `/cities/onboard`, integrate official municipal APIs only after formal MOU & credential authorization (`docs/AUTHORIZED_INTEGRATIONS.md`), and evaluate horizontal read replicas / PostgreSQL partitioning / read replicas on `cityId` when sustained collection volume justifies it.
