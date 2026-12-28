# Evidence Fusion & Reviewer Decision Support Improvements

**Endpoints:**  
- `GET /api/v1/incidents/{id}/duplicate-suggestions`  
- `POST /api/v1/incidents/{id}/duplicate-suggestions/{suggestionId}/review`  
- `POST /api/v1/incidents/{id}/merges/{mergeId}/reverse`  
- `GET /api/v1/admin/intelligence/decision-support/{incidentId}`

## 1. Multi-Signal Duplicate Evaluation
Duplicate candidates combine geographic distance, category match, text description similarity, reporting time proximity, and optional image similarity (only when `IMAGE_SIMILARITY_PROVIDER` is configured). Suggestions never merge automatically (`autoMergeEnabled = false`).

## 2. False-Positive & False-Negative Tracking
Evaluates `REJECTED` suggestions (false positives), `DUPLICATE_REPORT` citizen flags (potential false negatives), and reversed merges against human-reviewed decisions while preserving every original `Report` and `Evidence` record.

## 3. Reviewer Decision Support
For each inspected incident (`AdminIncidentReviewPage`), AI decision support presents nearby 500m context, evidence completeness, pending duplicate cluster counts, and suggested next actions—each paired with supporting evidence, uncertainty notes, and `humanAuthorityRequired = true`.
