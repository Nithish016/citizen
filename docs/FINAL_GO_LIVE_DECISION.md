# GroundTruth AI — Final Phase 20 Go-Live Decision

## Final Classification: `BLOCKED`

> **Classification:** **`BLOCKED`** — Do **NOT** route live public citizen traffic yet.

---

## 1. Evidence Supporting Decision

While **software engineering verification is green** across the repository:
- Backend unit & integration tests: **53 run, 0 failures, 0 errors, 0 skipped** (`.\mvnw.cmd -o test`).
- Backend production JAR built (`groundtruth-api-0.1.0-SNAPSHOT.jar`), boots cleanly (`BOOTED=True`, `version=1.20.0`), protects admin routes (`HTTP 401` unauthenticated), and validates production config (`ProductionConfigValidator` blocks `prod` boot without `DATABASE_URL`).
- Frontend Vitest suite: **14 passed, 0 failed** (`npm test`), and Vite production build succeeded (`15.90s`, `frontend/dist/`).

Public go-live remains **`BLOCKED`** solely by unprovisioned **external cloud infrastructure, legal sign-off, and post-deploy validation gates**:
1. **Production Database Missing Locally (`DB_STATUS=NOT_CONFIGURED`):** Live Managed PostgreSQL Production + Staging clusters (`DATABASE_URL`), `PostgreSQL bounding-box & Haversine` index creation verification, and non-production snapshot restore testing (`DISASTER_RECOVERY.md`) have not yet been executed against a live cluster.
2. **Production Secrets & External Service Configuration Pending:** Production `JWT_SECRET`, explicit static frontend host origin in `CORS_ALLOWED_ORIGINS`, Cloudinary credentials, commercial/policy-compliant `VITE_MAP_TILE_URL` (replacing public OSM demo tiles), and optional `AI_API_KEY` must be configured in the hosting platform.
3. **Qualified Legal Review Pending (`DPDP_READINESS.md`):** Draft Privacy Policy & Terms of Use on `/transparency` require Indian legal counsel sign-off before removing pre-launch draft warnings.
4. **Online Vulnerability Audit & Live Hosted E2E Smoke Tests Pending:** Offline sandbox blocked `npm audit --omit=dev` (`ENOTFOUND registry.npmjs.org`); CI vulnerability scan and desktop/mobile browser E2E checks against live HTTPS URLs (`PRODUCTION_SMOKE_TESTS.md`) must pass before opening public registration.
5. **Hyderabad Verified Ward Dataset & Operator Provisioning Pending:** Verified Hyderabad wards (`HYD_WARDS_COUNT=0`), departments, and live `REVIEWER` / `CITY_ADMIN` operator accounts must be configured prior to opening pilot intake.

---

## 2. Release Gate Criteria to Reclassify From `BLOCKED` -> `READY`

1. Provision Managed PostgreSQL (`DATABASE_URL`) and the hosting platform secrets; verify `GET /api/v1/health/ready` returns `HTTP 200 READY` (`databaseStatus=CONNECTED`).
2. Complete staging backup snapshot restoration drill cleanly (`DISASTER_RECOVERY.md`).
3. Pass GitHub Actions CI including `npm audit --omit=dev --audit-level=high` cleanly online.
4. Complete legal sign-off on DPDP notices/terms and populate verified Hyderabad (`hyd-in`) wards, departments, and operator roles.
5. Pass all desktop + mobile browser smoke checks in `docs/PRODUCTION_SMOKE_TESTS.md`.
