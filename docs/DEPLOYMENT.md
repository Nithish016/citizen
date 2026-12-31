# GroundTruth AI — Production Deployment Guide

## Architecture Overview
- **Frontend**: Static web host (`frontend/` — React 18 + Vite + Tailwind CSS + React Leaflet)
- **Backend**: Containerized Java 21 web service (`backend/Dockerfile` — Spring Boot 3.5 + Spring Data JPA)
- **Database**: Managed PostgreSQL (local `dev` falls back automatically to persistent H2 PostgreSQL-mode `./data/groundtruth_ai`)
- **Object Storage**: Cloudinary (EXIF-stripped public-safe sanitized uploads + authenticated private originals) or local private disk (`placeholder`)
- **Maps**: Leaflet + configurable OSM-compatible tile provider (OpenStreetMap, MapTiler, Geoapify, Protomaps, or self-hosted tiles — no Google Maps)

---

## 1. Managed PostgreSQL Setup
1. Provision a PostgreSQL instance (for example PostgreSQL 18 on Aiven).
2. With `JPA_DDL_AUTO=update`, Spring Boot automatically initializes all 25 tables on first boot (`backend/src/main/resources/db/postgres_schema.sql` also contains the full portable schema & indexes).
3. Copy your PostgreSQL credentials:
   - `DATABASE_URL=jdbc:postgresql://<host>:<port>/<database>?sslmode=require`
   - `DATABASE_USERNAME=<db-user>`
   - `DATABASE_PASSWORD=<db-password>`
4. Refer to [BACKUP_AND_RECOVERY.md](file:///c:/Users/gubba/Downloads/citizen%20app/docs/BACKUP_AND_RECOVERY.md) for backup verification & restore runbooks.

---

## 2. Backend Deployment (Docker)
1. Build and run `backend/Dockerfile` with `backend/` as the Docker build context.
2. Set the health check path to `/api/v1/health/ready` (also exposes `/api/v1/health` and `/api/v1/health/live`).
3. Configure required environment variables (`staging` and `prod` environments MUST use separate PostgreSQL databases and separate `JWT_SECRET` keys; Spring Boot binds to `0.0.0.0:${PORT}`):
   - `APP_ENV=prod` (or `staging`)
   - `SPRING_PROFILES_ACTIVE=prod` (or `staging`)
   - `DATABASE_URL=jdbc:postgresql://<host>:<port>/<database>?sslmode=require`
   - `DATABASE_USERNAME=<db-user>`
   - `DATABASE_PASSWORD=<db-password>`
   - `JPA_DDL_AUTO=update`
   - `JWT_SECRET=<strong random secret, >= 32 characters>`
   - `CORS_ALLOWED_ORIGINS=https://your-frontend.example.com` (no trailing slash; comma-separated for multiple domains)
4. Optional integrations (defaults to `placeholder` so registration, login, reporting, and maps work immediately):
   - `AI_PROVIDER=gemini` (or `openai`), `AI_API_KEY=<server-side AI key>`, `AI_MODEL=gemini-2.5-flash`
   - `IMAGE_STORAGE_PROVIDER=cloudinary`, `CLOUDINARY_CLOUD_NAME=<cloud_name>`, `CLOUDINARY_API_KEY=<api_key>`, `IMAGE_STORAGE_SECRET=<api_secret>`
   - `RATE_LIMIT_TRUST_FORWARDED_FOR=true`
5. `ProductionConfigValidator` blocks startup in both `staging` and `prod` profiles if `DATABASE_URL` (`jdbc:postgresql://...`), strong `JWT_SECRET`, or explicit non-wildcard `CORS_ALLOWED_ORIGINS` is missing.
6. Verify health, liveness, and readiness probes after deploy:
   ```bash
   curl https://your-api.example.com/api/v1/health
   curl https://your-api.example.com/api/v1/health/live
   curl https://your-api.example.com/api/v1/health/ready
   ```

---

## 3. Frontend Deployment (Static Build)
1. Set **Root Directory** to `frontend`, **Build Command** to `npm ci && npm run build`, and **Publish Directory** to `dist`.
2. Configure SPA rewrite rules so unknown paths (`/*`) serve `/index.html`.
3. Set public environment variables (never add backend secrets or `AI_API_KEY` here):
   - `VITE_API_BASE_URL=https://your-api.example.com/api/v1`
   - `VITE_MAP_TILE_URL=https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png`
   - `VITE_MAP_ATTRIBUTION=&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors`
   - `VITE_DEFAULT_CITY_LAT=17.3850`
   - `VITE_DEFAULT_CITY_LNG=78.4867`
   - `VITE_DEFAULT_CITY_ZOOM=12`
4. Ensure backend `CORS_ALLOWED_ORIGINS` matches your exact frontend HTTPS origin.

---

## 4. Hyderabad-First Launch Provisioning
- On startup, `CityBootstrapRunner` seeds the 6 default Indian city profiles (`hyd-in`, `blr-in`, `che-in`, `mum-in`, `del-in`, `pun-in`) idempotently.
- Public registration (`/register`) creates `CITIZEN` accounts only.
- Promote your initial `PLATFORM_ADMIN`, `CITY_ADMIN`, or `REVIEWER` account via SQL against your PostgreSQL database:
  ```sql
  UPDATE public.users SET role = 'PLATFORM_ADMIN' WHERE email = 'admin@example.com';
  ```
