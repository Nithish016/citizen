# Emerging Issue Detection Engine

**Endpoint:** `GET /api/v1/admin/intelligence/overview`

## 1. Detection Methodology
- Compares rolling **last 7 days** against the **prior 7-day baseline** per civic category (`POTHOLE_ROAD`, `BLOCKED_DRAINAGE`, `WATER_LEAKAGE`, `GARBAGE`, `BROKEN_STREETLIGHT`, `OTHER_INFRASTRUCTURE`).
- Flags a potential emerging spike when `recentCount >= 2` and `baselineCount == 0` OR `recentCount >= 1.5 * baselineCount`.
- Detects spatial recurring zones (`~450m` grid binning with `densityCount >= 2` and tracks `unresolvedCount`).

## 2. Safeguards Against Misrepresentation
- Every signal is tagged `patternLabel = "POTENTIAL_PATTERN_NOT_CONFIRMED_EMERGENCY"` with an explicit `uncertaintyNote`.
- Findings never trigger automatic emergency dispatches or mark incidents confirmed without human review.
