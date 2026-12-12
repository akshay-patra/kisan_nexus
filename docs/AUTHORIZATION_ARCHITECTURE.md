# Kisan Nexus — Authorization Architecture Blueprint

**Scope:** Role-based, permission-based, and object-level (ownership) authorization across Kisan Nexus backend modules and frontend portals.  
**Design Principle:** Authentication and authorization are strictly separated. Generic token/security infrastructure in `com.kisannexus.security` knows only about `AuthenticatedPrincipal`, `ROLE_*` authorities, and permission strings—never agricultural domain entities (`Farmer`, `Buyer`, `Fpo`, `SupplyListing`, `Order`). Business modules enforce their own ownership and domain invariants.

---

## 1. Authenticated Principal Design

`com.kisannexus.security.AuthenticatedPrincipal` (immutable Java `record` implementing `java.security.Principal` or Spring `AuthenticatedPrincipal`):

```java
public record AuthenticatedPrincipal(
    Long userId,
    Long roleAccountId,
    String activeRole,                  // "FARMER" | "BUYER" | "FPO" | "ADMIN" | null (PRE_AUTH)
    JwtTokenType tokenType,             // ACCESS | PRE_AUTH
    Long tokenVersion,                  // Verified against live users.token_version
    Set<String> authorities             // "ROLE_FARMER" | "PRE_AUTH" (+ permissions)
) implements Principal {}
```

- **Populated exclusively by `JwtAuthenticationFilter`** from a verified JWT (`ACCESS` or `PRE_AUTH` on `/api/auth/role/select` only).
- **Implemented in Milestones 3–6:**
  - `AuthenticatedPrincipal` holds `userId`, `roleAccountId`, `activeRole`, `tokenType`, `tokenVersion`, and server-derived `authorities`.
  - `JwtAuthenticationFilter` verifies live `User.identityStatus == ACTIVE`, live `RoleAccount.roleStatus == ACTIVE`, and exact `tokenVersion` match (`principal.tokenVersion().equals(user.getTokenVersion())`) via `ActiveSessionPrincipalChecker`, immediately rejecting pre-reset `ACCESS` JWTs across all instances and **always re-deriving `ROLE_*` and permission authorities server-side via `AuthorityResolver` (`RolePermissionRegistry`)**, ignoring any client/token-tampered permission strings.
  - `@EnableMethodSecurity(prePostEnabled = true)` enforces `@PreAuthorize` at both controller and service boundaries alongside module-level guards (`SupplyGuard`, `RequirementGuard`, `OrderGuard`, `FpoGuard`, `DomainIdentityResolver`).
- **`getName()`** returns `String.valueOf(userId)` for Spring Security auditing/logging compatibility.
- **No domain IDs in generic principal:** `farmerId`, `buyerId`, and `fpoIds` are **not** hardcoded into the generic JWT or `AuthenticatedPrincipal`. Instead, domain services/guards resolve the profile ID from `principal.roleAccountId()` using their own repository (`FarmerRepository.findByRoleAccountId(...)`, `BuyerRepository.findByRoleAccountId(...)`, `FpoMemberRepository.findByRoleAccountId(...)`). This keeps `com.kisannexus.security` completely extractable and guarantees profile/membership status (`FpoMember.membershipStatus`, `VerificationStatus`) is always checked live from PostgreSQL.

---

## 2. Role Authorities & Permission Authorities

### A. Role Authorities (Single Active Role Per Session)
Because Kisan Nexus uses **role-specific authenticated sessions**, an access token represents **one active `RoleAccount`** at a time. Spring Security `GrantedAuthority` receives:
- `ROLE_FARMER`
- `ROLE_BUYER`
- `ROLE_FPO`
- `ROLE_ADMIN`

> A user who owns both `FARMER` and `BUYER` `RoleAccount`s only holds `ROLE_FARMER` while operating in their Farmer session, and must explicitly switch roles via `POST /api/auth/role/select` to obtain a `ROLE_BUYER` session. This prevents accidental cross-role privilege bleed.

### B. Permission Authorities (`RolePermissionRegistry` implementing `AuthorityResolver`)
Permissions are defined in [PermissionConstants.java](file:///d:/NEXUS/LAB/KISAN%20NEXUS%20COMMERCE/kisan_nexus/backend/src/main/java/com/kisannexus/authorization/PermissionConstants.java) and mapped in [RolePermissionRegistry.java](file:///d:/NEXUS/LAB/KISAN%20NEXUS%20COMMERCE/kisan_nexus/backend/src/main/java/com/kisannexus/authorization/RolePermissionRegistry.java) without wildcard (`*`) grants:

| Role | Granted Role & Permission Authorities (Implemented) |
| :--- | :--- |
| **`FARMER`** | `ROLE_FARMER`, `farmer:profile:read`, `farmer:profile:update`, `supply:create`, `supply:read:own`, `supply:update:own`, `supply:delete:own`, `marketplace:browse`, `aggregation:contribute`, `order:read:own`, `order:status:farmer` |
| **`BUYER`** | `ROLE_BUYER`, `buyer:profile:read`, `buyer:profile:update`, `marketplace:browse`, `requirement:create`, `requirement:read:own`, `requirement:update:own`, `requirement:delete:own`, `order:create`, `order:read:own`, `order:cancel:own` |
| **`FPO`** | `ROLE_FPO`, `fpo:profile:read`, `fpo:profile:update`, `fpo:member:read`, `fpo:member:manage`, `marketplace:browse`, `supply:read:member`, `aggregation:create`, `aggregation:read:own`, `aggregation:update:own`, `aggregation:manage`, `order:read:own`, `order:status:fpo` |
| **`ADMIN`** | `ROLE_ADMIN`, `admin:dashboard:read`, `admin:users:read`, `admin:users:manage`, `admin:roles:manage`, `admin:supply:read`, `admin:supply:moderate`, `admin:requirement:read`, `admin:orders:read`, `admin:orders:manage`, `admin:audit:read`, `admin:system:manage` |

**Future-Ready Granularity:** If per-account custom permissions or FPO sub-roles (`FpoMembershipRole.ADMIN` vs `MEMBER`) need distinct permissions later, `RolePermissionRegistry` can be backed by a `role_permissions` / `user_permissions` table without changing `JwtAuthenticationFilter` or `@PreAuthorize` expressions.

---

## 3. Role-Specific Sessions & Multi-Role Isolation

1. `users` is the shared human identity (`userId`).
2. `role_accounts` holds each explicitly activated role (`roleAccountId`, `role`, `roleStatus`).
3. Every `ACCESS` JWT and every `refresh_tokens` row is bound to **both `user_id` and `role_account_id`**.
4. During `POST /api/auth/refresh`, `RefreshTokenService` verifies in DB:
   - `user.identityStatus == IdentityStatus.ACTIVE`
   - `roleAccount.roleStatus == RoleStatus.ACTIVE`
   - `roleAccount.user.id.equals(user.id)`
5. When a user switches roles or logs out, the backend preserves strict role-session isolation:
   - Single-role login and `POST /api/auth/role/select` bind the new `RefreshToken` row strictly to `(user_id, role_account_id)`.
   - `POST /api/auth/refresh` derives `user_id` and `role_account_id` solely from the persisted `refresh_tokens` row and never allows switching roles during refresh.
   - `POST /api/auth/logout` verifies that if an `ACCESS` principal is present, it cannot revoke another user's refresh session (`403 Forbidden`).

---

## 4. URL-Level & Method-Level Security

### A. URL-Level Security (`SecurityConfig`)
`SecurityFilterChain` enforced rules:
- `permitAll()` (CSRF/Origin guarded on `/refresh` and `/logout`): `/api/auth/register`, `/api/auth/login`, `/api/auth/refresh`, `/api/auth/logout`, `/api/auth/otp/send`, `/api/auth/otp/verify`, `/api/auth/otp/resend`, `/api/auth/forgot-password`, `/api/auth/forgot-password/verify-otp`, `/api/auth/reset-password`.
- `hasAuthority("PRE_AUTH")`: `POST /api/auth/role/select`.
- `denyAll()`: `/api/auth/select-role`.
- `hasRole("ADMIN")`: `/api/admin/**`, `/api/auth/users/**`.
- `hasRole("FARMER")`: `/api/farmer/**`.
- `hasRole("BUYER")`: `/api/buyer/**`.
- `hasRole("FPO")`: `/api/fpo/**`.
- `hasAnyRole("FARMER", "BUYER", "FPO", "ADMIN")`: `/api/orders/**`, `/api/marketplace/**`, `/api/auth/me`, and `.anyRequest()` fail-closed default.

### B. Method-Level Security (`@EnableMethodSecurity`)
`@EnableMethodSecurity(prePostEnabled = true)` is active on `SecurityConfig`:
- Service methods across `SupplyService`, `SupplyReservationService`, `RequirementService`, `OrderService`, `FpoService`, `AggregationService`, `AdminService`, `ProfileController`, and `RegistrationController` enforce `@PreAuthorize` permission and ownership predicates (`@supplyGuard`, `@requirementGuard`, `@orderGuard`, `@fpoGuard`) directly at the transactional service layer so internal callers cannot bypass HTTP checks.

**Error Response Policy:** Missing/invalid/tampered/`PRE_AUTH` tokens return `401 Unauthorized`; authenticated principals lacking permissions, ownership, active account/role status, or allowed transition rights return `403 Forbidden`; invalid lifecycle state transitions return `409 Conflict`.

---

## 5. Resource Ownership & Business-Module Guards

Each business module owns a lightweight `@Component` guard (or helper inside its service) that maps `principal.roleAccountId()` to domain records:

| Domain Resource | Ownership / Access Rule (Observed Schema Links) |
| :--- | :--- |
| **`User` (`/api/auth/users/{userId}/roles`)** | `principal.userId().equals(userId)` (or `ROLE_ADMIN`). Never allow modifying another user's roles. |
| **`Farmer` Profile** | `farmer.getRoleAccount().getId().equals(principal.roleAccountId())` or `ROLE_ADMIN`. |
| **`Buyer` Profile** | `buyer.getRoleAccount().getId().equals(principal.roleAccountId())` or `ROLE_ADMIN`. |
| **`Fpo` & `FpoMember`** | Caller's `roleAccountId` must have an `ACTIVE` `FpoMember` record for `fpoId`. Mutating FPO profile or managing members requires `FpoMembershipRole.ADMIN` (`membership_status = ACTIVE`). |
| **`SupplyListing` (`supply_listings`)** | `listing.getFarmer().getRoleAccount().getId().equals(principal.roleAccountId())` for write/delete. Verified `BUYER` / `FPO` can read `AVAILABLE` marketplace listings. |
| **`BuyerRequirement` (`buyer_requirements`)** | `requirement.getBuyer().getRoleAccount().getId().equals(principal.roleAccountId())` for write/cancel. Matched `FARMER` / `FPO` can read non-sensitive summary if matched/open. |
| **`Aggregation` (`aggregations`) & `AggregationContribution`** | Aggregation management requires `FpoMember(fpoId, principal.roleAccountId(), ACTIVE)` with `ADMIN` (or authorized FPO role). A `FARMER` can view/pledge/withdraw only contributions tied to their own `farmer.id` (`contribution.getFarmer().getRoleAccount().getId()`). |
| **`Order` (`orders`), `OrderItem`, `OrderStatusHistory`** | Read allowed if caller is: (a) `order.getBuyer().getRoleAccount().getId() == roleAccountId`, OR (b) a participant in `order_participants` / `order_items` (`supplyListing.farmer` or `aggregation.fpo` via `FpoMember`), OR (c) `ROLE_ADMIN`. Status transitions are strictly gated by role + state transition matrix (e.g., only `BUYER` cancels `PENDING`; only fulfilling `FARMER`/`FPO` or `ADMIN` marks `DISPATCHED`; `OrderService` must derive `actorUserId` from `principal.userId()`, never from request body). |
| **`Shipment` (`shipments`) & `ShipmentEvent`** | Readable by participants of `shipment.getOrder()`; status/event updates restricted to authorized `FPO` participant (or `ADMIN`). |
| **`VerificationDocument` (`verification_documents`)** | Uploader must own the referenced `farmer_id`, `buyer_id`, `fpo_id` (via active FPO `ADMIN`), or `role_account_id`. Review (`APPROVED`/`REJECTED`) is strictly `ROLE_ADMIN` (`admin:verification:review`), and `reviewedByUser` is populated from `principal.userId()`. |
| **`Notification` (`notifications`)** | `notification.getUser().getId().equals(principal.userId())`. |

---

## 6. Admin-Only Access Protection

1. **Registration Hard-Block:** `RegistrationService.register()` and `addRole()` explicitly reject `UserRole.ADMIN` (`IllegalArgumentException` / `403`). Admins can only be provisioned via controlled database seeding or an existing `ROLE_ADMIN` operator flow—never via public `/api/auth/register`.
2. **Admin Endpoints (`/api/admin/**`):** Protected at both `SecurityFilterChain` (`hasRole("ADMIN")`) and method level (`@PreAuthorize("hasRole('ADMIN')")`).
3. **Audit Trail Enforcement:** All privileged admin actions (identity suspension, role status change, verification approval/rejection, order override) must write an immutable record to `audit_logs` (`actor_user_id = principal.userId()`, `action`, `entity_type`, `entity_id`, `metadata_json`, `request_id`).

---

## 7. Frontend Authorization Alignment (`Next.js`)

- **Memory-Only Access Token:** Frontend stores `accessToken` and `me` state in a React AuthContext (in memory only). On initial page load, AuthContext calls `POST /api/auth/refresh` (with `credentials: "include"`) and `GET /api/auth/me` to restore the session.
- **Route Guards:** `FarmerLayout.tsx`, `BuyerLayout.tsx`, `FpoLayout.tsx`, and `AdminLayout.tsx` wrap children in a `RequireAuth` guard checking `isLoading`, `isAuthenticated`, and `activeRole === expectedRole` (redirecting unauthenticated users to `/login` and wrong-role users to their active role's dashboard or a role-switch prompt).
- **Defense in Depth:** Frontend route guards improve UX only; **all security enforcement resides on the Spring Boot backend**, because Next.js client layouts can always be inspected or bypassed by direct HTTP clients.
