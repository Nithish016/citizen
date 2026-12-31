# GroundTruth AI – Incident Response Runbook

## 1. Severity Classification
- **SEV-1 (Critical):** Authentication bypass, cross-city data leak, production outage (`GET /api/v1/health/ready` returning `503`), Managed PostgreSQL unreachable, or exposed credentials.
- **SEV-2 (High):** AI provider outage, image storage outage, elevated HTTP 5xx rate, or broken map tile provider.
- **SEV-3 (Medium/Low):** Isolated UI regression, non-blocking warning, or slow non-critical endpoint.

## 2. Immediate Containment
1. For active SEV-1/DB incidents, enable `APP_MAINTENANCE_MODE=true` on the backend to return `503` for new write mutations while keeping `/api/v1/health` and `/api/v1/admin/**` accessible.
2. For compromised secrets (`JWT_SECRET`, `AI_API_KEY`, `DATABASE_URL`), rotate keys immediately in PostgreSQL/the hosting platform/Cloudinary and trigger backend restart (existing JWTs are immediately invalidated upon `JWT_SECRET` rotation).
3. For AI provider or geocoding outages, verify human review workflows continue functioning cleanly without automated AI scoring.

## 3. Triage & Investigation
- Inspect `GET /api/v1/admin/monitoring` for `API_5XX_ERRORS`, `AI_PROVIDER_FAILURES`, `UPLOAD_FAILURES_DETECTED`, and `slowRequestCount`.
- Review immutable entries in `audit_logs` (`/admin/audit-logs`) for unauthorized administrative mutations or bulk changes.
- Verify Managed PostgreSQL backup availability before performing any non-destructive data recovery (see `docs/BACKUP_AND_RECOVERY.md`).

## 4. Recovery & Postmortem
- Roll back backend/frontend builds per `docs/RELEASE_CHECKLIST.md` if caused by a recent release.
- Restore `APP_MAINTENANCE_MODE=false` only after `/api/v1/health/ready` returns `200 READY`.
- Log root cause, affected scope, and preventive regression test/improvement task in `/admin/pilot` backlog within 48 hours.
