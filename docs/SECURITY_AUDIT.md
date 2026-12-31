# GroundTruth AI — Comprehensive Security Audit (Phase 19)

**Scope:** GroundTruth AI Web Application (`frontend/` React + Vite, `backend/` Java 21 + Spring Boot, Managed PostgreSQL, Leaflet OSM-compatible mapping).  
**Important Rule:** No legal certification or full external penetration test approval is claimed; remaining cloud-environment checks are explicitly listed below.

---

## 1. Audited Domains & Controls Verified in Code

| Domain | Mechanism Audited | Findings & Remediations Applied |
| :--- | :--- | :--- |
| **Authentication & JWT** | `JwtService`, `JwtAuthenticationFilter`, `ProductionConfigValidator` | HS256/HMAC SHA signing key (`>= 256` bits enforced in `prod`/`staging` by `ProductionConfigValidator`); dev fallback blocked in prod; stateless JWT claims include `uid`, `role`, `cityId`; frontend clears expired token on HTTP `401`. |
| **Password Policy & Hashing** | `AuthDtos.RegisterRequest`, `SecurityConfig.passwordEncoder()` | BCrypt work factor **`12`**. **Fixed in Phase 19:** Strengthened password validation to require `>= 8` characters with at least one letter and one numeric digit (`^(?=.*[A-Za-z])(?=.*\d).{8,100}$`). |
| **Brute-Force Protection** | `AuthService`, `RateLimitingFilter`, `MonitoringService` | **Fixed in Phase 19:** Added per-email brute-force tracking (`MAX_FAILED_ATTEMPTS=5` within `5m` triggers temporary account lockout), IP-scoped rate limiting (`RATE_LIMIT_AUTH_PER_MIN=20`, `RATE_LIMIT_REPORT_PER_MIN=10`), and sanitized telemetry (`authFailureCount`, `rateLimitHitCount`, `suspiciousRequestCount`) with zero passwords/tokens logged. |
| **RBAC & City Isolation** | `SecurityConfig`, `CityAccessValidator`, `@PreAuthorize` | Enforces 4 distinct roles (`CITIZEN`, `REVIEWER`, `CITY_ADMIN`, `PLATFORM_ADMIN`); `/register` hardcodes `Role.CITIZEN` preventing self-escalation; `REVIEWER`/`CITY_ADMIN` are rejected (`403`) on cross-city reports, incidents, intelligence, wards, or evidence originals. |
| **File Upload & Media Security** | `StorageService`, `EvidenceController` | Validates non-empty payload, `10 MB` cap, allowlist (`image/jpeg`, `image/png`, `image/webp`), `ImageIO` decodability check, path-traversal filename normalization, EXIF/GPS stripping via RGB re-encoding, and private `/originals` storage guarded by authority role + city match. **Fixed in Phase 19:** Wired pre-validation rejections (`EMPTY_FILE`, `FILE_TOO_LARGE`, `UNSUPPORTED_MIME`, `CORRUPT_OR_NON_IMAGE`) into `MonitoringService.recordUploadRejection`. |
| **CORS & Security Headers** | `SecurityConfig.securityFilterChain` & `corsConfigurationSource` | Production blocks wildcard `*` origins; CSP, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy` configured. **Fixed in Phase 19:** Added HSTS (`max-age=31536000; includeSubDomains`) and `Permissions-Policy` (`geolocation=(self), camera=(self), microphone=()`). |
| **Error Handling & Secrets** | `GlobalExceptionHandler`, `application*.properties`, `env.js` | Unhandled exceptions return generic safe message without stack traces; AI, storage, and PostgreSQL secrets remain exclusively server-side (`VITE_*` variables contain public API base & tile settings only). |

---

## 2. Dependency Audit Status & Remaining Security Risks

1. **Offline Dependency Scan Limitation:** Running `npm audit --omit=dev` inside this workspace failed to connect to `https://registry.npmjs.org` (`ENOTFOUND` — sandbox has no external network). Run `npm audit --omit=dev` and OWASP Dependency-Check / Maven vulnerability scanning inside GitHub Actions CI/CD before live launch.
2. **In-Memory Rate Limit & Lockout Scope:** `RateLimitingFilter` and `AuthService.loginTrackers` run in-process (`ConcurrentHashMap`), which is suitable for single-instance deployment; horizontal multi-instance scaling will require moving rate-limit buckets and lockout state to shared Redis.
3. **Production Infrastructure Checks Pending Provisioning:** Live `DATABASE_URL` TLS user-privilege review, production static frontend host origin locking in `CORS_ALLOWED_ORIGINS`, and independent third-party penetration testing remain pre-launch operational requirements.
