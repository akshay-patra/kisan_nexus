# Kisan Nexus — Stage 10 Architecture, Security, Deployment & Operations Guide

## 1. Platform Overview & Portal Architecture

Kisan Nexus is an agricultural marketplace connecting Indian Farmers, Buyers, Farmer Producer Organizations (FPOs), and Platform Admins using a unified Spring Boot + PostgreSQL backend and Next.js App Router frontend.

### Technology Stack
- **Frontend:** Next.js 16.3.4 (App Router + Turbopack), React 19, TypeScript, Tailwind CSS v4, Lucide icons, custom multilingual i18n (`en`, `hi`, `mr`).
- **Backend:** Java 25/26, Spring Boot 4.1.1, Spring Security 7, Spring Data JPA / Hibernate ORM 7.
- **Database:** PostgreSQL 18 (`001` through `016` SQL migrations in `database/migrations/`).
- **CI/CD:** `.github/workflows/security-ci.yml` (runs backend JUnit suite, frontend `test:i18n`, `tsc --noEmit`, `npm test`, `npm run lint`, `npm run build`, and `npm audit` advisory).

### Verified Portal Integration State (Post-Stage 10)
| Portal | Key Routes | Integration State |
| :--- | :--- | :--- |
| **Public / Auth** | `/`, `/login`, `/register`, `/forgot-password`, `/robots.txt` | Complete: JWT access token in memory + `KISAN_REFRESH_TOKEN` HttpOnly cookie, Brevo Email OTP, `robots.ts` blocks private routes. |
| **Farmer Portal** | `/farmer/dashboard`, `/farmer/profile`, `/farmer/farms`, `/farmer/crops`, `/farmer/documents`, `/farmer/harvest`, `/farmer/supply/*`, `/farmer/buyers/*`, `/farmer/requirements/*`, `/farmer/matches/*`, `/farmer/inquiries`, `/farmer/bids/*`, `/farmer/negotiations/*`, `/farmer/orders/*`, `/farmer/logistics/*`, `/farmer/earnings`, `/farmer/payments`, `/farmer/settlements`, `/farmer/transactions`, `/farmer/invoices`, `/farmer/refunds`, `/farmer/payout-settings`, `/farmer/notifications`, `/farmer/messages`, `/farmer/support`, `/farmer/complaints`, `/farmer/settings`, `/farmer/security`, `/farmer/help` | Integrated end-to-end across Stages 1–9 APIs and database tables (`submitFarmerOffer` UI form, Stage 9 private attachment download endpoint, and Admin UI views for Stage 8/9 APIs remain partial). |
| **Buyer Portal** | `/buyer/dashboard`, `/buyer/marketplace`, `/buyer/requirements`, `/buyer/orders`, `/buyer/profile` | **Stage 10 Upgraded:** `BuyerDashboard.tsx` now fetches live `/api/buyer/requirements`, `/api/buyer/stage7/orders`, and `/api/buyer/finance/payments`. |
| **FPO Portal (Model C Hybrid Network)** | `/fpo/dashboard`, `/fpo/farmers`, `/fpo/aggregation`, `/fpo/marketplace`, `/fpo/orders`, `/fpo/logistics`, `/fpo/forecasting`, `/fpo/profile` | **Stage 10 Upgraded:** `FpoDashboard.tsx` integrates live `/api/fpo/my-dashboard` and `/api/fpo/network/*` for member/aggregation summary, FPO discovery, bilateral collaborations, and visibility-scoped opportunities. |
| **Admin Portal** | `/admin/dashboard`, `/admin/users`, `/admin/listings`, `/admin/orders`, `/admin/impact`, `/admin/profile` | **Stage 10 Upgraded:** `AdminDashboard.tsx` integrates live `GET /api/admin/overview` platform metrics (`AdminController` / `AdminService`). |

---

## 2. Security, Privacy & Model C Hybrid Isolation Controls

1. **Zero Browser Token Persistence:** Access tokens are stored strictly in JS module memory (`tokenStore`); refresh tokens use `HttpOnly`, `SameSite=Lax` cookies scoped to `/api/auth` via the same-origin Next.js BFF proxy (`src/app/api/[...path]/route.ts`).
2. **CSRF & CORS Defense:** State-changing refresh/auth endpoints require `X-Requested-With` custom CSRF headers and validate browser `Origin` against `APP_CORS_ALLOWED_ORIGINS`.
3. **HTTP Security Headers (`frontend/next.config.ts`):** Applies `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`, `Permissions-Policy`, and `poweredByHeader: false`.
4. **RBAC & Record Ownership:** `@PreAuthorize` enforces role/authority checks on every controller (`FARMER`, `BUYER`, `FPO`, `ADMIN`). Farmer coordinates (`latitude`/`longitude`) are excluded from public discovery DTOs.
5. **Model C — Hybrid FPO Network Isolation (`FpoHybridNetworkService`):**
   - Each FPO's members and private aggregations remain strictly isolated to active members (`FpoMember` status = `ACTIVE`).
   - Collaboration requests require `fpo:profile:update` admin membership; only the invited partner FPO admin may accept/reject (`403 AccessDeniedException` otherwise).
   - Shared opportunities honor visibility tiers (`PRIVATE`, `COLLABORATORS_ONLY`, `PUBLIC_NETWORK`): revoking a collaboration (`REVOKED`) immediately cuts off access to `COLLABORATORS_ONLY` opportunities.
6. **Observability (`CorrelationIdFilter`):** Reads or generates `X-Correlation-Id` on every backend request, binds `correlationId` to SLF4J MDC logs, and echoes `X-Correlation-Id` in HTTP responses.

---

## 3. Database Architecture, Migrations & Backup/Recovery Runbook

### Performance & Schema Changes (Migration `016`)
File: `database/migrations/016_stage10_fpo_hybrid_network_and_indexes.sql`
- Tables: `fpo_collaborations`, `fpo_shared_opportunities`
- Compound Indexes: `ix_orders_status_placed`, `ix_supply_status_crop`, `ix_offers_farmer_status`, `ix_fin_tx_farmer_created`, `ix_notif_user_read_cat`

### Verified Backup & Restore Commands (PostgreSQL 18)
Tested non-destructively against local `kisan_nexus` PostgreSQL (`pg_dump 18.7`, 64 tables dumped):

```powershell
# Schema-only backup verification
pg_dump --schema-only -h localhost -p 5432 -U postgres -d kisan_nexus -f kisan_nexus_schema.sql

# Full compressed production backup
pg_dump -Fc -h <DB_HOST> -p 5432 -U <DB_USER> -d kisan_nexus -f kisan_nexus_$(Get-Date -Format yyyyMMdd_HHmm).dump

# Restore to staging/recovery target
pg_restore --clean --if-exists --no-owner -h <TARGET_HOST> -U <TARGET_USER> -d kisan_nexus kisan_nexus_backup.dump
```

### Rollback Procedure
1. **Frontend:** Re-promote previous Vercel deployment or checkout prior commit and run `npm run build`.
2. **Backend:** Redeploy previous JAR / container tag on Render; additive tables/indexes from Migration `016` are backwards-compatible with Stage 9 code.

---

## 4. Environment Configuration & Unconfigured External Providers

### Sanitized Templates
- Backend template: `backend/.env.example`
- Frontend template: `frontend/.env.example`

### External Integration Status (Honest Reporting)
| Service | Current Runtime Mode | Action Required for Production |
| :--- | :--- | :--- |
| **Email OTP (Brevo)** | **Configured** (`APP_EMAIL_PROVIDER_API_KEY` set in local `backend/.env`) | Configure verified domain sender & production API key in Render secrets. |
| **Payment Gateway (Razorpay / PG)** | **UNCONFIGURED** (honestly surfaced in Farmer/Buyer payment APIs & UI) | Supply live gateway credentials, webhook signature secret, and complete KYC/compliance onboarding. |
| **SMS Gateway** | **Disabled / Unconfigured** (`false`) | Configure DLT-registered Indian SMS provider credentials. |
| **Push Notifications** | **Disabled / Unconfigured** (`false`) | Configure FCM / Web Push VAPID keys if mobile/browser push is desired. |

---

## 5. Developer & QA Verification Commands

```powershell
# Backend full integration & unit test suite (requires Java 25+)
Set-Location backend; .\mvnw.cmd test -o

# Frontend i18n, unit/security tests, TypeScript check, ESLint & production build
Set-Location frontend
npm run test:i18n
npm run test
npx tsc --noEmit
npx eslint src/app/robots.ts src/app/admin/dashboard/AdminDashboard.tsx src/app/buyer/dashboard/BuyerDashboard.tsx src/app/fpo/dashboard/FpoDashboard.tsx
npm run build
```
