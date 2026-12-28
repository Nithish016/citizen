# GroundTruth AI — Citizen Privacy & Personal Data Inventory

**Scope:** Supabase PostgreSQL collections, media storage, telemetry logs, and public API responses across GroundTruth AI.  
**Notice:** This technical inventory supports privacy reviews and DPDP readiness assessments; it does not constitute formal legal advice.

---

## 1. Personal Data Inventory by Store

| Collection / Store | Personal / Sensitive Fields Stored | Processing Purpose | Access & Minimization Rules |
| :--- | :--- | :--- | :--- |
| **`users`** | `fullName`, `email`, `phone` (optional), `passwordHash` (BCrypt-12), `cityId`, `preferredLanguage`, `privacyConsentAt` | Account authentication, role/city scoping, user language preference, consent timestamp | Never returned in public map/incident/transparency APIs; excluded from exports; deleted/anonymized via `/api/v1/privacy/account`. |
| **`reports`** | `reporterId`, `reporterEmail`, `cityId`, `wardId`, `description`, GeoJSON `[lng, lat]` | Recording citizen civic issue submissions and corroboration | Only reporter or authorized same-city reviewer/admin can inspect raw `Report`; deleted/anonymized reports excluded from evaluation metrics. |
| **`evidence`** | `uploaderId`, `originalFilename`, `sanitizedFilename`, `sha256Hash` | Storing civic photos & resolution proof | Public `GET /api/v1/evidence/{id}/file` serves **only EXIF-stripped sanitized JPEG**; `/original` requires authority role + city match. |
| **`incidents`** | `contributorIds`, `assignedReviewerEmail`, `verifiedBy`, `internalNotes`, GeoJSON `[lng, lat]` | Consolidated civic incident tracking & auditability | Public feeds/maps strip `contributorIds`, `internalNotes`, and operator emails (`publicSafeOnly`), rounding public coordinates when marked approximate. |
| **`community_feedback` & `privacy_requests`** | `userId`, `cityId`, `comment`/`details`, `adminResponse` | Citizen usability/AI feedback and correction/deletion requests | Visible only to submitting user or city-scoped authorities. |
| **`notifications` & `audit_logs`** | `userId`, `actorId`, `actorEmail`, `actorRole`, `cityId`, `details` | Status alerts and immutable administrative audit trail | Scoped to target user/city; no passwords or JWTs permitted. |
| **`MonitoringService` (in-memory telemetry)** | Path pattern (query stripped), HTTP status/latency, anonymized event summary | Operational alerting & error monitoring | Passwords, JWT tokens, uploaded file bytes, emails, and phone numbers are strictly prohibited. |

---

## 2. Privacy Safeguards Enforced in Code

- **No Government ID Collection:** Registration never asks for Aadhaar, PAN, passport, or driver's license numbers.
- **EXIF Metadata Removal:** `StorageService.sanitizeAndOptimize` decodes and re-renders images onto a clean RGB canvas (`jpg`) removing embedded camera serials, timestamps, and EXIF GPS headers.
- **Configurable Retention & Erasure:** City retention defaults to `retentionDays = 365` (configurable `30–3650` days via `PATCH /api/v1/cities/{cityId}/retention`). Citizens can trigger immediate account anonymization/deletion (`DELETE /api/v1/privacy/account`) or submit correction/deletion requests (`/transparency`).
