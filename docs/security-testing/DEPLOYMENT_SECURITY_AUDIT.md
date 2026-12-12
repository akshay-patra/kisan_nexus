# Kisan Nexus — Deployment Security Audit

**Milestone:** 8 — Security Testing and Deployment Validation  
**Topology:** Next.js 16 on Vercel (`frontend/`) -> Same-origin Next.js proxy (`/api/[...path]`) -> Spring Boot 4.1.1 on Render (`backend/`) -> PostgreSQL on Neon (`database/migrations/`). FastAPI service (`ai_service/`) is currently a non-runtime scaffold.

## 1. Environment & Configuration Separation

| Component | File / Artifact | Verified Security Controls & Gaps |
| --- | --- | --- |
| Backend base config | `backend/src/main/resources/application.properties` | Imports optional `.env`; reads `JWT_SECRET`, `APP_EMAIL_PROVIDER_API_KEY`, `SPRING_DATASOURCE_*`, and `APP_CORS_ALLOWED_ORIGINS` from env vars; sets `spring.jpa.open-in-view=false`; `REFRESH_COOKIE_SECURE` defaults to `true`, `REFRESH_COOKIE_SAME_SITE` defaults to `Lax`. |
| Backend prod profile | `backend/src/main/resources/application-prod.properties` | Added in Milestone 8 (`SPRING_PROFILES_ACTIVE=prod`): disables Hibernate SQL echo (`spring.jpa.show-sql=${SPRING_JPA_SHOW_SQL:false}`, `hibernate.format_sql=false`) to prevent verbose SQL query logging in production while preserving configurable `ddl-auto=${SPRING_JPA_DDL_AUTO:update}`. |
| Backend test profile | `backend/src/test/resources/application-test.properties` | Isolated H2 `MODE=PostgreSQL` (`create-drop`), test-only signing secret, zero production dependency or external network calls. |
| Health check | `backend/src/main/java/com/kisannexus/common/HealthController.java` | Added `GET /api/health` returning `{"status":"UP"}` cleanly (permitted in `SecurityConfig`) with zero DB/env/host metadata exposure. |
| CORS & CSRF | `SecurityConfig.java`, `CookieCsrfOriginFilter.java` | Normalized trailing slashes in `corsConfigurationSource()` (`replaceAll("/+$", "")`) to stay consistent with `CookieCsrfOriginFilter`; untrusted origins receive `403 Forbidden`; `/api/auth/refresh` and `/api/auth/logout` require trusted `Origin`/`Referer` plus `X-Requested-With`. |
| Next.js Same-Origin Proxy | `frontend/src/app/api/[...path]/route.ts`, `frontend/src/lib/api/proxyHandler.ts` | Server-side proxy forwards `authorization`, `content-type`, `accept`, `origin`, `referer`, `x-requested-with`, `cookie`, and `x-forwarded-*` headers to `BACKEND_API_URL`, strips traversal segments (`.`, `..`), and preserves multi-value `set-cookie` headers via `getSetCookie()`. |
| AI Service Isolation | `ai_service/` | Only scaffold files (`.env`, `.env.example`, `README.md`, `requirements.txt`) exist in repo; no Python runtime endpoints or browser-to-AI calls exist. |
| CI Pipeline | `.github/workflows/security-ci.yml` | Configured automated GitHub Actions jobs for `backend` (`bash ./mvnw -B test` on Java 25) and `frontend` (`npm ci`, `npm test`, `npm run lint`, `npm run build`, non-blocking `npm audit --audit-level=high || true`). |

## 2. Database & Migration Inventory (`database/migrations/`)

Verified migration files present on disk:
- `001_identity_and_role_accounts.sql`
- `002_profiles_and_fpos.sql`
- `003_products_supply_requirements_matches.sql`
- `004_aggregations_orders_logistics.sql`
- `005_forecasting_verification_notifications_audit.sql`
- `007_auth_sessions_and_otp_consumed.sql`
- `008_refresh_token_absolute_expiry.sql`
- `009_account_recovery_and_security.sql`

Test coverage via `MigrationAndRefreshTokenIntegrationTest` (3/3) and `SchemaWorkflowIntegrationTest` (4/4) executed against H2 `MODE=PostgreSQL` with `0` failures.

## 3. External & Cloud Verification Status

| Target Check | Status | Observed Evidence / Reason |
| --- | --- | --- |
| Render `SPRING_PROFILES_ACTIVE=prod` runtime behavior & CORS test | **VERIFIED (Local Test Suite)** | `JwtAndTransportSecurityIntegrationTest` verified `GET /api/health` (`200`), TTLs, cookie flags, and normalized `https://kisan-nexus.vercel.app/` CORS preflight (`200`) + malicious origin denial (`403`). |
| Frontend `npm audit --audit-level=moderate` | **VERIFIED (0 Vulnerabilities)** | Initial scan reported 8 tooling/devDependency advisories (`cross-spawn`, `minimatch`); `npm --prefix frontend audit fix` upgraded 16 packages and reported **0 vulnerabilities** (`361 packages`), followed by passing `npm test` (`15/15`), `npm run lint`, and `npm run build` (`32/32`). |
| Live Vercel (`https://kisan-nexus.vercel.app/login`) & Render (`https://kisan-nexus.onrender.com/api/health`) HTTPS TLS / live headers | **NOT VERIFIED** | Outbound `curl.exe -sS -I` in Windows Schannel failed TLS trust verification (`curl: (60) schannel: SEC_E_UNTRUSTED_ROOT (0x80090325)`). Production URLs must be smoke-tested from an environment with trusted public CA roots / after Render + Vercel deploy. |
| Local `psql` interactive schema inspection | **NOT VERIFIED (Session)** | `psql -U postgres -d kisan_nexus` awaited local password input (`task-1476` cancelled cleanly); schema parity relies on H2 `MODE=PostgreSQL` integration tests (`7/7`) and earlier Milestones 4 & 6 PostgreSQL 18.6 runs. |
| Production Neon PostgreSQL | **INTENTIONALLY NOT ACCESSED** | Excluded per Milestone 8 non-destructive production safety constraints. |
| GitHub Actions CI run (`.github/workflows/security-ci.yml`) | **PENDING PUSH** | Workflow committed locally; remote runner execution occurs on git push / PR. |

## 4. Production Pre-Flight Checklist for Render & Vercel

1. Set `SPRING_PROFILES_ACTIVE=prod` on Render so `application-prod.properties` disables SQL query logging.
2. Confirm `JWT_SECRET` (>= 32 random bytes), `SPRING_DATASOURCE_*`, `APP_EMAIL_PROVIDER_API_KEY`, `APP_EMAIL_FROM`, `APP_CORS_ALLOWED_ORIGINS=https://kisan-nexus.vercel.app`, and `REFRESH_COOKIE_SECURE=true` are set in Render env vars.
3. Confirm `BACKEND_API_URL=https://kisan-nexus.onrender.com` and empty `NEXT_PUBLIC_API_BASE_URL` (same-origin `/api/[...path]`) are set in Vercel env vars.
4. Smoke-test `/api/health`, login, role selection, cookie `Set-Cookie` forwarding, refresh rotation, and logout directly in Chrome DevTools after pushing Milestone 8 commits.
