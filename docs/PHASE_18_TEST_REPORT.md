# GroundTruth AI — Phase 18 Test & Validation Report

**Scope:** Phase 18 (Advanced AI Intelligence, Emerging Pattern Detection, Hotspot Analytics, Statistical Forecasting, Reviewer Decision Support, Model Drift & Rollback, Multi-City Isolation)  
**Product Scope:** Web Application Only (React + Vite, Java 21 + Spring Boot, Supabase PostgreSQL, Leaflet OSM-compatible mapping).

---

## 1. Executed Test Suites & Build Checks

| Suite / Check | Command Executed | Actual Observed Result |
| :--- | :--- | :--- |
| **Backend Unit & Integration Tests** | `.\mvnw.cmd -o test` (`backend/`) | **PASS** — **50 tests run, 0 failures, 0 errors, 0 skipped** across 14 test classes including `PredictiveIntelligencePhase18Test` (3 new tests), `MultiCityExpansionPhase17Test` (3), `PilotEvaluationPhase16Test` (3), `Phase12IntelligenceTest` (2), `SecurityAndControllerIntegrationTest` (7), `AiResponseParserAndClientTest` (6), `DuplicateDetectionAndFusionTest` (4), `StorageAndSanitizationTest` (2), and others. |
| **Backend Production JAR Build** | `.\mvnw.cmd -o package -DskipTests` | **PASS** — Built executable `backend/target/groundtruth-api-0.1.0-SNAPSHOT.jar`. |
| **Frontend Workflow & UI Tests** | `npm test` (`vitest run` in `frontend/`) | **PASS** — **1 test file (`GroundTruthWorkflows.test.jsx`), 14 tests passed, 0 failed, 0 skipped**, including `AdminIntelligencePage` (insufficient-data guard, emerging potential patterns, city comparison) and `AdminModelEvaluationPage` (version, drift, confidence distribution, rollback controls). |
| **Frontend Production Bundle** | `npm run build` (`vite build`) | **PASS** — Built code-split production assets in `frontend/dist/` in **8.38s**. |
| **Live JAR Runtime Endpoint Security Probe** | Packaged JAR on `--server.port=8089` | **PASS** — `BOOTED=True`; unauthenticated probes to `/api/v1/admin/intelligence/overview`, `/api/v1/admin/intelligence/decision-support/inc-1`, `/api/v1/admin/intelligence/model-version`, and `/api/v1/admin/intelligence/city-comparison` all returned **HTTP 401**. |

---

## 2. Verified Functional & Security Coverage

- **Insufficient Data Guard:** Verified in both `Phase12IntelligenceTest` and `PredictiveIntelligencePhase18Test` + Vitest UI tests that sparse datasets (`< 10` reports or `< 14` historical days) return `INSUFFICIENT DATA` status with message `"Insufficient data for reliable prediction."` rather than fabricating numbers.
- **Time-Based Forecast Validation & Prediction Intervals:** Verified weighted baseline forecasting computes 7-day walk-forward holdout `maeReports` / `rmseReports`, prediction intervals (`lowerBound`, `expected`, `upperBound`), and per-category projections when adequate history exists.
- **Emerging Issue Labeling & Public Privacy:** Verified emerging spikes carry `patternLabel = "POTENTIAL_PATTERN_NOT_CONFIRMED_EMERGENCY"` and public hotspot cells suppress singletons (`densityCount < 2`) while rounding spatial coordinates (~450m grid).
- **City-Level Authorization & Human Authority:** Verified `AccessDeniedException` cross-city isolation on `PredictiveDecisionSupportService.getDecisionSupport`, mandatory `humanAuthorityRequired: true` advisory framing, and `AI_MODEL_VERSION_CHANGED` audit logging on model rollback.

---

## 3. Documented Limitations

- **Statistical Baseline Only:** Current forecasts rely solely on platform timestamped reports and ~450m spatial cells; external municipal interventions, rainfall, roadworks, and festival schedules are not modeled.
- **Experimental Forecasting Gate:** Predictive indicators remain scoped strictly to authorized reviewer/admin consoles and must not be exposed on public citizen dashboards without explicit operational approval and sufficient city-level pilot history.
- **Live Cloud PostgreSQL Load Benchmark:** Production-scale query latency benchmarks depend on provisioning live Supabase PostgreSQL (`DATABASE_URL`) and accumulating multi-week citizen traffic in Hyderabad.
