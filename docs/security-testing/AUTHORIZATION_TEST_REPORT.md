# Kisan Nexus — Authorization & IDOR Test Report

**Milestone:** 8 — Security Testing and Deployment Validation  
**Scope:** URL-level `SecurityConfig`, Spring `@EnableMethodSecurity` (`@PreAuthorize`), `AuthorityResolver` / `RolePermissionRegistry`, and business entity ownership checks.

## 1. Execution Results

| Test Class | Tests | Failures | Errors | Skipped | Focus |
| --- | ---: | ---: | ---: | ---: | --- |
| `com.kisannexus.authorization.RolePermissionRegistryTest` | 5 | 0 | 0 | 0 | Strict per-role authority mapping (`ROLE_FARMER`, `ROLE_BUYER`, `ROLE_FPO`, `ROLE_ADMIN`) and least privilege |
| `com.kisannexus.authorization.RbacAndOwnershipIntegrationTest` | 4 | 0 | 0 | 0 | Role namespace enforcement, method-level permission checks, cross-user resource protection |
| `com.kisannexus.authorization.CrossUserSecurityAndIdorIntegrationTest` | 3 | 0 | 0 | 0 | Cross-user IDOR isolation across profiles, orders, FPO aggregations, role attachment, `/api/auth/role/select`, DTO bounds validation, SQLi input safety |

## 2. Verified Authorization & Privilege Boundaries

### A. URL & Filter-Chain Controls (`SecurityConfig`)
- Unauthenticated protected API requests fail closed (`401 Unauthorized`).
- `PRE_AUTH` tokens are blocked by `JwtAuthenticationFilter` on all routes other than `POST /api/auth/role/select`.
- Retired legacy endpoint `/api/auth/select-role` is explicitly `denyAll()`.
- Role portal namespaces (`/api/admin/**`, `/api/farmer/**`, `/api/buyer/**`, `/api/fpo/**`) reject mismatched active roles with `403 Forbidden`.
- Authorities on `AuthenticatedPrincipal` are re-derived from `AuthorityResolver` on every request after checking `tokenVersion` and active status in `ActiveSessionPrincipalChecker`.

### B. Cross-User IDOR & Privilege Escalation Matrix (`CrossUserSecurityAndIdorIntegrationTest`)

| Attack Vector / Scenario | Expected Outcome | Observed Test Result |
| --- | --- | --- |
| Farmer B updates profile (`PUT /api/farmer/profile`) while Farmer A exists | Only Farmer B's record updated; Farmer A unchanged | Passed (`200 OK` on B; `fA.farmLocation` unchanged at `"Solapur"`) |
| Farmer A submits negative farm size (`{"farmSize":-5.0}`) on `PUT /api/farmer/profile` | Bean validation rejects request (`@DecimalMin("0.01")`) | Passed (`400 Bad Request`) |
| Farmer token accesses `GET /api/buyer/profile` | Cross-role access denied | Passed (`403 Forbidden`) |
| Buyer B attempts to cancel Buyer A's order (`PATCH /api/orders/{id}/status`) | Ownership check rejects Buyer B | Passed (`403 Forbidden`); Buyer A succeeds (`200 OK`) |
| FPO B attempts to contribute to FPO A's aggregation (`POST /api/fpo/aggregations/{id}/contributions`) | Outsider FPO rejected | Passed (`403 Forbidden`) |
| Farmer A attempts to contribute directly to FPO aggregation endpoint | Non-FPO role rejected | Passed (`403 Forbidden`) |
| Non-admin user calls `POST /api/auth/users/{id}/roles` to grant `ADMIN` | Non-admin blocked | Passed (`403 Forbidden`) |
| Verified `ADMIN` calls `POST /api/auth/users/{id}/roles` to grant `ADMIN` | Self/admin escalation via role attach rejected | Passed (`400 Bad Request`); valid `BUYER` attach succeeds (`201 Created`) |
| User A presents valid `PRE_AUTH` token and requests User B's `roleAccountId` at `POST /api/auth/role/select` | Role ownership check rejects foreign `roleAccountId` | Passed (`403 Forbidden`) |
| SQL injection payloads at `/api/auth/login` (`' OR '1'='1`) and `/api/auth/forgot-password` (`victim@example.com' OR 1=1--`) | Parameterized JPA queries + validation prevent bypass or DB mutation | Passed (`401 Unauthorized` / `400 Bad Request`; `userRepository.count()` unchanged) |

## 3. Frontend Route Portal Isolation

`sessionLifecycleAndSecurity.test.ts` verified isolated dashboard & portal prefixes per role (`FARMER` -> `/farmer`, `BUYER` -> `/buyer`, `FPO` -> `/fpo`, `ADMIN` -> `/admin`), paired with frontend route layout guards preventing cross-portal navigation while keeping real enforcement on the Spring Boot backend.
