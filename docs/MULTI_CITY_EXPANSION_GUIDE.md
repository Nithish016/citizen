# GroundTruth AI — India-Wide Multi-City Expansion Guide

**Launch Strategy:** Hyderabad-first (`hyd-in`), expanding across Indian cities (`blr-in`, `che-in`, `mum-in`, `del-in`, `pun-in`, and newly onboarded cities) via configuration without rewriting core backend logic.  
**Product Scope:** Web Application Only (React + Vite, Java 21 + Spring Boot modular monolith, Supabase PostgreSQL, Leaflet OSM-compatible mapping).

---

## 1. Geographic & Ward Dataset Standards

- **Coordinate Order:** All JPA `@Embeddable GeoJsonPoint`, `boundingBox` (`[minLng, minLat, maxLng, maxLat]`), and GeoJSON `Polygon` / `MultiPolygon` boundaries strictly use **`[longitude, latitude]`** order.
- **No Fabricated Boundaries:** GroundTruth AI never invents municipal ward polygons, ward IDs, or agency contacts. City Administrators or Platform Administrators upload verified ward geometries and record the authoritative `boundarySource` reference via:
  - `POST /api/v1/cities/{cityId}/wards` (supports `code`, `name`, `zone`, `lat`, `lng`, verified `boundaryGeoJson`, `boundarySource`)
  - `PATCH /api/v1/cities/{cityId}/config` (supports `boundarySource`, `boundaryGeoJson`, `boundingBox`, `defaultLanguage`, `supportedLanguages`, `reportingInstructions`)
- **Explicit City Validation on Submission (`ReportService`):** Reports submitted against an unconfigured or inactive `cityId` are **rejected** cleanly—never silently reassigned to Hyderabad or another city.

---

## 2. City-Level Security & Isolation

- Every operational collection (`reports`, `incidents`, `evidence`, `incident_updates`, `notifications`, `audit_logs`, `wards`, `departments`, `ai_analyses`, `duplicate_suggestions`) carries `cityId`.
- `CityAccessValidator` enforces city scoping across all authority endpoints (`/api/v1/admin/*`, `/api/v1/cities/{cityId}/*`, `/api/v1/reports/{id}`, `/api/v1/incidents/{id}/*`):
  - `REVIEWER` and `CITY_ADMIN` tokens may inspect private evidence, manage wards/departments/categories, view readiness/analytics, and review audit logs **only for their assigned `cityId`** (`403 Forbidden` otherwise).
  - `PLATFORM_ADMIN` manages cities globally (`POST /api/v1/cities`, `PATCH /api/v1/cities/{cityId}/status`, cross-city expansion readiness).
- Public APIs omit personal emails, phone numbers, and raw private upload URLs, and apply location approximation where privacy requires it.

---

## 3. India-Ready Localization Architecture

- Supported UI resource dictionaries (`frontend/src/i18n/translations.js`): **English (`en`), Telugu (`te`), Hindi (`hi`), Tamil (`ta`), Kannada (`kn`), Marathi (`mr`), Bengali (`bn`), and Malayalam (`ml`)**, plus localized Indian date/number formatting (`en-IN`, `te-IN`, `hi-IN`, etc.).
- Per-city default and supported languages are configurable on `City` (`defaultLanguage`, `supportedLanguages`), and AI triage prompt language is configurable server-side (`AI_PROMPT_LANGUAGE`).
- Legal/privacy notices and emergency guidance (`112`, official municipal disclaimers) must undergo human review before localized publication—do not rely on unreviewed machine translations.

---

## 4. Scalability Evaluation (Modular Monolith)

- **Why Modular Monolith Remains Appropriate:** Keeping authentication, citizen reporting, Evidence Fusion, AI intelligence, multi-city configuration, analytics, and expansion modules inside a single Spring Boot application avoids cross-service network serialization and operational sprawl until actual city traffic justifies service extraction.
- **Database Indexing (`supabase_schema.sql`):** `PostgreSQL bounding-box & Haversine` geospatial indexes plus `cityId` indexes and compound `(cityId, code)` / `(cityId, category)` indexes handle bounded city queries cleanly.
- **Caching & Bounded Queries:**
  - Public, non-sensitive lookups (`cities`, `cityWards`, `publicCityStats`) use Spring `@Cacheable` with explicit `@CacheEvict` on admin updates.
  - Private/citizen-scoped queries are never cached in shared caches.
  - API pagination is bounded (`maxPageSize = 100`, map endpoint capped at `200`).
- **Async Processing & Rate Limiting:** AI inference supports async execution (`POST /api/v1/reports/{id}/analyze-async`), per-city daily AI budget caps (`AI_DAILY_LIMIT_PER_CITY`), and per-IP/route rate limits (`RateLimitingFilter`).

---

## 5. Expansion Readiness Workflow (`/admin/expansion`)

Before toggling `active=true` or `pilotActive=true` for a new Indian city (`PLATFORM_ADMIN`), verify every prerequisite reported by `GET /api/v1/admin/expansion/readiness`:
1. GeoJSON center `[lng, lat]` & bounding box validated.
2. Verified ward dataset (`wards > 0`) or documented boundary source configured.
3. Local civic departments created under `cityId`.
4. At least one active `CITY_ADMIN` and `REVIEWER` provisioned for that `cityId`.
5. Data retention schedule configured (`>= 30` days) and verified post-deploy indexes checked.
