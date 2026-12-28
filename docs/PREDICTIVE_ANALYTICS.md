# Predictive Civic Analytics & Statistical Baselines

**Endpoint:** `GET /api/v1/admin/intelligence/predictions`

## 1. Honest Insufficient-Data Guardrail
- Requires at least **`10` reports** spanning **`14+` days** in the target city before emitting any numeric projection.
- Otherwise returns `"Insufficient data for reliable prediction."` with actual sample count and historical span.

## 2. Baseline Model, Validation & Uncertainty
- **Baseline:** Weighted 7-day moving average (`0.65 * last7 + 0.35 * prev7`) overall and per category.
- **Validation:** 7-day walk-forward holdout computes empirical `maeReports` and `rmseReports`.
- **Prediction Intervals:** Computes `[lowerBound, upperBound]` empirical bounds from recent volatility and sample variance.
- **Explicit Limitations:** External events (monsoon rainfall, civic works, municipal crew schedules) are not modeled; correlations do not establish causation. Experimental predictive indicators remain authority-only unless approved for release.
