# Kisan Nexus — Authentication & Authorization Audit

**Document Status:** Milestone 1 Audit Deliverable (Read-Only Assessment)  
**Scope:** Backend (`Spring Boot 4.1.1 / Java 25`), Database (`PostgreSQL / Neon` migrations), Frontend (`Next.js 16 / React 19 / TypeScript`)

---

## A. Current Authentication & Authorization Status

### 1. What Is Already Implemented

| Area | Existing Implementation | Observed Files |
| :--- | :--- | :--- |
| **Core Identity & Role-Account Entities** | `User` entity (`users` table) keyed by E.164 `mobile_number` with `password_hash`, `mobile_verified`, `identity_status`. `RoleAccount` entity (`role_accounts` table) with `(user_id, role)` uniqueness, `role_status`, `email`, `email_verified`, `profile_completed`. | `backend/src/main/java/com/kisannexus/users/User.java`, `RoleAccount.java`, `UserRepository.java`, `RoleAccountRepository.java` |
| **Role Profile Entities** | `Farmer` (`1:1` to `role_accounts`), `Buyer` (`1:1` to `role_accounts`), `Fpo` + `FpoMember` (`M:N` via `role_accounts`, with `FpoMembershipRole` `ADMIN`/`MEMBER`). | `backend/src/main/java/com/kisannexus/farmers/Farmer.java`, `buyers/Buyer.java`, `fpos/Fpo.java`, `fpos/FpoMember.java` |
| **Password Hashing** | `PasswordConfig` defines `PasswordEncoderFactories.createDelegatingPasswordEncoder()`, which encodes new passwords with `{bcrypt}` (`BCryptPasswordEncoder`). | `backend/src/main/java/com/kisannexus/security/PasswordConfig.java` |
| **OTP Persistence & Hashing** | `OtpVerification` entity (`otp_verifications` table) tracks `destination`, `purpose` (`OtpPurpose`), `otp_hash`, `expires_at`, `attempts`, `used`, `verified_at`, `created_at`. `DemoOtpService` hashes OTPs with `PasswordEncoder`, enforces 5-minute TTL and `MAX_ATTEMPTS = 5`, marks `used = true` on match, and never exposes the OTP in HTTP responses. | `backend/src/main/java/com/kisannexus/authentication/otp/OtpVerification.java`, `OtpRepository.java`, `OtpPurpose.java`, `OtpService.java`, `DemoOtpService.java`, `OtpController.java` |
| **Mobile Normalization** | `MobileNumberNormalizer` normalizes 10-digit Indian numbers to `+91...` E.164 and lowercases/trims optional emails. | `backend/src/main/java/com/kisannexus/common/util/MobileNumberNormalizer.java` |
| **Registration & Multi-Role Creation** | `RegistrationService` creates `User` + `RoleAccount` + role profile (`Farmer` / `Buyer` / `Fpo` + `FpoMember(ADMIN)`), prevents `ADMIN` self-registration, and checks email uniqueness via `RoleAccountRepository.existsByEmailIgnoreCase`. | `backend/src/main/java/com/kisannexus/authentication/RegistrationService.java`, `RegistrationController.java` |
| **Basic Multi-Role Login Lookup** | `AuthService.login` verifies password (or `LOGIN` OTP), resolves `ACTIVE` `RoleAccount`s, proceeds directly for 1 active role, or returns `requiresRoleSelection = true` with `availableRoles` for multiple active roles. | `backend/src/main/java/com/kisannexus/authentication/AuthService.java`, `AuthController.java` |
| **Test Infrastructure** | Isolated H2 (`MODE=PostgreSQL`) test configuration and passing unit/integration tests for OTP, registration, and multi-role persistence workflows. | `backend/src/test/resources/application-test.properties`, `DemoOtpServiceTest.java`, `OtpControllerTest.java`, `RegistrationServiceTest.java`, `SchemaWorkflowIntegrationTest.java` |

### 2. What Is Partially Implemented

- **Registration (`RegistrationController` / `RegistrationService` / `Register.tsx`):**
  - Persists `User`, `RoleAccount`, and domain profile, and hashes password via BCrypt, **but** currently gates registration on `MOBILE_REGISTRATION` OTP instead of `EMAIL_VERIFICATION` OTP, allows `email` to be `null`, sets `user.setMobileVerified(true)` upon registration, and sets `roleAccount.setEmailVerified(false)` without verifying email.
  - `Register.tsx` sends `MOBILE_REGISTRATION` OTP, marks email `(optional)`, and lacks FPO-specific fields (`fpoName`, etc.) required by `RegistrationService.createProfileForRole()` for `UserRole.FPO`.
- **Login & Role Selection (`AuthController` / `AuthService` / `Login.tsx`):**
  - `Login.tsx` renders a Mobile / Email method toggle and `Forgot password?` button, **but** submits nothing to the backend (displays a prototype stub message).
  - `AuthService` resolves active roles and returns `LoginResponse`, **but** does not support email login, does not issue any JWT or refresh token, and relies on an unauthenticated `POST /api/auth/select-role` endpoint that returns `RoleAccountSummary` without establishing a session.
- **OTP Subsystem (`DemoOtpService` / `OtpController`):**
  - Has hashed storage, expiry, and attempt tracking, **but** generates a hardcoded `"123456"` code printed to `System.out`, does not actually send emails, normalizes `FORGOT_PASSWORD` as a mobile number instead of an email, lacks resend cooldown / rate limiting, and leaves verified OTP rows open to indefinite reuse.

### 3. What Is Missing

- **Stateless JWT Access Token Infrastructure:** No `jjwt` / JOSE dependency, JWT key management, token signing/verification service, or `OncePerRequestFilter` authentication filter.
- **Opaque Refresh Token & Session Lifecycle:** No `refresh_tokens` (or `auth_sessions`) table, entity, repository, token rotation, reuse detection, `Secure` `HttpOnly` cookie handling, `/api/auth/refresh`, or `/api/auth/logout`.
- **Current User Endpoint:** No `GET /api/auth/me` endpoint or authenticated principal resolution.
- **Password Recovery:** No `POST /api/auth/forgot-password` or `POST /api/auth/reset-password` endpoints or frontend UI.
- **Authorization Framework:** No `AuthenticationEntryPoint`, `AccessDeniedHandler`, `@EnableMethodSecurity`, role/permission authority mapping, or domain resource ownership checks.
- **CORS & Production Security Hardening:** No `CorsConfigurationSource` for Vercel-to-Render cross-origin calls; no `spring-boot-starter-mail` (or email provider integration) for Email OTP delivery.
- **Frontend Auth State & Route Guards:** `frontend/src/lib/api`, `frontend/src/lib/auth`, `frontend/src/features/authentication`, and `middleware.ts` do not exist; `FarmerLayout.tsx`, `BuyerLayout.tsx`, `FpoLayout.tsx`, and `AdminLayout.tsx` have no auth checks, hardcoded placeholder user names, and unwired logout buttons.
- **API Prefix Alignment:** `frontend/.env.example` sets `NEXT_PUBLIC_API_URL=http://localhost:8080/api/v1`, whereas backend endpoints live at `/api/auth/*` (and `next.config.ts` only rewrites `/api/auth/:path*`).

### 4. What Is Insecure or Misconfigured

1. **Unauthenticated `addRole` Endpoint (`RegistrationController.java:32-39`, `SecurityConfig.java:18`):**
   `/api/auth/users/{userId}/roles` falls under `.requestMatchers("/api/auth/**").permitAll()`. Any unauthenticated caller can attach new roles (`FARMER`, `BUYER`, `FPO`) to any arbitrary `userId` without credentials.
2. **Unauthenticated `selectRole` Endpoint (`AuthController.java:28-32`, `AuthService.java:116-130`):**
   `POST /api/auth/select-role` accepts `{ userId, role }` without authentication or a pre-auth token, allowing unauthenticated enumeration of user roles and role-account emails.
3. **Mobile-Verified Spoofing & Login Gate Mismatch (`RegistrationService.java:83`, `AuthService.java:53, 60-69`):**
   `RegistrationService` sets `mobileVerified = true` without real SMS verification, and `AuthService.login` blocks login when `mobileVerified == false` while permitting passwordless login via `OtpPurpose.LOGIN`.
4. **Hardcoded Demo OTP (`DemoOtpService.java:117-119`):**
   `generateDemoOtp()` returns `"123456"` unconditionally in all environments, including production if not gated to dev/test profiles.
5. **Indefinite Verified-OTP Reuse (`RegistrationService.java:226-237`):**
   `findVerifiedMobileOtp()` fetches the latest `used=true AND verifiedAt IS NOT NULL` record with no expiry window on `verifiedAt` and without marking the verification record as consumed by registration.
6. **Non-Transactional / Non-Atomic OTP Attempt Increment (`DemoOtpService.java:57-106`):**
   Concurrent `verifyOtp` requests can read `attempts < 5` simultaneously before saving, bypassing `MAX_ATTEMPTS`.
7. **Legacy Stateful Security Defaults (`SecurityConfig.java:15-22`, `application.properties:7-8`):**
   `SecurityConfig` enables `.formLogin()` and `.httpBasic()` backed by a default `spring.security.user.name=kisan_nexus` instead of stateless JWT auth; CSRF is blanket-disabled without stateless token + refresh-cookie protections.
8. **Production Hibernate DDL & SQL Logging (`application.properties:10-11`):**
   `spring.jpa.hibernate.ddl-auto=update` and `spring.jpa.show-sql=true` are active globally.
9. **Business Endpoints Unimplemented / Unsecured:**
   Domain services (`OrderService`, `AggregationService`, `SupplyReservationService`) accept raw `actorUserId` / `buyerId` parameters; when controllers are added, there is currently no security layer preventing IDOR.

### 5. Existing Classes Inventory: Reuse, Modify, Retire

| Class / File | Action | Rationale |
| :--- | :--- | :--- |
| `User.java`, `UserRepository.java` | **Reuse (Minor Modify if schema adds identity email)** | Core identity model; keep `mobile_verified` false on registration. |
| `RoleAccount.java`, `RoleAccountRepository.java` | **Reuse / Modify** | Add query helpers if needed for login/role checks; enforce email rules. |
| `Farmer.java`, `Buyer.java`, `Fpo.java`, `FpoMember.java` & Repositories | **Reuse** | Domain profiles already cleanly linked via `role_account_id`. |
| `PasswordConfig.java` | **Reuse** | `createDelegatingPasswordEncoder()` already uses BCrypt (`{bcrypt}`) by default. |
| `MobileNumberNormalizer.java` | **Reuse** | Clean E.164 normalization and email lowercasing utility. |
| `OtpVerification.java`, `OtpRepository.java`, `OtpService.java`, `OtpPurpose.java` | **Reuse / Modify** | Add consumption tracking / atomic attempt increment / email normalization for `FORGOT_PASSWORD` and `REGISTRATION`. |
| `DemoOtpService.java` | **Modify / Scope to `dev,test`** | Gate `"123456"` demo service behind `@Profile({"dev", "test"})`; add `EmailOtpService` for real email delivery in production (using `SecureRandom`). |
| `OtpController.java` | **Modify** | Keep `/api/auth/otp/{send,verify,resend}`, add rate limiting / purpose validation and return a short-lived verification proof or bind verification cleanly. |
| `RegistrationController.java`, `RegistrationService.java` | **Modify** | Switch registration verification from mobile OTP to Email OTP (`email_verified = true`, `mobile_verified = false`), make email mandatory, secure `/users/{userId}/roles` behind authentication (`@AuthenticationPrincipal`). |
| `AuthController.java`, `AuthService.java` | **Modify** | Add email+password login, remove `LOGIN` OTP bypass & `mobileVerified` login block, issue JWT + refresh cookie, secure role selection with pre-auth token, add `/refresh`, `/logout`, `/me`, `/forgot-password`, `/reset-password`. |
| `SecurityConfig.java` | **Modify** | Replace `formLogin`/`httpBasic` with `STATELESS` session policy, `JwtAuthenticationFilter`, `CorsConfigurationSource`, `AuthenticationEntryPoint`, `AccessDeniedHandler`, and `@EnableMethodSecurity`. |
| `GlobalExceptionHandler.java`, `ErrorResponse.java` | **Modify** | Add handlers for `AuthenticationException`, `AccessDeniedException`, `BadCredentialsException`, and structured error codes/timestamps without breaking existing `ErrorResponse(message)` tests. |
| `Login.tsx`, `Register.tsx` | **Modify** | Connect `Login.tsx` to real login + role picker + forgot/reset password; update `Register.tsx` to verify Email OTP (mandatory email, no mobile OTP, FPO name field when `FPO` selected). |
| `FarmerLayout.tsx`, `BuyerLayout.tsx`, `FpoLayout.tsx`, `AdminLayout.tsx` | **Modify** | Replace hardcoded user labels with `/api/auth/me` session context, enforce role route guard, wire real logout. |
| `spring.security.user.*` in `application.properties` | **Retire** | Remove default single-user basic/form login credentials once custom auth is active. |

---

## B. Database Compatibility Analysis

Inspection source of truth: `database/migrations/001_identity_and_role_accounts.sql` through `006_drop_legacy_columns.sql` and JPA entities.

### Compatibility Matrix

| Fixed Requirement | Current Schema Support | Status | Exact Finding / Gap |
| :--- | :--- | :--- | :--- |
| **Mandatory full name** | `users.full_name VARCHAR(150) NOT NULL` | **Supported** | Matches `User.java`. |
| **Mandatory mobile number** | `users.mobile_number VARCHAR(20) NOT NULL` + `uk_users_mobile_number` | **Supported** | E.164 normalized and unique. |
| **Mandatory email** | `role_accounts.email VARCHAR(255)` (nullable!) + `ux_role_accounts_email_lower` (`WHERE email IS NOT NULL`). Legacy `users.email` dropped in `006`. | **Partial / Schema Friction** | 1. `role_accounts.email` is currently nullable (`NULL` allowed).<br>2. `email` is stored per `role_account`, NOT on `users`. Because `ux_role_accounts_email_lower` enforces global uniqueness across all `role_accounts`, a single user with two roles (`FARMER` and `BUYER`) **cannot** store the same email on both `role_accounts` rows! |
| **Email verification** | `role_accounts.email_verified BOOLEAN NOT NULL DEFAULT FALSE` | **Supported (on `role_accounts`)** | Works per role account; however, if a user logs in via `email + password` or resets password via email, `role_accounts.email` maps 1:1 to one `RoleAccount` -> `User`. |
| **Mobile verification status** | `users.mobile_verified BOOLEAN NOT NULL DEFAULT FALSE` | **Supported** | Schema defaults to `FALSE`. Only `RegistrationService.java:83` incorrectly forces `true`. |
| **Password hashing** | `users.password_hash VARCHAR(255) NOT NULL` | **Supported** | Shared across all roles of a `User`. Sufficient for BCrypt hashes (60–72 chars including `{bcrypt}` prefix). |
| **Multiple role accounts** | `role_accounts` with `UNIQUE (user_id, role)`, `role_status` (`ACTIVE`/`INACTIVE`/`SUSPENDED`) | **Supported** | Cleanly models 0..N roles per `User` and links `farmers`/`buyers`/`fpo_members` to `role_account_id`. |
| **Refresh-token session storage** | None | **Missing** | No table exists for refresh token hashes, expiry, or role-bound sessions. |
| **Token rotation & revocation** | None | **Missing** | Requires `refresh_tokens` table with `token_hash`, `token_family_id`, `replaced_by_id`, `revoked_at`, `revocation_reason`, `role_account_id`, `user_id`. |
| **OTP expiry & attempt tracking** | `otp_verifications` (`destination`, `purpose`, `otp_hash`, `expires_at`, `attempts`, `used`, `verified_at`, `created_at`) | **Partial** | Supports expiry, hashed OTP, and attempt count. Missing: `consumed_at` (or separate `used` vs `verified` lifecycle) so a verified OTP cannot be replayed after registration/password reset completes, and optionally `user_id`/channel metadata. |

### Detailed Schema Conflict: `email` on `role_accounts` vs. Multi-Role & Mandatory Email

In `001_identity_and_role_accounts.sql`:
- `users` does **not** have an `email` column (any legacy `users.email` is dropped in `006_drop_legacy_columns.sql`).
- `role_accounts` has `email VARCHAR(255)` (nullable) and `CREATE UNIQUE INDEX ux_role_accounts_email_lower ON role_accounts (LOWER(email)) WHERE email IS NOT NULL;`.

This creates two architectural edge cases under the finalized requirements:
1. **Multi-role registration with one email:** If a user registers as `FARMER` with `kartik@example.com`, and later adds `BUYER` (`POST /api/auth/users/{userId}/roles` or `/api/auth/roles`), they cannot register `BUYER` with `kartik@example.com` on `role_accounts.email` without violating `ux_role_accounts_email_lower`—yet forcing the same person to invent a second email address per role degrades UX unless primary email lives on `users` (or secondary role accounts leave `role_accounts.email` `NULL` while relying on `users.email`).
2. **Email login & password reset:** If email is only on `role_accounts`, a user who registered `FARMER` with `email = a@x.com` and `BUYER` with `email = b@x.com` has two different emails pointing to the same `User` (which shares one `password_hash`). Logging in with `a@x.com` finds `RoleAccount(FARMER)` -> `User`. Should `AuthService` offer all active roles of `User` or only the role matching that email?

### Smallest Safe Database Changes Proposed (For Milestone 2 Approval)

Do **not** drop or rewrite existing tables. Propose the smallest non-destructive migration (`007_auth_sessions_and_email_hardening.sql`):

1. **Create `refresh_tokens` table** (required):
   - `id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY`
   - `user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT`
   - `role_account_id BIGINT REFERENCES role_accounts(id) ON DELETE RESTRICT` *(nullable only if pre-role-selection tokens are avoided; in our design, refresh tokens are issued **only** after role resolution so `role_account_id` should be `NOT NULL`)*
   - `token_family_id UUID NOT NULL`
   - `token_hash VARCHAR(128) NOT NULL UNIQUE` *(SHA-256 hex/base64 of CSPRNG opaque token)*
   - `expires_at TIMESTAMPTZ NOT NULL`
   - `revoked_at TIMESTAMPTZ`
   - `revocation_reason VARCHAR(50)` *(e.g. `ROTATED`, `LOGOUT`, `LOGOUT_ALL`, `REUSE_DETECTED`, `PASSWORD_RESET`, `ADMIN_REVOKED`)*
   - `replaced_by_id BIGINT REFERENCES refresh_tokens(id) ON DELETE SET NULL`
   - `user_agent VARCHAR(500)`, `ip_address VARCHAR(64)`
   - `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`, `last_used_at TIMESTAMPTZ`
   - Indexes on `(user_id, revoked_at)`, `(token_family_id)`, `(expires_at)`.
2. **Add `consumed_at TIMESTAMPTZ` to `otp_verifications`** (smallest safe addition to prevent replay of already-verified OTPs in `register` / `reset-password`), or add `OtpPurpose` values (`REGISTRATION_EMAIL`, `PASSWORD_RESET`) if needed (since `purpose` is `VARCHAR(30)` with no DB check constraint, existing `EMAIL_VERIFICATION` and `FORGOT_PASSWORD` work without DDL!).
3. **Email placement decision (Requires Human Confirmation — see Implementation Plan):**
   - **Option A (Zero changes to `users` / `role_accounts` DDL):** Keep `email` on `role_accounts` (`email` enforced `@NotBlank` on `RegisterRequest`, optional on `AddRoleRequest` since the identity already has an email on its first `role_account`). Email login resolves `RoleAccountRepository.findByEmailIgnoreCase(email)` -> `User`.
   - **Option B (Identity-level email on `users`):** Add nullable-backfilled `email` and `email_verified` on `users` (`UNIQUE (LOWER(email))`), keeping `role_accounts.email` optional as a role-specific contact alias. **Requires explicit human confirmation** because it modifies `users`.

---

## E. Security Review & Threat Matrix

| Risk Area | Current Exposure | Concrete Attack / Failure Mode | Required Mitigation (Milestone 2+) |
| :--- | :--- | :--- | :--- |
| **JWT Signature & Expiry** | Not implemented yet | Unsigned/weak `alg:none` or HS256 with short secret can be forged; long-lived access tokens allow persistent access after logout. | Use HMAC-SHA256 (`>= 256-bit` secret from env `JWT_SECRET`, or RS256/EdDSA) with strict `iss`, `aud`, `exp` (10–15 min), `iat`, `jti`; reject tokens missing `alg` or `role_account_id`. |
| **Refresh-Token Theft & Reuse** | Not implemented yet | Stolen refresh token replayed after legitimate rotation goes undetected. | Store **SHA-256 hash** only; rotate on every `/api/auth/refresh`; bind to `token_family_id`. If a previously rotated (`revoked_at IS NOT NULL`, `revocation_reason = 'ROTATED'`) token is presented again, **revoke the entire `token_family_id`** immediately and return `401`. |
| **Cookie Configuration** | Not applicable yet | Refresh token exposed to XSS (`localStorage`) or sent over HTTP / cross-site CSRF. | Access token in JS memory only. Refresh token in `HttpOnly`, `Secure` (prod), `SameSite=None` (required when Vercel `*.vercel.app` / custom domain calls Render `*.onrender.com` cross-site; `SameSite=Lax` when same-site via Next.js proxy), `Path=/api/auth`, `Max-Age` matching DB expiry. |
| **CSRF** | `csrf.disable()` globally | With `SameSite=None` refresh cookies on `/api/auth/refresh` and `/api/auth/logout`, a malicious site can trigger a cross-origin POST with cookies. | Keep Bearer JWT immune to CSRF for API calls; protect cookie-bearing `/api/auth/refresh` and `/api/auth/logout` by verifying `Origin` / `Referer` allowlist + requiring a custom header (e.g., `X-Requested-With: XMLHttpRequest` or `X-Auth-Client: web`) or double-submit CSRF cookie. |
| **CORS** | No `CorsConfigurationSource` | Either browser blocks Vercel->Render requests, or wildcard `*` with `allowCredentials(true)` fails/exposes API. | Explicit `CorsConfiguration`: exact `allowedOrigins` from env (`FRONTEND_ORIGINS`), `allowCredentials(true)`, restricted methods & headers (`Authorization`, `Content-Type`, `X-Requested-With`). |
| **OTP Brute Force** | 5 attempts on `DemoOtpService`, non-atomic, no send rate limit | Parallel requests race past `attempts < 5`; attackers spam `/otp/send` for inbox flooding or attempt guessing across new OTPs. | Use `SecureRandom` 6-digit OTPs in prod; atomic DB increment (`UPDATE ... SET attempts = attempts + 1 WHERE id = :id AND attempts < 5 AND used = FALSE`); enforce per-destination resend cooldown (e.g., 60s) + hourly cap + IP rate limit; invalidate prior unused OTPs on new send. |
| **Login Brute Force** | Unlimited attempts | Credential stuffing / password guessing against mobile or email. | Rate-limit `/api/auth/login` by IP + normalized identifier (sliding window / progressive backoff or temporary lockout after N failed attempts, logged to `audit_logs`). |
| **Account Enumeration** | `AuthService` returns distinct messages (`"Invalid mobile number"`, `"User identity is not active"`, `"Invalid credentials"`); `select-role` leaks email | Attackers discover registered mobiles/emails and active roles. | Return uniform generic error `"Invalid credentials"` (`401`) on login failures; return generic `"If an account exists, an OTP has been sent"` (`200`) on `/forgot-password` / OTP sends; require authentication for `/users/{userId}/roles` and pre-auth proof for `/role/select`. |
| **Password Storage** | BCrypt via `DelegatingPasswordEncoder` | Weak password policy (`min=8` only). | Keep BCrypt (cost >= 10, currently default 10 in Spring Security); retain min 8 chars + complexity/common-password checks without breaking existing tests. |
| **Role Escalation** | `POST /api/auth/users/{userId}/roles` is `permitAll()`; `POST /api/auth/select-role` is `permitAll()` | Unauthenticated attacker adds roles to any user or claims any role; client could tamper with role header if trusted. | Require authenticated JWT (and password/re-auth or matching `principal.userId`) for adding roles; block `ADMIN` self-add/registration; require cryptographic `preAuthToken` (or authenticated JWT) for `/role/select` and always verify `role_accounts` ownership + `ACTIVE` status in DB. |
| **Insecure Object-Level Authorization (IDOR)** | `OrderService` accepts raw `buyerId` / `actorUserId`; no controllers secured yet | Authenticated Farmer A mutates Farmer B's `SupplyListing`, or Buyer A reads Buyer B's `Order`. | Never take `actorUserId` or `farmerId`/`buyerId` as trusted identity from client; derive from `AuthenticatedPrincipal` (`userId`, `roleAccountId`, profile ID) and enforce ownership predicates (`@PreAuthorize` + service-layer guards). |
| **Session Revocation** | No sessions exist | Password reset or identity suspension (`SUSPENDED`/`DEACTIVATED`) leaves old tokens valid. | Revoke all active `refresh_tokens` for `userId` on password reset, logout-all, or identity/role suspension; validate `identity_status == ACTIVE` and `role_status == ACTIVE` on refresh (and optionally short access TTL 10–15m, or token version check). |

---

## F. Post-Audit Remediation Status (Milestones 2–5)

- **Milestone 2:** Added identity-level `users.email`/`email_verified`, mandatory Email OTP with `otp_verifications.consumed_at`, `mobile_verified = false`, Brevo transactional delivery, `refresh_tokens` table, and public endpoint lockdown.
- **Milestone 3:** Replaced legacy mobile/form auth defaults with Spring Security `AuthenticationManager`, normalized email + mobile password login, stateless HS256 `ACCESS` & `PRE_AUTH` JWTs, `/api/auth/role/select`, and `/api/auth/me`.
- **Milestone 4:** Implemented 256-bit `SecureRandom` opaque refresh tokens, SHA-256 hash persistence with 14-day rolling + 30-day `absolute_expires_at` (`008_refresh_token_absolute_expiry.sql`), `HttpOnly`/`Secure`/`SameSite=Lax` cookies, atomic rotation with reuse detection, idempotent `/api/auth/logout`, and Origin/CSRF validation.
- **Milestone 5:** Added `RolePermissionRegistry` + `PermissionConstants`, `ActiveSessionPrincipalCheckerImpl` (immediate `ACCESS` rejection on suspended/inactive identity or role), `@EnableMethodSecurity(prePostEnabled = true)`, strict URL namespaces (`/api/admin/**`, `/api/farmer/**`, `/api/buyer/**`, `/api/fpo/**`, `/api/orders/**`, `/api/marketplace/**`), ownership guards (`DomainIdentityResolver`, `SupplyGuard`, `RequirementGuard`, `OrderGuard`, `FpoGuard`), DB-scoped queries, role-based order transition + item-redaction rules, and audited `/api/admin/**` operations.
- **Milestone 6:** Implemented complete non-enumerating email OTP account recovery (`/api/auth/forgot-password`, `/api/auth/forgot-password/verify-otp`, `/api/auth/reset-password`) using Brevo-backed `OtpSender`, single-use SHA-256 `PasswordResetToken` (`password_reset_tokens`), shared 12–72 UTF-8 byte `PasswordPolicyValidator` aligned across registration and reset, immediate JWT invalidation via `users.token_version` (`tokenVersion` claim verified live in `ActiveSessionPrincipalCheckerImpl`), cross-role `refresh_tokens` revocation + cookie clearance, and multi-instance PostgreSQL-backed rate limiting (`RateLimitService` + `rate_limit_buckets`, `009_account_recovery_and_security.sql`). Remaining unimplemented business modules outside current scope (`logistics/shipments`, `verification_documents`, `notifications`, `matching`, `forecasting`) still require future endpoints as those features are built.
