# GroundTruth AI – Long-Term Reliability, Backup Verification & Disaster Recovery

## 1. Automated & Verified Backups
- **Managed PostgreSQL:** Enable continuous cloud backups / scheduled daily snapshots with point-in-time recovery in a restricted PostgreSQL service.
- **Verification Cadence:** Operators perform quarterly staging restore drills and record snapshot references via `POST /api/v1/admin/data/backup-verification` (`audit_logs` event `BACKUP_VERIFIED`).
- **Evidence Storage:** Cloudinary original evidence uses `authenticated` private storage type alongside public-safe EXIF-stripped derivatives.

## 2. Monitoring & Incident Response
- **Health Checks:** `/api/v1/health` (DB, AI, storage status) and Spring Boot `/actuator/health`.
- **Telemetry Console (`GET /api/v1/admin/monitoring`):** Tracks API 5xx errors, AI provider failures, upload validation/storage errors, notification failures, and client-reported map tile errors (`MAP_TILE_FAILURE`) without storing passwords, JWTs, or citizen PII.
- **Response Playbook:**
  1. Acknowledge alert (`DATABASE_NOT_CONFIGURED`, `API_5XX_ERRORS`, `AI_PROVIDER_FAILURES`, or `MAP_TILE_FAILURES`).
  2. Fail gracefully to human-only review mode if AI provider is degraded (civic reporting remains operational without AI).
  3. Inspect `audit_logs` and deployment logs without logging bearer tokens or database URIs.

## 3. Deployment Rollback Procedures
- **Backend (Docker):** Pin immutable image tags/commits per release; revert via container rollback to the previous deploy and re-verify `/api/v1/health`.
- **Frontend (static frontend host):** Trigger the hosting platform rollback to the prior verified static build (`dist/`), maintaining backward-compatible `/api/v1` contracts.

## 4. Database Optimization & Security Patching
- Maintain compound `(cityId, status, createdAt DESC)` and `PostgreSQL bounding-box & Haversine` geospatial indexes via `postgres_schema.sql`.
- Enforce city data retention schedules (`PATCH /api/v1/cities/{cityId}/retention`, 30–3650 days).
- Run monthly Maven (`pom.xml`) and npm (`package.json`) security dependency updates alongside the full JUnit + Vitest + Vite verification gates before release promotion.
