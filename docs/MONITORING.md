# GroundTruth AI – Monitoring & Error Tracking Guide

## 1. Privacy Rules for Logs & Telemetry
Logs and monitoring payloads MUST NEVER record passwords, Bearer JWTs, citizen phone numbers, email addresses, or uploaded image payloads.
- Request paths are stripped of query strings before metric storage (`MonitoringService.sanitizePath`).
- Frontend `ErrorBoundary` and `window.onerror` handlers forward only `{ eventType: "FRONTEND_RUNTIME_ERROR", route: location.pathname, errorName }` to `POST /api/v1/monitoring/client-event`.

## 2. Health & Probe Endpoints
| Endpoint | Purpose | Success Condition |
| :--- | :--- | :--- |
| `GET /api/v1/health` | Full diagnostics summary | `200 OK` (`status: UP`, DB & integration summary) |
| `GET /api/v1/health/live` | the hosting platform / container liveness probe | `200 OK` (`status: UP`) |
| `GET /api/v1/health/ready` | Traffic readiness gate | `200 OK` only when DB ping `CONNECTED` and `maintenanceMode == false`; `503` otherwise |
| `GET /api/v1/admin/monitoring` | Admin telemetry & alerts | Authenticated `REVIEWER` / `CITY_ADMIN` / `PLATFORM_ADMIN` |

## 3. Tracked Metrics & Active Alerts
- **Backend Latency & Slow Requests:** Tracked via `WebConfig` `HandlerInterceptor` (`averageResponseTimeMs`, `totalRequestCount`, `slowRequestCount > 1000ms`).
- **Errors & Failures:** `apiErrorCount`, `server5xxCount`, `aiFailureCount`, `uploadFailureCount`, `mapTileFailureCount`, `frontendErrorCount`, `notificationFailureCount`.
- **Automated Alerts:** `DATABASE_NOT_CONFIGURED`, `API_5XX_ERRORS` (`CRITICAL`), `AI_PROVIDER_FAILURES`, `UPLOAD_FAILURES_DETECTED`, and `MAP_TILE_FAILURES`.
