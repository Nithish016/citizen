# GroundTruth AI – API & Developer Platform Documentation

## 1. Versioning & Base URL
- All REST endpoints are versioned under `/api/v1`.
- Standard JSON response envelope (`ApiResponse<T>`):
```json
{
  "success": true,
  "message": "OK",
  "data": { },
  "timestamp": "2026-12-27T14:30:00Z"
}
```

## 2. Authentication & Access Management
- **Citizen & Authority Users:** Bearer JWT via `POST /api/v1/auth/login` or `POST /api/v1/auth/register`. Include `Authorization: Bearer <token>`.
- **Developer API Keys:** Created by `CITY_ADMIN` or `PLATFORM_ADMIN` (`POST /api/v1/admin/developer/keys`), scoped strictly to `cityId`. Raw keys (`gt_dev_...`) are shown once on creation and stored exclusively as SHA-256 hashes.
- **External Integrations & Webhooks:** Webhooks registered via `POST /api/v1/admin/developer/webhooks` require HTTPS and remain `DISABLED_UNTIL_APPROVED` until formal partner and credential review.

## 3. Rate Limits
- Auth endpoints (`POST /api/v1/auth/login`, `/auth/register`): default `20 req/min` (`RATE_LIMIT_AUTH_PER_MIN`).
- Citizen report submission (`POST /api/v1/reports`): default `10 req/min` (`RATE_LIMIT_REPORT_PER_MIN`).
- Public feedback, client telemetry, and incident comments (`POST`): default `15 req/min` (`RATE_LIMIT_FEEDBACK_PER_MIN`).
- Exceeded limits return HTTP `429 Too Many Requests` with `Retry-After: 60`.

## 4. Pagination & Error Format
- Paginated list endpoints accept `?page=0&size=20` (server clamps `size` cleanly to `[1, 100]`).
- Error responses use HTTP status codes `400`, `401`, `403`, `404`, `405`, `409`, `413`, `415`, `429`, `502`, `503`, and `500` with `{"success": false, "message": "...", "data": null}`.

## 5. Integration Examples

### Query Public City Transparency Metrics
```bash
curl -s "https://api.groundtruth.example/api/v1/public/cities/hyd-in/stats"
```

### Register a Future Webhook Receiver (Admin Scope)
```bash
curl -X POST "https://api.groundtruth.example/api/v1/admin/developer/webhooks" \
  -H "Authorization: Bearer <ADMIN_JWT>" \
  -H "Content-Type: application/json" \
  -d '{"cityId":"hyd-in","targetUrl":"https://partner.example.org/webhooks/groundtruth","events":["INCIDENT_VERIFIED"]}'
```
