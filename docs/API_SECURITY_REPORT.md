# GroundTruth AI — API Security Report

**Base Path:** `/api/v1`  
**Security Architecture:** Stateless JWT Bearer authentication, Spring Security filter chain (`RateLimitingFilter` -> `JwtAuthenticationFilter` -> method-level `@PreAuthorize`), DTO Bean Validation, and `CityAccessValidator`.

---

## 1. OWASP API Security Top 10 Verification Summary

| OWASP API Risk | Verification & Safeguards in GroundTruth AI |
| :--- | :--- |
| **API1: Broken Object Level Authorization (BOLA)** | `ReportService.getReportAuthorized`, `IncidentService`, `EvidenceController.getOriginalEvidence`, `CityAccessValidator.assertCanAccessCity`, and `PredictiveDecisionSupportService` verify caller ownership or matching `cityId` before returning non-public data. Verified by unit/integration tests returning HTTP `403`. |
| **API2: Broken Authentication** | Passwords hashed with BCrypt (`12` rounds), strong password validation (`>=8` chars, letters+numbers), per-email brute-force temporary lockout after 5 consecutive failed logins, and `ProductionConfigValidator` blocking dev JWT fallbacks in `prod`/`staging`. |
| **API3: Broken Object Property Level Authorization** | Dedicated Request DTO records (`RegisterRequest`, `OnboardCityRequest`, `UpdateCityConfigRequest`, etc.) prevent mass assignment; `/auth/register` hardcodes `Role.CITIZEN`. Public map/incident endpoints serialize strictly stripped public DTO maps without email, phone, or `internalNotes`. |
| **API4: Unrestricted Resource Consumption** | `RateLimitingFilter` throttles auth (`20/min`), report submissions (`10/min`), comments/feedback (`15/min`), and client telemetry; file uploads capped at `10 MB` (`25 MB` request cap); pagination clamped (`size <= 100`, map `<= 200`); daily per-city AI call limit (`AI_DAILY_LIMIT_PER_CITY`). |
| **API5: Broken Function Level Authorization** | `/api/v1/admin/**` enforces `@PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")` globally or per method; sensitive admin actions (`users/*/role`, `cities` onboarding, `cities/*/status`, `audit-logs`, `backup-verification`) require `CITY_ADMIN` or `PLATFORM_ADMIN`. |
| **API8: Security Misconfiguration** | Security headers (`CSP`, `X-Content-Type-Options`, `X-Frame-Options: DENY`, `HSTS`, `Permissions-Policy`, `Referrer-Policy`), strict explicit `CORS_ALLOWED_ORIGINS` (wildcards rejected in `prod`), generic `500` error bodies suppressing stack traces. |
| **API9: Improper Inventory Management** | All REST controllers versioned cleanly under `/api/v1/*`; legacy debug endpoints absent; health/readiness cleanly separated (`/api/v1/health`, `/live`, `/ready`). |

---

## 2. Safe Retry Rules (Frontend Client)

- `frontend/src/services/api.js` enforces a `15000ms` request timeout, attaches Bearer JWT and `X-City-Id`, triggers clean session expiration (`groundtruth:session-expired`) on HTTP `401`, and **does not** attach automated Axios retry loops to non-idempotent `POST /reports` or `POST /feedback` calls so duplicate citizen submissions are never accidentally replayed.
