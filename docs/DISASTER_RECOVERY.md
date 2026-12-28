# GroundTruth AI — Disaster Recovery & Business Continuity Plan

**Infrastructure Stack:** Vercel (Frontend), Render / Managed Java 21 Host (Backend), MongoDB Atlas (Database), Cloudinary (Optional Media Storage).

---

## 1. Recovery Objectives (Target Baseline)

- **Recovery Point Objective (RPO):** Aligned with selected MongoDB Atlas continuous backup / snapshot cadence (target <= 24 hours on automated snapshots; continuous point-in-time on Atlas M10+ clusters).
- **Recovery Time Objective (RTO):** Target <= 2 hours for backend/frontend rollback + MongoDB Atlas snapshot restoration to a clean instance.

---

## 2. Backup Verification & Non-Production Restore Drill Procedure

1. **Automated Verification Audit:** Authorized admins record periodic backup checks via `POST /api/v1/admin/data/backup-verification` (`AuditLog` action `BACKUP_VERIFIED`, storing snapshot reference and timestamp).
2. **Staging Restore Drill (Never Test on Live Production DB):**
   - Restore the latest MongoDB Atlas snapshot into an **isolated Staging cluster** (`MONGODB_URI` for staging only).
   - Boot the backend pointing strictly at Staging (`SPRING_PROFILES_ACTIVE=staging`).
   - Confirm `GET /api/v1/health/ready` reports `ready: true`, `databaseStatus: "CONNECTED"`.
   - Confirm `2dsphere` geospatial queries (`GET /api/v1/incidents/nearby?lat=17.385&lng=78.4867`), collection document counts, and `audit_logs` integrity match expected snapshot baselines.
   - Verify no production citizen PII or production notifications leak from Staging.
3. **Production Rollback & Traffic Drain:**
   - Set `APP_MAINTENANCE_MODE=true` immediately to make `/api/v1/health/ready` return `503 NOT_READY`.
   - Redeploy prior tagged artifact on Render / Vercel (`docs/RELEASE_CHECKLIST.md`)—never execute destructive schema drops automatically during deploy.

---

## 3. Incident Escalation & Service Outage Communication Template

**Escalation Tiers:** Level 1 (Monitoring Alert / 5xx Spike -> On-Call Operator checks `/admin/pilot` & `/system`) -> Level 2 (`PLATFORM_ADMIN` drains traffic / rolls back) -> Level 3 (Legal & Security Lead notified immediately if citizen data exposure is suspected).

**Outage Notice Template (Draft for Operator Publication):**
> *"GroundTruth AI is temporarily undergoing maintenance due to a service disruption affecting `[web portal / uploads / maps]`. Citizen data remains protected; please dial **112** or use official municipal channels directly for urgent civic hazards while service is restored."*
