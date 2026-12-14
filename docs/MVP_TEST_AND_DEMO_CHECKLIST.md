# Kisan Nexus — MVP Test & Demonstration Checklist

**Important Baseline Disclosure (Grounded in Actual Inspection):**
- All existing automated backend tests (`backend/src/test/java/**`) use `application-test.properties` (`jdbc:h2:mem:kisan_nexus_test;MODE=PostgreSQL`), **not** live PostgreSQL or Neon.
- Frontend tests (`frontend/tests/*.test.ts`, `i18n.test.mjs`) are unit/static tests (`node --test`), **not** live browser E2E runs.
- Therefore, **live PostgreSQL, Render, Vercel, and real-browser end-to-end workflows have NOT yet been verified** in this session and must be executed and observed in **MVP-3**.

---

## 1. Existing Automated Tests Inventory

### 1.1 Backend (`backend/src/test/java/`)
- **Auth & Security (Preserved):** `AuthLoginAndJwtIntegrationTest`, `AuthSecurityEndpointsTest`, `RefreshTokenLifecycleIntegrationTest`, `RefreshTokenServiceTest`, `RegistrationServiceTest`, `DemoOtpServiceTest`, `OtpControllerTest`, `ProductionOtpProfileTest`, `AccountRecoveryAndRateLimitIntegrationTest`, `AccountRecoveryTransactionalRollbackIntegrationTest`, `JwtAndTransportSecurityIntegrationTest`, `JwtServiceTest`, `PasswordPolicyValidatorTest`, `LanguagePreferenceIntegrationTest`.
- **Authorization & Milestone 10 (Preserved):** `RolePermissionRegistryTest`, `RbacAndOwnershipIntegrationTest`, `CrossUserSecurityAndIdorIntegrationTest`, `Milestone10ASecurityAndDataIntegrityIntegrationTest`, `Milestone10BApiIntegrationTest`, `Milestone10CBusinessCorrectnessIntegrationTest`, `Milestone10DRemainingWorkflowsIntegrationTest`.
- **Stage Domain Suites:** `FarmerPortalStage3IntegrationTest`, `FarmerPortalStage4IntegrationTest`, `SupplyStage5IntegrationTest`, `FarmerStage6IntegrationTest`, `FarmerStage7IntegrationTest`, `FarmerStage8FinanceIntegrationTest`, `FarmerStage9IntegrationTest`, `Stage3BuyerDashboardIntegrationTest`, `Stage4BuyerProfileVerificationIntegrationTest`, `Stage10PlatformIntegrationTest`, `SchemaWorkflowIntegrationTest`, `MigrationAndRefreshTokenIntegrationTest`, `PrivateStorageServiceTest`, `UnitConverterTest`, `MatchExplanationServiceTest`.

### 1.2 Frontend (`frontend/tests/`)
- `apiClientAndSession.test.ts` (9 tests: tokenStore, single-flight refresh, safe retry, `requestBlob`, error normalization)
- `authWorkflowAndRoutes.test.ts` (role routing, password policy, authApi)
- `buyerNavigation.test.ts` (currently asserts Stage 3–9 Buyer nav routes; **must be updated in MVP-3** when non-MVP items are hidden!)
- `i18n.test.mjs` (4 tests: `en`/`hi`/`mr` key parity, static `t(...)` validation, locale formatting)
- `milestone10C.test.ts` (unit conversion & compatible default qty)
- `milestone10D.test.ts` (filename sanitization & `downloadAuthenticatedAttachment`)
- `proxyHandler.test.ts` (origin resolution, header/cookie forwarding, 503 JSON fallback)
- `sessionLifecycleAndSecurity.test.ts` (startup session restore, zero `localStorage`/`sessionStorage`/`document.cookie` scan)

---

## 2. New Tests & Updates Required Per Milestone

### MVP-1 Tests
1. **Update Existing Fixtures for Strict Verification Gate:**
   - Update `SupplyListing` test builders in `RbacAndOwnershipIntegrationTest`, `CrossUserSecurityAndIdorIntegrationTest`, `FarmerStage7IntegrationTest`, `FarmerStage6IntegrationTest`, `FarmerStage8FinanceIntegrationTest`, `Stage3BuyerDashboardIntegrationTest`, `SchemaWorkflowIntegrationTest` to set `EVIDENCE_ACCEPTED` (or verify via Admin) where verified listings are expected.
2. **New Integration Test Class (`Mvp1MarketplaceTrustIntegrationTest.java`):**
   - Legacy `POST /api/farmer/supply` creates `PENDING_VERIFICATION` + `NOT_SUBMITTED` (not `AVAILABLE`), and does **not** appear in `/api/marketplace/supply`, `/api/buyer/marketplace/supplies`, or `/api/buyer/dashboard/overview`.
   - `SupplyStage5Service.updateSupply` changing price/quantity/unit on an `EVIDENCE_ACCEPTED` listing with `0` reserved moves `status` to `PENDING_VERIFICATION` and hides it from Buyer Marketplace until re-verified; rejects material edits if `quantityReserved > 0`.
   - Admin verify rejects `EVIDENCE_ACCEPTED` + `InspectionStatus.FAILED`, rejects verifying `DRAFT`, and `EVIDENCE_REJECTED` moves `PAUSED` listing to `REJECTED`.
   - `POST /api/buyer/stage7/offers` and `SupplyReservationService.reserveSupply` reject `NOT_SUBMITTED`, `UNDER_REVIEW`, `EVIDENCE_REJECTED`, expired, and `InspectionStatus.FAILED` listings.
   - **Concurrency Test:** Concurrent `POST .../offers/{id}/accept` using `ExecutorService` + `CountDownLatch` creates **exactly 1** `Order`, reserves stock **exactly once**, and never duplicates orders.
   - Cross-unit edge case: `0.4 KG` offer against `TON` supply listing is rejected cleanly rather than rounding reservation to `0.000`.

### MVP-2 Tests
1. **New Integration Test Class (`Mvp2EndToEndTransactionIntegrationTest.java`):**
   - Full 11-step API walkthrough across **Farmer -> Admin -> Buyer -> Farmer -> Buyer**:
     1. Farmer creates supply (`DRAFT` / `PENDING_VERIFICATION`), creates capture session, uploads image + GPS evidence (`EVIDENCE_SUBMITTED`).
     2. Admin lists `/api/admin/supply`, views `/api/admin/supply/{id}` and downloads private evidence `/api/admin/supply/{id}/images/{imageId}`, then approves (`EVIDENCE_ACCEPTED` + `PASSED` -> `AVAILABLE`).
     3. Verify Farmer/Buyer cannot access `/api/admin/supply/**` (`403 Forbidden`).
     4. Buyer discovers listing in `/api/buyer/marketplace/supplies` and `/api/buyer/dashboard/overview`.
     5. Buyer submits offer (`PENDING`) -> Farmer counters (`COUNTERED`) -> Buyer accepts -> `CONFIRMED` Order created, stock reserved, `OrderPreparation` & `Shipment` (`trackingReference != null`) initialized.
     6. Linked `BuyerRequirement` (when supplied) updates to `PARTIALLY_FULFILLED` / `FULFILLED`.
     7. Farmer updates preparation (`READY` -> `READY_FOR_PICKUP`), schedules pickup (`PICKUP_SCHEDULED`), marks `PICKED_UP`, `IN_TRANSIT`, `DELIVERED` with JPEG/PDF proof upload.
     8. Buyer downloads delivery proof (`GET /api/buyer/stage7/orders/{id}/delivery-proof` with real `.jpg`/`.pdf` filename) and confirms delivery (`POST /api/buyer/stage7/orders/{id}/confirm-delivery` -> `COMPLETED`).
     9. Both Farmer and Buyer `GET .../orders/{id}` match on status, quantities, total, and timeline.
   - Buyer cancellation of `PENDING` order sets `ShipmentStatus.CANCELLED` and releases stock.
2. **Frontend Unit Tests (`frontend/tests/mvpWorkflow.test.ts` + updated `proxyHandler.test.ts`):**
   - Verify `proxyHandler` forwards `content-disposition`.
   - Verify `OfferDetailModule` turn-taking logic (`PENDING` + `farmerAcceptedAt != null` cannot self-accept).

### MVP-3 Tests
1. **Update `frontend/tests/buyerNavigation.test.ts`:** Assert simplified MVP Buyer navigation has zero `implemented: false` dead links and every visible link resolves to an active page.
2. **Run `npx tsc --noEmit`, `npm run lint`, `npm test`, `npm run test:i18n`, `npm run build`** in `frontend/`.
3. **Run `./mvnw.cmd test`** against H2 AND verify live Spring Boot startup + schema against configured **PostgreSQL** (`SPRING_DATASOURCE_URL`).
4. **Real-Browser E2E Walkthrough (Live Next.js + Spring Boot + PostgreSQL):** Execute the Examiner Demo Checklist below with zero `401`/`403`/`500`/console errors.

---

## 3. B.Tech Project Examiner Demonstration Checklist (11-Step Live Walkthrough)

### Pre-Demo Setup
- [ ] PostgreSQL running and migrations `001`–`021` + `001_reference_products.sql` + `002_mvp_demo_accounts.sql` applied.
- [ ] Backend running (`SPRING_PROFILES_ACTIVE=dev` for local demo, `JWT_SECRET` set, `REFRESH_COOKIE_SECURE=false` if `http://localhost`).
- [ ] Frontend running (`npm run dev` or `npm run build && npm start` on `http://localhost:3000`).
- [ ] Clean browser context / 3 profiles or incognito tabs ready: **Farmer**, **Admin**, **Buyer**.

### Live Demo Steps
1. **Farmer Login & Supply Creation:** Log in as Demo Farmer -> `/farmer/dashboard` -> `/farmer/supply/add` -> create Tomato listing (e.g., `100 KG` @ `₹35/KG`, Grade `A`).
2. **Evidence Capture:** Attach/capture produce photo + location via capture session -> status shows `Pending Verification` / `Evidence Submitted`.
3. **Trust Gate Check (Negative Proof):** In Buyer browser (`/buyer/marketplace`), search Tomato -> confirm unverified listing is **NOT visible** yet.
4. **Authorized Admin Verification:** Log in as Demo Admin -> `/admin/listings` -> open pending Tomato listing -> inspect uploaded evidence image -> select `PASSED` + `EVIDENCE_ACCEPTED` -> Approve -> status becomes `AVAILABLE`.
5. **Buyer Discovery:** Refresh Buyer `/buyer/marketplace` -> Tomato listing now appears with verified trust signals -> open `/buyer/marketplace/[id]`.
6. **Buyer Offer Creation:** Click **Make Offer** -> `/buyer/offers/create?listingId=...` -> submit offer for `40 KG` @ `₹32/KG` -> status `PENDING`.
7. **Farmer Counteroffer:** In Farmer portal -> `/farmer/bids` -> open offer -> counteroffer `40 KG` @ `₹34/KG` with message -> status `COUNTERED`.
8. **Buyer Mutual Acceptance & Atomic Order:** In Buyer portal -> `/buyer/offers/[id]` (also reachable directly from Buyer Dashboard) -> click **Accept** -> Offer transitions to `CONVERTED_TO_ORDER`, Order `KN-...` created as `CONFIRMED`.
9. **Inventory Reservation Sync:** In Farmer `/farmer/supply` -> verify Tomato listing shows `40 KG` reserved, `60 KG` remaining, status `PARTIALLY_ALLOCATED`.
10. **Farmer Fulfilment & Delivery Proof:**
    - `/farmer/logistics/preparation` -> mark `40 KG` `READY` (`READY_FOR_PICKUP`).
    - `/farmer/logistics/pickups` -> schedule pickup window (`PICKUP_SCHEDULED`).
    - `/farmer/logistics` -> record `PICKED_UP` -> `IN_TRANSIT` -> `DELIVERED` with delivery proof image/PDF uploaded.
11. **Buyer Proof Download, Receipt Confirmation & Portal Sync:**
    - In Buyer portal -> `/buyer/orders/[id]` -> download delivery proof -> verify real file opens cleanly.
    - Enter received quantity `40` + remarks -> click **Confirm Delivery** -> Order becomes `COMPLETED`.
    - Compare Farmer `/farmer/orders/[id]` and Buyer `/buyer/orders/[id]` side-by-side: identical order number, `COMPLETED` status, `40 KG`, `₹1,360.00` total, and full timeline.
