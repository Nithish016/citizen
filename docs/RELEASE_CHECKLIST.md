# GroundTruth AI — Release Checklist

## Pre-Release Verification
1. **CI Green:** `ci.yml` passes all backend JUnit/MockMvc tests (`54/54`), frontend Vitest workflow tests (`15/15`), `npm audit`, and production bundle secret scan.
2. **Non-Destructive DB Compatibility:** Confirm no destructive table drops or schema-breaking renames exist; verify `supabase_schema.sql` RLS rules and composite/geospatial indexes on staging.
3. **Staging Verification:** Confirm `/api/v1/health/ready` returns `HTTP 200` on staging (`SPRING_PROFILES_ACTIVE=staging`).
4. **Backup Taken:** Confirm latest Supabase PostgreSQL backup/snapshot is valid prior to merge.
5. **Environment Separation:** Verify `JWT_SECRET`, `DATABASE_URL`, `DATABASE_PASSWORD`, and `CORS_ALLOWED_ORIGINS` are distinct from staging.

## Post-Release Verification
1. Verify Render backend `GET /api/v1/health/live` and `GET /api/v1/health/ready` return `HTTP 200`.
2. Verify Render Static Site frontend loads `/` cleanly, Leaflet map tiles load on `/nearby`, and login/register authenticate cleanly.
3. Check `GET /api/v1/admin/pilot/monitoring` for any `API_5XX_ERRORS` or `DATABASE_NOT_CONFIGURED` alerts.
