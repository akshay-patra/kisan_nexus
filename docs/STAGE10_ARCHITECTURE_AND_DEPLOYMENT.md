# Kisan Nexus — Stage 10 Architecture, Security, Deployment & Operations Guide

> **Current verification status — 2026-12-13:** Stage 10 is **PARTIALLY COMPLETED**, not production-ready. Frontend unit/security tests (22/22), i18n tests (4/4), TypeScript checking, and ESLint passed in this workspace. The production build could not complete: the sandbox denied creation of `frontend/.next/server/app/farmer/dashboard/supply`. The shared local application returned HTTP 503 for authentication, so browser workflows and responsive screenshots were not verified. Backend integration tests, production database/migrations, deployment configuration, and live services were not verified in this pass. Do not treat the historical portal inventory below as a completion claim.

## 1. Platform Overview & Portal Architecture

Kisan Nexus is an agricultural marketplace connecting Indian Farmers, Buyers, Farmer Producer Organizations (FPOs), and Platform Admins using a unified Spring Boot + PostgreSQL backend and Next.js App Router frontend.

### Technology Stack
- **Frontend:** Next.js 16.3.4 (App Router + Turbopack), React 19, TypeScript, Tailwind CSS v4, Lucide icons, custom multilingual i18n (`en`, `hi`, `mr`).
- **Backend:** Java 25/26, Spring Boot 4.1.1, Spring Security 7, Spring Data JPA / Hibernate ORM 7.
- **Database:** PostgreSQL (migration files are present through `020`; apply and production-schema parity are not verified in this pass).
- **CI/CD:** `.github/workflows/security-ci.yml` defines backend JUnit and frontend i18n, typecheck, unit/security tests, lint, build, and npm advisory checks. A successful CI run was not verified in this pass.

### Portal Inventory (Implementation Exists; Full Integration Not Reverified)

The routes and services listed here are an inventory, not evidence that every workflow is complete. The test results and limitations in the status note above apply.

| Portal | Key Routes | Integration State |
| :--- | :--- | :--- |
| **Public / Auth** | `/`, `/login`, `/register`, `/forgot-password`, `/robots.txt` | Authentication architecture and automated tests are documented elsewhere. The local auth API returned 503 during this audit; live login, OTP, refresh, and logout are not verified here. |
| **Farmer Portal** | `/farmer/dashboard`, `/farmer/profile`, `/farmer/farms`, `/farmer/crops`, `/farmer/documents`, `/farmer/harvest`, `/farmer/supply/*`, `/farmer/buyers/*`, `/farmer/requirements/*`, `/farmer/matches/*`, `/farmer/inquiries`, `/farmer/bids/*`, `/farmer/negotiations/*`, `/farmer/orders/*`, `/farmer/logistics/*`, `/farmer/earnings`, `/farmer/payments`, `/farmer/settlements`, `/farmer/transactions`, `/farmer/invoices`, `/farmer/refunds`, `/farmer/payout-settings`, `/farmer/notifications`, `/farmer/messages`, `/farmer/support`, `/farmer/complaints`, `/farmer/settings`, `/farmer/security`, `/farmer/help` | Stage 1–9 implementation is present. Farmer workflow regression and backend authorization suites were not run in this pass. |
| **Buyer Portal** | `/buyer/dashboard`, `/buyer/marketplace`, `/buyer/requirements`, `/buyer/orders`, `/buyer/profile` | Stage 1–9 modules and related APIs are present. Frontend unit/i18n/type/lint checks passed; production build, authenticated browser flows, and backend integration were not verified. |
| **FPO Portal (Model C Hybrid Network)** | `/fpo/dashboard`, `/fpo/farmers`, `/fpo/aggregation`, `/fpo/marketplace`, `/fpo/orders`, `/fpo/logistics`, `/fpo/forecasting`, `/fpo/profile` | Shared-order and network implementations exist. FPO product discovery and live carrier/GPS routing must not be inferred; portal end-to-end tests were not run here. |
| **Admin Portal** | `/admin/dashboard`, `/admin/users`, `/admin/listings`, `/admin/orders`, `/admin/impact`, `/admin/profile` | Admin integration and authorization were not independently verified in this pass. |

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

Additional migration files present:
- `017_buyer_profile_verification_addresses.sql`
- `018_buyer_saved_supply_listings.sql`
- `019_buyer_purchase_requirements_stage6.sql`
- `020_stage9_logistics_and_supplier_network.sql`

These are additive domain changes. Apply them only in documented order after confirming the target schema and backup; migrations `017`–`020` were not applied to a database as part of this audit.

### Backup & Restore Commands
The following commands are a runbook, not a claim that backup restoration has been tested against the current schema. Validate backup integrity and restore to a non-production target before production use.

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
