# GroundTruth AI — Indian DPDP Act, 2023 Readiness Checklist

> **IMPORTANT DISCLAIMER:** GroundTruth AI is **not** declaring statutory legal compliance merely because technical controls and draft documentation exist below. Qualified Indian legal counsel must review all notices, consent flows, retention durations, and processor agreements prior to unrestricted public launch.

---

## 1. Technical Controls Mapped to DPDP Principles

| DPDP Area | Technical Control Implemented | Legal Review Item Pending Sign-Off |
| :--- | :--- | :--- |
| **Notice & Explicit Consent** | `RegisterPage` requires affirmative opt-in (`privacyConsent: true`, persisted as `privacyConsentAt` on `User`). Draft privacy notice displayed on `/onboarding` and `/transparency`. | Qualified legal counsel must finalize approved English and regional-language Privacy Policy & Terms text before removing pre-launch draft warnings. |
| **Purpose Limitation & Minimization** | Only name, email, optional phone, city, and civic issue evidence are collected; no Aadhaar/government ID documents required. | Verify whether optional `phone` should be removed entirely during pilot phases if not operationally required. |
| **Data Principal Rights (Access, Correction, Erasure)** | Self-service authenticated `CORRECTION`/`DELETION` workflow (`POST /api/v1/privacy/requests`, `/transparency`) plus self-service account erasure/anonymization (`DELETE /api/v1/privacy/account`, `/citizen/profile`). | Counsel to verify statutory SLA wording (turnaround days, Grievance Officer contact identity/email) before publication. |
| **Children's Data & Vulnerable Groups** | Platform is general public civic reporting; community guidelines prohibit uploading bystander faces/minors' photos. | Legal counsel to advise on age attestation / parental consent threshold text under applicable DPDP rules. |
| **Storage Retention & Security Safeguards** | BCrypt-12 password hashing, EXIF stripping, city-scoped access control, server-side secrets, configurable per-city retention (`retentionDays = 365`). | Operational verification of automated PostgreSQL retention cleanup execution matching legal retention schedule. |
| **Breach Response Readiness** | Security telemetry (`authFailureCount`, `rateLimitHitCount`, `suspiciousRequestCount`, `server5xxCount`) + `docs/INCIDENT_RESPONSE.md`. | Define statutory notification contact channels (CERT-In / Data Protection Board / affected users) with legal team. |

---

## 2. Sub-Processor / Third-Party Provider Inventory

Configure and execute Data Processing Agreements (DPAs) / terms review with selected production vendors:
1. **Database Hosting:** Managed PostgreSQL (cluster region selection, e.g., Singapore / Mumbai).
2. **Backend Hosting:** Managed JVM cloud host (e.g., the hosting platform).
3. **Frontend Hosting:** static frontend host (static bundle CDN).
4. **Media Storage (if configured):** Cloudinary (`IMAGE_STORAGE_PROVIDER=cloudinary`).
5. **Vision/Text AI Provider (optional, if enabled):** Gemini API or OpenAI API (photos/descriptions transmitted only if `AI_API_KEY` is configured).
6. **Map Tiles & Geocoding:** Policy-compliant OSM-compatible tile provider / geocoder (must prohibit bulk PII transmission).
