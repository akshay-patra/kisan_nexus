# Kisan Nexus — Authentication Architecture Blueprint

**Scope:** Internal modular authentication subsystem inside the Kisan Nexus Spring Boot backend (`com.kisannexus.authentication` and `com.kisannexus.security`) paired with the Next.js frontend (`frontend/src`).  
**Design Principle:** No separate auth microservice and no premature external library, while preserving strict package boundaries (`security` / `authentication` vs. domain modules) so core token, OTP, and session mechanics can be extracted cleanly later.

---

## 1. Modular Package Boundaries

```text
com.kisannexus
├── security/                           # Generic Spring Security & stateless token mechanics (domain-agnostic)
│   ├── SecurityConfig.java             # FilterChain, STATELESS, explicit CORS, AuthenticationManager, EntryPoint, AccessDeniedHandler
│   ├── PasswordConfig.java             # DelegatingPasswordEncoder (BCrypt default)
│   ├── JwtProperties.java              # @ConfigurationProperties(prefix = "app.security.jwt")
│   ├── RefreshProperties.java          # @ConfigurationProperties(prefix = "app.security.refresh")
│   ├── AccountRecoveryProperties.java  # @ConfigurationProperties(prefix = "app.security.recovery")
│   ├── PasswordPolicyValidator.java    # Shared 12-72 byte BCrypt-safe password policy validator
│   ├── RateLimitBucket.java            # JPA entity -> rate_limit_buckets (hashed IP/identifier buckets)
│   ├── RateLimitRepository.java        # Pessimistic row-locked sliding-window persistence
│   ├── RateLimitService.java           # Multi-instance PostgreSQL-backed rate limiting (REQUIRES_NEW)
│   ├── ClientIpResolver.java           # Caller IP extraction for hashed rate-limit keys
│   ├── JwtTokenType.java               # ACCESS, PRE_AUTH
│   ├── JwtService.java                 # HS256 ACCESS (with tokenVersion) + PRE_AUTH token service (jjwt 0.12.6)
│   ├── AuthorityResolver.java          # Domain-agnostic SPI resolving backend authorities for activeRole
│   ├── ActiveSessionPrincipalChecker.java # SPI verifying live User/RoleAccount active status on ACCESS JWT requests
│   ├── JwtAuthenticationException.java # AuthenticationException for token failures
│   ├── JwtAuthenticationFilter.java    # OncePerRequestFilter extracting Bearer JWT (skips /refresh; tolerant on /logout)
│   ├── CookieCsrfOriginFilter.java     # Origin/Referer allowlist + X-Requested-With check on cookie endpoints
│   ├── RefreshCookieService.java       # HttpOnly, Secure, SameSite=Lax, Path=/api/auth cookie builder/clearer
│   ├── RestAuthenticationEntryPoint.java # 401 JSON ErrorResponse
│   ├── RestAccessDeniedHandler.java    # 403 JSON ErrorResponse
│   └── AuthenticatedPrincipal.java     # Immutable principal (userId, roleAccountId, activeRole, tokenType, authorities)
│
├── authentication/                     # Identity workflows (registration, login, role select, refresh, logout, me, OTP)
│   ├── AuthController.java             # /api/auth/login, /role/select, /refresh, /logout, /me
│   ├── RegistrationController.java     # /api/auth/register (/users/{userId}/roles locked down in SecurityConfig)
│   ├── AuthService.java                # AuthenticationManager credential check, role resolution, token/session orchestration
│   ├── RefreshTokenService.java        # CSPRNG 256-bit opaque tokens, SHA-256 hashing, atomic rotation, reuse detection
│   ├── RefreshTokenException.java      # Generic 401 authentication exception for refresh failures
│   ├── KisanUserDetails.java           # Spring Security UserDetails backed by User entity & IdentityStatus
│   ├── KisanUserDetailsService.java    # Loads identity by normalized email or E.164 mobile number
│   ├── RegistrationService.java        # Identity/role/profile atomic onboarding (Email OTP gated)
│   ├── RefreshToken.java               # JPA entity -> refresh_tokens table (SHA-256 hash + absolute_expires_at)
│   ├── RefreshTokenRepository.java     # Atomic consumeIfActive update, replacement link, family/user revocation
│   ├── recovery/
│   │   ├── AccountRecoveryController.java # /api/auth/forgot-password, /forgot-password/verify-otp, /reset-password
│   │   ├── AccountRecoveryService.java    # Non-enumerating recovery, reset token issuance, session/JWT revocation
│   │   ├── PasswordResetToken.java        # Entity -> password_reset_tokens (SHA-256 hash, 10m TTL, single-use)
│   │   ├── PasswordResetTokenRepository.java # Atomic consumeIfValid + active-token revocation
│   │   └── dto/                           # Recovery request/response DTOs
│   └── otp/
│       ├── OtpController.java          # /api/auth/otp/{send,verify,resend}
│       ├── OtpService.java             # Hardened OTP verification & rate-limiting logic
│       ├── DemoOtpService.java         # Demo OTP service restricted to @Profile({"dev", "test"})
│       ├── OtpSender.java              # Delivery abstraction (ConsoleOtpSender vs BrevoEmailOtpSender)
│       ├── OtpVerification.java        # Entity -> otp_verifications (+ consumedAt)
│       ├── OtpRepository.java
│       └── OtpPurpose.java             # EMAIL_VERIFICATION, FORGOT_PASSWORD, ADD_ROLE (legacy MOBILE_REGISTRATION/LOGIN deprecated)
```

> **Extraction Boundary Rule:** Classes in `com.kisannexus.security` MUST NOT import `Farmer`, `Buyer`, `Fpo`, `Order`, or `SupplyListing`. Domain-specific profile creation during registration is isolated behind `RoleProfileProvisioner` (or `RegistrationService` orchestrating domain repositories), and domain-specific authority loading is isolated behind an `AuthorityLoader` interface.

---

## 2. Exact Component Responsibilities

### A. Registration (`RegistrationController` + `RegistrationService`)
1. Accepts `RegisterRequest` with **mandatory** `fullName`, `mobileNumber`, `email`, `password`, and `role` (`FARMER`, `BUYER`, or `FPO`; `ADMIN` strictly rejected).
2. Normalizes `mobileNumber` to E.164 via `MobileNumberNormalizer.normalizeToE164()` and `email` via `normalizeOptionalEmail()` (trimmed lowercase, non-blank).
3. Verifies that a recent, **unconsumed** `OtpVerification` exists for `(normalizedEmail, OtpPurpose.EMAIL_VERIFICATION)` where `used = true`, `verifiedAt != null`, `verifiedAt` is within a short completion window (e.g., 15 minutes), and `consumedAt == null`. Marks `consumedAt = now` atomically inside the registration transaction so it cannot be replayed.
4. Enforces `email` uniqueness via `RoleAccountRepository.existsByEmailIgnoreCase(normalizedEmail)`.
5. Checks `UserRepository.findByMobileNumber(normalizedMobile)`:
   - **New user:** Creates `User` with `passwordHash = passwordEncoder.encode(rawPassword)`, `identityStatus = ACTIVE`, and **`mobileVerified = false`** (never `true`).
   - **Existing user (adding a role during registration):** Requires `identityStatus == ACTIVE`, verifies `passwordEncoder.matches(rawPassword, user.getPasswordHash())`, and does **not** alter `user.getMobileVerified()`.
6. Creates `RoleAccount` (`roleStatus = ACTIVE`, `email = normalizedEmail`, **`emailVerified = true`**, `profileCompleted` computed from actual supplied profile fields) and delegates profile creation (`Farmer`, `Buyer`, or `Fpo` + `FpoMember(ADMIN)`).
7. Returns `RegistrationResponse` (HTTP `201`). **Does not issue login tokens automatically** (or redirects user to `/login` to authenticate cleanly — consistent with existing `Register.tsx` flow).

### B. Email OTP Generation & Verification (`OtpController` + `OtpService` + `OtpSender`)
1. **Supported active purposes:** `EMAIL_VERIFICATION` (registration / email verification), `FORGOT_PASSWORD` (password recovery), and `ADD_ROLE` (optional if adding role requires email verification). `MOBILE_REGISTRATION` and `LOGIN` remain in enum only for schema/legacy compatibility and must be rejected/disabled in production login/registration flows.
2. **Generation (`sendOtp` / `resendOtp`):**
   - Normalizes destination as email (`trim().toLowerCase()`) for `EMAIL_VERIFICATION` and `FORGOT_PASSWORD`.
   - Enforces cooldown (e.g., 60s since latest `created_at` for same `destination + purpose`) and per-destination/per-IP rate limit.
   - Invalidates prior unused (`used = false`) OTPs for the same `(destination, purpose)`.
   - Generates a 6-digit numeric OTP using `SecureRandom` in production (`DemoOtpService` with `"123456"` strictly gated to `dev`/`test` profiles).
   - Stores `passwordEncoder.encode(otp)` in `otp_verifications.otp_hash` with `expires_at = now + 5m`, `attempts = 0`, `used = false`.
   - Dispatches email asynchronously via `OtpSender` (`JavaMailSender` SMTP or transactional email API in `prod`; console log in `dev`/`test`).
3. **Verification (`verifyOtp`):**
   - Atomically increments `attempts` (`attempts < MAX_ATTEMPTS (5)`, `used = false`, `expires_at > now`).
   - Compares candidate OTP with `otp_hash` via `passwordEncoder.matches()`.
   - On match: sets `used = true`, `verified_at = now`. Never returns the OTP or sensitive identity data.
   - For `FORGOT_PASSWORD`: returns a short-lived single-use **password-reset proof token** (or consumes the verified OTP directly inside `POST /api/auth/reset-password` within the verification window). See API Contract for details.

### C. Password Hashing (`PasswordConfig`)
- Reuses `PasswordEncoderFactories.createDelegatingPasswordEncoder()` which defaults to `{bcrypt}` (`BCryptPasswordEncoder`).
- Used consistently for `users.password_hash` and `otp_verifications.otp_hash`.

### D. Email / Mobile Login (`AuthController` + `AuthService` + `KisanUserDetailsService`)
1. Accepts `LoginRequest` with `identifier` (email or mobile number; `@JsonAlias("mobileNumber")` kept for backward compatibility) and mandatory `password`.
2. **Identifier Resolution (`KisanUserDetailsService`):**
   - If `identifier` contains `@`: normalize lowercase trimmed email -> look up `UserRepository.findByEmailIgnoreCase(email)` with `RoleAccountRepository.findByEmailIgnoreCase(email)` fallback.
   - Else: normalize via `MobileNumberNormalizer.normalizeToE164(identifier)` -> look up `UserRepository.findByMobileNumber(mobile)`.
3. **Spring Security Authentication:** `AuthService` delegates credential + identity-status verification to Spring Security's `AuthenticationManager` (`DaoAuthenticationProvider` backed by `KisanUserDetailsService` and `PasswordEncoder`).
   - **No OTP during normal login.**
   - **Does NOT block on `user.getMobileVerified() == false`** (since mobile verification is deferred).
   - Maps `BadCredentialsException` / unknown user to uniform `401` (`"Invalid credentials"`) to prevent account enumeration, and `AccountStatusException` (`SUSPENDED` / `DEACTIVATED`) to `403` (`"Account is not active"`).
4. Queries `RoleAccountRepository.findByUserIdAndRoleStatus(user.getId(), RoleStatus.ACTIVE)`.
   - **0 active roles:** Throws `DisabledException` (`403`, no tokens issued).
   - **1 active role:** Proceeds directly — calls `JwtService.generateAccessToken(...)` (`15m` TTL, role-scoped `ACCESS` JWT) and returns `LoginResponse` with `accessToken`, `tokenType = "Bearer"`, `expiresIn`, `requiresRoleSelection = false`, and `selectedRole`.
   - **2+ active roles:** **Does NOT issue an `ACCESS` token yet.** Calls `JwtService.generatePreAuthToken(userId)` (`5m` TTL, `tokenType = PRE_AUTH`, authority `PRE_AUTH`) and returns `requiresRoleSelection = true`, `preAuthToken`, `tokenType = "Bearer"`, `expiresIn`, and `availableRoles`.

### E. Role Selection (`POST /api/auth/role/select`)
1. Protected in `SecurityConfig` to require `PRE_AUTH` authority (supplied via `Authorization: Bearer <preAuthToken>`).
2. Accepts `SelectRoleRequest` (`@NotNull Long roleAccountId`).
3. Extracts `userId` strictly from the verified `AuthenticatedPrincipal` (`principal.tokenType() == JwtTokenType.PRE_AUTH`) — **never** trusts a client-supplied `userId` or unverified role claim.
4. Loads `RoleAccountRepository.findById(request.getRoleAccountId())` and verifies `roleAccount.getUser().getId().equals(principal.userId())` and `roleAccount.getRoleStatus() == RoleStatus.ACTIVE` and `user.getIdentityStatus() == IdentityStatus.ACTIVE` (otherwise throws `AccessDeniedException` -> `403`).
5. Issues a role-specific `ACCESS` JWT (`roleAccountId`, `activeRole`) via `JwtService.generateAccessToken(...)` and returns `LoginResponse` with `accessToken`, `selectedRole`, and `availableRoles`.
*(Note: Legacy `/api/auth/select-role` has been retired and is explicitly `.denyAll()` in `SecurityConfig`.)*

### F. JWT Generation & Validation (`JwtService` + `JwtAuthenticationFilter`)
- **Access Token (Stateless HS256 JWT, 15 min / 900000 ms default TTL):**
  - Claims: `sub` (`userId` string), `userId` (Long), `roleAccountId` (Long), `activeRole` (`FARMER`|`BUYER`|`FPO`|`ADMIN`), `tokenType` (`"ACCESS"`), `authorities` (`["ROLE_<ACTIVE_ROLE>"]`), `jti` (UUID), `iss` (`"kisan-nexus"`), `iat`, `exp`.
  - Kept in **frontend memory only** (Milestone 5) — never in `localStorage` or `sessionStorage`.
  - Sent on API requests via `Authorization: Bearer <accessToken>`.
- **Pre-Auth Token (Short-lived HS256 JWT, 5 min / 300000 ms default TTL):**
  - Claims: `sub` (`userId` string), `userId` (Long), `tokenType` (`"PRE_AUTH"`), `authorities` (`["PRE_AUTH"]`), `jti` (UUID), `iss` (`"kisan-nexus"`), `iat`, `exp`.
  - Explicitly rejected (`401`) by `JwtAuthenticationFilter` for all endpoints except `POST /api/auth/role/select`.
- **Validation (`JwtAuthenticationFilter`):** `OncePerRequestFilter` extracts `Authorization: Bearer ...`, verifies HMAC-SHA256 signature (`>= 32-byte` secret), `iss`, `exp`, `tokenType`, and endpoint compatibility (`PRE_AUTH` only allowed on `POST /api/auth/role/select`; `ACCESS` disallowed on `POST /api/auth/role/select`), populates `SecurityContextHolder` with `AuthenticatedPrincipal`, and delegates failures to `RestAuthenticationEntryPoint` (`401` JSON `ErrorResponse`).

### G. Refresh-Token Generation, Rotation & Reuse Detection (`RefreshTokenService` + `RefreshCookieService`) *(Implemented — Milestone 4)*
1. **Token Generation & Storage:** Uses `SecureRandom` (256-bit / 32 random bytes, Base64URL without padding) so tokens carry zero embedded user/role metadata. Only the 64-character lowercase SHA-256 hex digest is persisted in `refresh_tokens` (`007` + `008_refresh_token_absolute_expiry.sql`), compared with `MessageDigest.isEqual` during validation, and raw tokens are never logged or returned in JSON responses.
2. **Rolling & Absolute Lifetimes:** Every new session sets `absolute_expires_at = now + 30 days` (`REFRESH_SESSION_ABSOLUTE_EXPIRATION_MS=2592000000`) and `expires_at = min(now + 14 days, absolute_expires_at)` (`REFRESH_TOKEN_EXPIRATION_MS=1209600000`). Subsequent rotations may advance rolling expiry by 14 days but **never beyond `absolute_expires_at`**.
3. **Cookie Delivery & Same-Origin Proxy:** `RefreshCookieService` issues `KISAN_REFRESH_TOKEN` (`REFRESH_COOKIE_NAME`) with `HttpOnly=true`, `Secure=true` in production (`REFRESH_COOKIE_SECURE`), `SameSite=Lax`, `Path=/api/auth`, and no `Domain` attribute. In the frontend, [next.config.ts](file:///d:/NEXUS/LAB/KISAN%20NEXUS%20COMMERCE/kisan_nexus/frontend/next.config.ts) already defines `rewrites` from `/api/auth/:path*` to the Render backend origin so browser requests are same-origin for `SameSite=Lax`; live Vercel-to-Render proxy cookie forwarding still requires cloud deployment verification in Milestone 5.
4. **Origin & CSRF Defense (`CookieCsrfOriginFilter` + CORS):** All `POST /api/auth/refresh` and `POST /api/auth/logout` requests must pass both an explicit `Origin`/`Referer` allowlist (`APP_CORS_ALLOWED_ORIGINS`, never `*`) and the custom `X-Requested-With` header (`403 Forbidden` otherwise). Explicit CORS with `allowCredentials(true)` permits `X-Requested-With`, `Authorization`, `Content-Type`.
5. **Atomic Rotation & Concurrency Policy:** `RefreshTokenService.rotateToken` verifies user (`ACTIVE`) + role (`ACTIVE`) and executes an atomic conditional SQL update (`RefreshTokenRepository.consumeIfActive`: `UPDATE ... SET revoked_at = :now, revocation_reason = 'ROTATED' WHERE id = :id AND revoked_at IS NULL AND expires_at > :now AND absolute_expires_at > :now`). Only one concurrent request can return `1` and insert a linked replacement (`replaced_by_id`) preserving `user_id`, `role_account_id`, `token_family_id`, and `absolute_expires_at`.
6. **Reuse Detection:** Presenting an already `ROTATED` or `REUSE_DETECTED` token (including losing concurrent calls under strict single-use policy; Milestone 5 frontend avoids parallel calls via a single-flight mutex) triggers `PROPAGATION_REQUIRES_NEW` revocation of the entire `token_family_id` (`REUSE_DETECTED`), records a sanitized `AuditLog` (`REFRESH_TOKEN_REUSE_DETECTED` / `CONCURRENT_REFRESH_OR_REPLAY_DETECTED` with `tokenFamilyId` only — never raw tokens), clears the cookie, and returns `401`. Unrelated user sessions and ordinary expired cookies (`expires_at <= now` without prior revocation) do not trigger false theft revocations.

### H. Logout & Session Revocation (`POST /api/auth/logout`) *(Implemented — Milestone 4)*
- Protected by `CookieCsrfOriginFilter` (`Origin`/`Referer` + `X-Requested-With`). Does **not** require a valid/unexpired `ACCESS` JWT (and ignores `PRE_AUTH` or expired Bearer tokens in `JwtAuthenticationFilter`), while checking that an authenticated `ACCESS` principal cannot revoke another user's unrelated cookie (`403`).
- Revokes the active `token_family_id` (`revocation_reason = "LOGOUT"`), clears `KISAN_REFRESH_TOKEN` with matching `HttpOnly`, `Secure`, `SameSite=Lax`, `Path=/api/auth`, `Max-Age=0`, and returns `200 OK` `{ "message": "Logged out successfully" }` idempotently.
- **Stateless Access JWT Limitation:** Existing `ACCESS` JWTs remain valid until their 15-minute expiration unless a server-side token denylist is added later; Milestone 5 clears the in-memory `accessToken` immediately on logout.

### I. Forgot Password, Recovery Verification & Reset Password *(Implemented — Milestone 6)*
1. **`POST /api/auth/forgot-password`:** Normalizes email, checks PostgreSQL-backed IP & per-email limits (`429` + `Retry-After`), looks up authoritative `UserRepository.findByEmailIgnoreCase(email)` (never role-specific `role_accounts.email`), and dispatches `FORGOT_PASSWORD` OTP via the existing Brevo-backed `OtpSender` strictly when `IdentityStatus == ACTIVE && emailVerified == true`. Always returns uniform `200` (`"If the account is eligible, recovery instructions will be sent to the registered email address."`). Brevo failure rolls back the pending OTP and returns `503`.
2. **`POST /api/auth/forgot-password/verify-otp`:** Enforces purpose isolation (`FORGOT_PASSWORD` rejected on generic `/api/auth/otp/verify`), identity binding, 5-attempt limit, expiry, and atomic single-use OTP consumption (`OtpService.verifyAndConsumeOtp`), revokes any prior active `PasswordResetToken` for that user, and issues a single-use 256-bit `SecureRandom` Base64URL `resetToken` (10m TTL, persisted solely as SHA-256 hex hash in `password_reset_tokens`).
3. **`POST /api/auth/reset-password`:** Validates confirmation match and `PasswordPolicyValidator` (`>= 12` chars, `<= 72` UTF-8 bytes without truncation, passphrases/spaces allowed, weak patterns rejected), rejects JWTs/`PRE_AUTH`/refresh tokens, atomically consumes `PasswordResetToken`, hashes password with BCrypt, atomically increments `users.token_version` (immediately invalidating all previously issued `ACCESS` JWTs across instances), revokes all active `refresh_tokens` across all roles (`PASSWORD_RESET`), clears `KISAN_REFRESH_TOKEN` cookie, and logs `PASSWORD_RESET_COMPLETED` in `audit_logs`.

### J. Current Authenticated User (`GET /api/auth/me`)
- Protected by `JwtAuthenticationFilter` (requires valid `ACCESS` JWT).
- Reads `userId` and `roleAccountId` from `AuthenticatedPrincipal`, loads `User` and active `RoleAccount`s from the database, and returns `AuthMeResponse` (`userId`, `fullName`, `mobileNumber`, `email`, `emailVerified`, `mobileVerified`, `identityStatus`, `selectedRole`, `availableRoles`, `authorities`).

---

## 3. End-to-End Request Flows

### Flow 1: Registration with Mandatory Email OTP
```text
Client (Register.tsx)              Backend (/api/auth/*)                   PostgreSQL
  |                                   |                                      |
  |-- POST /otp/send                  |                                      |
  |   {destination: email,            |-- normalize email, check cooldown -->|
  |    purpose: EMAIL_VERIFICATION}   |-- hash 6-digit OTP (BCrypt) -------->| INSERT otp_verifications
  |<-- 200 {success: true} -----------|-- send email via OtpSender           |
  |                                   |                                      |
  |-- POST /otp/verify                |                                      |
  |   {destination: email, otp,       |-- atomic attempts++, BCrypt match ---->| UPDATE used=true, verified_at=now
  |    purpose: EMAIL_VERIFICATION}   |                                      |
  |<-- 200 {success: true} -----------|                                      |
  |                                   |                                      |
  |-- POST /register                  |                                      |
  |   {fullName, mobileNumber, email, |-- check unconsumed EMAIL_VERIFICATION| UPDATE consumed_at=now
  |    password, role, profileFields} |-- BCrypt password, mobileVerified=false
  |                                   |-- create User + RoleAccount(emailVerified=true) + Profile
  |<-- 201 RegistrationResponse ------|<-- COMMIT ---------------------------|
```

### Flow 2: Login, Role Selection, Refresh Rotation & Logout (Milestones 3 + 4)
```text
Client (In-Memory JWT + Cookie)     Backend (/api/auth/*)                   PostgreSQL
  |-- POST /login {identifier, pw} -->|                                      |
  |                                   |-- KisanUserDetailsService ---------->| SELECT users / role_accounts
  |                                   |-- AuthenticationManager (BCrypt)     |
  |                                   |-- verify IdentityStatus == ACTIVE    |
  |                                   |                                      |
  | [Case A: 1 active role]           |-- mint ACCESS JWT (15m) + opaque RT->| INSERT refresh_tokens (SHA-256 hash)
  |<-- 200 {accessToken, selectedRole}| + Set-Cookie: KISAN_REFRESH_TOKEN (HttpOnly, Secure, SameSite=Lax)
  |                                   |                                      |
  | [Case B: 2+ active roles]         |-- mint PRE_AUTH JWT (5m, NO cookie)  |
  |<-- 200 {preAuthToken, availableRoles, requiresRoleSelection:true}        |
  |-- POST /role/select               |                                      |
  |   Auth: Bearer <preAuthToken>     |-- verify PRE_AUTH + DB role owner -->| SELECT role_accounts
  |   {roleAccountId: 12}             |-- mint ACCESS JWT + opaque RT ------>| INSERT refresh_tokens (SHA-256 hash)
  |<-- 200 {accessToken, selectedRole}| + Set-Cookie: KISAN_REFRESH_TOKEN    |
  |                                   |                                      |
  | [Refresh Rotation]                |                                      |
  |-- POST /refresh (Origin + X-Requested-With + Cookie) ------------------->|
  |                                   |-- SHA-256 lookup, reuse/TTL checks ->| UPDATE consumeIfActive (atomic)
  |                                   |-- mint new ACCESS JWT + new RT ----->| INSERT replacement + link replacedBy
  |<-- 200 {accessToken, selectedRole}| + Set-Cookie: rotated KISAN_REFRESH_TOKEN
  |                                   |                                      |
  | [Logout]                          |                                      |
  |-- POST /logout (Origin + X-Requested-With + Cookie) -------------------->|
  |                                   |-- verify optional principal owner -->| UPDATE family revoked_at=now (LOGOUT)
  |<-- 200 {message: "Logged out"} ---| + Set-Cookie: KISAN_REFRESH_TOKEN=; Max-Age=0
```

### Flow 3: Forgot & Reset Password (Milestone 6 Implemented)
```text
Client                              Backend (/api/auth/*)                   PostgreSQL
  |-- POST /forgot-password {email} ->|-- RateLimit (IP + email) ----------->| rate_limit_buckets
  |                                   |-- lookup users.email (ACTIVE/verified)|
  |                                   |-- OtpService + Brevo OtpSender ------>| INSERT otp_verifications
  |<-- 200 (uniform non-enumerating) -|                                      |
  |-- POST /forgot-password/verify-otp|-- RateLimit + atomic verifyAndConsume>| UPDATE used=true, consumed_at=now
  |   {email, otp}                    |-- revoke prior reset tokens, mint 256-bit resetToken
  |<-- 200 {verified:true, resetToken}|                                      | INSERT password_reset_tokens (SHA-256)
  |-- POST /reset-password            |-- check policy (12..72B) & confirm   |
  |   {resetToken, newPw, confirmPw}  |-- atomic consumeIfValid (SHA-256) --->| UPDATE consumed_at=now
  |                                   |-- BCrypt hash + token_version + 1 --->| UPDATE users
  |                                   |-- revoke ALL active role sessions --->| UPDATE refresh_tokens (PASSWORD_RESET)
  |                                   |-- write PASSWORD_RESET_COMPLETED ---->| INSERT audit_logs
  |<-- 200 {success: true} + Clear KISAN_REFRESH_TOKEN Cookie ---------------|
```
