# MILESTONE 11 — SYSTEM AUDIT
## Kisan Nexus | Farmer, Buyer, Admin & FPO Marketplace, Offers, Orders & Logistics Audit

> **Phase:** Milestone 11 — Step 1 & Step 2 (Read-Only Audit & Baseline Documentation)  
> **Scope:** End-to-end marketplace lifecycle across Farmer Portal, Buyer Portal, Admin Portal, FPO/Aggregation, Logistics, Collection Centres, and Finance/Settlements  
> **Status:** Read-only code and schema inspection complete; no source code or database changes applied.

---

## 1. Executive Summary

Across Milestones 1–10, Kisan Nexus established strong foundations:
- Shared JWT + HttpOnly refresh-token authentication, token rotation, reuse detection, RBAC, and resource-ownership guards (`Milestones 1–7`).
- Hardened Farmer Portal ownership validation, single-flight refresh/retry safety, unit conversion consistency (`KG`, `QUINTAL`, `TON`, `PIECE`, `DOZEN`, `LITRE`, `BAG`, `BOX`), capture session/nonce binding, mixed evidence metadata, and Stage 7 Farmer order/pickup transition integrity (`Milestone 10A–10D`).

However, tracing the **complete cross-portal lifecycle** — **Verified Supply Publication -> Buyer Discovery & Requirements -> Matching -> Offer Negotiation -> Concurrent Order Creation -> Requirement Fulfillment -> Pickup / Logistics / Collection Centre -> Buyer Receipt & Proof -> Payment & Settlement Eligibility** — reveals **structural cross-portal gaps, concurrency/integrity vulnerabilities, competing order state machines, and incomplete Buyer/Admin wiring** that must be systematically resolved in Milestone 11 before live marketplace operations are production-safe.

---

## 2. Preserved Foundations (Confirmed Operational)

1. **Authentication & Session Security (`Milestones 1–7` & `10A.5`):**
   - `AuthController` (`/api/auth/*`), `OtpController` (`/api/auth/otp/*`), `AccountRecoveryController` (`/api/auth/forgot-password*`, `/reset-password`), `RegistrationController`, `SecurityConfig`.
   - Frontend `frontend/src/lib/auth/AuthContext.tsx` and `tokenStore.ts` retain access tokens in memory, rely on HttpOnly refresh cookies, and execute single-flight token refresh via `frontend/src/lib/api/apiClient.ts`.
2. **Farmer Portal Hardened Workflows (`Milestones 10A–10D`):**
   - `SupplyStage5Controller` (`/api/farmer/supply-portal/*`), `SupplyStage5Service` (no direct `DRAFT -> AVAILABLE` Farmer bypass; nonce-bound `CaptureSession`; per-item evidence metadata).
   - `FarmerMarketplaceController` (`/api/farmer/marketplace/*`): buyer discovery (`verifiedFirst` fixed in `10C.4`), requirement browsing with enriched DTO fields (`10C.5`), dimension-safe inquiry math (`10C.6`), expired/exhausted match guards (`10D.4`).
   - `FarmerStage7Controller` (`/api/farmer/stage7/*`): offers, preparation, pickup scheduling/cancellation, delivery milestones, issues, status transitions.
   - `FarmerFinanceController` (`/api/farmer/finance/*`) & `FinanceService`: read-only transaction bug fixed (`10C.2`), CSV export via `requestBlob` (`10B.1`), idempotency & dispute ownership enforced (`10A.2`).

---

## 3. Cross-Portal Workflow Inventory & Current Status

| Workflow Domain | Farmer Portal Status | Buyer Portal Status | Admin / FPO Portal Status | Overall Readiness |
|---|---|---|---|---|
| **Supply Listing Creation & Evidence Verification** | Stage 5 UI & `SupplyStage5Controller` hardened | Sees marketplace listings via `BuyerMarketplaceController` | `AdminController.verifySupplyEvidence` exists (`PATCH /api/admin/supply/{listingId}/verify`), **but no Admin supply list/detail GET or evidence image access**; `AdminListings.tsx` is a 14-line stub | **PARTIAL / GAPS** |
| **Marketplace Visibility & Verification Gating** | Legacy `/api/farmer/supply` (`FarmerSupplyController`) still creates `AVAILABLE` listings with `verificationStatus = NOT_SUBMITTED` | `SupplyRepository.searchMarketplace` filters `status` only, **not `verificationStatus = EVIDENCE_ACCEPTED`** | `AdminService.moderateSupplyListing` overwrites `status` without updating `verificationStatus` or status history | **BROKEN GATE (P0/P1)** |
| **Buyer Requirements & Publication** | Reads open requirements via `/api/farmer/marketplace/requirements` | Stage 6 requirements UI (`BuyerRequirements.tsx`, `CreateBuyerRequirement.tsx`, `RequirementDetails.tsx`) wired to `BuyerRequirementController` | No Admin requirement moderation endpoints; `listPublicOpenRequirements` does not filter expired records | **PARTIAL** |
| **Supply–Requirement Matching** | Evaluates & views matches (`/api/farmer/marketplace/matches*`), expired/exhausted guards present | Views requirement matches via `/api/buyer/requirements/{id}/matches` | `Match` entity lacks `@Version`, `@Lock`, and uniqueness constraints on `(requirement_id, supply_listing_id)` | **PARTIAL (Integrity Gap)** |
| **Formal Offers, Counteroffers & Negotiations** | `/api/farmer/stage7/offers*` wired in Stage 7 | `BuyerOffers.tsx`, `CreateBuyerOffer.tsx`, `BuyerOfferDetail.tsx` wired to `/api/buyer/stage7/offers*` | `BuyerDashboard.tsx:474-482` disables "Review Offer" button and `:403/:785` use broken query params (`?id=`, `?orderId=`) | **PARTIAL** |
| **Order Creation & Supply Reservation** | Mutual acceptance creates `CONFIRMED` order + reserves stock via `SupplyReservationService.reserveSupply` (`PESSIMISTIC_WRITE`) | Same (`OfferManagementService` -> `OrderCreationService`) | `BuyerOfferRepository` lookups lack `PESSIMISTIC_WRITE`; `orders.source_offer_id` lacks `UNIQUE` constraint; `BuyerRequirement.status` is never updated on conversion | **PARTIAL (Concurrency Gap)** |
| **Legacy vs Stage 7 Order Dualism** | Uses `/api/farmer/stage7/orders/*` (16 statuses) | `BuyerOrders.tsx` uses Stage 7; `AdminController.listOrders` (`GET /api/admin/orders`) returns **legacy 6-status `OrderService` DTO** | `SecurityConfig.java:76-77` blocks `ADMIN` from `/api/buyer/stage7/**` & `/api/farmer/stage7/**`; `AdminOrders.tsx` is a 14-line stub | **FRAGMENTED** |
| **Pickup Scheduling, Collection Centre & Delivery** | Preparation, `PUT /pickup`, `POST /milestones`, `delivery-proof` upload | `BuyerLogistics.tsx` & `BuyerOrderDetail.tsx` exist, **but miss `confirm-delivery` action, `delivery-proof` download, prep/shipment display, and Stage 7 issue resolution UI** | **Zero `CollectionCentre` entity/table/API** (only free-text `Shipment.collectionCentre`); multi-item `buyerConfirmDeliveryReceipt` throws `IllegalStateException` | **PARTIAL / BROKEN EDGE CASES** |
| **Order Cancellation Synchronization** | Cancels via `OrderStateTransitionService` (`releaseSupply` + `ShipmentStatus.CANCELLED`) | `POST /api/buyer/stage7/orders/{orderId}/cancel` delegates to `OrderStateTransitionService` without setting `ShipmentStatus.CANCELLED` or voiding payment/refund state | Admin Stage 7 cancellation/oversight missing | **DESYNCED** |
| **Expiration Lifecycle** | Evaluates expiry lazily on reads/actions | Evaluates expiry lazily on reads/actions | **Zero `@Scheduled` jobs / `@EnableScheduling` in backend**; stale OPEN/PENDING statuses linger in DB | **LAZY ONLY** |
| **FPO Aggregation & Marketplace Bridging** | Supports farmer network/discovery | **Cannot discover FPO aggregated supply on Buyer Marketplace** | `FpoController` supports `createAggregation` and `addContributionInternal`; no withdrawal/completion/order-conversion; `supplyListing == null` NPEs in 3 services | **INCOMPLETE** |
| **Finance, Payments & Settlement Coupling** | `FarmerFinanceController` wired; settlements/disputes/payout accounts | `BuyerFinance.tsx` lacks live payment initiation (`UnconfiguredPaymentGatewayProvider` returns `503`) | `FinanceService.requestSettlement` checks payment exists, **does not check `order.status == COMPLETED/DELIVERED`**, open disputes/issues, hold days, or payout verification | **DECOUPLED / RISK** |

---

## 4. Detailed Entity, Frontend & Controller Findings

### 4.1 Frontend Surface Inventory (Verified Files)
- **Farmer Portal (`frontend/src/lib/farmerStage*Api.ts`, `farmerPortalApi.ts`):** Audited in Milestones 9–10; Stages 3–10 implemented and hardened in Milestone 10.
- **Buyer Portal (`frontend/src/app/buyer/`, 44 `.tsx` files across routes):**
  - Core clients: `buyerPortalApi.ts`, `buyerStage4Api.ts`, `buyerFinanceApi.ts`, `buyerStage9Api.ts`, `buyerNavigation.ts`.
  - Live routes: `dashboard`, `marketplace` (plus `saved`, `suppliers`, `verified`, `[id]`), `requirements` (`create`, `[id]`), `offers` (`create`, `[id]`), `orders` (`[id]`), `logistics`, `finance`, `supplier-network`, `messages`, `support`, `verification`, `profile`, `addresses`, `settings`, `security`.
  - Specific Buyer defects observed:
    - `BuyerDashboard.tsx` (lines 474–482) disables `"Review Offer"` instead of routing to `/buyer/offers/${offerId}`; lines 403 & 785 construct broken query-parameter links (`?id=`, `?orderId=`) rather than dynamic route paths (`/buyer/requirements/${id}`, `/buyer/orders/${orderId}`).
    - `BuyerOrderDetail.tsx` omits preparation/shipment/issue timelines and provides no UI for `POST /api/buyer/stage7/orders/{orderId}/confirm-delivery` or `GET /api/buyer/stage7/orders/{orderId}/delivery-proof`.
    - `BuyerLogistics.tsx` omits delivery confirmation, delivery proof retrieval, and issue resolution (`PATCH /api/buyer/stage7/issues/{issueId}`).
    - `BuyerFinance.tsx` cannot complete checkout because backend uses `UnconfiguredPaymentGatewayProvider` (`503`).
    - `buyerNavigation.ts` marks 9 items with `implemented: false` (e.g., `/connections` disconnected).
- **Admin Portal (`frontend/src/app/admin/`, 14 `.tsx` files):**
  - `AdminDashboard.tsx`: Wired to `GET /api/admin/overview` (`AdminController.java:40`).
  - **5 Empty Stub Pages (14 lines each, zero API integration):** `AdminUsers.tsx`, `AdminListings.tsx`, `AdminOrders.tsx`, `AdminImpact.tsx`, `AdminProfile.tsx`.

### 4.2 Confirmed Security, Concurrency & Business-Logic Defects

1. **[M11-P0-01] Unverified Supply Can Enter & Be Offered in Marketplace:**
   - `FarmerSupplyController` (`POST /api/farmer/supply`) / `SupplyService.createSupply` creates supplies straight into `SupplyStatus.AVAILABLE` with `verificationStatus = NOT_SUBMITTED`.
   - `SupplyRepository.searchMarketplace` (`SupplyRepository.java:48-103`), `findMarketplaceListingById` (`199-221`), `findMarketplaceListingsByProductId` (`223-246`), `SupplyService.isMarketplaceAvailable` (`199-212`), and `OfferManagementService.ensureOfferableSupply` (`516-531`) check `SupplyStatus` (`AVAILABLE`/`PARTIALLY_ALLOCATED`), **ignoring `verificationStatus == EVIDENCE_ACCEPTED`**.
   - `SupplyStage5Service.updateSupply` (`271-274`) downgrades `verificationStatus` to `UNDER_REVIEW` on spec changes while leaving `status = AVAILABLE`.
   - `SupplyStage5Service.applyAdminVerificationDecision` (`646-699`) promotes `PENDING_VERIFICATION -> AVAILABLE` even if `inspectionStatus == FAILED` in the same payload, ignores `EVIDENCE_REJECTED` for `PAUSED`/`PARTIALLY_ALLOCATED`, and does not verify evidence exists before accepting.
   - `AdminService.moderateSupplyListing` (`AdminService.java:255-278`) directly alters `status` without updating `verificationStatus`, `verifiedAt`, or `SupplyStatusHistory`.

2. **[M11-P0-02] Concurrent Offer Acceptance & Order Duplication Exposure:**
   - `BuyerOffer` has `@Version` (`BuyerOffer.java:95-97`), **but `BuyerOfferRepository.findByIdAndFarmerId` / `findByIdAndBuyerId` (`BuyerOfferRepository.java`) do not use `@Lock(LockModeType.PESSIMISTIC_WRITE)`**.
   - `Order.sourceOfferId` (`Order.java:71-72`) has **no `UNIQUE` constraint or FK**, and `Order` has no `@Version`.
   - Under concurrent `POST /offers/{offerId}/accept` requests before transaction commit, two transactions can read `createdOrderId == null`, reserve stock twice if sufficient quantity exists, and persist duplicate orders for one offer.

3. **[M11-P0-03] Unbounded Settlement Requests Without Order Delivery or Hold Checks:**
   - `FinanceService.requestSettlement` (`434-505`) only verifies a `SUCCESSFUL`/`PARTIALLY_REFUNDED` payment exists. It **does not enforce** `order.status` in `{DELIVERED, COMPLETED}`, open `FinancialDispute` / `OrderIssue` / `Refund` blockers, `settlementHoldDays`, or `PayoutVerificationStatus.VERIFIED`.

4. **[M11-P1-01] `BuyerRequirement` Status Never Updates on Offer Conversion:**
   - `OrderCreationService.createConfirmedOrderFromOffer` (`OrderCreationService.java:71-210`) transitions the offer to `CONVERTED_TO_ORDER` and creates the `CONFIRMED` order, **but never increments/calculates fulfilled quantity or transitions `BuyerRequirement.status` (`OPEN -> PARTIALLY_FULFILLED / FULFILLED`)**. `BuyerRequirement` also lacks `@Version` / `@Lock`.

5. **[M11-P1-02] Competing Order APIs & Admin Stage 7 RBAC Block:**
   - Legacy `OrderController` (`/api/orders`, 6 statuses via `OrderService`) coexists alongside Stage 7 (`/api/farmer|buyer/stage7/orders`, 16 statuses via `OrderStateTransitionService`).
   - `AdminController` (`GET /api/admin/orders`, `AdminController.java:68`) reads legacy `OrderService` rather than Stage 7 orders/issues.
   - `SecurityConfig.java:75-77` restricts `/api/farmer/**` strictly to `ROLE_FARMER` and `/api/buyer/**` strictly to `ROLE_BUYER`, blocking `ROLE_ADMIN` even where services annotate `@PreAuthorize` with `admin:orders:manage`.

6. **[M11-P1-03] Multi-Item Delivery Crash & FPO (`supplyListing == null`) NPE Risk:**
   - `FarmerOrderFulfilmentService.buyerConfirmDeliveryReceipt` (`513-516`) throws `IllegalStateException` whenever `order.getItems().size() != 1`.
   - `OrderStateTransitionService.java:147`, `FarmerOrderFulfilmentService.java:935`, and `FinanceService.resolveOrderFarmer:1003-1008` dereference `item.getSupplyListing().getFarmer()` without null guards (latent `NullPointerException` for FPO/aggregated order items where `supplyListing` is null).

7. **[M11-P1-04] Buyer Cancellation Logistics/Finance Desync:**
   - `FarmerOrderFulfilmentService.buyerCancelOrder` releases reserved supply stock via `OrderStateTransitionService`, **but omits `ShipmentStatus.CANCELLED` and leaves linked payments/refund eligibility untouched**.

8. **[M11-P1-05] Missing Admin Verification Read/Evidence Endpoints & Dead Buyer Endpoints:**
   - `AdminController` lacks `GET /api/admin/supply`, `GET /api/admin/supply/{id}`, evidence image access (blocked by `@supplyGuard.isOwner` in `SupplyStage5Service.loadSupplyImageFile:609`), `GET /api/admin/buyers`, buyer document download, Stage 7 order/issue management, and `GET /api/admin/finance/*` list endpoints.
   - `ADMIN_SUPPLY_READ` authority (`"admin:supply:read"`) is currently unused.
   - `BuyerStage7Controller` exposes `/confirm-delivery`, `/delivery-proof`, and `/issues/{issueId}` endpoints that `BuyerOrderDetail.tsx` and `BuyerLogistics.tsx` do not call.

9. **[M11-P2-01] Missing Collection Centre First-Class Model & Shipment Tracking Reference Initialization:**
   - No `CollectionCentre` entity, table, or CRUD API exists (`Shipment.collectionCentre` is free-text `String`).
   - `OrderCreationService` creates `Shipment(PLANNED)` with `trackingReference = null` unless pickup is scheduled later (`"TRK-" + orderNumber`). `Shipment` lacks `@Version`.

10. **[M11-P2-02] Purely Lazy Expiration & Public Requirement Filtering Gap:**
    - Zero `@Scheduled` tasks or `@EnableScheduling` configuration exist.
    - `RequirementService.listPublicOpenRequirements()` (`241`) calls `findByStatus(RequirementStatus.OPEN)` without filtering expired `expiresAt`/`requiredBy` timestamps.
    - `Match` lacks `@Version`, `@Lock`, and DB unique constraints on `(requirement_id, supply_listing_id)` and `(requirement_id, aggregation_id)`.

---

## 5. Summary Assessment for Milestone 11 Planning

Milestone 11 should **NOT** rewrite Stage 5, Stage 6, Stage 7, or Milestone 10 APIs. Instead, it should:
1. Seal verification, locking, concurrency, and expiration integrity (`Phase 11A`).
2. Complete Stage 7 order-logistics synchronization, requirement fulfillment updates, multi-item receipt, cancellation cleanup, and FPO null-safety (`Phase 11B`).
3. Introduce additive `CollectionCentre` support, expose missing Admin read/moderation/oversight endpoints, and wire the incomplete Buyer/Admin frontend screens (`Phase 11C`).
4. Gate `FinanceService` settlements/refunds cleanly on authoritative Stage 7 delivery/dispute states and validate the entire Farmer -> Buyer -> Admin flow with concurrency & E2E backend/frontend test suites (`Phase 11D`).
