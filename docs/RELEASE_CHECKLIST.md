# GroundTruth AI – Release Management & Pre-Launch Checklist

## 1. Release Versioning
- Tag approved releases semantically (`vMAJOR.MINOR.PATCH`, e.g., `v1.14.0`).
- Match `APP_VERSION` in Render and record release notes in `/admin/growth` (`ROADMAP -> RELEASE_NOTE`).

## 2. Pre-Release Gate (Staging -> Production)
1. **CI Pipeline Passed:** Verify `.github/workflows/ci.yml` is green (`npm test`, `npm run build`, `./mvnw -B test`, `./mvnw -B package`).
2. **Non-Destructive DB Compatibility:** Confirm no destructive collection drops or schema-breaking renames exist; verify `MongoIndexInitializer` 2dsphere and compound indexes on staging.
3. **Environment Audit:** Verify `SPRING_PROFILES_ACTIVE=prod`, distinct Atlas DB, strong 256-bit `JWT_SECRET`, non-wildcard `CORS_ALLOWED_ORIGINS`, and commercial `VITE_MAP_TILE_URL`.
4. **Backup Taken:** Confirm latest MongoDB Atlas snapshot is valid prior to merge.

## 3. Deployment Verification Smoke Tests (Post-Deploy)
- `GET /api/v1/health/ready` returns HTTP `200` with `databaseStatus: "CONNECTED"`.
- Citizen registration & login (`/register`, `/login`) issue valid JWTs and verify BCrypt auth.
- Report submission (`/citizen/report`) uploads image, strips EXIF, captures GPS/pin, and generates reference code.
- Incident filtering, `HYD-RPT-...` reference search, and `/nearby` Leaflet map load cleanly across desktop, tablet, and mobile viewports.
- AI analysis & duplicate suggestions render safely (or show explicit unavailable state if unconfigured).
- Authority verify, Evidence Fusion merge/reverse, bulk update audit logs, and city isolation return expected 200/403 codes.
- Citizen notifications deliver in preferred language.

## 4. Rollback Procedure
1. **Optional Maintenance Gate:** Set `APP_MAINTENANCE_MODE=true` to pause mutating citizen writes cleanly (`HTTP 503` with `Retry-After: 300`).
2. **Backend Rollback:** In Render Dashboard, trigger **"Rollback to previous deploy"** or re-run `deploy-production.yml` on the previous git tag.
3. **Frontend Rollback:** In Vercel Deployments, click **"Instant Rollback"** on the prior verified production deployment.
4. **Verify:** Confirm `GET /api/v1/health/ready` returns HTTP `200` and clear `APP_MAINTENANCE_MODE=false`.
