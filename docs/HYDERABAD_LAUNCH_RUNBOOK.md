# GroundTruth AI — Hyderabad Launch Runbook

**Product:** GroundTruth AI (*"From Citizen Voices to Verified Ground Reality."*)  
**Scope:** Production Web Application Only (React + Vite frontend, Java 21 + Spring Boot backend, Supabase PostgreSQL, Leaflet + OSM-compatible tile provider)  
**Primary Launch City:** Hyderabad, Telangana, India (`cityId = "hyd-in"`)

---

## 1. Hyderabad Launch Configuration (`hyd-in`)

Multi-city configuration is seeded non-destructively at startup by `CityBootstrapRunner` (`backend/src/main/java/com/groundtruth/config/CityBootstrapRunner.java`) only when `DATABASE_URL` is provided and `cities` does not already contain each `cityId`:

- **City ID:** `hyd-in`
- **Name / State / Country:** Hyderabad / Telangana / India
- **Incident Code Prefix:** `HYD` (`app.city.default-prefix`)
- **Center (GeoJSON `[lng, lat]`):** `[78.4867, 17.3850]` (`app.city.default-lat=17.3850`, `app.city.default-lng=78.4867`)
- **Bounding Box (`[minLng, minLat, maxLng, maxLat]`):** `[78.20, 17.20, 78.70, 17.60]`
- **Supported Languages (`hyd-in`):** `en`, `te`, `hi` (UI architecture also supports `ta`, `kn`, `mr`, `bn`, `ml` across future Indian cities)
- **Pilot Flag:** `pilotActive = true`, `active = true`, `retentionDays = 365`
- **Pre-registered Inactive Expansion Profiles:** `blr-in` (Bengaluru), `che-in` (Chennai), `mum-in` (Mumbai), `del-in` (Delhi), `pun-in` (Pune) — inactive until explicitly enabled.

> **Important Guardrail:** Ward polygons/identifiers and municipal departments are **not** fabricated. Administrators configure verified ward records and participating departments in Admin -> City / Pilot Ops (`POST /api/v1/admin/cities` or ward endpoints) from authoritative datasets prior to opening public ward-scoped campaigns. No GHMC or municipal integration is claimed or enabled without written authorization.

---

## 2. Required Production Environment Variables

Configure secrets strictly in Render Environment Variables (frontend public keys only on `groundtruth-ai-web`; backend secrets on `groundtruth-ai-api`). Never commit `.env` files.

### Backend (`SPRING_PROFILES_ACTIVE=prod`)
| Variable | Purpose | Production Requirement |
| :--- | :--- | :--- |
| `DATABASE_URL` | Supabase PostgreSQL SRV string | Dedicated least-privilege production user + IP allowlist; TLS required |
| `JWT_SECRET` | HS256/HS512 signing key | >= 256-bit cryptographically random secret (never dev fallback) |
| `CORS_ALLOWED_ORIGINS` | Explicit frontend origin(s) | Exact production Render Static Site HTTPS origin(s), e.g. `https://groundtruth-ai-web.onrender.com` |
| `APP_ENV` | Environment identifier | `prod` |
| `APP_VERSION` | Release identifier | e.g. `1.15.0` |
| `APP_MAINTENANCE_MODE` | Traffic drain switch | `false` during live launch; `true` triggers `503` on `/api/v1/health/ready` |
| `RATE_LIMIT_TRUST_FORWARDED_FOR` | Real client IP handling | `true` behind trusted reverse proxy/load balancer |
| `IMAGE_STORAGE_PROVIDER` | Media backend | `cloudinary` (with `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `IMAGE_STORAGE_SECRET`) |
| `AI_PROVIDER` | Vision/text classifier | `gemini` or `openai` (optional; degrades cleanly to unavailable without breaking reporting) |
| `AI_API_KEY` | Provider key | Server-side only; daily budget capped via `AI_DAILY_LIMIT_PER_CITY` |
| `GEOCODING_PROVIDER` | Compliant location search | Configured compliant provider (do not point unrestricted high-traffic prod to public OSM Nominatim) |

### Frontend (Render Static Site — Public Variables Only)
| Variable | Purpose | Requirement |
| :--- | :--- | :--- |
| `VITE_API_BASE_URL` | Backend REST base | HTTPS production URL ending in `/api/v1` |
| `VITE_MAP_TILE_URL` | OSM-compatible tiles | Commercial/policy-compliant provider URL (avoid unrestricted public OSM tiles in production) |
| `VITE_MAP_ATTRIBUTION` | Attribution bar | Exact attribution matching chosen tile provider |

---

## 3. Pre-Launch Steps & Administrator Provisioning

1. **Verify Legal Sign-Off:** Obtain qualified legal counsel approval for the draft Privacy Policy and Terms of Use displayed on `/transparency` (Indian DPDP Act readiness, retention schedule, citizen consent wording). Remove the pre-launch draft notice only after approval.
2. **Verify Supabase PostgreSQL & Indexes:** Run index and RLS verification (`backend/src/main/resources/db/supabase_schema.sql`; verify bounding-box coordinates and city-scoped compound indexes per `docs/DEPLOYMENT.md`).
3. **Provision Initial Hyderabad Admin & Reviewers:**
   - Register designated operator accounts via `/register` (always defaults to `CITIZEN`).
   - Promote initial `PLATFORM_ADMIN` / `CITY_ADMIN` (`hyd-in`) / `REVIEWER` (`hyd-in`) strictly via controlled Supabase PostgreSQL admin update or existing `PLATFORM_ADMIN` via `Admin -> Users & Departments` (`/api/v1/admin/users/{id}/role`). Never ship default passwords.
4. **Configure Pilot Scope (Admin -> Pilot Ops `/admin/pilot`):**
   - Upload/register verified ward boundaries and ward IDs.
   - Set pilot start/end dates and reviewer assignments.
   - Confirm `app.maintenance-mode=false`.
5. **Verify Live Readiness:**
   - `GET /api/v1/health/live` -> HTTP `200` `{"status":"UP"}`
   - `GET /api/v1/health/ready` -> HTTP `200` `{"ready":true,"status":"READY","databaseStatus":"CONNECTED"}`

---

## 4. City-Scoped Isolation Verification

- Every citizen report, incident, evidence record, notification, audit entry, and analytics query enforces `cityId`.
- `REVIEWER` and `CITY_ADMIN` tokens scoped to `hyd-in` are rejected (`403 Forbidden`) when querying or mutating records in another `cityId`. Only `PLATFORM_ADMIN` may query cross-city administrative views.
- Public endpoints (`GET /api/v1/incidents`, `/map`, `/nearby`, `/api/v1/public/*`) strip personal citizen identifiers, phone numbers, email addresses, raw private uploads, and apply location approximation where flagged.

---

## 5. Emergency Drain & Rollback Procedure

1. Set `APP_MAINTENANCE_MODE=true` on the backend host to immediately return `503 NOT_READY` on `/api/v1/health/ready` while stopping new load-balancer traffic cleanly.
2. If disabling only a subsystem without downtime, toggle feature flags via environment variables:
   - `FEATURE_AI_ANALYSIS_ENABLED=false`
   - `FEATURE_PREDICTIVE_ANALYTICS_ENABLED=false`
   - `FEATURE_PUBLIC_DISCUSSIONS_ENABLED=false`
   - `FEATURE_PARTNER_APPLICATIONS_ENABLED=false`
3. For full release rollback, follow `docs/RELEASE_CHECKLIST.md` and `docs/BACKUP_AND_RECOVERY.md` (never run destructive database migrations automatically on deploy).
