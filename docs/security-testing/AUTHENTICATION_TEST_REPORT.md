# Kisan Nexus — Authentication Test Report

**Milestone:** 8 — Security Testing and Deployment Validation  
**Backend Execution Command:** `mvn -o clean test`  
**Backend Result Summary:** **98 tests executed across 19 test classes — 0 failures, 0 errors, 0 skipped**  
**Frontend Execution Commands:** `npm test` (15/15 passed), `npm run lint` (0 errors, 0 warnings), `npm run build` (32/32 routes built cleanly)

## 1. Backend Authentication Test Coverage & Results

| Test Class | Tests | Failures | Errors | Skipped | Verified Authentication Controls |
| --- | ---: | ---: | ---: | ---: | --- |
| `com.kisannexus.authentication.AuthLoginAndJwtIntegrationTest` | 10 | 0 | 0 | 0 | Email & mobile password login, inactive/disabled account rejection, single-role `ACCESS` vs multi-role `PRE_AUTH` issuance, `/api/auth/role/select` validation |
| `com.kisannexus.authentication.AuthSecurityEndpointsTest` | 2 | 0 | 0 | 0 | Auth security boundary behavior, deprecated auth paths blocked (`LOGIN` OTP bypass disabled) |
| `com.kisannexus.authentication.RegistrationServiceTest` | 6 | 0 | 0 | 0 | Mandatory email/mobile/password, verified email OTP prerequisite, single-use OTP consumption, `emailVerified=true`, `mobileVerified=false`, ADMIN self-registration rejected |
| `com.kisannexus.authentication.otp.OtpControllerTest` | 8 | 0 | 0 | 0 | OTP normalization, attempt caps, expiry, resend cooldown, hourly send rate limits, generic non-enumerating send response |
| `com.kisannexus.authentication.otp.DemoOtpServiceTest` | 11 | 0 | 0 | 0 | Dev/test OTP lifecycle controls |
| `com.kisannexus.authentication.otp.ProductionOtpProfileTest` | 4 | 0 | 0 | 0 | Safe fail-closed production email OTP sender validation without Brevo credentials, absence of demo OTP fallback in production |
| `com.kisannexus.authentication.RefreshTokenLifecycleIntegrationTest` | 9 | 0 | 0 | 0 | Opaque refresh token cookie attributes, SHA-256 DB storage, rotation, reuse detection revoking token family, logout revocation & cookie clearing, absolute expiry cap |
| `com.kisannexus.authentication.RefreshTokenServiceTest` | 3 | 0 | 0 | 0 | Rolling (14d) vs absolute (30d) session expiration logic & family revocation |
| `com.kisannexus.authentication.recovery.AccountRecoveryAndRateLimitIntegrationTest` | 8 | 0 | 0 | 0 | Non-enumerating `/api/auth/forgot-password`, OTP verification issuing opaque single-use reset token, `/api/auth/reset-password` revoking sessions & rotating `tokenVersion`, rate limits |
| `com.kisannexus.authentication.recovery.AccountRecoveryTransactionalRollbackIntegrationTest` | 2 | 0 | 0 | 0 | Transactional atomicity on reset failure so reset tokens are not partially consumed |
| `com.kisannexus.security.JwtServiceTest` | 7 | 0 | 0 | 0 | JWT claims (`sub`, `userId`, `roleAccountId`, `activeRole`, `tokenType`, `tokenVersion`, `iss=kisan-nexus`), TTLs, signature checks |
| `com.kisannexus.security.JwtAndTransportSecurityIntegrationTest` | 4 | 0 | 0 | 0 | Exact configured defaults (900,000 ms access / 300,000 ms pre-auth / 14d rolling / 30d max), `alg=none`, wrong issuer, wrong signing key, expired/malformed/blank JWT rejection (`401`), `/api/health` (`200`), CORS trailing-slash normalization |
| `com.kisannexus.security.PasswordPolicyValidatorTest` | 4 | 0 | 0 | 0 | Minimum 12-character policy and BCrypt compatibility validation |

## 2. Token Configuration Verification (`JwtAndTransportSecurityIntegrationTest`)

Observed assertions in `JwtAndTransportSecurityIntegrationTest.tokenTtlAndCookieSecurityDefaultsMatchSpecification`:
- Access JWT expiration: `900_000` ms (15 minutes)
- Pre-auth JWT expiration: `300_000` ms (5 minutes)
- JWT issuer: `kisan-nexus`
- Refresh rolling expiration: `1_209_600_000` ms (14 days)
- Refresh absolute session expiration: `2_592_000_000` ms (30 days)
- Refresh cookie settings: `KISAN_REFRESH_TOKEN`, `HttpOnly`, `Secure=true` (configurable per environment), `SameSite=Lax`, `Path=/api/auth`, `X-Requested-With` custom CSRF header required (`true`)

## 3. JWT Attack & Transport Resistance (`JwtAndTransportSecurityIntegrationTest`)

Verified via `MockMvc` against `GET /api/auth/me` with `springSecurity()` active:
1. Unsigned JWT (`{"alg":"none","typ":"JWT"}` with empty signature) -> `401 Unauthorized`
2. Valid signature with unexpected issuer (`evil-issuer`) -> `401 Unauthorized`
3. Valid structure signed with unauthorized HMAC key -> `401 Unauthorized`
4. Expired `ACCESS` JWT -> `401 Unauthorized`
5. Malformed token (`not.a.jwt`) and blank `Bearer ` header -> `401 Unauthorized`
6. Valid `ACCESS` JWT signed by `JwtService` -> `200 OK`

## 4. Frontend Authentication & Proxy Verification

| Test File | Tests | Result | Verified Client Security Properties |
| --- | ---: | --- | --- |
| `frontend/tests/apiClientAndSession.test.ts` | 6 | Passed | Memory-only `tokenStore`, Bearer header attachment, single-flight refresh lock, 401 retry vs 403 no-refresh separation |
| `frontend/tests/authWorkflowAndRoutes.test.ts` | 2 | Passed | Auth routes and workflow routing |
| `frontend/tests/proxyHandler.test.ts` | 3 | Passed | Same-origin proxy `/api/[...path]` forwarding (`Authorization`, `Origin`, `Referer`, `X-Requested-With`, `Cookie`, multi-header `Set-Cookie` preservation) |
| `frontend/tests/sessionLifecycleAndSecurity.test.ts` | 4 | Passed | Startup session restoration (`/api/auth/refresh` -> `/api/auth/me`), failed restoration clearing `tokenStore`, static source scan across `frontend/src` confirming zero `localStorage`, `sessionStorage`, `document.cookie`, or sensitive `console.*` token logging, and isolated role portal prefixes (`/farmer`, `/buyer`, `/fpo`, `/admin`) |
