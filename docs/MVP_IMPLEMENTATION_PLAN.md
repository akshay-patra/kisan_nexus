# Kisan Nexus — MVP Implementation Plan

**Scope:** Detailed technical plan for **MVP-1**, **MVP-2**, and **MVP-3**.  
**Rule:** Preserve Milestones 1–7 auth/session architecture and Milestones 10A–10D Farmer Portal hardening. Never delete existing code when modifying code—follow the repository's comment-preservation rule when edits are executed after approval.

---

## 1. Consolidated Milestone Breakdown & Implementation Order

```
MVP-1: Data Integrity & Marketplace Trust (Backend Core + Schema + Unit/Concurrency Guards)
   ├── 1.1 Verification gate on legacy & Stage 5 supply creation/updates/admin decisions
   ├── 1.2 Verification gate on Marketplace, Buyer Dashboard, Matching & Offer eligibility
   ├── 1.3 Offer pessimistic locking, Order.sourceOfferId uniqueness, & atomic reservation
   ├── 1.4 Unit conversion precision & cross-unit offer validation
   └── 1.5 Expiry safety (query filtering + scheduled/lazy consistency)
         |
         v
MVP-2: Complete Farmer–Buyer Transaction (Admin Verification + Negotiation + Fulfilment + Delivery)
   ├── 2.1 Admin Supply Verification API (list/detail/evidence download) & /admin/listings UI
   ├── 2.2 Buyer Dashboard link/button fixes + Offer turn-taking & cross-unit fixes
   ├── 2.3 Order tracking reference, BuyerOrderDetail delivery confirmation & proof download
   ├── 2.4 Delivery proof MIME->extension fix & Next.js proxy Content-Disposition forwarding
   ├── 2.5 Cancellation shipment sync, multi-item receipt guard, & requirement fulfillment sync
   └── 2.6 Basic issue handling alignment (Farmer <-> Buyer Stage 7 issue view & resolution)
         |
         v
MVP-3: Professional Demonstration Readiness (UI Polish + Nav Simplification + Postgres + E2E)
   ├── 3.1 Simplify Farmer, Buyer, and Admin navigation (hide stubs, finance, analytics, planned modules)
   ├── 3.2 Human-readable statuses, consistent labels, loading/empty/error/success states
   ├── 3.3 Deterministic demo seed / setup script (Admin, Farmer, Buyer + products)
   ├── 3.4 Real PostgreSQL schema/connectivity verification & backend concurrency/E2E tests
   └── 3.5 Real-browser end-to-end validation of the full 11-step workflow
```

---

## 2. MVP-1: Data Integrity and Marketplace Trust

### 2.1 Exact Backend Business Logic & Security Changes

1. **Close Legacy Unverified Supply Creation Bypass (`P0` — `MVP-P0-01`)**
   - **File:** `backend/src/main/java/com/kisannexus/supply/SupplyService.java`
   - **Change:** In `createSupply(...)` (lines `96-115`), initialize `listing.setStatus(SupplyStatus.PENDING_VERIFICATION)`, `listing.setVerificationStatus(SupplyEvidenceStatus.NOT_SUBMITTED)`, `listing.setInspectionStatus(InspectionStatus.NOT_INSPECTED)` instead of `SupplyStatus.AVAILABLE`.
   - **Change:** In `updateMySupply(...)` (lines `137-162`), if `quantityAvailable`, `expectedPricePerUnit`, or `availableUntil` changes meaningfully while `EVIDENCE_ACCEPTED`, either follow Stage 5 re-review rules (`status = PENDING_VERIFICATION`, `verificationStatus = UNDER_REVIEW`) or block direct status bypass; forbid increasing quantity on `RESERVED`/`SOLD` listings.

2. **Enforce Strict Verification Gate Across Discovery, Recommendations, Matching & Offers (`P0` — `MVP-P0-02`, `MVP-P0-03`)**
   - **File:** `backend/src/main/java/com/kisannexus/supply/SupplyRepository.java`
     - Add `AND s.verificationStatus = com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED` AND `AND s.inspectionStatus <> com.kisannexus.common.enums.InspectionStatus.FAILED` to:
       - `searchMarketplace(...)` (lines `48-54`, `112-118`)
       - `findMarketplaceListingById(...)` (lines `206-214`)
       - `findMarketplaceListingsByProductId(...)` (lines `230-238`)
       - `findMarketplaceCategories(...)` (lines `255-263`)
       - `findMarketplaceSuppliers(...)` (lines `280-286`, `302-308`)
       - `findMarketplaceCropsByFarmerIds(...)` (lines `335-343`)
     - Note on `:evidenceAccepted` filter parameter in `searchMarketplace`: keep the parameter in signature for backward API compatibility, while the base `WHERE` clause guarantees only `EVIDENCE_ACCEPTED` listings ever enter marketplace queries.
   - **File:** `backend/src/main/java/com/kisannexus/supply/SupplyService.java`
     - Update `isMarketplaceAvailable(SupplyListing listing, LocalDate today)` (lines `199-212`) to require:
       `listing.getVerificationStatus() == SupplyEvidenceStatus.EVIDENCE_ACCEPTED && listing.getVerifiedAt() != null && listing.getInspectionStatus() != InspectionStatus.FAILED`.
     - Note: `BuyerDashboardService.getBuyerDashboardOverview` (`234`) and `MarketplaceController.getActiveSupplyPrimaryImage` (`55`) both call `SupplyService.isMarketplaceAvailable`, so fixing this single helper secures Buyer Dashboard recommendations, Market Intelligence benchmarks, `/api/marketplace/supply`, and image retrieval simultaneously!
   - **File:** `backend/src/main/java/com/kisannexus/matching/SupplyMatchingService.java`
     - Update `isSupplyEligibleForMatching(SupplyListing s, LocalDate today)` (lines `309-313`) to require `s.getVerificationStatus() == SupplyEvidenceStatus.EVIDENCE_ACCEPTED && s.getInspectionStatus() != InspectionStatus.FAILED`.
   - **File:** `backend/src/main/java/com/kisannexus/farmers/FarmerPortalService.java`
     - Update `isOverviewSupplyMatchable` (`699-706`) and recommendation loops (`1061`) to also require `s.getVerificationStatus() == SupplyEvidenceStatus.EVIDENCE_ACCEPTED`.
   - **File:** `backend/src/main/java/com/kisannexus/orders/OfferManagementService.java`
     - Update `ensureOfferableSupply(SupplyListing supply)` (`516-531`) to require `supply.getVerificationStatus() == SupplyEvidenceStatus.EVIDENCE_ACCEPTED && supply.getVerifiedAt() != null && supply.getInspectionStatus() != InspectionStatus.FAILED`.
   - **File:** `backend/src/main/java/com/kisannexus/supply/SupplyReservationService.java`
     - Update `reserveSupply(...)` (`42-44`) to check `listing.getVerificationStatus() == SupplyEvidenceStatus.EVIDENCE_ACCEPTED && listing.getInspectionStatus() != InspectionStatus.FAILED` (plus expiry check `availableUntil == null || !availableUntil.isBefore(LocalDate.now(IST))`) under the `PESSIMISTIC_WRITE` lock.

3. **Fix Unsafe Listing Updates & Admin Verification Transitions (`P0` — `MVP-P0-04`)**
   - **File:** `backend/src/main/java/com/kisannexus/supply/SupplyStage5Service.java`
     - In `updateSupply` (`271-275`): when `materialSpecChanged` downgrades `verificationStatus` from `EVIDENCE_ACCEPTED` to `UNDER_REVIEW`, also check `if (listing.getQuantityReserved() != null && listing.getQuantityReserved().compareTo(BigDecimal.ZERO) > 0)` (forbid changing unit/price/quality when reservations exist!) and transition `status` from `AVAILABLE` -> `PENDING_VERIFICATION` + call `recordHistory(...)`.
     - In `applyAdminVerificationDecision` (`648-699`):
       - Reject `EVIDENCE_ACCEPTED` if `request.inspectionStatus() == InspectionStatus.FAILED` (throw `IllegalArgumentException`).
       - Require at least one uploaded evidence image (`imageRepository.existsByListingId(listingId)`) before accepting `EVIDENCE_ACCEPTED` (or allow explicit admin override only if verified inspection `PASSED`? Best for MVP trust: require >= 1 image OR explicit admin inspection `PASSED`, and reject if neither).
       - On `EVIDENCE_REJECTED` or `InspectionStatus.FAILED`: clear `verifiedAt` (or keep null), transition any non-terminal non-reserved status (`PENDING_VERIFICATION`, `AVAILABLE`, `PAUSED`, `DRAFT`) to `REJECTED` (if `quantityReserved == 0`; if `quantityReserved > 0`, forbid rejecting active reserved stock or move to `PAUSED` + audit).
       - Reject verifying `DRAFT` listings directly (`if (listing.getStatus() == SupplyStatus.DRAFT)` throw `IllegalStateException("Farmer must submit draft for verification first")`).
   - **File:** `backend/src/main/java/com/kisannexus/authorization/AdminService.java`
     - In `moderateSupplyListing` (`257-278`): forbid setting `AVAILABLE` unless `listing.getVerificationStatus() == SupplyEvidenceStatus.EVIDENCE_ACCEPTED`, and write a `SupplyStatusHistory` row alongside the `AuditLog`.

4. **Offer Locking & Duplicate Order Prevention (`P0` — `MVP-P0-05`)**
   - **File:** `backend/src/main/java/com/kisannexus/orders/BuyerOfferRepository.java`
     - Add `@Lock(LockModeType.PESSIMISTIC_WRITE)` queries: `findByIdAndFarmerIdForUpdate` and `findByIdAndBuyerIdForUpdate` (or annotate `findByIdAndFarmerId` / `findByIdAndBuyerId` with `@Lock(LockModeType.PESSIMISTIC_WRITE)` for write paths, keeping unlocked queries for read-only GETs).
   - **File:** `backend/src/main/java/com/kisannexus/orders/OfferManagementService.java`
     - Use the locked repository methods in `farmerAcceptOffer`, `buyerAcceptOffer`, `farmerCounterOffer`, `buyerCounterOffer`, `farmerRejectOffer`, `buyerRejectOffer`, `farmerWithdrawOffer`, `buyerWithdrawOffer`.
     - Inside `applyAccept`, re-verify `offer.getCreatedOrderId() == null` and `offer.getStatus() != OfferStatus.CONVERTED_TO_ORDER` after acquiring the lock; also check `orderRepository.existsBySourceOfferId(offer.getId())`.
   - **File:** `backend/src/main/java/com/kisannexus/orders/Order.java` & `OrderRepository.java`
     - Add `@Version` to `Order.java`.
     - Add `unique = true` on `Order.sourceOfferId` (`@Column(name = "source_offer_id", unique = true)`) — note: PostgreSQL `UNIQUE` constraints natively allow multiple `NULL`s, matching H2 PostgreSQL mode and Hibernate `ddl-auto=update`! Also keep `ux_orders_source_offer` in SQL migrations.
     - Add `boolean existsBySourceOfferId(Long sourceOfferId);` to `OrderRepository.java`.

5. **Unit Conversion Precision & Cross-Unit Offer Validation (`P0` — `MVP-P0-08`)**
   - **File:** `backend/src/main/java/com/kisannexus/supply/SupplyReservationService.java` & `OfferManagementService.java`
     - After `UnitConverter.convert(requestedQuantity, requestedUnit, listing.getUnit())`, check `if (quantityInListingUnit.compareTo(BigDecimal.ZERO) <= 0)` and throw `IllegalArgumentException("Requested quantity is too small to represent in listing unit " + listing.getUnit())` so sub-milliton fractions can never round to `0.000` and bypass stock deduction.
     - In `OfferManagementService.toDto` (`608`): convert `supplyListing.getUnreservedQuantity()` into `o.getUnit()` (when compatible) or expose `supplyUnit` alongside `supplyRemainingQuantity` so the frontend `max` attribute uses the same unit as the offer!

6. **Expiry Safety (`P1` — `MVP-P1-08`)**
   - **File:** `backend/src/main/java/com/kisannexus/requirements/RequirementService.java`
     - Update `listPublicOpenRequirements()` (`241`) to filter out records where `expiresAt < today` or `requiredBy < today`, and include `PARTIALLY_FULFILLED` alongside `OPEN`.
   - **File:** `backend/src/main/java/com/kisannexus/orders/OfferManagementService.java`
     - In `submitBuyerOffer` and `applyCounterOffer`, if `offer.getRequirement() != null`, verify requirement is not expired (`expiresAt`/`requiredBy >= today`) and still `OPEN` or `PARTIALLY_FULFILLED`.
   - **Optional Lightweight Scheduled Expiry Job (`BackendApplication.java` + `SupplyExpiryScheduler.java`):**
     - Enable `@EnableScheduling` and run a safe idempotent `@Scheduled` task (or keep lazy + batch status cleanup on read/write) to mark expired `BuyerOffer` (`PENDING`/`COUNTERED` with `expiresAt < now`) -> `EXPIRED` and expired `SupplyListing` (`AVAILABLE`/`PAUSED`/`PENDING_VERIFICATION` with `availableUntil < today` and `quantityReserved == 0`) -> `EXPIRED`.

---

## 3. MVP-2: Complete Farmer–Buyer Transaction

### 3.1 Exact Files to Create / Modify

#### Backend Files
1. **Admin Supply Verification Endpoints (`P0` — `MVP-P0-06`)**
   - **Modify:** `backend/src/main/java/com/kisannexus/authorization/AdminController.java`
     - Add `GET /api/admin/supply` (optional query param `status`, `verificationStatus`) -> returns list of `SupplyStage5Dtos.SupplyDetailDto` (or summary DTOs).
     - Add `GET /api/admin/supply/{listingId}` -> returns `SupplyStage5Dtos.SupplyDetailDto`.
     - Add `GET /api/admin/supply/{listingId}/images/{imageId}` -> streams private evidence image bytes (`CacheControl.noStore()`), authorized by `ADMIN_SUPPLY_READ` (`@PreAuthorize("hasAuthority('admin:supply:read')")`).
   - **Modify:** `backend/src/main/java/com/kisannexus/supply/SupplyStage5Service.java`
     - Add `@PreAuthorize("hasAuthority('admin:supply:read')")` service methods: `listSuppliesForAdmin(...)`, `getSupplyDetailForAdmin(Long listingId)`, `loadSupplyImageForAdmin(Long listingId, Long imageId)`.
     - Reuse existing `toDetailDto(...)` and `storageService.loadFileBytes(...)`.
   - **Modify:** `backend/src/main/java/com/kisannexus/supply/SupplyRepository.java`
     - Add `findAllWithFarmerAndProductOrderByCreatedAtDesc()` (or `@EntityGraph` / `JOIN FETCH`) to avoid N+1 queries in Admin list.

2. **Delivery Proof Extension & Order Tracking Reference (`P1` — `MVP-P1-02`, `MVP-P1-03`)**
   - **Modify:** `backend/src/main/java/com/kisannexus/orders/OrderCreationService.java`
     - Initialize `shipment.setTrackingReference("TRK-" + order.getOrderNumber())` upon shipment creation (matches `Shipment.trackingReference` unique column and fixes empty `()` in `OrderDetailModule.tsx:264`). Note: verify migration `020` cleared legacy `TRK-` only for backfill or intentional reset; setting a unique deterministic tracking reference on `OrderCreationService` (or only displaying it if non-null in UI!) guarantees no `null` formatting bug. Best safe approach: both generate `"TRK-" + order.getOrderNumber()` (or only show parentheses in UI when non-null).
   - **Modify:** `backend/src/main/java/com/kisannexus/orders/FarmerOrderFulfilmentService.java`
     - Fix `loadDeliveryProof` (`683`) and `loadIssueEvidence` (`705`) MIME-to-extension mapping (`application/pdf` -> `.pdf`, `image/jpeg`/`image/jpg` -> `.jpg`, `image/png` -> `.png`, `image/webp` -> `.webp`, fallback `.bin`).
     - In `buyerCancelOrder` (`124-149`): when transitioning to `OrderStatus.CANCELLED`, also update `shipmentRepository.findByOrderId(orderId)` to `ShipmentStatus.CANCELLED` and `PickupStatus.CANCELLED` (`P1` — `MVP-P1-04`).
     - In `buyerConfirmDeliveryReceipt` (`513-544`): allow single-item orders cleanly AND if multi-item orders occur, validate sum across items or keep safe per-order calculation; guard `item.getSupplyListing() != null` in `OrderStateTransitionService.java:147` and `FarmerOrderFulfilmentService.java:935` (`P1` — `MVP-P1-05`).
   - **Modify:** `backend/src/main/java/com/kisannexus/orders/OrderCreationService.java` & `RequirementRepository.java`
     - **Requirement Fulfillment Sync (`P1` — `MVP-P1-06`):** When `createConfirmedOrderFromOffer` converts an offer that has `offer.getRequirement() != null`, lock the `BuyerRequirement` (`PESSIMISTIC_WRITE`), compute total confirmed ordered quantity across non-cancelled orders linked to that requirement (converted via `UnitConverter` into `req.getUnit()`), and transition `req.status` to `RequirementStatus.FULFILLED` (when `fulfilled >= requestedQuantity`) or `RequirementStatus.PARTIALLY_FULFILLED` (when `0 < fulfilled < requestedQuantity`). Release/recalculate on order cancellation in `OrderStateTransitionService`!

#### Frontend Files
3. **Next.js Proxy `Content-Disposition` Forwarding (`P1` — `MVP-P1-02`)**
   - **Modify:** `frontend/src/lib/api/proxyHandler.ts`
     - Add `"content-disposition"` to `FORWARDED_RESPONSE_HEADERS` (`30-36`) so authenticated blob downloads (`delivery-proof`, `issue-evidence`, `supply/images`) preserve real server filenames and extensions.

4. **Admin Supply Verification UI (`P0` — `MVP-P0-06`)**
   - **Create:** `frontend/src/lib/adminSupplyApi.ts` (typed client for `GET /api/admin/supply`, `GET /api/admin/supply/{id}`, `GET /api/admin/supply/{id}/images/{imageId}`, `PATCH /api/admin/supply/{id}/verify`).
   - **Modify:** `frontend/src/app/admin/listings/AdminListings.tsx`
     - Replace the 14-line stub with a clean Supply Verification Queue:
       - Filter tabs: `Pending Verification`, `Flagged / Under Review`, `Verified`, `Rejected`, `All`.
       - Listing table/cards showing crop, farmer, quantity, asking price, harvest/availability dates, trust signals (camera capture, location evidence, image count).
       - Detail drawer/panel with authenticated image preview (fetched with Bearer token via `apiClient.requestBlob`), location/GPS metadata, quality grade selector (`A`/`B`/`C`), inspection status (`PASSED`/`FAILED`), verification decision (`EVIDENCE_ACCEPTED` / `EVIDENCE_REJECTED`), remarks input, and submit action.

5. **Buyer Dashboard & Offer Fixes (`P0` — `MVP-P0-08`, `MVP-P0-09`; `P1` — `MVP-P1-01`)**
   - **Modify:** `frontend/src/app/buyer/dashboard/BuyerDashboard.tsx`
     - Line `403`: change `/buyer/requirements?id=${r.id}` -> `/buyer/requirements/${r.id}`.
     - Lines `474-482`: enable `"Review Offer"` button and route `href={`/buyer/offers/${offer.offerId}`}`.
     - Line `665`: change `/buyer/marketplace?listingId=${supply.listingId}` -> `/buyer/marketplace/${supply.listingId}` for direct product detail access.
     - Line `757`: change `href="/buyer/orders"` -> `href={`/buyer/orders/${o.orderId}`}`.
     - Line `785`: change `/buyer/orders?orderId=${d.orderId}` -> `/buyer/orders/${d.orderId}`.
   - **Modify:** `frontend/src/app/farmer/bids/[id]/OfferDetailModule.tsx`
     - Fix `canFarmerAcceptOrCounter` (`79-83`): replace `offer?.status === "PENDING"` with `(offer?.status === "PENDING" && offer?.farmerAcceptedAt == null) || (offer?.status === "COUNTERED" && offer?.farmerAcceptedAt == null)` so Farmer sees "Waiting for buyer response" instead of broken Accept/Counter buttons on Farmer-initiated offers.
   - **Modify:** `frontend/src/app/buyer/offers/[id]/BuyerOfferDetail.tsx` & `frontend/src/lib/farmerStage7Api.ts`
     - Ensure `max` on counter-offer quantity uses converted remaining quantity in `offer.unit` (if `supplyRemainingQuantityInOfferUnit` is provided or aligned).

6. **Buyer Order Detail, Delivery Proof Download & Delivery Confirmation (`P0` — `MVP-P0-07`; `P1` — `MVP-P1-03`, `MVP-P1-06`)**
   - **Modify:** `frontend/src/lib/buyerPortalApi.ts`
     - Add `confirmBuyerDelivery(orderId, payload)` (`POST /api/buyer/stage7/orders/${orderId}/confirm-delivery`).
     - Add `downloadBuyerDeliveryProof(orderId)` (`downloadAuthenticatedAttachment('/api/buyer/stage7/orders/${orderId}/delivery-proof', 'delivery-proof-${orderId}')`).
     - Add `reportBuyerStage7Issue`, `resolveBuyerStage7Issue`, and `downloadBuyerStage7IssueEvidence` (or reuse `buyerStage9Api` + Stage 7 `PATCH /api/buyer/stage7/issues/{issueId}`).
   - **Modify:** `frontend/src/app/buyer/orders/[id]/BuyerOrderDetail.tsx`
     - Render **Preparation Status** (`order.preparation`), **Shipment & Pickup Details** (`order.shipment` — status, pickup window, carrier/vehicle if set, events), and **Delivery Proof Download Button** when `order.shipment?.hasDeliveryProof` is true.
     - Render **Confirm Delivery Receipt** panel when `order.status === "DELIVERED" || order.status === "IN_TRANSIT"` (pre-filled with confirmed ordered quantity, editable `deliveredQuantity` + `deliveryRemarks` + submit -> updates order to `COMPLETED`!).
     - Render **Order Issues** section: list issues (`order.issues`), allow reporting an issue (`POST /api/buyer/stage7/orders/{orderId}/issues`), downloading evidence, and responding/resolving counterparty issues (`PATCH /api/buyer/stage7/issues/{issueId}`).
   - **Modify:** `frontend/src/app/farmer/orders/[id]/OrderDetailModule.tsx`
     - Line `264`: guard `order.shipment.trackingReference` so `()` is not rendered when `trackingReference` is null.
     - Add basic issue resolution controls (when `issue.reportedByRole === "BUYER"` and status is open, allow Farmer to propose resolution or resolve via existing `PATCH /api/farmer/stage7/issues/{issueId}` just like `DeliveryIssuesModule.tsx`).

---

## 4. MVP-3: Professional Demonstration Readiness

1. **Navigation Simplification & Hiding Non-MVP Features (`P1` — `MVP-P1-07`)**
   - **Modify:** `frontend/src/lib/farmerNavigation.ts` & `frontend/src/app/farmer/FarmerLayout.tsx`
     - Gate or remove non-MVP nav groups/items from the sidebar for the MVP demo:
       - Hide `farmIntelligence` group (8 analytics/forecasting/reports pages).
       - Hide `finance` group (7 pages — payments/settlements/payouts).
       - Hide `collectionCentres` item (`PlannedModuleView` placeholder!).
       - Hide `helpCenter`, `helpSupport`, `complaints` (or keep only core notifications/messages).
       - Keep: Overview (`Dashboard`), My Farm (`Profile`, `Farms`, `Crops`), Supply Management (`My Supplies`, `Add Supply`, `Verified Harvest`, `Supply Verification`, `Supply History`), Marketplace (`Buyer Requirements`, `Smart Matching` if verified-gated), Bids & Orders (`Received Offers`, `Sent Offers`, `Negotiations`, `Active Orders`, `Order History`), Logistics (`Order Preparation`, `Pickup Schedule`, `Delivery Tracking`, `Delivery Issues`), Account (`Notifications`, `Settings`, `Security`, `Logout`).
   - **Modify:** `frontend/src/lib/buyerNavigation.ts` & `frontend/src/app/buyer/BuyerLayout.tsx`
     - Remove or filter out all 11 `implemented: false` items (`procurementIntelligence`, `nearbySuppliers`, `supplierApplications`, `supplierConnections`, `procurementReports`, `purchaseHistory`, `priceComparison`, `spendingAnalytics`, `supplierAnalytics`, `notifications`, `staffPermissions`) so zero disabled "Coming soon" dead links clutter the sidebar!
     - Hide `paymentsFinance` group (since `UnconfiguredPaymentGatewayProvider` returns `503`), `supplierNetwork`, and `supportComplaints` for the focused demo.
     - Keep: Overview (`Dashboard`, `Activity Overview`), Product Discovery (`Explore Products`, `Verified Harvest`, `Browse Farmers`, `Saved Products`), Purchase Requirements (`My Requirements`, `Create Requirement`), Offers & Negotiations (`Offers & Negotiations`), Orders & Fulfilment (`Orders`, `Delivery & Receipt`), Account (`Business Profile`, `Delivery Addresses`, `Settings`, `Security`, `Logout`).
   - **Modify:** `frontend/src/app/admin/AdminLayout.tsx` & `AdminDashboard.tsx`
     - Simplify Admin sidebar to MVP-active pages (`Dashboard`, `Supply Verification`, Logout) and hide/remove stub links (`/admin/users`, `/admin/orders`, `/admin/impact`, `/admin/profile`) or add a concise read-only list on `/admin/orders` if desired; remove dead stub links from `AdminDashboard.tsx` quick actions (`111-121`).
   - **Modify:** `frontend/src/app/farmer/dashboard/FarmerDashboard.tsx` & `BuyerDashboard.tsx`
     - Hide or suppress links to `/farmer/intelligence*`, `/farmer/earnings`, `/farmer/payments`, `/buyer/finance`, and remove misleading `503 Payment Gateway Not Configured` banners from the primary Buyer Dashboard overview (or collapse under non-MVP notice).
     - Ensure `BuyerDashboard.tsx` KPI cards and pipeline counts do not reference unavailable payment actions.

2. **Human-Readable Statuses, States & Error Consistency (`P1`)**
   - Verify `FarmerStatusBadge` / `BuyerStatusBadge` / `OrderStatusBadge` render human-readable labels (`Pending Verification`, `Evidence Accepted`, `Ready for Pickup`, `Pickup Scheduled`, `In Transit`, `Delivered`, `Completed`) via i18n keys across `en.json`, `hi.json`, `mr.json`.
   - Ensure `frontend/tests/i18n.test.mjs` continues to pass (`4/4`) after any dictionary key additions/updates.

3. **Database Migrations, Demo Accounts & PostgreSQL Validation (`P1` — `MVP-P1-09`, `MVP-P1-10`)**
   - **Create (SQL Seed):** `database/seed/002_mvp_demo_accounts.sql` (or documented Spring CLI/dev-only bootstrap command/SQL script) with explicit, repeatable demo accounts (1 Admin, 1 Farmer with 1 Farm + 1 Crop, 1 Buyer with 1 Delivery Address) using valid BCrypt hashes and `ACTIVE` + `email_verified = true` status. Never ship hardcoded demo passwords in production profiles (`prod`).
   - **Verify:** Apply migrations `001`–`020` (and `001_reference_products.sql`) against the configured PostgreSQL instance, verify Hibernate `ddl-auto=update` starts cleanly with zero schema errors, and run backend + frontend + browser E2E checks.

---

## 5. Required Database Changes & Migration Risks

| Change | Migration / Entity | Risk & Mitigation |
|---|---|---|
| **Unique `orders.source_offer_id`** | `Order.java`: `@Column(name = "source_offer_id", unique = true)` + existing `013_bids_negotiations_orders_fulfilment.sql` (`ux_orders_source_offer`) | **Low Risk** if existing DB has no duplicate `source_offer_id` rows. **Mitigation:** Run pre-check query `SELECT source_offer_id, COUNT(*) FROM orders WHERE source_offer_id IS NOT NULL GROUP BY source_offer_id HAVING COUNT(*) > 1` before Hibernate `ddl-auto=update` or adding constraint. |
| **Optimistic lock `@Version` on `Order`** | `Order.java`: add `@Version @Column(nullable = false) private Long version = 0L;` + SQL `ALTER TABLE orders ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;` | **Medium Risk** on existing PostgreSQL rows if `NOT NULL` column added without default via Hibernate `ddl-auto=update`. **Mitigation:** Create `database/migrations/021_mvp_integrity_locks.sql` with `ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0` and run it before app boot (or use `@ColumnDefault("0")` / nullable-safe migration). |
| **Optimistic lock `@Version` on `BuyerRequirement`** | `BuyerRequirement.java`: add `@Version` + SQL `ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0` in `021_mvp_integrity_locks.sql`. | Same mitigation via `021_mvp_integrity_locks.sql`. |
| **Legacy unverified listings in existing DB** | Existing `supply_listings` rows with `status = 'AVAILABLE'` and `verification_status = 'NOT_SUBMITTED'` | **Behavior Change:** Once `MVP-1` verification gates activate, legacy unverified `AVAILABLE` listings will immediately disappear from Buyer Marketplace until verified by Admin (intentional trust fix!). |

---

## 6. Dependencies & Smallest Safe Implementation Set

1. **Must execute in order:** `MVP-1` -> `MVP-2` -> `MVP-3`.
2. **Existing tests impacted by `MVP-1`:**
   - `RbacAndOwnershipIntegrationTest.java` (lines `222-278`, `366-425`)
   - `CrossUserSecurityAndIdorIntegrationTest.java` (lines `129-160`)
   - `FarmerStage7IntegrationTest.java` (lines `85-99`, `326`, `395`, `455`, `506`)
   - `FarmerStage6IntegrationTest.java`, `FarmerStage8FinanceIntegrationTest.java`, `Stage3BuyerDashboardIntegrationTest.java`, `SchemaWorkflowIntegrationTest.java` (any fixture creating `SupplyListing` without `EVIDENCE_ACCEPTED`).
   - All such fixtures must be updated to set `EVIDENCE_ACCEPTED` (or go through Admin verification) when testing downstream flows, PLUS new dedicated tests verifying that unverified listings are **rejected** by marketplace/offers/reservations.

3. **Smallest Safe Set of Changes for Complete 11-Step Demo:**
   - **Backend (6 files):** `SupplyService.java`, `SupplyRepository.java`, `SupplyStage5Service.java`, `SupplyReservationService.java`, `OfferManagementService.java` (+ `BuyerOfferRepository.java`, `Order.java`/`OrderRepository.java`, `OrderCreationService.java`, `FarmerOrderFulfilmentService.java`, `AdminController.java`).
   - **Frontend (8 files):** `proxyHandler.ts`, `AdminListings.tsx` (+ `adminSupplyApi.ts`), `BuyerDashboard.tsx`, `OfferDetailModule.tsx`, `BuyerOrderDetail.tsx` (+ `buyerPortalApi.ts`), `farmerNavigation.ts`, `buyerNavigation.ts`, `AdminLayout.tsx`.
   - **Database (2 files):** `021_mvp_integrity_locks.sql` + `002_mvp_demo_accounts.sql`.
