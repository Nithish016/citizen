# GroundTruth AI — Final Security & Privacy Report

**Reference Audits:** Phase 19 [SECURITY_AUDIT.md](file:///c:/Users/gubba/Downloads/citizen%20app/docs/SECURITY_AUDIT.md), [PRIVACY_DATA_INVENTORY.md](file:///c:/Users/gubba/Downloads/citizen%20app/docs/PRIVACY_DATA_INVENTORY.md), [DPDP_READINESS.md](file:///c:/Users/gubba/Downloads/citizen%20app/docs/DPDP_READINESS.md), and [API_SECURITY_REPORT.md](file:///c:/Users/gubba/Downloads/citizen%20app/docs/API_SECURITY_REPORT.md).

---

## 1. Verified Security & Privacy Posture

- **Password Hashing & Policy:** BCrypt work factor `12`; registration enforces `>= 8` characters with letters and digits.
- **JWT & Production Guard:** HS256/HMAC SHA tokens carry `uid`, `role`, `cityId`; `ProductionConfigValidator` blocks `prod`/`staging` boot if `DATABASE_URL`, `JWT_SECRET` (>= 32 chars, no dev marker), or non-wildcard `CORS_ALLOWED_ORIGINS` are missing.
- **Brute-Force & Rate Limiting:** 5 consecutive bad login attempts trigger a 5-minute temporary lockout (`AuthService`); IP sliding-window limits protect `/auth/login`, `/auth/register`, `/reports`, `/feedback`, `/comments`, and telemetry (`RateLimitingFilter`).
- **Role & City Isolation:** 4 roles enforced backend-side (`CITIZEN`, `REVIEWER`, `CITY_ADMIN`, `PLATFORM_ADMIN`); `/register` forces `CITIZEN`; `CityAccessValidator` restricts city-scoped staff with `403 Forbidden` across cross-city routes.
- **Upload & Public Map Privacy:** 10 MB limit, MIME allowlist, `ImageIO` decodability verification, EXIF stripping via clean RGB JPEG re-encoding, traversal-safe paths, private `/original` downloads, and stripped public map/incident DTOs.
- **Security Headers Verified Live:** `Content-Security-Policy`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy`, `Permissions-Policy`, plus `HSTS` enabled cleanly for HTTPS responses.

---

## 2. Explicit Remaining Security & Legal Risks

1. **Offline Package Vulnerability Scan:** Online `npm audit --omit=dev` could not reach `registry.npmjs.org` inside the offline sandbox; must run cleanly in GitHub Actions CI before release.
2. **External Penetration Testing & Staging Managed PostgreSQL TLS Audit:** Third-party pentest, Managed PostgreSQL connection security confirmation, and HTTPS HSTS validation remain pending live cloud provisioning.
3. **DPDP Legal Sign-Off Pending:** Draft Privacy Policy & Terms notices require qualified Indian legal counsel review before removing draft warnings.
