# GroundTruth AI — Phase 15 Public Go-Live & Hyderabad Launch Report

**Product:** GroundTruth AI  
**Tagline:** *From Citizen Voices to Verified Ground Reality.*  
**Initial Target Launch City:** Hyderabad, Telangana, India (`hyd-in`)  
**Product Scope:** Web Application Only (React + Vite, Java 21 + Spring Boot, Managed PostgreSQL, Leaflet OSM-compatible mapping)  

---

## Launch Decision: `BLOCKED`

> **Classification:** **`BLOCKED`** — Application codebase builds cleanly and passes all automated unit, workflow, security, and controller integration tests executed in this workspace, **but live public launch is blocked until cloud production infrastructure secrets, Managed PostgreSQL connectivity, storage/map/AI providers, legal counsel sign-off, and post-deploy smoke tests against live production URLs are completed.**

---

## 1. Verified Pre-Launch Checks (Actually Executed)

| Area | Command / Check Executed | Measured Result |
| :--- | :--- | :--- |
| **Backend Automated Tests** | `.\mvnw.cmd -o test` | **PASS** — `41` tests run across JUnit/Spring Boot test suites (`0` failures, `0` errors, `0` skipped) including `SecurityAndControllerIntegrationTest` (`7`), `AiResponseParserAndClientTest` (`6`), `DuplicateDetectionAndFusionTest` (`4`), and `StorageAndSanitizationTest` (`2`). |
| **Backend Production JAR Build** | `.\mvnw.cmd -o package -DskipTests` | **PASS** — Built executable `backend/target/groundtruth-api-0.1.0-SNAPSHOT.jar`. |
| **Frontend Workflow & Trust UI Tests** | `npm test` (`vitest run`) | **PASS** — `1` test file (`src/test/GroundTruthWorkflows.test.jsx`), `11` tests passed (`0` failures, `0` skipped), covering landing CTAs, onboarding privacy/GPS fallback, consent enforcement on registration, report wizard location/description validation, AI unavailable retry UI, duplicate actions, 8 Indian regional languages, transparency/legal-draft/official-channel disclaimers, and citizen feedback/pilot ops views. |
| **Frontend Production Bundle** | `npm run build` (`vite build`) | **PASS** — `2178` modules transformed into code-split production assets in `frontend/dist/` (`index.html`, route chunks, vendor chunks `vendor-react`, `vendor-maps`, `vendor-charts`). |
| **Runtime Startup & API Probes (Default Profile)** | Packaged JAR on `--server.port=8089` | **PASS** — `GET /api/v1/health/live` -> `{"status":"UP"}`; `GET /api/v1/health` -> `{"status":"UP","application":"GroundTruth AI","version":"1.14.0","environment":"dev","defaultCity":"Hyderabad","database":{"configured":false,"status":"NOT_CONFIGURED"}}`; `GET /api/v1/meta/config` -> Hyderabad `hyd-in` active; `GET /api/v1/public/integrations/status` -> `authorized: false` disclaimer; `GET /api/v1/admin/dashboard` without token -> HTTP `401`. |
| **Production Fail-Fast Config Guard** | Packaged JAR with `--spring.profiles.active=prod` (no `DATABASE_URL`) | **PASS** — `ProductionConfigValidator` blocked insecure production startup cleanly (`IllegalStateException: Production startup blocked: valid DATABASE_URL is required.`). |

---

## 2. Unresolved Blockers Preventing Immediate `READY` Classification

1. **Live Managed PostgreSQL Production Cluster (`DATABASE_URL`) Not Provisioned Locally:**
   - Currently `database.status` reports `NOT_CONFIGURED` locally, so live round-trip persistence, geospatial `PostgreSQL bounding-box & Haversine` query timing under real Managed PostgreSQL traffic, and post-deploy index verification against production Managed PostgreSQL remain unexecuted.
2. **Production Secrets & External Providers Pending Deployment Configuration:**
   - `JWT_SECRET` (cryptographically strong production key), `CORS_ALLOWED_ORIGINS` (production Render Static Site origin), `IMAGE_STORAGE_PROVIDER=cloudinary` credentials, commercial/policy-compliant `VITE_MAP_TILE_URL`, and optional `AI_API_KEY` + compliant `GEOCODING_PROVIDER` are not yet set in cloud hosting environments.
3. **Qualified Legal Review Pending:**
   - Draft Privacy Policy and Draft Terms of Use sections rendered in `TransparencyPage.jsx` require qualified Indian legal counsel sign-off (DPDP Act readiness, retention wording, liability disclaimers) before formal public promotion.
4. **Live Hosted Staging & Production Smoke Validation Not Yet Executed:**
   - Browser-based E2E tests against live HTTPS Render frontend + backend URLs on desktop and real mobile browsers (`docs/PRODUCTION_SMOKE_TESTS.md`) have not been executed because live hosting environments are not yet provisioned.
5. **Verified Ward Dataset Import Pending Admin Configuration:**
   - Hyderabad (`hyd-in`) defaults are seeded (`[78.4867, 17.3850]`), while verified Hyderabad ward boundaries and approved city departments must be uploaded/configured by an authorized `PLATFORM_ADMIN` from verified sources prior to opening ward-scoped campaigns.

---

## 3. Verified Trust, Security & Operational Guardrails

- **No Fabricated Claims:** Public UI (`LandingPage.jsx`, `TransparencyPage.jsx`, `OnboardingPage.jsx`) and `GET /api/v1/public/integrations/status` explicitly state GroundTruth AI is an independent platform, not affiliated with GHMC, and does not automatically register official government/emergency complaints.
- **No Unapproved Legal Claims:** Both `TransparencyPage.jsx` and `LandingPage.jsx` footer state the Privacy Policy summary and Terms of Use remain pre-launch drafts awaiting formal legal counsel review.
- **Mandatory Human Authority Review:** AI triage returns `UNCERTAIN` on ambiguous inputs and never auto-verifies incidents or auto-merges citizen submissions. Original reports/photos are preserved and merges are reversible with `audit_logs` entries.
- **Privacy & City-Level Isolation:** Uploaded images strip EXIF metadata; public APIs exclude email/phone/private raw upload keys; `REVIEWER` and `CITY_ADMIN` endpoints enforce city-level scoping and reject cross-city requests (`403 Forbidden`).

---

## 4. Exact Path From `BLOCKED` to `READY`

1. Provision dedicated Production Managed PostgreSQL project + least-privilege credentials (`DATABASE_URL`) and verify `PostgreSQL bounding-box & Haversine` & city-scoped indexes (`docs/DEPLOYMENT.md`).
2. Configure Render backend (`SPRING_PROFILES_ACTIVE=prod`) and Render Static Site frontend (`VITE_API_BASE_URL`, policy-compliant `VITE_MAP_TILE_URL`) environment variables (`docs/HYDERABAD_LAUNCH_RUNBOOK.md`).
3. Obtain written legal counsel approval on Privacy Policy and Terms of Use, then remove draft labels in UI.
4. Seed initial authorized `PLATFORM_ADMIN` / Hyderabad `CITY_ADMIN` / `REVIEWER` accounts and import verified Hyderabad ward/department records.
5. Execute every check in `docs/PRODUCTION_SMOKE_TESTS.md` on Desktop + Mobile browsers against live Production URLs, then obtain human approval before publishing `docs/LAUNCH_ANNOUNCEMENT.md`.
