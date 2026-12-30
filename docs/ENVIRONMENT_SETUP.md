# GroundTruth AI – Environment Separation Guide

Never share databases, JWT signing keys, or storage credentials between Local, Staging, and Production. Never copy real citizen data from Production into Staging or Local environments.

| Parameter | Local Development | Staging (`staging` profile) | Production (`prod` profile) |
| :--- | :--- | :--- | :--- |
| Spring Profile | `default` (`dev`) | `staging` (`application-staging.properties`) | `prod` (`application-prod.properties`) |
| Database (`DATABASE_URL`) | Persistent H2 PostgreSQL-mode (`./data/groundtruth_ai`) or local Supabase | Isolated Supabase PostgreSQL staging project (`jdbc:postgresql://...`) | Dedicated Supabase PostgreSQL production project (`jdbc:postgresql://...`) |
| Frontend Env Template | `frontend/.env.example` | `frontend/.env.staging.example` | `frontend/.env.production.example` |
| `JWT_SECRET` | Dev fallback allowed | Unique 256-bit staging secret | Unique 256-bit production secret |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5174` / `5173` | Staging Render Static Site origin(s) | Approved production Render Static Site domain(s) only |
| `AI_API_KEY` | Optional (`placeholder` mode) | Dedicated rate-capped test key | Production key with daily city quota |
| `APP_MAINTENANCE_MODE` | `false` | `false` (`true` during drills) | `false` (`true` during emergency window) |

## Feature Flags (`application*.properties`)
- `FEATURE_AI_ANALYSIS_ENABLED` (`true` default)
- `FEATURE_PREDICTIVE_ANALYTICS_ENABLED` (`true` default)
- `FEATURE_PUBLIC_DISCUSSIONS_ENABLED` (`true` default)
- `FEATURE_PARTNER_APPLICATIONS_ENABLED` (`true` default)

## GitHub Actions Secrets Required (Never Committed)
- `RENDER_STAGING_DEPLOY_HOOK` / `RENDER_PROD_DEPLOY_HOOK`
- `RENDER_WEB_STAGING_DEPLOY_HOOK` / `RENDER_WEB_PROD_DEPLOY_HOOK`
- Repository Variables: `STAGING_HEALTH_URL`, `PROD_HEALTH_URL`, `STAGING_WEB_URL`, `PROD_WEB_URL`
