# GroundTruth AI

> **"From Citizen Voices to Verified Ground Reality."**

An AI-powered citizen civic issue reporting, Evidence Fusion, and civic intelligence web platform built for **Hyderabad, Telangana, India**, with configurable multi-city support across India (**Bengaluru**, **Chennai**, **Mumbai**, **Delhi**, **Pune**, and custom cities).

> **Independence Notice:** GroundTruth AI is an independent civic intelligence platform. Submitting a report logs citizen evidence for verification and community transparency and does not automatically register an official government or municipal complaint.

---

## Architecture & Tech Stack

- **Frontend (`frontend/`):** React 18, Vite, Tailwind CSS, React Router, Axios, Lucide React, Recharts, Leaflet + React Leaflet (`leaflet.markercluster`), PWA Service Worker & Offline Fallback.
- **Backend (`backend/`):** Java 21, Spring Boot 3.5, Spring Security + JWT (BCrypt password hashing, RBAC, city-scoped isolation, rate limiting), Spring Data JPA, Jakarta Bean Validation, Spring Actuator.
- **Database:**
  - **Production / Staging:** **Supabase PostgreSQL 17** (`jdbc:postgresql://...`) with Row Level Security (`RLS`) enabled on all 25 tables ([`supabase_schema.sql`](backend/src/main/resources/db/supabase_schema.sql)) and bounding-box + Haversine geospatial queries.
  - **Local Development:** Zero-config persistent file-backed **H2 (PostgreSQL compatibility mode)** at `backend/data/groundtruth_ai` when `DATABASE_URL` is unset.
- **Maps:** Leaflet + OpenStreetMap-compatible tile provider (configurable via `VITE_MAP_TILE_URL` — no Google Maps dependency).
- **Evidence Storage:** EXIF-stripping JPEG sanitizer with configurable Cloudinary (`cloudinary`) or local private disk (`placeholder`) storage.
- **AI Intelligence:** Configurable backend vision/text provider (`gemini`, `openai`, or `placeholder`), explainable Evidence Fusion duplicate detection (human approval required; reversible merges), and transparent priority scoring.

---


## Civic Impact Command Center

Authority users can open **/admin/impact** for an operational view that combines existing incident records with new decision-support summaries:

- **Rainfall-aware drainage watch:** Retrieves the next 24 hours of precipitation forecast from Open-Meteo for the selected supported city and places it alongside existing drainage hotspot clusters. It is a screening signal only, not a flood forecast or causal claim.
- **SLA escalation queue:** Calculates transparent pilot response windows from incident creation (Critical 6h, High 24h, Medium 72h, Low 168h), highlights overdue open incidents, and reports the within-target rate. These defaults are not statutory service commitments and must be configured to local authority policy before operational use.
- **Ward Civic Health Index:** Calculates a 0–100 operational score from unresolved share, critical-priority share and overdue share. It is a decision-support indicator, not an official ward rating.
- **Community evidence network:** Surfaces incidents with multiple linked citizen reports and counts additional reports as corroboration signals. This is not proof of independent identity or truth.
- **Ground-reality verification:** Reuses incident-level verification and citizen resolution feedback, with before/after evidence available for human review. Uploaded photographs are not automatically treated as proof of repair.

Existing **/admin/intelligence** and **/admin/hotspots** continue to provide predictive baselines, model evaluation, explainable priority scoring, emerging-pattern signals, and privacy-safe geographic aggregation. Predictions are withheld when the historical sample is insufficient.

### External data and privacy notes
- Open-Meteo forecast access is keyless for this pilot feature and requires an internet connection. If unavailable, the command center displays a weather-unavailable state without blocking incident operations.
- Weather and incident clusters are contextual signals, not an official emergency alert. Human review is required.
- SLA targets are pilot defaults. Do not present them as government-approved service-level commitments.
- Ward scores use aggregate incident metrics; public hotspot endpoints continue to suppress singleton cells and use approximate spatial bins.

## Local Development Quick Start (Zero-Config)

### Prerequisites
- **Java 21+** (`java -version`)
- **Node.js 22.22.2+** (`node -v`)
- Maven Wrapper is included (`backend/mvnw.cmd` / `backend/mvnw`)

### 1. Run Backend (`http://127.0.0.1:8082/api/v1`)
```powershell
cd backend
.\mvnw.cmd spring-boot:run -Dspring-boot.run.arguments="--server.port=8082 --app.cors.allowed-origins=http://localhost:5174,http://127.0.0.1:5174"
```
> By default in `dev`, Spring Boot automatically creates and uses a persistent PostgreSQL-mode database at `backend/data/groundtruth_ai` and seeds 6 Indian cities (`hyd-in`, `blr-in`, `che-in`, `mum-in`, `del-in`, `pun-in`). To connect directly to Supabase PostgreSQL locally, set `DATABASE_URL`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD` in `.env` (never committed to Git).

### 2. Run Frontend (`http://127.0.0.1:5174/`)
```powershell
cd frontend
npm ci
$env:VITE_API_BASE_URL = "http://127.0.0.1:8082/api/v1"
npm run dev -- --port 5174 --host 127.0.0.1
```

### 3. Verify Tests & Production Builds
```powershell
# Backend tests (54 tests) & JAR package
cd backend
.\mvnw.cmd test
.\mvnw.cmd package

# Frontend tests (15 tests) & production bundle
cd frontend
npm test
npm run build
```

---

## Production Deployment Guide (Supabase + Vercel)

### Step 1: Supabase PostgreSQL
1. Create a Supabase project.
2. Run [`backend/src/main/resources/db/supabase_schema.sql`](backend/src/main/resources/db/supabase_schema.sql) in the Supabase SQL Editor.
3. Copy the database connection values from **Connect**. Configure `DATABASE_URL`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD` in the backend runtime environment. Keep credentials private and never add them to frontend variables or Git.

### Step 2: Backend API
Deploy the Spring Boot backend using your chosen Java 21-compatible hosting environment. Configure:
- `APP_ENV=prod` and `SPRING_PROFILES_ACTIVE=prod`
- `DATABASE_URL`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD` for Supabase PostgreSQL
- `JWT_SECRET` with a strong random value of at least 32 characters
- `CORS_ALLOWED_ORIGINS` with your exact Vercel production domain
- Optional AI: `AI_PROVIDER=gemini` (or `openai`) and `AI_API_KEY`
- Optional persistent evidence storage: `IMAGE_STORAGE_PROVIDER=cloudinary` and the required Cloudinary credentials

Verify the backend health endpoint returns `status: UP` and a connected database before pointing the frontend to it.

### Step 3: Vercel frontend
1. Import `https://github.com/Nithish016/groundtruthai` into Vercel.
2. Set **Root Directory** to `frontend`.
3. Add these environment variables in **Project Settings → Environment Variables**:

| Variable | Value |
| --- | --- |
| `VITE_API_BASE_URL` | `https://YOUR-BACKEND-API-URL/api/v1` |
| `VITE_MAP_TILE_URL` | `https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png` |
| `VITE_MAP_ATTRIBUTION` | `&copy; OpenStreetMap contributors` |
| `VITE_DEFAULT_CITY_LAT` | `17.3850` |
| `VITE_DEFAULT_CITY_LNG` | `78.4867` |
| `VITE_DEFAULT_CITY_ZOOM` | `12` |

4. Redeploy after changing environment variables. The map can use OpenStreetMap tiles without a map API key. Follow the tile provider's usage policy and use a suitable provider for production-scale traffic.

## Post-Deploy Verification Checklist
1. Open `https://<your-app>.vercel.app/system` → confirm `GET /api/v1/health` shows `status: UP` and `database.status: CONNECTED`.
2. Open `/nearby` → confirm Leaflet map tiles load with OpenStreetMap attribution and Hyderabad city filters work.
3. Open `/register` → register a citizen account, verify redirect to `/citizen/dashboard`, and confirm `/login` signs in cleanly.
4. Open `/citizen/report` → upload an image, select map pin / GPS, submit report, and confirm it appears in **My Reports**, **Nearby Incidents**, and **Public Transparency**.

---

## Documentation
Operational, security, DPDP readiness, backup, release, and evaluation docs are available in [`docs/`](docs/):
- [`docs/DEPLOYMENT.md`](docs/DEPLOYMENT.md)
- [`docs/ENVIRONMENT_SETUP.md`](docs/ENVIRONMENT_SETUP.md)
- [`docs/SECURITY_AUDIT.md`](docs/SECURITY_AUDIT.md)
- [`docs/BACKUP_AND_RECOVERY.md`](docs/BACKUP_AND_RECOVERY.md)
- [`docs/RELEASE_CHECKLIST.md`](docs/RELEASE_CHECKLIST.md)
