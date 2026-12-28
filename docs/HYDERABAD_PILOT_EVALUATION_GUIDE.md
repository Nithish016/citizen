# GroundTruth AI — Hyderabad Pilot Evaluation & Impact Measurement Guide

**Pilot City:** Hyderabad, Telangana, India (`hyd-in`)  
**Scope:** Phase 16 real-data evaluation framework across `PilotEvaluationService`, `CivicIntelligenceService`, `PilotOperationsService`, and the web admin evaluation dashboards (`/admin/pilot-evaluation`, `/admin/data-quality`, `/admin/model-evaluation`).

---

## 1. Core Integrity & Governance Rules

1. **Zero Fabricated Metrics:** Every KPI reads directly from PostgreSQL records (`reports`, `incidents`, `wards`, `ai_analyses`, `duplicate_suggestions`, `incident_reviews`, `evidence`, `community_feedback`). Empty or below-threshold samples explicitly display `NOT ENOUGH DATA` or `INSUFFICIENT DATA`.
2. **Independence From External Municipal Action:** Verified status confirms GroundTruth AI human review of citizen evidence. No GHMC or municipal integration is implied. Fixed/resolved claims require linked `RESOLUTION_PROOF` `Evidence`; `RESOLVED` incidents without proof are excluded from evidence-backed resolution claims and tracked separately.
3. **Human Authority Over AI & Evidence Fusion:** AI classification, confidence, and duplicate suggestions remain strictly advisory (`autoMergeEnabled = false`). Confidence scores are never presented as verified accuracy.
4. **Anti-Double-Counting & Data Hygiene:**
   - Records are deduplicated by document ID.
   - Merged duplicate shadow incidents (`mergedIntoIncidentId != null`) are excluded from canonical incident counts, rejection denominators, and evidence-backed resolution totals.
   - Deleted, anonymized, or invalid reports (`status` in `DELETED`, `ANONYMIZED`, `INVALID`) are excluded cleanly.
   - All exports strip citizen emails, user IDs, phone numbers, and raw media references (`piiStripped = true`).
5. **Non-Ranking Reviewer Operations:** Queue capacity metrics (`totalPendingQueue`, `averageHoursToFirstReview`, `averageReviewCompletionHours`, `reopenedIncidentsCount`) measure operational load—individual reviewers are never ranked publicly (`publicRankingDisabled = true`).

---

## 2. Endpoint Reference

| Endpoint | Role Access | Capabilities |
| :--- | :--- | :--- |
| `GET /api/v1/admin/pilot-evaluation/summary` | `REVIEWER`, `CITY_ADMIN`, `PLATFORM_ADMIN` | Full Phase 16 evaluation payload with `fromDate`, `toDate`, `category`, `wardId`, `status` filters + `metricDefinitions` |
| `GET /api/v1/admin/pilot-evaluation/export` | `REVIEWER`, `CITY_ADMIN`, `PLATFORM_ADMIN` | Anonymized JSON export of filtered evaluation metrics |
| `GET /api/v1/admin/pilots/quality-metrics` | `REVIEWER`, `CITY_ADMIN`, `PLATFORM_ADMIN` | Filtered Report Quality metrics (`missingOrUnusableEvidence`, `incorrectCategorySuggestions`, `incorrectLocationFlags`) |
| `GET /api/v1/admin/pilots/reviewer-analytics` | `REVIEWER`, `CITY_ADMIN`, `PLATFORM_ADMIN` | Filtered workload & resolution timing metrics (`averageCompletionHours`, `reopenedIncidents`, `publicRankingDisabled: true`) |
| `GET /api/v1/admin/intelligence/model-evaluation` | `REVIEWER`, `CITY_ADMIN`, `PLATFORM_ADMIN` | AI run stats, `confidenceDisclaimer`, gated Precision/Recall/F1 matrix, Evidence Fusion TP/FP/Reversed stats |
| `POST /api/v1/feedback` | Authenticated users | Accepts `EXPERIENCE_RATING`, `STATUS_UPDATE_FEEDBACK`, `USABILITY_FEEDBACK`, `INCORRECT_AI`, `INCORRECT_LOCATION`, `DUPLICATE_REPORT`, `SUGGESTION`, `INAPPROPRIATE_CONTENT` |

---

## 3. Calculation Definitions & Sample Gating

- **Valid Civic Report %:** `((Canonical incidents - REJECTED incidents) / Canonical incidents) * 100`
- **Incomplete Report %:** `(Clean reports missing >=15-char description, GPS/manual location, or evidence / Clean reports) * 100`
- **Evidence-Backed Resolution Rate %:** `(Canonical RESOLVED incidents with >=1 RESOLUTION_PROOF Evidence / Canonical incidents) * 100`
- **AI Precision / Recall / F1:** Calculated per `AICategory` strictly using completed AI classifications paired with human-verified (`verified = true`) or human-reviewed (`IncidentReview`) incidents. Returns `NOT ENOUGH DATA` / `INSUFFICIENT DATA` when `humanLabelledSampleSize < 5`.
- **Evidence Fusion False-Positive Rate %:** `(Human-REJECTED duplicate suggestions / (ACCEPTED + REJECTED suggestions)) * 100`. Citizen `DUPLICATE_REPORT` flags and reversed merges are reported alongside as false-negative / reversal indicators.
