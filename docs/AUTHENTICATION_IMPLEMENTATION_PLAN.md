# Kisan Nexus — Authentication & Authorization Implementation Plan

**Baseline:** Milestone 1 (Audit & Security Blueprint — completed in `docs/`).  
**Constraint:** Keep all authentication inside the Kisan Nexus backend (`com.kisannexus.security` & `com.kisannexus.authentication`) with clean modular boundaries. Do not execute until Milestone 1 blueprint and open human decisions are approved.

---

## Open Decisions Requiring Human Confirmation (Pre-Milestone 2 Gate)

1. **Email Storage Semantics for Multi-Role Accounts (Database Schema Decision):**
   - *Current Schema (`001_identity_and_role_accounts.sql`, `006_drop_legacy_columns.sql`):* `email` and `email_verified` live on `role_accounts` (nullable `email`, globally unique `ux_role_accounts_email_lower` across all `role_accounts`), NOT on `users`.
   - *Impact:* Because `email` is globally unique on `role_accounts`, a single `User` activating a second role (`FARMER` + `BUYER`) cannot reuse the same email across two `role_accounts` rows.
   - *Options:*
     - **Option A (No DDL change to `users`/`role_accounts`):** Enforce `@NotBlank @Email` on `RegisterRequest` (first registration), allow `AddRoleRequest.email` to remain optional (or require a distinct email), and resolve email login via `RoleAccountRepository.findByEmailIgnoreCase()`.
     - **Option B (Add `email` + `email_verified` back to `users` in `007_*.sql`):** Store primary login/recovery email on `users` (`NOT NULL` after backfill, `UNIQUE LOWER(email)`), while keeping `role_accounts.email` optional as a role-specific contact email.
   - **Recommendation:** **Option B** (or explicitly confirm Option A if `users` table must remain untouched).
2. **Email OTP Delivery Provider in Production (Render):**
   - Choose SMTP (`spring-boot-starter-mail` with Gmail/SES/Brevo/Zoho SMTP) vs. HTTP transactional API (Resend/SendGrid/Postmark) for `JavaMailOtpSender` / `EmailOtpSender`. `DemoOtpService` (`123456`) will be gated strictly to `@Profile({"dev", "test"})`.
3. **Production Cross-Origin Cookie Topology (Vercel + Render):**
   - Confirm whether Vercel (`frontend`) will proxy `/api/*` via Next.js rewrites (`SameSite=Lax`, same-origin to browser) OR call Render directly (`SameSite=None; Secure; HttpOnly`, requires custom domain or Render HTTPS + `FRONTEND_ORIGINS` CORS allowlist).
   - *Note:* Safari ITP / strict third-party cookie blocking can block `SameSite=None` cookies across unrelated `*.vercel.app` and `*.onrender.com` domains—using Next.js Route Handler / rewrite proxy or a shared apex domain (`api.kisannexus.com` + `app.kisannexus.com`) avoids third-party cookie rejection.
4. **Access Token & Refresh Token TTLs:**
   - Proposed defaults: Access JWT = `15 minutes`, Pre-Auth JWT = `5 minutes`, Refresh Token = `14 days` (sliding rotation). Confirm if shorter/longer TTLs are desired.
5. **`/api/auth/select-role` Backward Compatibility:**
   - Confirm whether to keep `/api/auth/select-role` as a deprecated alias (with full `preAuthToken` security) alongside `/api/auth/role/select`, or replace it outright with `/api/auth/role/select`.

---

## Milestone 2 — Database Prep, Email OTP Hardening & Registration Alignment *(Completed)*

**Goal:** Align OTP and registration with fixed requirements (Email OTP mandatory, `mobile_verified = false`, consumed-OTP protection, profile-gated demo OTP) and add `refresh_tokens` persistence.

- **Implemented:** `007_auth_sessions_and_otp_consumed.sql` (identity-level `users.email`/`email_verified`, `otp_verifications.consumed_at`, `refresh_tokens` table + `RefreshToken`/`RefreshTokenRepository`), `OtpSender` + `TransactionalEmailOtpSender` (Brevo v3 HTTP API), `ProductionOtpService` (`SecureRandom`), `DemoOtpService` (`@Profile({"dev", "test"})`), hardened `AbstractHardenedOtpService`, mandatory Email OTP in `RegistrationService`, and lockdown of `/api/auth/users/{userId}/roles`.

---

## Milestone 3 — Password Login, Stateless Security & JWT Access Tokens *(Completed)*

**Goal:** Implement Spring Security password authentication (email + mobile), inactive/suspended account handling, `ACCESS` & `PRE_AUTH` HS256 JWTs, `POST /api/auth/role/select`, and `GET /api/auth/me`.

- **Backend Files Added:** `JwtProperties.java`, `JwtTokenType.java`, `JwtService.java`, `JwtAuthenticationFilter.java`, `JwtAuthenticationException.java`, `AuthenticatedPrincipal.java`, `RestAuthenticationEntryPoint.java`, `RestAccessDeniedHandler.java`, `KisanUserDetails.java`, `KisanUserDetailsService.java`, `AuthMeResponse.java`.
- **Backend Files Modified:** `pom.xml` (`jjwt` 0.12.6), `LoginRequest.java`, `LoginResponse.java`, `SelectRoleRequest.java`, `AuthService.java`, `AuthController.java`, `SecurityConfig.java`, `GlobalExceptionHandler.java`, `application.properties`, `backend/.env.example`, and test properties.
- **Environment Variables:** `JWT_SECRET` (>= 32 bytes), `JWT_ACCESS_EXPIRATION_MS=900000` (`15m`), `JWT_PREAUTH_EXPIRATION_MS=300000` (`5m`), `JWT_ISSUER=kisan-nexus`.

---

## Milestone 4 — Refresh Tokens and Session Lifecycle *(Completed)*

**Goal:** Implement cryptographically secure opaque refresh tokens (256-bit `SecureRandom`, SHA-256 hashes), rolling 14-day + absolute 30-day session expiry, `HttpOnly` `Secure` `SameSite=Lax` cookies (`KISAN_REFRESH_TOKEN`), atomic rotation with reuse detection, `POST /api/auth/refresh`, `POST /api/auth/logout`, and Origin/CORS/CSRF protections.

- **Database Migration:** `database/migrations/008_refresh_token_absolute_expiry.sql` (adds `absolute_expires_at` + `idx_refresh_tokens_family_revoked`).
- **Backend Files Added:** `RefreshProperties.java`, `RefreshCookieService.java`, `CookieCsrfOriginFilter.java`, `RefreshTokenService.java`, `RefreshTokenException.java`, `RefreshResponse.java`, `LogoutResponse.java`.
- **Backend Files Modified:** `RefreshToken.java`, `RefreshTokenRepository.java`, `JwtAuthenticationFilter.java`, `SecurityConfig.java`, `AuthService.java`, `AuthController.java`, `application.properties`, `backend/.env.example`, and test configs.
- **Environment Variables:** `REFRESH_TOKEN_EXPIRATION_MS=1209600000`, `REFRESH_SESSION_ABSOLUTE_EXPIRATION_MS=2592000000`, `REFRESH_COOKIE_NAME=KISAN_REFRESH_TOKEN`, `REFRESH_COOKIE_PATH=/api/auth`, `REFRESH_COOKIE_SECURE=true`, `REFRESH_COOKIE_SAME_SITE=Lax`, `APP_CORS_ALLOWED_ORIGINS`, `APP_CSRF_REQUIRE_HEADER=true`, `APP_CSRF_HEADER_NAME=X-Requested-With`.

---

## Milestone 5 — Authorization Framework, Role/Permission Guards & Domain Ownership *(Completed)*

**Goal:** Enforce least-privilege role/permission authorities, `@EnableMethodSecurity`, URL namespaces, and DB-scoped object ownership across existing domain services and controllers.

- **Database Changes:** None (uses existing `users`, `role_accounts`, `farmers`, `buyers`, `fpos`, `fpo_members`, `supply_listings`, `buyer_requirements`, `aggregations`, `orders`, `order_items`, `audit_logs` relationships).
- **Backend Files Added:** `AuthorityResolver.java`, `ActiveSessionPrincipalChecker.java` (in `com.kisannexus.security`); `PermissionConstants.java`, `RolePermissionRegistry.java`, `ActiveSessionPrincipalCheckerImpl.java`, `DomainIdentityResolver.java`, `AdminService.java`, `AdminController.java` (in `com.kisannexus.authorization`); `SupplyGuard.java`, `SupplyService.java`, `FarmerSupplyController.java`, `MarketplaceController.java`; `RequirementGuard.java`, `RequirementService.java`, `BuyerRequirementController.java`; `OrderGuard.java`, `OrderController.java`; `FpoGuard.java`, `FpoService.java`, `FpoController.java`; `ProfileController.java`.
- **Backend Files Modified:** `SecurityConfig.java` (`@EnableMethodSecurity`, URL RBAC namespaces), `JwtAuthenticationFilter.java` (server-side authority re-derivation + active account check), `AuthService.java`, `RegistrationController.java`, `GlobalExceptionHandler.java` (`409` on `IllegalStateException`), `SupplyReservationService.java`, `OrderService.java`, `AggregationService.java`, and scoped repository queries (`RoleAccountRepository`, `FarmerRepository`, `BuyerRepository`, `FpoMemberRepository`, `SupplyRepository`, `RequirementRepository`, `OrderRepository`, `OrderItemRepository`, `AggregationRepository`).

---

## Milestone 6 — Forgot Password, Account Recovery & Abuse Prevention *(Completed)*

**Goal:** Implement secure non-enumerating email OTP account recovery, single-use reset authorization tokens, consistent `12–72` byte password policy, immediate cross-instance JWT invalidation via `users.token_version`, full cross-role refresh-session revocation, and multi-instance PostgreSQL-backed rate limiting.

- **Database Migration:** `database/migrations/009_account_recovery_and_security.sql` (`users.token_version`, `password_reset_tokens`, `rate_limit_buckets`).
- **Backend Files Added:** `PasswordResetToken.java`, `PasswordResetTokenRepository.java`, `AccountRecoveryService.java`, `AccountRecoveryController.java`, `recovery/dto/*`; `PasswordPolicyValidator.java`, `AccountRecoveryProperties.java`, `RateLimitBucket.java`, `RateLimitRepository.java`, `RateLimitService.java`, `ClientIpResolver.java`.
- **Backend Files Modified:** `User.java`, `UserRepository.java`, `OtpRepository.java`, `OtpService.java`, `AbstractHardenedOtpService.java`, `OtpRateLimitException.java`, `OtpController.java`, `RegisterRequest.java`, `RegistrationService.java`, `AuthenticatedPrincipal.java`, `JwtService.java`, `ActiveSessionPrincipalChecker.java`, `ActiveSessionPrincipalCheckerImpl.java`, `JwtAuthenticationFilter.java`, `AuthService.java`, `AuthController.java`, `RefreshTokenService.java`, `SecurityConfig.java`, `GlobalExceptionHandler.java`, `application.properties`, `backend/.env.example`, and test configs.

---

## Milestone 7 — Frontend Auth Integration, Route Protection & Security Hardening *(Completed)*

**Goal:** Wire Next.js frontend to the live authentication API using **in-memory-only access tokens** + `HttpOnly` refresh cookies via same-origin Next.js API proxy, complete registration/login/role-picker/forgot-password flows, and protect role portals.

- **Dependencies:** Milestones 2–6.
- **Database Changes:** None.
- **Frontend Files Created:** `src/types/auth.ts`, `src/lib/auth/tokenStore.ts`, `src/lib/api/apiError.ts`, `src/lib/auth/authRoutes.ts`, `src/lib/api/apiClient.ts`, `src/lib/api/proxyHandler.ts`, `src/app/api/[...path]/route.ts`, `src/lib/auth/authApi.ts`, `src/lib/auth/AuthContext.tsx`, `src/components/auth/RequireAuth.tsx`, `src/app/forgot-password/ForgotPassword.tsx`, `src/app/forgot-password/page.tsx`, `tsconfig.test.json`, `tests/apiClientAndSession.test.ts`, `tests/proxyHandler.test.ts`, `tests/authWorkflowAndRoutes.test.ts`.
- **Frontend Files Modified:** `package.json`, `.gitignore`, `eslint.config.mjs`, `next.config.ts`, `.env.example`, `.env.local`, `src/app/layout.tsx`, `src/app/login/page.tsx`, `src/app/login/Login.tsx`, `src/app/register/Register.tsx`, `src/app/farmer/FarmerLayout.tsx`, `src/app/farmer/dashboard/FarmerDashboard.tsx`, `src/app/buyer/BuyerLayout.tsx`, `src/app/fpo/FpoLayout.tsx`, `src/app/admin/AdminLayout.tsx`, `src/app/admin/dashboard/AdminDashboard.tsx`, `src/app/Home.tsx`.
- **Verification Executed:** `npm test` (`11/11` pass), `npm run lint` (`0` errors), `npm run build` (`32/32` routes), and full-stack live E2E via Next.js proxy (`13000`) -> Spring Boot (`18090`) -> local PostgreSQL (`kisan_nexus`).
