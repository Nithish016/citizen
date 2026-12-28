# GroundTruth AI – Authorized Municipal & Government Integration Interfaces

> **Important Status Notice:** GroundTruth AI is an independent citizen civic intelligence platform. No official municipal, state, or central government API integration is active in this codebase. All gateway implementations default to `UnconfiguredMunicipalIntegrations` where `isAuthorized()` explicitly returns `false`.

## 1. Documented Java Integration Interfaces

Located under `backend/src/main/java/com/groundtruth/integration/`:

| Interface | Method(s) | Purpose |
| :--- | :--- | :--- |
| `MunicipalGrievanceGateway` | `systemName()`, `isAuthorized()`, `forwardVerifiedIncident(Incident)` | Forward human-verified civic incidents to an authorized municipal grievance portal once formal credentials and MOU/API agreements exist. |
| `CityDataPlatformPublisher` | `systemName()`, `isAuthorized()`, `publishAggregatedCityMetrics(String, Map)` | Publish strictly anonymized city-level aggregates to an authorized Smart City / Open Data portal. |
| `OfficialNotificationGateway` | `systemName()`, `isAuthorized()`, `sendOfficialUpdate(String, String, String)` | Deliver authorized citizen/department alerts over government-approved SMS/WhatsApp/push channels. |

## 2. Default Runtime Behavior

`UnconfiguredMunicipalIntegrations` (`@Component`) implements all three interfaces:
- `systemName()` returns `"none (no authorized municipal integration configured)"`.
- `isAuthorized()` returns `false`.
- `forwardVerifiedIncident(...)` returns `Optional.empty()`.
- Public status check endpoint: `GET /api/v1/public/integrations/status`.

## 3. Onboarding a Real Authorized Integration

1. Obtain formal written authorization, API documentation, and staging/production credentials from the target municipal body.
2. Store credentials strictly in backend environment variables (never `VITE_*`).
3. Implement a dedicated Spring `@Profile` bean implementing the interfaces above with `@Primary` (or conditional property flag) so `isAuthorized()` returns `true` only when credentials are verified.
4. Record every outbound integration handoff in `audit_logs` via `AuditLogService`.
