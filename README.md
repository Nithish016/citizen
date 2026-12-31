# GroundTruth AI

> **"From Citizen Voices to Verified Ground Reality."**

An AI-powered citizen civic issue reporting, Evidence Fusion, and civic intelligence web platform built for **Hyderabad, Telangana, India**, with configurable multi-city support across India (**Bengaluru**, **Chennai**, **Mumbai**, **Delhi**, **Pune**, and custom cities).

> **Independence Notice:** GroundTruth AI is an independent civic intelligence platform. Submitting a report logs citizen evidence for verification and community transparency and does not automatically register an official government or municipal complaint.

---

## Architecture & Tech Stack

- **Frontend (`frontend/`):** React 18, Vite, Tailwind CSS, React Router, Axios, Lucide React, Recharts, Leaflet + React Leaflet (`leaflet.markercluster`), PWA Service Worker & Offline Fallback.
- **Backend (`backend/`):** Java 21, Spring Boot 3.5, Spring Security + JWT (BCrypt password hashing, RBAC, city-scoped isolation, rate limiting), Spring Data JPA, Jakarta Bean Validation, Spring Actuator.
- **Database:**
  - **Production / Staging:** **Managed PostgreSQL** (`Aiven PostgreSQL`, `jdbc:postgresql://...`) initialized automatically via Hibernate (`JPA_DDL_AUTO=update`) or [`postgres_schema.sql`](backend/src/main/resources/db/postgres_schema.sql) with bounding-box + Haversine geospatial queries.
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
> By default in `dev`, Spring Boot automatically creates and uses a persistent PostgreSQL-mode database at `backend/data/groundtruth_ai` and seeds 6 Indian cities (`hyd-in`, `blr-in`, `che-in`, `mum-in`, `del-in`, `pun-in`). To connect directly to managed PostgreSQL locally, set `DATABASE_URL`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD` in `.env` (never committed to Git).

### 2. Run Frontend (`http://127.0.0.1:5174/`)
```powershell
cd frontend
npm ci
$env:VITE_API_BASE_URL = "http://127.0.0.1:8082/api/v1"
npm run dev -- --port 5174 --host 127.0.0.1
```

### 3. Verify Tests & Production Builds
```powershell
# Backend tests (55 tests) & JAR package
cd backend
.\mvnw.cmd test
.\mvnw.cmd package

# Frontend tests (15 tests) & production bundle
cd frontend
npm test
npm run build
```

---

## Production Deployment Guide (Managed PostgreSQL + Docker + Static Frontend)

GroundTruth AI runs as two independent services backed by **Managed PostgreSQL (Aiven PostgreSQL)**:
- **Backend API:** Java 21 + Spring Boot Docker container ([`backend/Dockerfile`](backend/Dockerfile), listens on `0.0.0.0` and dynamic `PORT`, health check `/api/v1/health/ready`)
- **Frontend Web App:** React + Vite static bundle (`frontend/`, build command `npm ci && npm run build`, publish directory `dist`, SPA rewrite `/* -> /index.html`)

### Step 1: Managed PostgreSQL Database (Aiven)
1. Provision a PostgreSQL 18 service (for example `groundtruth-pg` in `do-sgp` Singapore via [Aiven Console](https://console.aiven.io)).
2. Spring Boot automatically initializes all 25 tables on first startup when `JPA_DDL_AUTO=update` is set (and [`backend/src/main/resources/db/postgres_schema.sql`](backend/src/main/resources/db/postgres_schema.sql) provides the portable PostgreSQL DDL).
3. Copy your PostgreSQL connection details from Aiven **Overview / Connection information**:
   - `DATABASE_URL`: `jdbc:postgresql://<aiven-host>:<port>/<database>?sslmode=require`
   - `DATABASE_USERNAME`: `<aiven-user>` *(e.g., `avnadmin`)*
   - `DATABASE_PASSWORD`: `<your-postgres-password>`

### Step 2: Deploy Backend API (Docker)
Deploy [`backend/Dockerfile`](backend/Dockerfile) with Docker context `./backend` and configure these environment variables:
| Variable | Value |
| --- | --- |
| `APP_ENV` | `prod` |
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `DATABASE_URL` | `jdbc:postgresql://<aiven-host>:<port>/<database>?sslmode=require` |
| `DATABASE_USERNAME` | `<aiven-user>` |
| `DATABASE_PASSWORD` | `<your-postgres-password>` |
| `JPA_DDL_AUTO` | `update` |
| `JWT_SECRET` | Strong random secret (`>= 32` characters) |
| `CORS_ALLOWED_ORIGINS` | Your deployed frontend HTTPS origin (no trailing slash; comma-separated for multiple domains) |
| `RATE_LIMIT_TRUST_FORWARDED_FOR` | `true` |
| `GEOCODING_PROVIDER` | `nominatim` |
| `GEOCODING_URL` | `https://nominatim.openstreetmap.org/search` |

Optional integrations (safe defaults `placeholder` are already set so reporting & auth work out of the box):
- **AI Classification:** `AI_PROVIDER=gemini` (or `openai`), `AI_API_KEY=<key>`, `AI_MODEL=gemini-2.5-flash`
- **Persistent Cloud Evidence Storage:** `IMAGE_STORAGE_PROVIDER=cloudinary`, `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `IMAGE_STORAGE_SECRET`

### Step 3: Deploy Frontend Static Site (Firebase Hosting)
Configured via [`firebase.json`](firebase.json) and [`.firebaserc`](.firebaserc) (project `studio-9754648249-24a43`). Set your live backend URL in `frontend/.env` (`VITE_API_BASE_URL=https://<your-api-host>/api/v1`), then build and deploy:
```powershell
cd frontend
npm ci
npm run build
cd ..
firebase login
firebase deploy --only hosting
```
*(Firebase Hosting serves the React + Vite frontend over HTTPS with SPA rewrites `** -> /index.html`. Deploy `backend/Dockerfile` separately to a Java 21 Docker host such as Google Cloud Run and update `CORS_ALLOWED_ORIGINS` to include your `https://<project-id>.web.app` URL.)*

## Post-Deploy Verification Checklist
1. Check `GET https://<your-api-host>/api/v1/health/ready` (or `/api/v1/health`) → confirm `status: READY` / `UP` and `databaseStatus: CONNECTED`.
2. Open `https://<your-frontend-host>/system` → confirm frontend connects cleanly to the backend API.
3. Open `/nearby` → confirm Leaflet map tiles load with OpenStreetMap attribution and Hyderabad city filters work.
4. Open `/register` → register a citizen account, verify redirect to `/citizen/dashboard`, and confirm `/login` signs in cleanly.
5. Open `/citizen/report` → upload an image, select map pin / GPS, submit report, and confirm it appears in **My Reports**, **Nearby Incidents**, and **Public Transparency**.

---

## Documentation
Operational, security, DPDP readiness, backup, release, and evaluation docs are available in [`docs/`](docs/):
- [`docs/DEPLOYMENT.md`](docs/DEPLOYMENT.md)
- [`docs/ENVIRONMENT_SETUP.md`](docs/ENVIRONMENT_SETUP.md)
- [`docs/SECURITY_AUDIT.md`](docs/SECURITY_AUDIT.md)
- [`docs/BACKUP_AND_RECOVERY.md`](docs/BACKUP_AND_RECOVERY.md)
- [`docs/RELEASE_CHECKLIST.md`](docs/RELEASE_CHECKLIST.md)

---

**Developer:** Gubba Nithish  
*GroundTruth AI — From Citizen Voices to Verified Ground Reality.*
