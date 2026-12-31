# GroundTruth AI — Round 3 Deployment Readiness

## Verified repository configuration

- The frontend dependency lockfile includes packages that require Node.js 22.22.2 or newer. Use Node.js 22.22.2 locally and in CI.
- The backend production database is Managed PostgreSQL. The backend must receive `DATABASE_URL`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD` as hosting environment variables.
- Keep `JWT_SECRET`, database credentials, AI provider keys, and Cloudinary credentials in the hosting provider's secret environment settings. Never commit them or put them in Vite `VITE_*` variables.
- The deployment config defaults `AI_PROVIDER=placeholder` and `IMAGE_STORAGE_PROVIDER=placeholder`. This allows the application to start without external credentials, but it does not provide real AI image classification or durable cloud image storage. Configure `AI_PROVIDER=gemini` (or `openai`) with a valid server-side `AI_API_KEY` and configure Cloudinary before presenting those integrations as enabled.

## Required deployment checks

1. In the hosting platform, set `APP_ENV=prod`, `SPRING_PROFILES_ACTIVE=prod`, `PORT=8080`, `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, a strong unique `JWT_SECRET` (at least 32 characters), and the exact deployed frontend origin in `CORS_ALLOWED_ORIGINS`.
2. Confirm `GET /api/v1/health` reports `status: UP` and `database.status: CONNECTED`.
3. Confirm `GET /api/v1/health/ready` returns HTTP 200 and the database readiness check succeeds.
4. In static frontend host (`groundtruth-ai-web`), verify `VITE_API_BASE_URL` points to the backend API base URL (`backend/Dockerfile` wires this via `fromService` `BACKEND_PUBLIC_URL`) and set map tile/attribution variables. Do not add backend secrets to `VITE_*` variables.
5. Register a test citizen, submit a report with a real image and map location, then verify the report persists after a backend restart.
6. Submit a second nearby report for the same issue. Verify duplicate detection creates a suggestion; an authorized reviewer must approve the merge. Verify the merge can be reversed and original evidence remains linked correctly.
7. Verify priority score and factor breakdown are visible to authorized reviewers. Describe it as an internal recommendation, not an official government priority.
8. Test from the deployed static frontend host URL, not only localhost. Save screenshots and redact personal data before using them in the hackathon demo.

## Items that require owner credentials or live hosting access

The repository alone cannot provision a Managed PostgreSQL project, hosting services, AI API key, or Cloudinary account. These must be configured by the project owner. Do not claim production deployment, live AI classification, or cloud evidence storage until the checks above pass.
