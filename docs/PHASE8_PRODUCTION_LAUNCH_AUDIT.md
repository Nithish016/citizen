# GroundTruth AI – Phase 8 Production Audit & Launch Readiness Report

**Audit Date:** 2026-12-27  
**Target Scope:** Hyderabad Controlled Pilot & India-Wide Multi-City Platform  
**Launch Classification (Current Workspace State):** **NOT READY FOR LAUNCH** (for unrestricted public traffic)  
**Target Classification After Env Provisioning & Staging E2E:** **READY FOR CONTROLLED PILOT**

---

## 1. Overall Project Health
The core modular monolith (`backend/`: Spring Boot 3.5 / Java 21 / PostgreSQL) and client application (`frontend/`: React 18 / Vite 7 / Leaflet / Tailwind CSS) compile, package, pass all automated unit/integration/UI suites, and boot cleanly into an executable JAR. During Phase 8, 7 real security, correctness, performance, and multi-city bugs were identified and fixed with regression tests added.

Remaining blockers to **public launch** are operational, legal, and infrastructure-provisioning gaps rather than broken application architecture: live cloud credentials (`DATABASE_URL`, `AI_API_KEY`, Cloudinary storage, commercial map tile key) are not yet provisioned in this environment, account deletion is logged as an `OPEN` manual ticket rather than an automated workflow, and DPDP Act, 2023 legal review has not been performed.

---

## 2. Prioritized Findings & Fixes Executed in Phase 8

### Critical / High-Severity Findings (All Fixed & Verified)
1. **Cross-City Audit Log Leakage in AI Analytics (`AuthorityReviewService.getAiAnalytics`)** — *HIGH (Fixed)*
   - **Problem:** `getAiAnalytics(cityId)` queried `auditLogRepository.findAll()`, allowing a city-scoped `CITY_ADMIN` or `REVIEWER` to see `recentAuditLogs` from other Indian cities.
   - **Fix:** Scoped query to `auditLogRepository.findByCityIdOrderByCreatedAtDesc(cityId)` whenever `cityId` is present (`backend/src/main/java/com/groundtruth/service/AuthorityReviewService.java`).
   - **Verification:** `Phase7ExpansionAndLoadTest.aiAnalyticsScopesRecentAuditLogsToRequestedCity` passed (`verify(auditRepo, never()).findAll()`).

2. **Cross-City Exact Coordinate Exposure on Public/City Incident Queries (`IncidentController`)** — *HIGH (Fixed)*
   - **Problem:** Authenticated `REVIEWER` or `CITY_ADMIN` callers querying `/api/v1/incidents`, `/api/v1/incidents/map`, or `/api/v1/incidents/nearby` with another city's `cityId` received exact coordinates (`approximateLocation = false`) without a matching city ownership check.
   - **Fix:** Added `canSeeExactCityDetails` & `resolvePublicOrScopedCity` in `IncidentController` so non-`PLATFORM_ADMIN` authority callers receive rounded coordinates (`approximateLocation = true`) when querying outside their assigned `cityId`.
   - **Verification:** `SecurityAndControllerIntegrationTest.preventsCrossCityExactCoordinateLeakAndSpoofedRateLimitBypass` passed.

3. **Stored XSS in Leaflet Map Popups (`IncidentMap.jsx`)** — *HIGH (Fixed)*
   - **Problem:** `marker.bindPopup(...)` interpolated `incidentCode`, `title`, `status`, and `priority` into a raw HTML template string.
   - **Fix:** Replaced HTML string interpolation with `document.createElement` + `textContent` DOM construction in `frontend/src/components/IncidentMap.jsx`.

4. **Rate Limiting `X-Forwarded-For` Spoofing Bypass, Missing Feedback Limit & Bucket Growth (`RateLimitingFilter.java`)** — *HIGH (Fixed)*
   - **Problem:** Unconditionally reading client-supplied `X-Forwarded-For` allowed trivial IP-rotation bypass of auth/report limits; `POST /api/v1/public/incidents/*/feedback` lacked rate limiting; `requestBuckets` never evicted stale entries.
   - **Fix:** Added `app.rate-limit.trust-forwarded-headers` (default `false`), added 15 req/min limit on public feedback `POST`, and added stale-bucket eviction (`RateLimitingFilter.java`, `AppProperties.java`, `application.properties`).
   - **Verification:** `SecurityAndControllerIntegrationTest` verified HTTP `429` despite rotating `X-Forwarded-For` headers.

5. **Spring MVC 4xx Errors Masked as HTTP 500 (`GlobalExceptionHandler.java`)** — *HIGH (Fixed)*
   - **Problem:** Missing handlers for `HttpMediaTypeNotSupportedException`, `HttpRequestMethodNotSupportedException`, `MissingServletRequestParameterException`, `MissingServletRequestPartException`, `HttpMessageNotReadableException`, and `MethodArgumentTypeMismatchException` caused malformed client requests to hit the catch-all handler and return HTTP `500`.
   - **Fix:** Mapped those exceptions cleanly to HTTP `415`, `405`, and `400`.

### Medium-Severity Findings (Fixed)
6. **N+1 Query & Full-Collection `.findAll()` Scans (`IncidentService`, `AdminAiController`)** — *MEDIUM (Fixed)*
   - **Problem:** `IncidentService.listIncidents` ran `.findAll()` + per-incident `aiAnalysisRepository` queries; `AdminAiController.dashboard`, `generalAnalytics`, and `listUsers` ran `.findAll()` across all cities.
   - **Fix:** Added `UserRepository.findByCityId`, `ReportRepository.countByCityId`, pre-fetched AI incident IDs once, and used `findByCityIdOrderByCreatedAtDesc` in `IncidentService` and `AdminAiController`.

7. **Frontend Multi-City Selection Desync (`ReportIssuePage.jsx`, `NearbyIncidentsPage.jsx`, `incidentService.js`)** — *MEDIUM (Fixed)*
   - **Problem:** Switching the active city in the Navbar did not update `cityId` in report submission or recenter/scope `NearbyIncidentsPage`.
   - **Fix:** Synced `groundtruth_city_id` and `groundtruth:city-changed` events across `ReportIssuePage.jsx` and `NearbyIncidentsPage.jsx`.

### Remaining Medium / Operational / Legal Gaps (Open)
- `AuthorityReviewService.assignReviewer`, `Department`, and `AIAnalysisService` remain unverified against a live remote Supabase PostgreSQL instance locally because `DATABASE_URL` is unset.
- `PrivacyRequest` (`DELETION` / `CORRECTION`) logs an `OPEN` intake record rather than automated self-service account erasure.
- `frontend/.env` defaults `VITE_MAP_TILE_URL` to public OSM tiles for local dev; production deployment on Render Static Site must supply a compliant tile provider URL (e.g., MapTiler).
- Rate limiting uses in-memory per-instance `ConcurrentHashMap` buckets (effective for single-instance Render starter; requires Redis-backed distributed limits before multi-instance horizontal scaling).

---

## 3. Automated Test & Build Results (Observed)

| Check | Command | Result | Details |
| :--- | :--- | :--- | :--- |
| Backend Tests | `.\mvnw.cmd -o test` | **PASS (30/30)** | 0 failures, 0 errors, 0 skipped across 8 test classes (`AiResponseParserAndClientTest` 6, `DuplicateDetectionAndFusionTest` 4, `GroundTruthApplicationTests` 2, `Phase7ExpansionAndLoadTest` 6, `ProductionConfigValidatorTest` 2, `PublicMapAndPilotOpsTest` 3, `SecurityAndControllerIntegrationTest` 5, `StorageAndSanitizationTest` 2) |
| Backend Package | `.\mvnw.cmd -o package -DskipTests` | **PASS** | Built `backend/target/groundtruth-api-0.1.0-SNAPSHOT.jar` |
| Live JAR Startup | `java -jar ... --server.port=8089` | **PASS** | `GET /api/v1/health` -> `status: UP`; `GET /api/v1/public/integrations/status` -> `authorized: false` |
| Frontend Tests | `npm test` (Vitest) | **PASS (7/7)** | 1 test file, 7 passed, 0 failed |
| Frontend Build | `npm run build` (Vite) | **PASS** | 2,167 modules bundled cleanly into `frontend/dist/` in 24.15s |
| Secret Leak Check | `Select-String` on `frontend/dist/*.js` | **PASS (0 matches)** | Zero backend env secret keys in client JS bundle |

### Performance & Load Findings
- **In-Process Concurrent Multi-City Load Benchmark** (`Phase7ExpansionAndLoadTest`, 8 threads × 2,400 operations across 6 Indian cities with mocked repositories): `elapsedMs=122`, `throughput=19672.1 ops/sec`, `p50=0.260ms`, `p95=0.965ms`, `heapDeltaMb=18.19`.
- **Frontend Bundle Sizes**: Largest lazy-loaded chunk `DataChart` = `424.68 kB` (`114.73 kB` gzip); main entry `index` = `295.57 kB` (`99.73 kB` gzip); Leaflet map chunk = `40.36 kB` (`11.52 kB` gzip) + TileLayer chunk = `153.05 kB` (`44.56 kB` gzip).
- **Important Scope Limitation:** Live Supabase PostgreSQL query p95 latencies and live Cloudinary/Gemini network latencies are not yet measured locally because cloud credentials are unset.

---

## 4. Privacy & Legal Readiness (DPDP Act, 2023)
Implemented safeguards:
- BCrypt (strength 12) password hashing, EXIF metadata removal before image persistence, public coordinate rounding (`~100m`), stripped citizen PII on public incident & feedback responses, and authenticated `CORRECTION` / `DELETION` intake (`PrivacyRequest`).

Items requiring **qualified Indian legal counsel review** before public launch:
- Formal **Privacy Policy** and **Terms of Use** compliant with the Digital Personal Data Protection (DPDP) Act, 2023 and applicable rules (purpose limitation, Data Fiduciary notice, Grievance Officer contact details, verifiable parental consent handling where applicable, retention schedules).
- Binding SLA/automation to fulfill Data Principal erasure (`DELETION`) and correction (`CORRECTION`) requests within statutory timelines rather than manual `OPEN` queue tickets.

---

## 5. Deployment Status & Blockers to Launch

| Component | Status | Blocker / Required Action |
| :--- | :--- | :--- |
| Render Backend (`render.yaml`, `Dockerfile`, `ProductionConfigValidator`) | Config & JAR ready; **not deployed live** | Provision `DATABASE_URL`, 256-bit `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`, `AI_API_KEY`, Cloudinary vars, and `RATE_LIMIT_TRUST_FORWARDED_FOR=true` (behind Render proxy) |
| Render Static Frontend (`render.yaml`, `dist/`) | Build & SPA rewrites ready; **not deployed live** | Set `VITE_API_BASE_URL` and commercial `VITE_MAP_TILE_URL` (non-public OSM provider) |
| Supabase PostgreSQL & Backups | Index definitions coded (`supabase_schema.sql`); **not provisioned** | Provision Supabase PostgreSQL project, restricted DB user, IP allowlist, automated snapshots, and test restore drill |
| Monitoring & Rollback | `/actuator/health` & `/api/v1/health` live; **external APM/alerts unset** | Configure uptime monitoring, error alerts, and verified Render rollback tags |

---

## 6. Recommended Next Steps
1. Provision Supabase PostgreSQL, Cloudinary, Gemini/OpenAI API key, and MapTiler (or compatible OSM provider) keys into Render staging environments (`prod` profile active).
2. Execute end-to-end smoke tests against live staging URLs (citizen signup, photo EXIF verification, real AI analysis, Evidence Fusion merge/reverse, `CITY_ADMIN` Hyderabad/Bengaluru isolation).
3. Complete DPDP Act legal review with counsel, add Data Fiduciary contact notice + automated account erasure handler, then transition to **READY FOR CONTROLLED PILOT** (Hyderabad invite pilot) before opening public national registration.
