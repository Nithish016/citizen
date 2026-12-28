# AI Model Monitoring & Governance

**Endpoints:**  
- `GET /api/v1/admin/intelligence/model-evaluation`  
- `GET /api/v1/admin/intelligence/model-version`  
- `POST /api/v1/admin/intelligence/model-version` (`CITY_ADMIN`, `PLATFORM_ADMIN`)

## 1. Tracked Telemetry
- **Model Version Tracking:** Tracks active AI provider, active model identifier, and safe rollback options (`gemini-2.5-flash`, `gpt-4o-mini`, `placeholder`) without exposing API keys in frontend code.
- **Confidence Distribution:** Buckets AI runs across `low (<0.5)`, `medium (0.5–0.8)`, and `high (>0.8)`, alongside explicit warning that model confidence is never equal to verified accuracy.
- **Data Drift Indicator:** Compares recent 7-day mean confidence against prior 7-day mean confidence (`DRIFT_DETECTED` when shift `> 0.15`, `STABLE` when consistent, `INSUFFICIENT DATA` below 3 recent & 3 prior runs).
- **Operator Rollback:** Authorized admins can switch or roll back the active advisory model cleanly with immutable `AI_MODEL_VERSION_CHANGED` entries in `audit_logs`.
