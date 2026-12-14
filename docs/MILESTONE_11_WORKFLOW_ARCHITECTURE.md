# MILESTONE 11 — TARGET WORKFLOW ARCHITECTURE
## Kisan Nexus | End-to-End Supply, Matching, Negotiation, Order, Logistics & Settlement Architecture

> **Goal:** Define the authoritative, concurrency-safe end-to-end architecture connecting Farmer, Buyer, Admin, and FPO workflows without breaking Milestones 1–7 authentication or Milestone 10 hardening.

---

## 1. End-to-End Lifecycle Overview

```
[Farmer Creates Supply] (DRAFT + CaptureSession/Nonce)
        │  upload evidence (camera/file) & submit verification
        ▼
[PENDING_VERIFICATION] ── Admin Review (GET /api/admin/supply* + PATCH /verify) ──┐
        │ (Rejected -> DRAFT / EVIDENCE_REJECTED)                                │ (EVIDENCE_ACCEPTED + Inspection != FAILED)
        ▼                                                                        ▼
  (Remains Unlisted)                                               [AVAILABLE Marketplace Listing]
                                                                                 │
   ┌─────────────────────────────────────────────────────────────────────────────┘
   ▼
[Buyer Discovers Verified Supply]  <──(Matching Engine + UnitConverter)──> [Buyer Creates & Publishes Requirement (OPEN)]
   │                                                                             │
   └──────────────► [Inquiry / Negotiation / Formal BuyerOffer] ◄────────────────┘
                                        │
                    Mutual Acceptance (PESSIMISTIC_WRITE Lock on BuyerOffer + SupplyListing)
                                        │
                    ┌───────────────────┴───────────────────┐
                    ▼                                       ▼
    [SupplyReservationService.reserveSupply]   [OrderCreationService -> Order(CONFIRMED)]
    (Deducts availableQty atomically)          (Single source_offer_id -> Unique Order + OrderPreparation + Shipment(PLANNED, TRK-...))
                    │                                       │
                    ▼                                       ▼
      [BuyerRequirement Fulfillment]           [Stage 7 Fulfilment & Collection Centre]
      (OPEN -> PARTIALLY_FULFILLED / FULFILLED) (READY_FOR_PICKUP -> PICKUP_SCHEDULED -> DISPATCHED -> DELIVERED)
                                                            │
                                                            ▼
                                               [Buyer Confirm Delivery / Quality Receipt]
                                               (DELIVERED -> COMPLETED; supports 1..N items)
                                                            │
                                                            ▼
                                               [Stage 8 Settlement Eligibility Gate]
                                               (Requires COMPLETED/DELIVERED, no open disputes/issues, verified payout account)
```

---

## 2. Core Workflow Invariants & Guardrails

### 2.1 Verification Gate Before Marketplace Exposure & Offering
- **Authoritative Rule:** A `SupplyListing` is discoverable on `/api/buyer/marketplace/**` and `/api/marketplace/**`, eligible for `/api/farmer/marketplace/**` matching, and eligible for `OfferManagementService` (`Offer` creation/acceptance) **if and only if**:
  1. `status` is `AVAILABLE` or `PARTIALLY_ALLOCATED`,
  2. `verificationStatus == EVIDENCE_ACCEPTED`,
  3. `availableQuantity > 0`, and
  4. `availableUntil` / expiry is not past.
- **Legacy Entry Point (`/api/farmer/supply`):** Deprecate direct `AVAILABLE` creation or align `SupplyService.createSupply` so newly created listings start in `DRAFT` / `PENDING_VERIFICATION` (`NOT_SUBMITTED`), preventing unverified listings from appearing in buyer searches.
- **Material Specification Edits:** If a verified `AVAILABLE` listing undergoes material specification edits (`SupplyStage5Service.updateSupply`), transitioning `verificationStatus -> UNDER_REVIEW` must also move `status -> PENDING_VERIFICATION` (releasing zero active order reservations, blocking new offers until re-verified).
- **Admin Moderation & Verification Alignment:**
  - `applyAdminVerificationDecision` must reject `AVAILABLE` promotion if `inspectionStatus == FAILED` or zero valid evidence items exist.
  - `EVIDENCE_REJECTED` must consistently suspend `AVAILABLE`, `PARTIALLY_ALLOCATED`, and `PAUSED` listings into `VERIFICATION_REJECTED` / `DRAFT` (never remaining `PAUSED` -> re-activatable without re-verification).
  - `AdminService.moderateSupplyListing` must append `SupplyStatusHistory` and never mark an unverified listing `AVAILABLE`.

### 2.2 Concurrency-Safe Offer Acceptance & Zero-Overselling Order Creation
- **Zero Duplicate Orders per Offer:**
  1. `BuyerOfferRepository` adds `@Lock(LockModeType.PESSIMISTIC_WRITE)` lookups (`findByIdAndFarmerIdForUpdate`, `findByIdAndBuyerIdForUpdate`) used inside `farmerAcceptOffer`, `buyerAcceptOffer`, `applyCounterOffer`, and `applyRejectOrWithdraw`.
  2. `OfferManagementService` acquires the row lock on `BuyerOffer`, re-checks `offer.getCreatedOrderId() != null`, `OfferStatus` mutability, and expiry before transitioning state.
  3. `Order.sourceOfferId` receives a database `UNIQUE` constraint (`uq_orders_source_offer_id`) so concurrent bypass is impossible even across distributed backend instances.
- **Zero Overselling on Supply Stock:**
  1. `SupplyReservationService.reserveSupply(supplyListingId, offerQty, offerUnit)` locks `SupplyListing` (`findByIdForUpdate`), validates `verificationStatus == EVIDENCE_ACCEPTED`, `availableUntil` expiry, converts `offerQty` cleanly via `UnitConverter`, and executes atomic `reserveQuantityIfAvailable`.
  2. If two different accepted offers compete for the same listing concurrently, serialization via `PESSIMISTIC_WRITE` ensures the second transaction sees the updated `availableQuantity` and rolls back cleanly (`409 Conflict` / insufficient stock) rather than overselling.
- **Active Offer Uniqueness Policy:** Prevent redundant duplicate active negotiations by scoping conflict checks (active `PENDING` / `COUNTERED` offers by the same buyer on the same listing/requirement) rather than breaking valid historical re-offers.

### 2.3 Requirement Fulfillment Synchronization
- Inside `OrderCreationService.createConfirmedOrderFromOffer`:
  - When the originating `BuyerOffer` references a `BuyerRequirement` (`offer.getRequirement() != null`), lock `BuyerRequirement` (`findByIdForUpdate`), sum converted fulfilled quantities across confirmed/non-cancelled linked orders (`UnitConverter`), and transition:
    - `0 < fulfilledQty < requestedQuantity` -> `RequirementStatus.PARTIALLY_FULFILLED`
    - `fulfilledQty >= requestedQuantity` -> `RequirementStatus.FULFILLED`
  - When an order linked to a `BuyerRequirement` transitions to `CANCELLED`, recompute fulfilled quantity under lock and restore `RequirementStatus` (`PARTIALLY_FULFILLED` or `OPEN`) provided `expiresAt` has not passed.

### 2.4 Expiration Lifecycle (Dual Lazy + Scheduled Sweeper)
- **Defense-in-Depth:**
  - Keep existing **lazy expiry checks** on all reads/writes (zero window between cron runs).
  - Enable `@EnableScheduling` and add a lightweight idempotent **Expiry Sweeper (`MarketplaceExpirationScheduler`)** running safely in bounded batches with read/write separation:
    - Expired `SupplyListing` (`availableUntil < now`) -> `EXPIRED` (when no blocking active preparation invariant forbids status update, preserving active orders).
    - Expired `BuyerRequirement` (`expiresAt < now`) -> `EXPIRED` (`OPEN` / `PARTIALLY_FULFILLED`).
    - Expired `BuyerOffer` (`expiresAt < now`) -> `EXPIRED` (`SUBMITTED` / `UNDER_REVIEW` / `COUNTERED`).
    - Expired `Match` (`expiresAt < now`) -> `EXPIRED`.
  - Fix `RequirementService.listPublicOpenRequirements` to exclude expired requirements explicitly in JPQL.

### 2.5 Unified Order State Machine, Logistics & Collection Centres
- **Stage 7 as Single Authoritative Flow:**
  - Consolidate Buyer, Farmer, and Admin order operations on Stage 7 (`Order` + `OrderPreparation` + `Shipment` + `OrderIssue` + `DeliveryReceipt`). Keep `/api/orders` strictly as a deprecated compatibility shim or map Admin order oversight cleanly onto Stage 7 DTOs via `/api/admin/orders/**` (avoiding `ROLE_ADMIN` needing `/api/farmer/stage7/**` or `/api/buyer/stage7/**` routes blocked by `SecurityConfig`).
- **Collection Centre Integration:**
  - Introduce an additive `CollectionCentre` reference entity (`id`, `code`, `name`, `district`, `state`, `address`, `active`, `managedByFpoId` optional) exposed to authenticated Farmers/Buyers (read active centres) and Admins (create/update/toggle).
  - Preserve `Shipment.collectionCentre` (free-text/display snapshot) alongside nullable `collectionCentreId` FK so existing orders and free-text fallbacks stay 100% backward compatible.
- **Tracking & Multi-Item Delivery Receipt:**
  - Generate non-null `Shipment.trackingReference` (`"TRK-" + orderNumber`) at `OrderCreationService` creation time so every order has an immediate trackable reference.
  - Refactor `FarmerOrderFulfilmentService.buyerConfirmDeliveryReceipt` so multi-item `Order`s (`1..N` `OrderItem`s) compute accepted/rejected totals cleanly instead of failing on `items.size() != 1`.
  - Add null-safe `SupplyListing` / `Farmer` resolution helpers across `OrderStateTransitionService`, `FarmerOrderFulfilmentService`, and `FinanceService` so FPO-aggregated order items never trigger `NullPointerException`.
- **Symmetric Order Cancellation:**
  - Extract a shared cancellation coordinator used by both Farmer and Buyer cancellation endpoints:
    1. Validate permissible non-terminal/cancellable states.
    2. Transition `Order.status -> CANCELLED`, set `Shipment.status -> CANCELLED`, set `PickupStatus -> CANCELLED` if active.
    3. Release `SupplyListing` reserved quantity via `SupplyReservationService.releaseSupply` and recompute `BuyerRequirement` status if applicable.
    4. Void `PENDING` / `INITIATED` payments or mark refund eligibility if payment already `SUCCESSFUL`.

### 2.6 Finance & Settlement Eligibility Coupling
- Enforce authoritative Stage 8 gating inside `FinanceService.requestSettlement`:
  1. Associated `Order.status` must be `DELIVERED` or `COMPLETED` (never `CONFIRMED`, `IN_TRANSIT`, or `CANCELLED`).
  2. Zero unresolved `OrderIssue` (`OPEN` / `IN_REVIEW`) and zero active `FinancialDispute` or `PENDING`/`PROCESSING` `Refund` against the order/payment.
  3. Order `deliveredAt` / completion timestamp respects configured `PlatformFeeConfig.settlementHoldDays` (if `> 0`).
  4. Farmer's target `FarmerPayoutAccount` must have `verificationStatus == VERIFIED`.
- Document existing `UnconfiguredPaymentGatewayProvider` (`503` on real external gateway execution) and ensure simulated/offline/test payment paths remain cleanly isolated in test profiles while live gateway wiring remains scoped for its dedicated milestone.

---

## 3. Cross-Portal Synchronization Rules

- **Buyer Offer -> Order -> Logistics Visibility:** Fixing `BuyerDashboard.tsx` links, wiring `confirm-delivery` & `delivery-proof` download in `BuyerOrderDetail.tsx` and `BuyerLogistics.tsx`, and wiring `PATCH /api/buyer/stage7/issues/{issueId}` guarantees Buyers and Farmers see identical real-time lifecycle state.
- **Admin Moderation & Oversight Visibility:** Exposing dedicated `/api/admin/**` GET/PATCH endpoints and wiring `AdminListings.tsx`, `AdminOrders.tsx`, `AdminUsers.tsx` enables Admin to approve Stage 5 supplies, inspect verification evidence, moderate Stage 7 orders/issues, and oversee settlements without opening `/api/farmer/**` or `/api/buyer/**` security matchers.
