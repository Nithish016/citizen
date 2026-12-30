# GroundTruth AI — Performance Audit

**Scope:** Vite Production Bundle, Route Code-Splitting, Image Optimization, PostgreSQL Indexing, Caching, and Query Bounding.

---

## 1. Measured Frontend Production Bundle (`npm run build`)

Actual observed Vite build output (`vite v7.3.8`, `9.34s` build time):
- **Core Entry Shell (`index-*.js`):** `123.05 kB` (`43.54 kB` gzip)
- **Vendor Split Chunks:**
  - `vendor-react`: `181.44 kB` (`59.87 kB` gzip)
  - `vendor-maps` (Leaflet + clustering): `189.33 kB` (`53.71 kB` gzip)
  - `vendor-charts` (Recharts): `423.22 kB` (`114.11 kB` gzip)
- **Route-Based Lazy Loading (`React.lazy` in `App.jsx`):** Every citizen and admin page (`AdminPilotOpsPage` 19.88 kB, `PilotEvaluationPage` 17.18 kB, `AdminIntelligencePage` 12.91 kB, `CitiesPage` 6.96 kB, `LandingPage` 5.58 kB, etc.) is lazily split so initial citizen page loads do not download admin dashboards or charts unnecessarily.

---

## 2. Backend & Media Performance Safeguards

- **Server-Side Pagination & Caps:** Public/admin list endpoints clamp page sizes (`size <= 100`), map markers cap at `200`, and Leaflet marker clustering renders large marker sets cleanly.
- **Image Optimization:** `StorageService.sanitizeAndOptimize` downscales oversized photos (`MAX_IMAGE_DIMENSION = 1920`) and re-encodes as compressed JPEG (`Cache-Control: public, max-age=3600` on `/api/v1/evidence/{id}/file`).
- **Public Read Caching:** Spring `@Cacheable` caches non-sensitive `cities`, `cityWards`, and `publicCityStats` with explicit `@CacheEvict` on admin mutations.
- **PostgreSQL Indexes (`postgres_schema.sql`):** Compound indexes on `cityId`, unique reference/incident codes, and `PostgreSQL bounding-box & Haversine` GeoJSON indexes support city-scoped geospatial queries without collection scans.
- **Observed Bottleneck / Follow-Up:** High-volume analytics methods (`PilotEvaluationService`, `CivicIntelligenceService`) currently filter in-memory lists retrieved per `cityId`; as report volume grows past tens of thousands per city, migrate date/category filters into native PostgreSQL SQL queries (`PostgreSQL native queries`) and benchmark with real Managed PostgreSQL datasets.
