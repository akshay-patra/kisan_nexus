# MILESTONE 11 — PHASED IMPLEMENTATION PLAN
## Kisan Nexus | Phased Delivery Roadmap, Acceptance Criteria & Verification Strategy

> **Execution Protocol:** Do NOT implement any phase until the user explicitly approves this plan. Execute sequentially (`11A -> 11B -> 11C -> 11D`), running tests after each phase and preserving Milestones 1–7 authentication and Milestone 10 fixes.

---

## Phase 11A — Verification Integrity, Concurrency Locks & Expiration Safety (Backend Core + Migration)

### Scope & Target Files
1. **Supply Verification Gate:**
   - `SupplyService.java` (`/api/farmer/supply`): Stop creating listings straight into `AVAILABLE` with `verificationStatus = NOT_SUBMITTED`; default to `DRAFT`.
   - `SupplyRepository.java` (`searchMarketplace`, `findMarketplaceListingById`, `findMarketplaceListingsByProductId`), `SupplyService.java` (`isMarketplaceAvailable`), `OfferManagementService.java` (`ensureOfferableSupply`): Require `verificationStatus == EVIDENCE_ACCEPTED` and active expiry (`availableUntil` not expired).
   - `SupplyStage5Service.java`:
     - In `updateSupply`: transition `status -> PENDING_VERIFICATION` when spec edits reset `verificationStatus -> UNDER_REVIEW`.
     - In `applyAdminVerificationDecision`: block `AVAILABLE` promotion if `inspectionStatus == FAILED` or zero uploaded evidence exists; suspend `PAUSED`/`PARTIALLY_ALLOCATED` on `EVIDENCE_REJECTED`.
   - `AdminService.java` (`moderateSupplyListing`): append `SupplyStatusHistory` and prohibit moderating unverified supplies into `AVAILABLE`.
2. **Offer & Order Concurrency Locks + DB Integrity:**
   - Create additive `database/migrations/021_milestone11_integrity_and_collection_centres.sql` (`uq_orders_source_offer_id`, `version` columns on `orders`/`buyer_requirements`/`matches`/`shipments`, `matches` uniqueness, expiry indexes, `collection_centres`).
   - `BuyerOfferRepository.java`, `OfferManagementService.java`, `OrderCreationService.java`, `SupplyReservationService.java`: Lock `BuyerOffer` (`PESSIMISTIC_WRITE`) before state transitions/acceptance; block duplicate active buyer offers on same target; wrap unique-constraint collisions into `409 Conflict`.
3. **Expiration Sweeper & Requirement Filtering:**
   - Fix `RequirementService.listPublicOpenRequirements()` to exclude expired records.
   - Add `@EnableScheduling` and `MarketplaceExpirationScheduler` for batched safe expiry transitions across `SupplyListing`, `BuyerRequirement`, `BuyerOffer`, and `Match` while retaining lazy expiry checks.

### Phase 11A Acceptance Criteria & Tests
- Unverified / `FAILED`-inspection / `DRAFT` / `UNDER_REVIEW` supplies never appear in `/api/buyer/marketplace/**` or accept offers.
- Concurrent offer-acceptance threads (`ExecutorService` / `CountDownLatch`) produce **at most 1 `Order`**, reserve stock **exactly once**, and never allow overselling (`availableQuantity >= 0`).
- Expired supplies, requirements, matches, and offers cannot be accepted or acted upon lazily or after scheduler runs.

---

## Phase 11B — End-to-End Order Lifecycle, Fulfillment, Cancellation Sync & Null Safety

### Scope & Target Files
1. **Requirement Fulfillment Sync:**
   - `OrderCreationService.java` & `BuyerRequirement.java`/`BuyerRequirementRepository.java`: Under `PESSIMISTIC_WRITE` lock, recompute fulfilled quantities using `UnitConverter` on order confirmation and transition `BuyerRequirement.status` (`OPEN -> PARTIALLY_FULFILLED -> FULFILLED`), reversing cleanly on order cancellation.
2. **Tracking Reference, Multi-Item Receipt & Null Safety:**
   - `OrderCreationService.java`: Initialize non-null `Shipment.trackingReference = "TRK-" + orderNumber` on creation.
   - `FarmerOrderFulfilmentService.java` (`buyerConfirmDeliveryReceipt`): Support `1..N` `OrderItem`s cleanly without throwing `IllegalStateException`.
   - `OrderStateTransitionService.java`, `FarmerOrderFulfilmentService.java`, `FinanceService.java`: Add null-safe farmer/listing extraction helpers when `item.getSupplyListing()` is null (protecting FPO/aggregated orders).
3. **Symmetric Cancellation Sync:**
   - `OrderStateTransitionService.java` & `FarmerOrderFulfilmentService.java` (`buyerCancelOrder`): Ensure buyer cancellation marks `ShipmentStatus.CANCELLED` and `PickupStatus.CANCELLED`, releases reserved stock, recomputes requirement status, and voids pending payments / opens refund readiness.

### Phase 11B Acceptance Criteria & Tests
- Offer acceptance linked to a `BuyerRequirement` accurately transitions requirement status (`PARTIALLY_FULFILLED` then `FULFILLED`), and cancellation restores availability.
- Multi-item orders confirm delivery cleanly and reach `COMPLETED`.
- Buyer and Farmer cancellations synchronize `Order`, `Shipment`, `SupplyListing`, and `BuyerRequirement` states atomically.

---

## Phase 11C — Collection Centres, Admin APIs & Buyer/Admin Portal Wiring

### Scope & Target Files
1. **Collection Centre Support (Backend + Additive Schema):**
   - Add `CollectionCentre` entity/repository/service/controller (`GET /api/collection-centres`, Admin `POST`/`PATCH /api/admin/collection-centres`).
   - Add optional `collectionCentreId` to Stage 7 pickup/shipment DTOs alongside existing `collectionCentre` string snapshot.
2. **Missing Admin Read & Stage 7 Oversight Endpoints (`AdminController`, `AdminFinanceController`, `SupplyStage5Service`):**
   - `GET /api/admin/supply`, `GET /api/admin/supply/{listingId}`, `GET /api/admin/supply/{listingId}/images/{imageId}` (authorized for `ROLE_ADMIN` via dedicated service method without opening owner-only `/api/farmer/**`).
   - `GET /api/admin/buyers`, `GET /api/admin/buyers/documents/{docId}/file`.
   - `GET /api/admin/orders/stage7`, `GET /api/admin/orders/stage7/{orderId}`, `PATCH /api/admin/orders/stage7/{orderId}/status`, `PATCH /api/admin/orders/stage7/issues/{issueId}`.
   - `GET /api/admin/finance/settlements`, `/refunds`, `/disputes`, `/payout-accounts`.
3. **Buyer Portal UI Fixes (`frontend/src/app/buyer/`, `frontend/src/lib/buyer*.ts`):**
   - `BuyerDashboard.tsx`: Fix disabled `"Review Offer"` action (`BuyerDashboard.tsx:474-482`) and broken query-param links (`:403`, `:785`) to dynamic routes (`/buyer/offers/${id}`, `/buyer/requirements/${id}`, `/buyer/orders/${id}`).
   - `BuyerOrderDetail.tsx` & `BuyerLogistics.tsx`: Display preparation, shipment tracking, collection centre, delivery milestones, and issues; wire `confirm-delivery`, `delivery-proof` download (via `requestBlob`), and `PATCH /issues/{issueId}`.
   - Add Collection Centre selector (with free-text fallback) in pickup scheduling UI.
4. **Admin Portal UI Wiring (`frontend/src/app/admin/`, new `frontend/src/lib/adminApi.ts`):**
   - Replace stub pages `AdminListings.tsx`, `AdminOrders.tsx`, `AdminUsers.tsx` (plus `AdminProfile.tsx`/`AdminImpact.tsx` visibility alignment) with authenticated `apiClient` calls.
   - Coordinate shared `apiClient`, error parsing, and `en.json` / `hi.json` / `mr.json` i18n keys cleanly to avoid breaking Farmer Portal changes.

### Phase 11C Acceptance Criteria & Tests
- Admin can review supply details + private evidence images, approve/reject supplies (`ADMIN` cannot leak to unauthenticated or Farmer/Buyer users), review buyer KYC docs, and oversee Stage 7 orders/issues from live UI screens.
- Buyer can inspect an accepted offer from Dashboard, track order pickup/collection centre/shipment, download delivery proof, confirm multi-item delivery, and resolve/manage issues end-to-end.

---

## Phase 11D — Finance Settlement Gating & Full Cross-Portal Regression Verification

### Scope & Target Files
1. **Finance Settlement Eligibility Hardening (`FinanceService.java`, `FinanceController` / `SettlementRepository` / `OrderIssueRepository`):**
   - Enforce inside `FinanceService.requestSettlement`:
     - `Order.status` is `DELIVERED` or `COMPLETED`,
     - No open `OrderIssue`, active `FinancialDispute`, or active `Refund`,
     - `PlatformFeeConfig.settlementHoldDays` satisfied,
     - Payout account `verificationStatus == VERIFIED`.
   - Note: `UnconfiguredPaymentGatewayProvider` (`503` for external live payment gateway capture/payout) remains out of scope for production gateway keys and is explicitly mocked/documented in tests.
2. **Cross-Portal Automated Verification Suite:**
   - Backend JUnit/Spring Boot H2 integration suite covering full lifecycle: Farmer creates DRAFT -> captures/uploads evidence -> Admin reviews image & verifies (`AVAILABLE`) -> Buyer searches marketplace -> creates Requirement -> submits/negotiates Offer -> concurrent Accept produces 1 Order + updates Requirement -> Farmer schedules pickup at CollectionCentre & uploads delivery proof -> Buyer confirms delivery (`COMPLETED`) -> Farmer requests Settlement (`VERIFIED` payout) -> Negative checks for unverified offer, oversell race, premature settlement, Buyer/Farmer/Admin RBAC isolation.
   - Frontend Vitest/TypeScript/i18n checks (`npm test`, `npx tsc --noEmit`, `npm run test:i18n`).

---

## 5. Risks, Dependencies & Mitigations

| Risk / Dependency | Impact | Mitigation |
|---|---|---|
| **Parallel Frontend Work (`en/hi/mr.json`, shared libs)** | Merge conflicts or missing translation keys | Keep shared `apiClient` untouched unless strictly additive; validate all 3 locales with `npm run test:i18n`. |
| **Neon Partial Index vs H2 Test Parity** | Migration `021` uses PostgreSQL partial unique indexes | Keep JPA `@Table`/entity schema compatible with H2 `create-drop` test mode and validate SQL syntax cleanly for Postgres `021_*.sql`; pre-check duplicates before any production execution. |
| **Dual Legacy `/api/orders` vs Stage 7 Orders** | Admin or old callers expecting legacy DTOs | Keep `GET /api/admin/orders` intact for legacy compatibility and add `/api/admin/orders/stage7/**` cleanly rather than breaking existing responses. |
| **Payment Gateway External Dependency** | `UnconfiguredPaymentGatewayProvider` returns `503` in live mode | Gate settlement checks cleanly on persisted order/payment/issue records; test payment-linked flows in isolated test profile without fabricating live Razorpay/Stripe settlement claims. |
| **FPO Order Item Full Conversion** | Full FPO aggregation checkout is wider than Farmer-to-Buyer MVP | Fix null-safety (`supplyListing == null` NPEs) in M11 and cleanly scope full FPO aggregation-to-order conversion if deferred beyond M11 verification. |
