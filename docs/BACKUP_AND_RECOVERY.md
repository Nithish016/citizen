# GroundTruth AI — MongoDB Atlas Backup & Recovery Guide

## 1. Automated Continuous Backups (MongoDB Atlas)
- Enable **Cloud Backup (Continuous / Scheduled Snapshots)** on your Atlas M10+ production cluster in `ap-south-1`.
- Recommended snapshot schedule:
  - **Hourly snapshots** retained for 2 days
  - **Daily snapshots** retained for 7 days
  - **Weekly snapshots** retained for 4 weeks
  - **Point-in-Time Recovery (PITR)** enabled with a 24–72 hour oplog window so accidental deletes or bad merges can be rolled back to the exact second.

## 2. Logical Export (mongodump / mongorestore)
For pre-release snapshots or M0 development clusters:
```powershell
mongodump --uri="$env:MONGODB_URI" --out="backups/groundtruth-$(Get-Date -Format yyyyMMdd-HHmm)"
```
Restore into a staging cluster first before touching production:
```powershell
mongorestore --uri="$env:STAGING_MONGODB_URI" --drop "backups/groundtruth-20261227-1900"
```

## 3. Private Evidence Storage Backup
- Original evidence images in `private-uploads/originals/` (or Cloudinary private assets) must be backed up on the same schedule as MongoDB collections so `Evidence.originalFilename` / `Evidence.sanitizedFilename` pointers remain consistent.

## 4. Recovery Objectives & Operational Responsibilities
- **RPO (Recovery Point Objective):** <= 24 hours on daily Atlas snapshots; <= 5 minutes with M10+ Point-in-Time Recovery (PITR) oplog enabled.
- **RTO (Recovery Time Objective):** <= 60 minutes for staging restore verification or production Atlas cluster snapshot restore.
- **Index Verification After Restore:** Confirm `MongoIndexInitializer` runs cleanly at startup (`Verified MongoDB Atlas collections and 2dsphere/compound indexes`) or inspect `db.incidents.getIndexes()`, `db.reports.getIndexes()`, and `db.users.getIndexes()`.
- **Operator Drill Log:** Record every non-production restoration drill via `POST /api/v1/admin/data/backup-verification`.

## 5. Merge & Audit Recovery
- Every Evidence Fusion merge stores a `FusionRecord` on the target `Incident` and preserves `Report.originalIncidentId`.
- Incorrect merges should be reversed via `POST /api/v1/incidents/{id}/merges/{mergeId}/reverse` rather than manual database edits so `audit_logs` remains immutable and accurate.
