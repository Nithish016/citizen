# GroundTruth AI — Production Deployment Status (Phase 20)

**Architecture:** Render Static Site (React + Vite Static Bundle) + Render Docker Web Service (`render.yaml` / `backend/Dockerfile`) + Managed PostgreSQL + Leaflet OSM-compatible tiles + Cloudinary (optional).

---

## 1. Repository Deployment Readiness vs Live Cloud Provisioning

| Layer | Repository Artifact Ready? | Live Cloud Status |
| :--- | :--- | :--- |
| **Frontend (Render Static Site)** | **Yes** — `render.yaml` (`runtime: static`, SPA `/* -> /index.html` rewrites + security headers), `frontend/.env.production.example`, `.github/workflows/deploy-production.yml`, verified Vite build in `frontend/dist/`. | **Not Provisioned Here** — Requires Render Blueprint apply, auto-wired `VITE_API_BASE_URL`, and policy-compliant commercial `VITE_MAP_TILE_URL`. |
| **Backend (Render / Docker)** | **Yes** — `render.yaml`, `backend/Dockerfile`, `application-prod.properties`, `ProductionConfigValidator`, `/api/v1/health`, `/live`, `/ready`. | **Not Provisioned Here** — Requires `SPRING_PROFILES_ACTIVE=prod`, strong `JWT_SECRET`, explicit `CORS_ALLOWED_ORIGINS`, `AI_API_KEY` (optional), Cloudinary credentials. |
| **Database (Managed PostgreSQL)** | **Yes** — `postgres_schema.sql` + `DEPLOYMENT.md` + `DISASTER_RECOVERY.md`. | **Not Configured Locally (`NOT_CONFIGURED`)** — Requires provisioned Production + isolated Staging Managed PostgreSQL databases, IP allowlist, TLS user, and automated snapshots. |
| **Monitoring & Rollback** | **Yes** — `MonitoringService` (`/api/v1/admin/monitoring`), `APP_MAINTENANCE_MODE=true` readiness drain (`503`), rollback checklist. | **Awaiting Hosted Deployment** — Connect uptime monitors to `/api/v1/health/ready` and alerts post-deploy. |

> **Zero Secrets Exposed:** No production tokens, Managed PostgreSQL database connection strings, or API keys are committed anywhere in this repository.
