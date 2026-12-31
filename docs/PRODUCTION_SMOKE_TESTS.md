# GroundTruth AI — Production Smoke Tests

Execute these verification steps against Staging before promotion and immediately after Production deployment (`VITE_API_BASE_URL` + HTTPS frontend URL). Never run destructive tests using real citizen accounts or real PII in shared logs.

---

## 1. Automated & Build Verification (Pre-Deploy Gate)

Run from repository root:

```powershell
# Backend unit + integration tests (Spring Boot / Java 21)
cd backend
.\mvnw.cmd -o test
.\mvnw.cmd -o package -DskipTests

# Frontend unit/workflow tests + Vite production bundle
cd ..\frontend
npm test
npm run build
```

All suites must report **0 failures, 0 errors, and 0 skipped tests**.

---

## 2. Live API Health & Readiness Probes

Replace `$API` with the deployed production backend origin (e.g., `https://api.your-domain.in`):

| # | Check | Command / Action | Expected Result |
| :--- | :--- | :--- | :--- |
| 1 | Liveness probe | `GET $API/api/v1/health/live` | HTTP `200`, `{"status":"UP"}` |
| 2 | Readiness probe | `GET $API/api/v1/health/ready` | HTTP `200`, `ready: true`, `status: "READY"`, `databaseStatus: "CONNECTED"` |
| 3 | System health summary | `GET $API/api/v1/health` | HTTP `200`, `status: "UP"`, `application: "GroundTruth AI"`, `database.status: "CONNECTED"` |
| 4 | Platform metadata | `GET $API/api/v1/meta/config` | HTTP `200`, `defaultCity.cityId: "hyd-in"`, feature flags active |
| 5 | Integration status | `GET $API/api/v1/public/integrations/status` | HTTP `200`, `officialMunicipalIntegration: false` (truthful disclosure) |
| 6 | Unauthenticated protection | `GET $API/api/v1/admin/dashboard` (no token) | HTTP `401 Unauthorized` |

---

## 3. End-to-End Web Smoke Checklist (Desktop & Mobile Viewports)

Verify each scenario on **Desktop (>= 1280px)** and **Mobile Browser (390x844 responsive viewport)** with browser DevTools Console & Network tabs open (confirm zero uncaught errors and zero exposed secrets/API keys):

1. **Homepage & Public Trust Pages (`/`, `/onboarding`, `/transparency`)**
   - Hero, features, categories (`hyd-in`), EN/TE language selector, official-channel notice, and draft legal notices the hosting platform cleanly.
   - `GET /api/v1/public/cities/hyd-in/stats` populates real counts (or empty/zero state if no real reports exist yet).
2. **Citizen Registration & Login (`/register`, `/login`)**
   - Register a dedicated test citizen account, receive JWT, confirm automatic role is `CITIZEN`, verify `/citizen/dashboard` loads and `/admin/dashboard` redirects / forbids access.
3. **Report Submission & Image Upload (`/citizen/report`)**
   - Select category (e.g., `ROAD_DAMAGE`), enter description (>= 15 chars), upload test JPEG/PNG, test GPS prompt fallback & manual Leaflet marker placement in Hyderabad (`17.3850, 78.4867`), submit `POST /api/v1/reports`.
   - Confirm unique complaint reference ID is returned (`HYD-...`), EXIF metadata is stripped cleanly, and non-image / oversized files are rejected with clear validation errors.
4. **Live Map & Incident Details (`/nearby`, `/incidents/:id`)**
   - Leaflet map renders OSM-compatible tiles with visible attribution, category/status/priority filters, and clustering.
   - Public response omits reporter email, phone number, and private raw upload references.
   - Submit supporting evidence (`POST /api/v1/reports/{id}/evidence`) and verify timeline updates.
5. **AI Classification & Unavailable Fallback**
   - Trigger `POST /api/v1/reports/{id}/analyze`: if provider key is active, verify structured classification (`category`, `severity`, `confidence`, `uncertainties`); if key absent or provider times out, verify clean `UNAVAILABLE` UI state with retry button and **no fabricated analysis**.
6. **Reviewer Operations & Evidence Fusion (`/admin/incidents/:id`)**
   - Log in as Hyderabad `REVIEWER` (`cityId = "hyd-in"`): inspect duplicate suggestions (`GET /api/v1/incidents/{id}/duplicate-suggestions`), approve or reject suggestion, reverse test merge (`/merges/{mergeId}/reverse`) confirming original reports remain intact, manually verify (`/verify`), update status, and confirm `audit_logs` records every action.
7. **Admin Dashboard, Analytics & City Isolation (`/admin/dashboard`, `/admin/audit-logs`)**
   - Verify `CITY_ADMIN` (`hyd-in`) sees Hyderabad analytics, cannot access another city (e.g., `blr-in` returns `403`), and `CITIZEN` receives `403` on all `/api/v1/admin/*` endpoints.
8. **Error Monitoring, Security Headers & PWA Offline Check**
   - Verify `/system` displays sanitized runtime reliability snapshot without tokens or credentials.
   - Verify offline fallback / network banner renders gracefully when network is toggled offline in DevTools without caching private authenticated citizen data.
