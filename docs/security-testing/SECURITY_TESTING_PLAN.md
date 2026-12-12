# Kisan Nexus — Milestone 8 Security Testing Plan

**Milestone:** 8 — Security Testing and Deployment Validation  
**Scope:** End-to-end verification of Milestones 1–7 across `backend/` (Spring Boot 4.1.1 / Java 25), `frontend/` (Next.js 16 / React 19 / TypeScript), `database/migrations/`, and `.github/workflows/security-ci.yml`.

## 1. Objectives

1. Validate all authentication controls implemented in Milestones 2, 3, 4, and 6 without altering the core security architecture.
2. Verify role-based access control (RBAC), permission authorities, URL rules, method-level `@PreAuthorize` enforcement, and resource ownership isolation (IDOR prevention).
3. Verify frontend token storage hygiene (memory-only access tokens, HttpOnly refresh cookies via `/api/[...path]`), single-flight refresh retry logic, and static XSS/storage leak absence.
4. Audit production vs. local/test configuration (`application-prod.properties`, `SecurityConfig`, `RefreshCookieService`, `CookieCsrfOriginFilter`, `HealthController`), dependency advisories, and deployment readiness.

## 2. Test Architecture & Scope Matrix

| Layer | Suite / Script | Scope Covered | Environment |
| --- | --- | --- | --- |
| Backend Auth & OTP | `OtpControllerTest`, `DemoOtpServiceTest`, `ProductionOtpProfileTest`, `RegistrationServiceTest` | Email OTP normalization, SHA-256/BCrypt hashing, attempts, expiry, cooldown, production Brevo config enforcement, `mobileVerified=false`, ADMIN registration block | H2 `MODE=PostgreSQL` (`test` profile) |
| Backend Login & JWT | `AuthLoginAndJwtIntegrationTest`, `JwtServiceTest`, `JwtAndTransportSecurityIntegrationTest` | Email & mobile login, single-role `ACCESS` JWT (15m), multi-role `PRE_AUTH` JWT (5m), `/api/auth/role/select`, `alg=none`, tampered/expired/wrong-issuer/wrong-key/malformed JWTs | H2 `MODE=PostgreSQL` (`test` profile) |
| Backend Refresh & Session Lifecycle | `RefreshTokenLifecycleIntegrationTest`, `RefreshTokenServiceTest` | Opaque Base64URL cookies (`HttpOnly`, `SameSite=Lax`, `Path=/api/auth`), SHA-256 storage, rotation, reuse family revocation, concurrency, logout cleanup | H2 `MODE=PostgreSQL` (`test` profile) |
| Backend Recovery & Abuse Controls | `AccountRecoveryAndRateLimitIntegrationTest`, `AccountRecoveryTransactionalRollbackIntegrationTest`, `PasswordPolicyValidatorTest` | `FORGOT_PASSWORD` generic responses, single-use opaque reset tokens, rollback atomicity, login/OTP/recovery rate limiting, `tokenVersion` invalidation | H2 `MODE=PostgreSQL` (`test` profile) |
| Backend RBAC & IDOR | `RolePermissionRegistryTest`, `RbacAndOwnershipIntegrationTest`, `CrossUserSecurityAndIdorIntegrationTest` | Authority resolution, `FARMER`/`BUYER`/`FPO`/`ADMIN` route & method guards, cross-user profile/order/aggregation/role-selection IDOR, privilege escalation, SQLi inputs, DTO validation | H2 `MODE=PostgreSQL` (`test` profile) |
| Schema & Migration Constraints | `MigrationAndRefreshTokenIntegrationTest`, `SchemaWorkflowIntegrationTest` | Migration scripts (`001`–`009`), entity constraints, reservations, concurrent safety | H2 `MODE=PostgreSQL` (`test` profile) + SQL files |
| Frontend Security & Proxy | `apiClientAndSession.test.ts`, `authWorkflowAndRoutes.test.ts`, `proxyHandler.test.ts`, `sessionLifecycleAndSecurity.test.ts` | Memory-only `tokenStore`, single-flight refresh & 401/403 separation, proxy header/`Set-Cookie` forwarding, startup session restore, zero `localStorage`/`sessionStorage`/`document.cookie` scan | Node test runner (`npm test`), ESLint, Next.js build |
| CI & Dependency Audit | `.github/workflows/security-ci.yml`, `npm audit` | Automated backend tests, frontend tests, ESLint, production build, npm advisory check | GitHub Actions + local CLI |

## 3. Non-Destructive & Secret-Hygiene Constraints

- No tests or scripts target the live production Neon PostgreSQL database or modify production environment variables on Render or Vercel.
- No tests weaken TLS validation, cookie `HttpOnly`/`Secure` defaults, CSRF origin filters, or JWT signature verification.
- Sensitive secrets (`backend/.env`, `ai_service/.env`) are never inspected or printed in test logs or documentation.
