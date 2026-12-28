# GroundTruth AI — Final System Audit (Phase 20)

**Product:** GroundTruth AI — *"From Citizen Voices to Verified Ground Reality."*  
**Target:** Web Application Only (React + Vite + Tailwind CSS, Java 21 + Spring Boot, Supabase PostgreSQL, Leaflet + OSM-compatible tiles).

---

## 1. Architecture & Codebase Inventory

- **Frontend (`frontend/src/`):** 33 routed pages (`App.jsx` with `React.lazy` code splitting), modular Axios service wrappers (`api.js`, `reportService.js`, `incidentService.js`, `adminService.js`, `pilotService.js`, `intelligenceService.js`, `growthService.js`, `publicService.js`), EN/TE + 6 Indian regional language translation dictionaries (`translations.js`), Leaflet clustering/heatmap components (`IncidentMap.jsx`), and PWA/SEO manifest + offline shell (`frontend/public/`).
- **Backend (`backend/src/main/java/com/groundtruth/`):** 16 REST controllers versioned cleanly under `/api/v1/*`, Spring Security filter chain (`RateLimitingFilter`, `JwtAuthenticationFilter`), modular monolith service layer (`AuthService`, `ReportService`, `IncidentService`, `AIAnalysisService`, `DuplicateDetectionService`, `EvidenceFusionService`, `PriorityScoringService`, `AuthorityReviewService`, `PilotOperationsService`, `PilotEvaluationService`, `CivicIntelligenceService`, `PredictiveDecisionSupportService`, `MultiCityExpansionService`, `StorageService`, `MonitoringService`, `AuditLogService`), and 25 Spring Data JPA (PostgreSQL) repositories.
- **Database (`supabase_schema.sql`):** Automated `PostgreSQL bounding-box & Haversine` GeoJSON `[longitude, latitude]`, unique code, and `cityId`-scoped index definitions applied when `DATABASE_URL` is present (`auto-index-creation=false` in properties).

---

## 2. Audit Findings & Cleanup Applied in Phase 20

| Finding | Severity | Action Taken |
| :--- | :--- | :--- |
| Unused leftover Phase 1 page `DashboardShellPage.jsx` (`0` imports) | Low (Dead Code) | Deleted `frontend/src/pages/DashboardShellPage.jsx` cleanly. |
| Default release version fallback stale (`1.14.0` in properties) | Low | Updated `app.release-version` fallback to `1.20.0` in `application.properties` and `application-prod.properties`. |
| CI workflow lacked frontend vulnerability check | Medium | Added `npm audit --omit=dev --audit-level=high` step to `.github/workflows/ci.yml`. |
| Route integrity across all `Link` / `NavLink` / `Navigate` usages | Verified Clean | Inspected all `to="/..."` links against `App.jsx`; `0` dead routes or broken paths found. |
| Mobile/native platform code check | Verified Clean | Zero Android, iOS, or Flutter directories exist in repository. |
| Frontend secret leakage check (`frontend/.env`, `env.js`, Vite build) | Verified Clean | `VITE_*` variables contain only public API base, map tile template, and Hyderabad center defaults. |

---

## 3. Remaining Technical Debt & Cloud Dependencies

1. **Public OSM Tile Usage in `.env.example` / `.env`:** Local `.env` points to `tile.openstreetmap.org` for dev; production `VITE_MAP_TILE_URL` MUST use a policy-compliant commercial/dedicated tile provider prior to public launch.
2. **In-Memory Analytics Filtering & Rate-Limit State:** At multi-city scale (>100k incidents), migrate in-memory analytics filters (`PilotEvaluationService`, `CivicIntelligenceService`) to native PostgreSQL SQL queries and migrate `RateLimitingFilter` / `AuthService.loginTrackers` to shared Redis.
3. **ESLint Script Absence:** `frontend/package.json` ships `dev`, `build`, `preview`, `test` without an `eslint` target; adding ESLint in CI is recommended post-pilot.
