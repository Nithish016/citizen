# GroundTruth AI — India-Wide Multi-City Expansion Readiness

**Architectural Verdict:** Software architecture **SUPPORTS** India-wide expansion across multiple states and languages cleanly via configuration without backend rewrites (`MultiCityExpansionService`, `CityController`, `CityBootstrapRunner`, `translations.js`).  
**Operational Rule:** Additional Indian cities (`blr-in`, `che-in`, `mum-in`, `del-in`, `pun-in`, and future onboarded cities) MUST remain inactive for pilots until local readiness prerequisites are verified.

---

## 1. Multi-City Capabilities Verified in Code

- **City Data Model (`City`):** Supports unique `cityId`, `name`, `state`, `country`, `incidentPrefix`, `defaultLanguage`, `supportedLanguages`, `enabledCategories`, `center` (`[lng, lat]`), `boundingBox`, verified `boundaryGeoJson`, `boundarySource`, `reportingInstructions`, `retentionDays`, `active`, and `pilotActive`.
- **Citizen Discovery & Safe Submission Guard:** `/cities` (`CitiesPage.jsx`) supports city search, displays active/pilot badges and city reporting instructions, switches active map/report city context cleanly, shows an explicit *"City Not Yet Supported"* notice when absent, and `ReportService` rejects submissions targeting unknown or inactive cities instead of silently defaulting to Hyderabad.
- **City-Level Isolation & Platform Oversight:** `CityAccessValidator` restricts `REVIEWER` and `CITY_ADMIN` access strictly to their assigned `cityId` (`403` cross-city, verified by unit & controller tests), while `PLATFORM_ADMIN` manages global onboarding (`POST /api/v1/cities`), launch status toggles (`PATCH /api/v1/cities/{cityId}/status`), and aggregated cross-city comparisons (`GET /api/v1/admin/intelligence/city-comparison`).
- **India-Ready Localization:** Configurable EN, TE, HI, TA, KN, MR, BN, ML dictionaries + locale-aware date/number formatters (`translations.js`, `formatters.js`). Unreviewed machine translations are prohibited for legal/emergency notices.
- **Expansion Readiness Gate (`/admin/expansion`):** Automated readiness checks refuse to mark any unconfigured city `READY_FOR_PILOT` (`NOT_READY` until center/bounds, verified wards or boundary source, local departments, assigned reviewers, assigned city admin, and retention policy are all configured).
