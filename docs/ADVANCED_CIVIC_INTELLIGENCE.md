# Advanced Civic Intelligence Dashboard Architecture

**Scope:** GroundTruth AI Web Application (`AdminIntelligencePage.jsx`, `CivicIntelligenceController.java`, `CivicIntelligenceService.java`, `PredictiveDecisionSupportService.java`)

## 1. Real-Data Analytics Views
All charts and counters query live MongoDB collections (`incidents`, `reports`, `evidence`, `wards`, `ai_analyses`, `duplicate_suggestions`, `incident_reviews`) scoped strictly by `cityId`:
- **Category-wise distribution (`byCategory`)** and **verified ward distribution (`wardDistribution`)** matched exclusively against verified `Ward` records.
- **Time-series trend (`timeSeries`)**, **unresolved incident trend (`unresolvedTrends`)**, **human verification trend (`verificationTrends`)**, and **evidence-backed resolution trend (`resolutionTrends`)** distinguishing `RESOLVED` incidents with `RESOLUTION_PROOF` evidence from unverified closures.
- **Dimensional Filtering:** Date range (`fromDate`, `toDate`), `category`, verified `wardId`, and `status`.

## 2. Observed Facts vs Forecasts Separation
Observed historical counts are rendered cleanly apart from statistical projections. Multi-city aggregated comparisons (`GET /api/v1/admin/intelligence/city-comparison`) evaluate each city strictly on its own dataset without cross-city interpolation.
