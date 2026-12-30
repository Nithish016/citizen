# GroundTruth AI — Production Deployment Guide

## Architecture Overview
- **Frontend**: Render Static Site (`frontend/` via `render.yaml` — React 18 + Vite + Tailwind CSS + React Leaflet)
- **Backend**: Render Managed Web Service via Docker (`backend/Dockerfile` — Java 21 + Spring Boot 3.5 + Spring Data JPA)
- **Database**: Managed PostgreSQL (e.g., Aiven PostgreSQL `do-sgp` Singapore; local `dev` falls back automatically to persistent H2 PostgreSQL-mode `./data/groundtruth_ai`)
- **Object Storage**: Cloudinary (EXIF-stripped public-safe sanitized uploads + authenticated private originals) or local private disk (`placeholder`)
- **Maps**: Leaflet + configurable OSM-compatible tile provider (OpenStreetMap, MapTiler, Geoapify, Protomaps, or self-hosted tiles — no Google Maps)

---

## 1. Managed PostgreSQL Setup (Aiven)
1. Provision a PostgreSQL 18 instance (for example `groundtruth-pg` in `do-sgp` Singapore on [Aiven Console](https://console.aiven.io)).
2. With `JPA_DDL_AUTO=update`, Spring Boot automatically initializes all 25 tables on first boot (`backend/src/main/resources/db/postgres_schema.sql` also contains the full portable schema & indexes).
3. Copy your PostgreSQL credentials from Aiven Console → **Overview / Connection information**:
   - `DATABASE_URL=jdbc:postgresql://<aiven-host>:<port>/<database>?sslmode=require`
   - `DATABASE_USERNAME=<aiven-user>` *(e.g., `avnadmin`)*
   - `DATABASE_PASSWORD=<your-postgres-password>`
4. Refer to [BACKUP_AND_RECOVERY.md](file:///c:/Users/gubba/Downloads/citizen%20app/docs/BACKUP_AND_RECOVERY.md) for backup verification & restore runbooks.

---

## 2. Backend Deployment (Render)
1. Connect your GitHub repository to Render using the root [render.yaml](file:///c:/Users/gubba/Downloads/citizen%20app/render.yaml) Blueprint (or create a Docker Web Service pointing to `backend/Dockerfile` with `backend/` as Docker build context).
2. Set `healthCheckPath` to `/api/v1/health/ready` (also exposes `/api/v1/health` and `/api/v1/health/live`).
3. Configure required environment variables in Render Dashboard (`staging` and `prod` environments MUST use separate PostgreSQL databases and separate `JWT_SECRET` keys; Render injects `PORT` dynamically and Spring Boot binds to `0.0.0.0:${PORT}`):
   - `APP_ENV=prod` (or `staging`)
   - `SPRING_PROFILES_ACTIVE=prod` (or `staging`)
   - `DATABASE_URL=jdbc:postgresql://<aiven-host>:<port>/<database>?sslmode=require`
   - `DATABASE_USERNAME=<aiven-user>`
   - `DATABASE_PASSWORD=<your-postgres-password>`
   - `JPA_DDL_AUTO=update`
   - `JWT_SECRET=<strong random secret, >= 32 characters>`
   - `CORS_ALLOWED_ORIGINS=https://groundtruth-ai-web.onrender.com` (no trailing slash; comma-separated for multiple domains)
4. Optional integrations (defaults to `placeholder` so registration, login, reporting, and maps work immediately):
   - `AI_PROVIDER=gemini` (or `openai`), `AI_API_KEY=<server-side AI key>`, `AI_MODEL=gemini-2.5-flash`
   - `IMAGE_STORAGE_PROVIDER=cloudinary`, `CLOUDINARY_CLOUD_NAME=<cloud_name>`, `CLOUDINARY_API_KEY=<api_key>`, `IMAGE_STORAGE_SECRET=<api_secret>`
   - `RATE_LIMIT_TRUST_FORWARDED_FOR=true`
5. Note: `ProductionConfigValidator` blocks startup in both `staging` and `prod` profiles if `DATABASE_URL` (`jdbc:postgresql://...`), strong `JWT_SECRET`, or explicit non-wildcard `CORS_ALLOWED_ORIGINS` is missing.
6. Verify health, liveness, and readiness probes after deploy:
   ```bash
   curl https://your-backend-service.onrender.com/api/v1/health
   curl https://your-backend-service.onrender.com/api/v1/health/live
   curl https://your-backend-service.onrender.com/api/v1/health/ready
   ```
   `/api/v1/health/ready` runs `SELECT 1` against PostgreSQL (`CONNECTED`) and checks `maintenanceMode == false` before returning HTTP `200`.

---

## 3. Frontend Deployment (Render Static Site)
1. Deployed automatically alongside the backend when creating a Render Blueprint from [render.yaml](file:///c:/Users/gubba/Downloads/citizen%20app/render.yaml), or manually create a **Render Static Site** with **Root Directory** `frontend`, **Build Command** `npm ci && npm run build`, and **Publish Directory** `dist`.
2. [render.yaml](file:///c:/Users/gubba/Downloads/citizen%20app/render.yaml) configures React Router SPA rewrites (`/* -> /index.html`), security headers (`X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`), and auto-wires `VITE_API_BASE_URL` from `groundtruth-ai-api`'s `RENDER_EXTERNAL_URL`.
3. Public environment variables on Render Static Site (never add backend secrets or `AI_API_KEY` here):
   - `VITE_API_BASE_URL=https://groundtruth-ai-api.onrender.com/api/v1`
   - `VITE_MAP_TILE_URL=https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png` *(or your MapTiler/OSM provider tile URL)*
   - `VITE_MAP_ATTRIBUTION=&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors`
   - `VITE_DEFAULT_CITY_LAT=17.3850`
   - `VITE_DEFAULT_CITY_LNG=78.4867`
   - `VITE_DEFAULT_CITY_ZOOM=12`
4. Ensure your backend `CORS_ALLOWED_ORIGINS` on Render matches your exact Render Static Site URL (`https://<your-web-service>.onrender.com`).

---

## 4. Hyderabad-First Launch Provisioning
- On startup, `CityBootstrapRunner` seeds the 6 default Indian city profiles (`hyd-in`, `blr-in`, `che-in`, `mum-in`, `del-in`, `pun-in`) idempotently without claiming official government integration.
- Public registration (`/register`) creates `CITIZEN` accounts only.
- Promote your initial `PLATFORM_ADMIN`, `CITY_ADMIN`, or `REVIEWER` account via SQL against your PostgreSQL database:
  ```sql
  UPDATE public.users SET role = 'PLATFORM_ADMIN' WHERE email = 'admin@example.com';
  ```
