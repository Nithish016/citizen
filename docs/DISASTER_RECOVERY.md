# GroundTruth AI — Disaster Recovery Runbook

**Infrastructure Stack:** Render Static Site (Frontend), Render Docker Web Service (Backend), Supabase PostgreSQL (Database), Cloudinary (Optional Media Storage).

---

## 1. Recovery Objectives
- **Recovery Point Objective (RPO):** Aligned with Supabase PostgreSQL backup / PITR cadence (target <= 24 hours on daily backups; continuous WAL point-in-time recovery on PITR-enabled plans).
- **Recovery Time Objective (RTO):** Target <= 2 hours for backend/frontend rollback + Supabase snapshot restoration to a clean instance.

---

## 2. Staging Restoration Drill Procedure (Never Run Against Production)
1. Provision or select an isolated **Staging** Supabase PostgreSQL project (`DATABASE_URL` for staging only).
2. Restore the latest backup snapshot or `pg_dump` archive into the staging database.
3. Verify schema integrity, Row Level Security (`RLS`), geospatial queries (`GET /api/v1/incidents/nearby?lat=17.385&lng=78.4867`), table row counts, and `audit_logs` consistency.
4. Boot backend pointing to staging (`SPRING_PROFILES_ACTIVE=staging`) and check `GET /api/v1/health/ready` returns `HTTP 200 READY`.
5. Record the drill outcome via `POST /api/v1/admin/pilot/reliability/backup-verify`.

---

## 3. Production Rollback Procedure
1. **Frontend (Render Static Site):** Trigger manual rollback to the previous verified commit/deploy in Render Dashboard.
2. **Backend (Render):** Trigger manual rollback to the previous working commit/image in Render Dashboard.
3. **Database Compatibility:** Never execute destructive `DROP` or column-dropping migrations automatically during application deploys. Keep schema changes additive (`supabase_schema.sql`) so previous backend builds remain compatible during rollback.
