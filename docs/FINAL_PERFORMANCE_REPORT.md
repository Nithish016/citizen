# GroundTruth AI — Final Performance Report

**Measurements Verified From Final Phase 20 Vite Build & JAR Verification:**

---

## 1. Frontend Build & Loading Metrics (`npm run build`)

- **Build Tooling:** `vite v7.3.8`, `2179` modules transformed cleanly in **`15.90s`**.
- **Core App Shell (`index-*.js`):** `123.05 kB` raw / **`43.54 kB` gzip**.
- **Vendor Chunks:**
  - `vendor-react`: `181.44 kB` (`59.87 kB` gzip)
  - `vendor-maps` (Leaflet + `leaflet.markercluster`): `189.33 kB` (`53.71 kB` gzip)
  - `vendor-charts` (Recharts): `423.22 kB` (`114.11 kB` gzip)
- **Route Splitting:** All citizen and admin views use `React.lazy`, preventing non-admin users from loading chart libraries or admin pages upfront.

---

## 2. Backend Scalability, Caching & Indexing

- **Startup Latency:** Packaged Spring Boot JAR started on embedded Tomcat in **`8.802s`** locally (without Supabase PostgreSQL latency).
- **Pagination & Query Bounds:** All public/admin listings clamp `size <= 100`; map incident view caps at `200`; Leaflet clustering handles dense map markers cleanly.
- **Caching:** Public non-sensitive lookups (`cities`, `cityWards`, `publicCityStats`) use Spring `@Cacheable` with explicit cache eviction on config changes.
- **Media Optimization:** `StorageService` caps image dimensions at `1920px`, compresses to sanitized JPEG, and serves sanitized photos with 1-hour public cache headers.
- **Database Indexes:** `supabase_schema.sql` defines `PostgreSQL bounding-box & Haversine` GeoJSON `[lng, lat]` indexes and `cityId`-scoped compound indexes across core collections.
- **Scale Bottleneck Noted:** Multi-collection analytics services (`PilotEvaluationService`, `CivicIntelligenceService`) currently filter in-memory per-city datasets; once city datasets exceed ~50,000 documents, migrate date/category filters into native PostgreSQL SQL queries and measure live p95 query timings on Supabase PostgreSQL.
