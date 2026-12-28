# Civic Hotspot Analytics

**Endpoints:** `GET /api/v1/admin/intelligence/hotspots`, `GET /api/v1/public/cities/{cityId}/hotspots`  
**UI:** [AdminHotspotsPage.jsx](file:///c:/Users/gubba/Downloads/citizen%20app/frontend/src/pages/admin/AdminHotspotsPage.jsx)

## 1. Spatial Binning & Privacy Protections
- Uses ~450m (`0.004` degree) spatial grid aggregation rather than raw citizen reporter coordinates on public maps.
- Public `/public/cities/{cityId}/hotspots` suppresses singleton cells (`densityCount < 2`) (`suppressSingletons = true`, `publicSafeRounded = true`).
- Computes `densityCount`, `unresolvedCount`, `recurringIssueLocation` (`densityCount >= 2`), `dominantCategory`, `maxSeverity`, and normalized `intensity`.
- Supports Leaflet marker clustering, category/severity/date filters, and overlays verified `Ward` boundaries when configured by city administrators.
