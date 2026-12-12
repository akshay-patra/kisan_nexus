# Kisan Nexus — Authentication API Contract

**Base Path:** `/api/auth` (Note: `frontend/.env.example` currently specifies `http://localhost:8080/api/v1` while `frontend/next.config.ts` rewrites `/api/auth/:path*` to `${apiOrigin}/api/auth/:path*`; keep `/api/auth` canonical across backend, Next.js rewrites, and frontend API client).  
**Content-Type:** `application/json`

---

## Existing Endpoints Mapping & Consolidation

| Existing / Planned Endpoint | Status (Milestone 3) |
| :--- | :--- |
| `POST /api/auth/register` (`RegistrationController`) | **Implemented (Milestone 2):** Mandatory `email` + verified `EMAIL_VERIFICATION` OTP; `mobileVerified = false`; identity email stored on `users`. |
| `POST /api/auth/otp/send`, `/verify`, `/resend` (`OtpController`) | **Implemented (Milestone 2):** Hardened email OTP (`EMAIL_VERIFICATION`, `FORGOT_PASSWORD`, `ADD_ROLE`); Brevo HTTP sender in `prod`; `DemoOtpService` restricted to `dev`/`test`. |
| `POST /api/auth/login` (`AuthController`) | **Implemented (Milestone 3):** Email OR mobile + password via Spring Security `AuthenticationManager`; issues `ACCESS` JWT (1 role) or `PRE_AUTH` JWT (2+ roles). |
| `POST /api/auth/role/select` (`AuthController`) | **Implemented (Milestone 3):** Canonical role selection using `Authorization: Bearer <preAuthToken>` and `{ "roleAccountId": ... }`. Legacy `/api/auth/select-role` is removed/denied. |
| `GET /api/auth/me` (`AuthController`) | **Implemented (Milestone 3):** Returns live `AuthMeResponse` for valid `ACCESS` JWT. |
| `POST /api/auth/users/{userId}/roles` (`RegistrationController`) | **Temporarily Denied (`403`):** Locked down until dedicated authenticated role-management milestone. |
| `POST /api/auth/forgot-password`, `/forgot-password/verify-otp`, `/reset-password` (`AccountRecoveryController`) | **Implemented (Milestone 6):** Non-enumerating Email OTP recovery, atomic OTP consumption -> single-use SHA-256 `resetToken` (`10m` TTL), BCrypt password reset (`12–72` UTF-8 bytes), `token_version` JWT invalidation, cross-role `refresh_tokens` revocation, cookie clearance, and `rate_limit_buckets` (`429`). |

---

## Standard Error Format

Reuses `com.kisannexus.common.exception.ErrorResponse` (`message`), extended cleanly (non-breaking) with optional `code` and `timestamp`:

```json
{
  "code": "INVALID_CREDENTIALS",
  "message": "Invalid credentials",
  "timestamp": "2026-12-10T10:15:30Z"
}
```

---

## Endpoint Specifications

### 1. `POST /api/auth/otp/send` (and `POST /api/auth/otp/resend`)
- **Purpose:** Generate and email a 6-digit OTP (`OtpPurpose`) for email verification or password reset.
- **Authentication:** Public (`permitAll`), rate-limited by IP and normalized destination.
- **Required Input:**
  ```json
  {
    "destination": "farmer@example.com",
    "purpose": "EMAIL_VERIFICATION"
  }
  ```
  - `purpose`: `EMAIL_VERIFICATION`, `FORGOT_PASSWORD` (or `ADD_ROLE`).
- **Expected Output (`200 OK`):**
  ```json
  {
    "success": true,
    "message": "If eligible, a verification code has been sent"
  }
  ```
- **Validation:** `@NotBlank @Email @Size(max = 255)` for email purposes; `@NotNull` purpose; reject unsupported/retired purposes (`MOBILE_REGISTRATION`, `LOGIN`) in production.
- **Error Cases:**
  - `400 Bad Request`: Missing/invalid email format or invalid `purpose`.
  - `429 Too Many Requests`: Resend cooldown active (< 60s) or hourly limit exceeded.

---

### 2. `POST /api/auth/otp/verify`
- **Purpose:** Verify a 6-digit OTP against the latest active `OtpVerification` record (`MAX_ATTEMPTS = 5`, 5-minute TTL).
- **Authentication:** Public (`permitAll`), rate-limited.
- **Required Input:**
  ```json
  {
    "destination": "farmer@example.com",
    "otp": "482910",
    "purpose": "EMAIL_VERIFICATION"
  }
  ```
- **Expected Output (`200 OK`):**
  ```json
  {
    "success": true,
    "message": "OTP verified successfully"
  }
  ```
- **Validation:** `@NotBlank` destination (normalized lowercase email), `@Pattern(regexp = "^\\d{6}$")` otp, `@NotNull` purpose.
- **Error Cases:**
  - `400 Bad Request`: Invalid format, expired OTP, wrong OTP, max attempts (5) reached, or already used (`{ "success": false, "message": "Invalid or expired OTP" }`).
  - `429 Too Many Requests`: Brute-force IP throttling triggered.

---

### 3. `POST /api/auth/register`
- **Purpose:** Create a new `User` identity (or attach a new `RoleAccount` to an existing mobile identity upon password verification), verify Email OTP, and provision the domain profile (`Farmer`, `Buyer`, or `Fpo` + `FpoMember`). Sets `emailVerified = true` and keeps **`mobileVerified = false`**.
- **Authentication:** Public (`permitAll`).
- **Required Input:**
  ```json
  {
    "fullName": "Ramesh Patil",
    "mobileNumber": "9876543210",
    "email": "ramesh@example.com",
    "password": "StrongPassword123",
    "role": "FARMER",
    "location": "Solapur, Maharashtra",
    "farmSize": 4.5,
    "farmSizeUnit": "ACRE",
    "farmingType": "ORGANIC"
  }
  ```
  - Mandatory fields: `fullName`, `mobileNumber`, `email`, `password`, `role` (`FARMER` | `BUYER` | `FPO`).
  - Role-specific mandatory field: `fpoName` when `role == FPO` (matches existing `RegistrationService`).
- **Expected Output (`201 Created`):**
  ```json
  {
    "id": 101,
    "roleAccountId": 201,
    "profileId": 301,
    "fullName": "Ramesh Patil",
    "mobileNumber": "+919876543210",
    "email": "ramesh@example.com",
    "role": "FARMER",
    "message": "Registration successful"
  }
  ```
- **Validation:**
  - `fullName`: `@NotBlank`, 2–150 chars.
  - `mobileNumber`: `@NotBlank`, valid E.164 or 10-digit Indian mobile (`MobileNumberNormalizer`).
  - `email`: `@NotBlank`, `@Email`, max 255 chars (upgraded from optional in Milestone 2).
  - `password`: `@NotBlank`, 8–100 chars.
  - `role`: `@NotNull`, must not be `ADMIN`.
  - Unconsumed verified `EMAIL_VERIFICATION` OTP within verification window (e.g. 15 min) must exist for `email`.
- **Error Cases:**
  - `400 Bad Request`: Validation error, unverified/expired/consumed Email OTP, missing `fpoName` for `FPO`, `ADMIN` role requested.
  - `409 Conflict` (or `400` if preserving existing handler): Email already registered, duplicate `role` on mobile identity, or duplicate `fpoRegistrationNumber`.
  - `401 Unauthorized`: Existing mobile identity found but supplied `password` does not match.

---

### 4. `POST /api/auth/login` *(Implemented — Milestone 3)*
- **Purpose:** Authenticate via **email + password** or **mobile number + password** (no OTP) using Spring Security `AuthenticationManager`. Issues an `ACCESS` JWT directly if 1 active role exists, or a short-lived `PRE_AUTH` JWT if 2+ active roles exist.
- **Authentication:** Public (`permitAll`).
- **Required Input:**
  ```json
  {
    "identifier": "ramesh@example.com",
    "password": "StrongPassword123"
  }
  ```
  *(Supports `@JsonAlias("mobileNumber")` for backward-compatible client payloads; `identifier` may be an email or E.164 / 10-digit Indian mobile number.)*
- **Expected Output (`200 OK`):**
  - **Single active role:**
    ```json
    {
      "userId": 101,
      "fullName": "Ramesh Patil",
      "mobileNumber": "+919876543210",
      "email": "ramesh@example.com",
      "accessToken": "<access-jwt>",
      "preAuthToken": null,
      "tokenType": "Bearer",
      "expiresIn": 900,
      "requiresRoleSelection": false,
      "requiresRoleCreation": false,
      "selectedRole": {
        "roleAccountId": 201,
        "role": "FARMER",
        "email": "ramesh@example.com",
        "emailVerified": true,
        "profileCompleted": true
      },
      "availableRoles": [
        {
          "roleAccountId": 201,
          "role": "FARMER",
          "email": "ramesh@example.com",
          "emailVerified": true,
          "profileCompleted": true
        }
      ],
      "message": "Login successful"
    }
    ```
    Also sets header `Set-Cookie: KISAN_REFRESH_TOKEN=<opaque>; Path=/api/auth; Max-Age=1209600; HttpOnly; Secure; SameSite=Lax`.
  - **Multiple active roles (NO `accessToken` and NO refresh cookie issued):**
    ```json
    {
      "userId": 101,
      "fullName": "Ramesh Patil",
      "mobileNumber": "+919876543210",
      "email": "kartik@example.com",
      "accessToken": null,
      "preAuthToken": "<pre-auth-jwt>",
      "tokenType": "Bearer",
      "expiresIn": 300,
      "requiresRoleSelection": true,
      "requiresRoleCreation": false,
      "selectedRole": null,
      "availableRoles": [
        { "roleAccountId": 201, "role": "FARMER", "email": "kartik@example.com", "emailVerified": true, "profileCompleted": true },
        { "roleAccountId": 202, "role": "BUYER", "email": "kartik@example.com", "emailVerified": true, "profileCompleted": true }
      ],
      "message": "Select an active role to continue"
    }
    ```
- **Validation:** `@NotBlank` `identifier` and `@NotBlank` `password`.
- **Error Cases:**
  - `400 Bad Request`: Blank `identifier` or blank `password`.
  - `401 Unauthorized`: Unknown identifier or incorrect password (`{ "message": "Invalid credentials" }`; never reveals whether the account exists).
  - `403 Forbidden`: Identity status is `SUSPENDED` or `DEACTIVATED` (`{ "message": "Account is not active" }`).

---

### 5. `POST /api/auth/role/select` *(Implemented — Milestones 3 & 4)*
- **Purpose:** Validate role-account ownership in DB for a multi-role user, mint a role-specific `ACCESS` JWT, and issue a persistent `HttpOnly` refresh session cookie.
- **Authentication:** Requires `Authorization: Bearer <preAuthToken>` (`tokenType == PRE_AUTH`, authority `PRE_AUTH`). Never trusts a client-supplied `userId`.
- **Required Input:**
  ```json
  {
    "roleAccountId": 202
  }
  ```
- **Expected Output (`200 OK` + `Set-Cookie: KISAN_REFRESH_TOKEN=...; Path=/api/auth; HttpOnly; Secure; SameSite=Lax`):**
  ```json
  {
    "userId": 101,
    "fullName": "Ramesh Patil",
    "mobileNumber": "+919876543210",
    "email": "kartik@example.com",
    "accessToken": "<role-scoped-access-jwt>",
    "preAuthToken": null,
    "tokenType": "Bearer",
    "expiresIn": 900,
    "requiresRoleSelection": false,
    "requiresRoleCreation": false,
    "selectedRole": {
      "roleAccountId": 202,
      "role": "BUYER",
      "email": "kartik@example.com",
      "emailVerified": true,
      "profileCompleted": true
    },
    "availableRoles": [ ... ],
    "message": "Role selected successfully"
  }
  ```
- **Validation:** `@NotNull` `roleAccountId`. `PRE_AUTH` JWT signature, issuer, and expiry verified; DB check confirms `roleAccount` exists, belongs to `principal.userId()`, `roleAccount.roleStatus == ACTIVE`, and `user.identityStatus == ACTIVE`.
- **Error Cases:**
  - `401 Unauthorized`: Missing, expired, tampered, malformed token, or `ACCESS` token sent instead of `PRE_AUTH`.
  - `403 Forbidden`: `roleAccountId` does not exist, belongs to another user, or role/identity is inactive.

---

### 6. `POST /api/auth/refresh` *(Implemented — Milestone 4)*
- **Purpose:** Atomically rotate the opaque refresh token from the `KISAN_REFRESH_TOKEN` `HttpOnly` cookie and issue a fresh 15-minute `ACCESS` JWT for the same user and role account.
- **Authentication:** `KISAN_REFRESH_TOKEN` `HttpOnly` cookie + `Origin`/`Referer` allowlist + `X-Requested-With` custom CSRF header (`JwtAuthenticationFilter` skips Bearer validation on `/refresh` so expired `ACCESS` headers do not block refresh).
- **Required Input:** Empty body (raw refresh token read exclusively from cookie; client `userId`/`roleAccountId` ignored).
- **Expected Output (`200 OK` + rotated `Set-Cookie: KISAN_REFRESH_TOKEN=...; Path=/api/auth; HttpOnly; Secure; SameSite=Lax`):**
  ```json
  {
    "accessToken": "<new-access-jwt>",
    "tokenType": "Bearer",
    "expiresIn": 900,
    "selectedRole": {
      "roleAccountId": 201,
      "role": "FARMER",
      "email": "ramesh@example.com",
      "emailVerified": true,
      "profileCompleted": true
    },
    "message": "Session refreshed successfully"
  }
  ```
- **Validation:** Well-formed opaque cookie present; SHA-256 hash exists in `refresh_tokens`; unrevoked; within rolling (14d) and absolute (30d) expiry; `user.identityStatus == ACTIVE` and `roleAccount.roleStatus == ACTIVE`; atomic single-use update succeeds (`consumeIfActive == 1`).
- **Error Cases (all clear `KISAN_REFRESH_TOKEN` cookie with `Max-Age=0`):**
  - `401 Unauthorized`: Missing/malformed/unknown/expired/logged-out token, or **token reuse detected** (revokes entire `token_family_id` and records `AuditLog`).
  - `403 Forbidden`: Untrusted/missing `Origin`/`Referer` or missing `X-Requested-With` header, or user/role account deactivated/suspended.

---

### 7. `POST /api/auth/logout` *(Implemented — Milestone 4)*
- **Purpose:** Revoke the current session's refresh-token family (`LOGOUT`) and clear the `KISAN_REFRESH_TOKEN` cookie. *(Note: Stateless `ACCESS` JWTs remain valid until their 15-minute expiry; frontend clears in-memory JWTs immediately.)*
- **Authentication:** Cookie + `Origin`/`Referer` + `X-Requested-With`. Does not require a valid `ACCESS` JWT (`PRE_AUTH` and expired Bearer headers are ignored); if a valid `ACCESS` JWT is provided, cross-user session revocation is blocked (`403`).
- **Required Input:** Empty body.
- **Expected Output (`200 OK` + `Set-Cookie: KISAN_REFRESH_TOKEN=; Path=/api/auth; Max-Age=0; HttpOnly; Secure; SameSite=Lax`):**
  ```json
  {
    "message": "Logged out successfully"
  }
  ```
- **Error Cases:** `403 Forbidden` (invalid Origin / missing `X-Requested-With`, or authenticated principal attempting to revoke a different user's cookie).

---

### 8. `GET /api/auth/me` *(Implemented — Milestone 3)*
- **Purpose:** Return authenticated user identity, live `selectedRole`, `availableRoles`, and `authorities` for a valid `ACCESS` JWT.
- **Authentication:** Required (`Authorization: Bearer <accessToken>`; `PRE_AUTH` tokens rejected with `401`).
- **Required Input:** None.
- **Expected Output (`200 OK`):**
  ```json
  {
    "userId": 101,
    "fullName": "Ramesh Patil",
    "mobileNumber": "+919876543210",
    "email": "ramesh@example.com",
    "emailVerified": true,
    "mobileVerified": false,
    "identityStatus": "ACTIVE",
    "selectedRole": {
      "roleAccountId": 201,
      "role": "FARMER",
      "email": "ramesh@example.com",
      "emailVerified": true,
      "profileCompleted": true
    },
    "availableRoles": [ ... ],
    "authorities": ["ROLE_FARMER"]
  }
  ```
- **Error Cases:** `401 Unauthorized` (missing/expired/tampered/malformed JWT or `PRE_AUTH` token), `403 Forbidden` (identity or active role account is no longer `ACTIVE`).

---

### 9. `POST /api/auth/forgot-password` *(Implemented — Milestone 6)*
- **Purpose:** Initiate password recovery by sending a `FORGOT_PASSWORD` Email OTP via Brevo (`OtpSender`) to an eligible active user's registered identity email (`users.email`), enforcing multi-instance IP and per-email rate limits (`429` + `Retry-After`).
- **Authentication:** Public (`permitAll`), PostgreSQL-backed rate limits (`FORGOT_PASSWORD_IP`, `FORGOT_PASSWORD_EMAIL`).
- **Required Input:**
  ```json
  {
    "email": "ramesh@example.com"
  }
  ```
- **Expected Output (`200 OK` — identical whether email exists, is unregistered, or is inactive/unverified):**
  ```json
  {
    "success": true,
    "message": "If the account is eligible, recovery instructions will be sent to the registered email address."
  }
  ```
- **Validation:** `@NotBlank @Email @Size(max = 255)`. Authoritative lookup uses `users.email` only (never `role_accounts.email`).
- **Error Cases:** `400 Bad Request` (invalid email format), `429 Too Many Requests` (`Retry-After` header set; cooldown `< 60s` or hourly limit exceeded), `503 Service Unavailable` (Brevo delivery outage; unsent OTP transactionally rolled back).

---

### 10. `POST /api/auth/forgot-password/verify-otp` *(Implemented — Milestone 6)*
- **Purpose:** Atomically verify and consume a `FORGOT_PASSWORD` OTP (`used=true`, `consumedAt=now`) and issue a single-use 256-bit opaque `resetToken` (`10m` TTL, SHA-256 hash persisted in `password_reset_tokens`). Note: `POST /api/auth/otp/verify` rejects `FORGOT_PASSWORD` to guarantee recovery flows use this endpoint.
- **Authentication:** Public (`permitAll`), PostgreSQL-backed rate limits (`FORGOT_PWD_VERIFY_IP`, `FORGOT_PWD_VERIFY_EMAIL`).
- **Required Input:**
  ```json
  {
    "email": "ramesh@example.com",
    "otp": "482910"
  }
  ```
- **Expected Output (`200 OK`):**
  ```json
  {
    "verified": true,
    "resetToken": "<opaque-256-bit-base64url-token>",
    "expiresIn": 600,
    "message": "OTP verified successfully. Proceed to reset your password."
  }
  ```
- **Error Cases:** `400 Bad Request` (`"Invalid or expired OTP"` for wrong/expired/max-5-attempt/already-consumed/other-identity/other-purpose OTP), `429 Too Many Requests` (`Retry-After`).

---

### 11. `POST /api/auth/reset-password` *(Implemented — Milestone 6)*
- **Purpose:** Validate password confirmation and shared `12–72` UTF-8 byte password policy, atomically consume `PasswordResetToken` (SHA-256 lookup + constant-time digest check), update `users.password_hash` via BCrypt, atomically increment `users.token_version` (immediately invalidating old `ACCESS` JWTs across instances), revoke all active `refresh_tokens` across every role account (`PASSWORD_RESET`), clear `KISAN_REFRESH_TOKEN` cookie, and write `PASSWORD_RESET_COMPLETED` to `audit_logs`.
- **Authentication:** Public (`permitAll`), gated by single-use `resetToken` and IP failure rate limit (`RESET_PASSWORD_IP`).
- **Required Input:**
  ```json
  {
    "resetToken": "<opaque-256-bit-base64url-token>",
    "newPassword": "UpdatedPassphrase 2026!",
    "confirmPassword": "UpdatedPassphrase 2026!"
  }
  ```
- **Expected Output (`200 OK` + `Set-Cookie: KISAN_REFRESH_TOKEN=; Max-Age=0`):**
  ```json
  {
    "success": true,
    "message": "Password has been reset successfully. Please log in again."
  }
  ```
- **Error Cases:** `400 Bad Request` (policy failure `<12` chars or `>72` UTF-8 bytes or weak/repeated password, confirmation mismatch, or invalid/expired/consumed/JWT/refresh token used as `resetToken`), `429 Too Many Requests` (`Retry-After`).

---

### 12. `POST /api/auth/users/{userId}/roles` *(Protected — Milestone 5)*
- **Purpose:** Allow an authorized administrator to attach an additional non-admin role (`FARMER`, `BUYER`, `FPO`) to an existing verified identity (`ADMIN` addition remains blocked).
- **Authentication:** Required (`Authorization: Bearer <accessToken>`).
- **Authorization:** URL rule `.hasRole("ADMIN")` + method guard `@PreAuthorize("hasAuthority('admin:users:manage')")`. Non-admin roles receive `403 Forbidden`.
- **Required Input:** `AddRoleRequest`.
- **Expected Output (`201 Created`):** `RegistrationResponse`.

---

### 13. RBAC Domain & Admin APIs *(Implemented — Milestone 5)*

| Endpoint | Required Role / Authority | Ownership & Visibility Rule |
| :--- | :--- | :--- |
| `GET/PUT /api/farmer/profile` | `ROLE_FARMER` (`farmer:profile:read` / `update`) | Resolves `Farmer` strictly from `principal.roleAccountId()`. |
| `POST/GET/PUT/DELETE /api/farmer/supply/**` | `ROLE_FARMER` (`supply:*`) | Creates/reads/updates/deletes strictly scoped to `farmer.roleAccount.id == principal.roleAccountId()` via `@supplyGuard` & scoped queries. |
| `GET/PUT /api/buyer/profile` | `ROLE_BUYER` (`buyer:profile:read` / `update`) | Resolves `Buyer` strictly from `principal.roleAccountId()`. |
| `POST/GET/PUT/DELETE /api/buyer/requirements/**` | `ROLE_BUYER` (`requirement:*`) | Ownership-scoped to `buyer.roleAccount.id == principal.roleAccountId()` via `@requirementGuard` & scoped queries. |
| `GET /api/marketplace/supply`, `GET /api/marketplace/requirements` | `marketplace:browse` (`FARMER`, `BUYER`, `FPO`) | Returns public non-PII summaries only (no email, mobile, `farmerId`, or `billingAddress`). |
| `POST /api/orders` | `ROLE_BUYER` (`order:create`) | Derives `Buyer` and optional `requirementId` ownership strictly from `principal`. |
| `GET /api/orders/my`, `GET /api/orders/{id}` | `order:read:own` or `admin:orders:read` | Scoped to buyer, fulfilling farmer (sees **only own items**, private buyer address/ID redacted), active FPO member (sees **only own FPO aggregation items**), or `ADMIN`. |
| `PATCH /api/orders/{id}/status` | `order:cancel:own` / `order:status:farmer` / `order:status:fpo` / `admin:orders:manage` | `BUYER`: `CANCELLED` only; `FARMER`: `CONFIRMED`/`DISPATCHED`/`DELIVERED` on own supplied orders; `FPO`: `CONFIRMED`/`AGGREGATING`/`DISPATCHED`/`DELIVERED` on FPO aggregation orders; invalid transitions return `409`. |
| `GET/PUT /api/fpo/{fpoId}`, `/aggregations`, `/contributions` | `ROLE_FPO` (`fpo:*`, `aggregation:*`) | Verified active `FpoMember` (`FpoMembershipRole.ADMIN` required for org update & aggregation creation). |
| `GET /api/admin/dashboard`, `/users`, `/orders`, `PATCH /users/{id}/status`, `/roles/{id}/status`, `/supply/{id}/moderate` | `ROLE_ADMIN` (`admin:*`) | Suspensions revoke active refresh tokens immediately and write immutable `audit_logs` entries; user list omits `passwordHash`. |
