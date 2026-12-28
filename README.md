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

## Local Development Quick Start (Zero-Config)

### Prerequisites
- **Java 21+** (`java -version`)
- **Node.js 20+** (`node -v`)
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
npm install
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

## Production Deployment Guide (Supabase + Render + Vercel)

Follow these steps in order so **login, registration, interactive Leaflet maps, geolocation, image uploads, and analytics** all work immediately after deploying.

### Step 1: Supabase PostgreSQL Database
1. Create a Supabase project (or use an existing project in `ap-south-1` Mumbai).
2. Run [`backend/src/main/resources/db/supabase_schema.sql`](backend/src/main/resources/db/supabase_schema.sql) in the Supabase SQL Editor (creates all 25 tables, composite indexes, `postgis` extension, and enables `RLS` with Data API access revoked so all traffic goes through Spring Boot RBAC).
3. In **Connect -> Method: Session pooler** (`port 5432` — IPv4-compatible for cloud hosts like Render), copy your connection details:
   - `DATABASE_URL`: `jdbc:postgresql://<session-pooler-host>:5432/postgres?sslmode=require`
   - `DATABASE_USERNAME`: `postgres.<project-ref>`
   - `DATABASE_PASSWORD`: `<your-supabase-db-password>`

### Step 2: Deploy Backend API on Render (`render.yaml` / Docker)
1. In Render, click **New -> Blueprint** (uses [`render.yaml`](render.yaml) & [`backend/Dockerfile`](backend/Dockerfile)) or create a **Web Service** (`Runtime: Docker`, `Root Directory` or Dockerfile `./backend/Dockerfile`, `Docker Context`: `./backend`).
2. Configure these required Environment Variables in Render:
   | Variable | Value |
   | --- | --- |
   | `APP_ENV` | `prod` |
   | `SPRING_PROFILES_ACTIVE` | `prod` |
   | `PORT` | `8080` |
   | `DATABASE_URL` | `jdbc:postgresql://<pooler-host>:5432/postgres?sslmode=require` |
   | `DATABASE_USERNAME` | `postgres.<project-ref>` |
   | `DATABASE_PASSWORD` | `<your-supabase-db-password>` |
   | `JPA_DDL_AUTO` | `update` |
   | `JWT_SECRET` | Strong random secret (`>= 32` characters) |
   | `CORS_ALLOWED_ORIGINS` | Your exact Vercel URL, e.g. `https://groundtruthai.vercel.app` (no trailing slash; comma-separated for multiple domains) |
3. Optional integrations (safe defaults `placeholder` are already set so reporting & auth never break before adding keys):
   - **AI Classification:** `AI_PROVIDER=gemini` (or `openai`), `AI_API_KEY=<key>`, `AI_MODEL=gemini-2.5-flash`
   - **Persistent Cloud Evidence Storage (recommended on Render):** `IMAGE_STORAGE_PROVIDER=cloudinary`, `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `IMAGE_STORAGE_SECRET`
4. Verify your deployed backend returns `status: UP` and `database.status: CONNECTED`:
   ```text
   GET https://<your-render-service>.onrender.com/api/v1/health
   ```

### Step 3: Deploy Frontend on Vercel
1. In Vercel, import `https://github.com/Nithish016/groundtruthai` and set **Root Directory** to **`frontend`** (uses [`frontend/vercel.json`](frontend/vercel.json) SPA rewrites and security headers).
2. Add these **Environment Variables** in Vercel Project Settings (**no secrets here**):
   | Variable | Value |
   | --- | --- |
   | `VITE_API_BASE_URL` | `https://<your-render-service>.onrender.com/api/v1` |
   | `VITE_MAP_TILE_URL` | `https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png` *(or your MapTiler/OSM provider tile template)* |
   | `VITE_MAP_ATTRIBUTION` | `&copy; OpenStreetMap contributors` |
   | `VITE_DEFAULT_CITY_LAT` | `17.3850` |
   | `VITE_DEFAULT_CITY_LNG` | `78.4867` |
   | `VITE_DEFAULT_CITY_ZOOM` | `12` |
3. Deploy on Vercel, copy your final production domain (`https://<your-app>.vercel.app`), and ensure it matches **`CORS_ALLOWED_ORIGINS`** on Render!

---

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
