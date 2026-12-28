# GroundTruth AI — Supabase PostgreSQL Backup & Recovery Guide

## 1. Automated Continuous Backups (Supabase PostgreSQL)
- Enable scheduled daily backups and Point-in-Time Recovery (PITR) on the Production Supabase PostgreSQL project (`prod` / Pro plan or higher).
- Maintain separate Supabase projects for `staging` and `prod` — never restore production citizen data into staging or local development.

## 2. Logical Export (`pg_dump` / `pg_restore`)
```powershell
# Export production schema & data cleanly
pg_dump --format=custom --no-owner --dbname="$env:SUPABASE_PROD_DIRECT_URI" -f "backups/groundtruth-$(Get-Date -Format yyyyMMdd-HHmm).dump"

# Restore to an isolated non-production staging database for verification
pg_restore --clean --if-exists --no-owner --dbname="$env:SUPABASE_STAGING_DIRECT_URI" "backups/groundtruth-20261228-1800.dump"
```

## 3. Evidence Object & RLS Parity
- Original evidence images in `private-uploads/originals/` (or Cloudinary private assets) must be backed up on the same schedule as PostgreSQL tables so `Evidence.originalFilename` and `Evidence.sanitizedFilename` pointers remain consistent.
- Local development uses file-backed H2 PostgreSQL-mode (`backend/data/groundtruth_ai`) which should never be confused with production backups.

## 4. Recovery Objectives & Verification
- **Index & RLS Verification After Restore:** Confirm `supabase_schema.sql` RLS policies (`ALTER TABLE ... ENABLE ROW LEVEL SECURITY; REVOKE ALL ... FROM anon, authenticated;`) and composite indexes on `incidents`, `reports`, and `users` are intact, then run `GET /api/v1/health/ready`.
