# GroundTruth AI — PostgreSQL Backup & Recovery Guide

## 1. Automated Continuous Backups (Managed PostgreSQL)
- Enable scheduled daily backups / Point-in-Time Recovery on the Production PostgreSQL instance (e.g., Aiven PostgreSQL `prod`).
- Maintain separate databases for `staging` and `prod` — never restore production citizen data into staging or local development.

## 2. Manual Logical Backup & Restore Verification (Staging Only)
```powershell
# Export encrypted/consistent custom-format dump using pg_dump
pg_dump --format=custom --no-owner --dbname="$env:PG_PROD_URI" -f "backups/groundtruth-$(Get-Date -Format yyyyMMdd-HHmm).dump"

# Test restoration cleanly into an isolated STAGING PostgreSQL database (never production)
pg_restore --clean --if-exists --no-owner --dbname="$env:PG_STAGING_URI" "backups/groundtruth-20261228-1800.dump"
```

## 3. Recovery Objectives & Verification
- **RPO:** <= 24 hours (daily scheduled snapshots; shorter with WAL continuous archiving).
- **RTO:** <= 2 hours (re-provision PostgreSQL instance or rollback backend deployment + restore snapshot).
- **Index Verification After Restore:** Confirm `postgres_schema.sql` unique constraints and composite indexes on `incidents`, `reports`, and `users` are intact, then run `GET /api/v1/health/ready`.
- Record verified restore drills via `POST /api/v1/admin/pilot/reliability/backup-verify` (`audit_logs`).
