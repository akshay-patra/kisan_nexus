# MILESTONE 11 — API CONTRACTS
## Kisan Nexus | Existing & Proposed Marketplace, Offer, Order, Logistics, Admin & Finance Contracts

> **Compatibility Policy:** Preserve all existing Stage 4–10 endpoints, Milestones 1–7 authentication flows, and Milestone 10 hardening. New contracts are strictly additive under `/api/admin/**`, `/api/farmer/**`, `/api/buyer/**`, `/api/fpo/**`, or `/api/reference/**` without exposing private cross-portal endpoints or duplicating negotiation logic.

---

## 1. Supply Verification & Marketplace Discovery Contracts

### 1.1 Existing Endpoints Requiring Behavioural Hardening (Same Signatures)

| HTTP | Endpoint | Controller / Method | Role & Ownership | Required Milestone 11 Hardening |
|---|---|---|---|---|
| `POST` | `/api/farmer/supply` | `FarmerSupplyController` (`SupplyService.createSupply`) | `ROLE_FARMER` | **Stop creating `AVAILABLE` + `NOT_SUBMITTED` directly.** Align initial status to `DRAFT` / require Stage 5 verification, or restrict legacy direct publication. |
| `PUT` | `/api/farmer/supply-portal/{listingId}` | `SupplyStage5Controller.updateSupply` | `ROLE_FARMER` (Owner) | When material specs change and `verificationStatus` resets to `UNDER_REVIEW`, also demote `status` from `AVAILABLE`/`PAUSED` -> `PENDING_VERIFICATION`. |
| `PATCH` | `/api/admin/supply/{listingId}/verify` | `AdminController.verifySupplyEvidence` | `ROLE_ADMIN` | Reject `AVAILABLE` transition when `inspectionStatus == FAILED` or zero uploaded evidence exists; suspend `PAUSED`/`PARTIALLY_ALLOCATED` on `EVIDENCE_REJECTED`. |
| `PATCH` | `/api/admin/supply/{listingId}/moderate` | `AdminController.moderateSupply` | `ROLE_ADMIN` | Update `SupplyStatusHistory`, disallow unverified promotion to `AVAILABLE`, and sync `verificationStatus`. |
| `GET` | `/api/buyer/marketplace/supplies` | `BuyerMarketplaceController` (`SupplyRepository.searchMarketplace`) | `ROLE_BUYER` | Enforce `verificationStatus = EVIDENCE_ACCEPTED` and active expiry filtering alongside `SupplyStatus`. |
| `GET` | `/api/buyer/marketplace/supplies/{listingId}` | `BuyerMarketplaceController` (`findMarketplaceListingById`) | `ROLE_BUYER` | Same verification & active expiry gate (`404`/`409` if unverified or expired). |
| `GET` | `/api/marketplace/supply` | `MarketplaceController` | `FARMER, BUYER, FPO, ADMIN` | Gate public/marketplace listing queries on `verificationStatus = EVIDENCE_ACCEPTED`. |
| `GET` | `/api/marketplace/requirements` | `MarketplaceController` (`RequirementService.listPublicOpenRequirements`) | `FARMER, BUYER, FPO, ADMIN` | Filter out expired requirements (`expiresAt` / `requiredBy` in past). |

### 1.2 `[PROPOSED M11]` Missing Admin Supply & Buyer Read/Evidence Endpoints

| HTTP | Endpoint | Controller | Auth / Role | Request / Response Contract |
|---|---|---|---|---|
| `GET` | `/api/admin/supply` | `AdminController` | `ROLE_ADMIN` (`admin:supply:read`) | Paginated/filtered list of supply listings (`status`, `verificationStatus`, `farmerId`, `q`) -> `List`/`Page<SupplyDetailDto>` (or Admin summary DTO). |
| `GET` | `/api/admin/supply/{listingId}` | `AdminController` | `ROLE_ADMIN` (`admin:supply:read`) | Full Stage 5 `SupplyDetailDto` including image metadata IDs and verification history. |
| `GET` | `/api/admin/supply/{listingId}/images/{imageId}` | `AdminController` | `ROLE_ADMIN` (`admin:supply:read`) | Streams private verification image/PDF bytes (`Content-Disposition: inline`, `Cache-Control: no-store`) without opening owner-only `/api/farmer/**` route. |
| `GET` | `/api/admin/buyers` | `AdminController` | `ROLE_ADMIN` | Lists buyer accounts + verification statuses (`PENDING`, `VERIFIED`, `REJECTED`) for `AdminUsers.tsx`. |
| `GET` | `/api/admin/buyers/documents/{docId}/file` | `AdminController` | `ROLE_ADMIN` | Streams buyer KYC/verification document bytes cleanly to reviewers. |

---

## 2. Offers, Concurrency & Order Creation Contracts

### 2.1 Existing Stage 7 Offer Endpoints (`OfferManagementService`)

- **Farmer Endpoints (`FarmerStage7Controller` — `/api/farmer/stage7`):**
  - `GET /offers`, `GET /offers/{offerId}`
  - `POST /offers` (`FarmerCreateOfferRequest`)
  - `POST /offers/{offerId}/counter` (`CounterOfferRequest`)
  - `POST /offers/{offerId}/accept` (`OfferDecisionRequest`, optional)
  - `POST /offers/{offerId}/reject` (`OfferDecisionRequest`, optional)
  - `POST /offers/{offerId}/withdraw` (`OfferDecisionRequest`, optional)
- **Buyer Endpoints (`BuyerStage7Controller` — `/api/buyer/stage7`):**
  - `GET /offers`, `GET /offers/{offerId}`
  - `POST /offers` (`BuyerCreateOfferRequest`)
  - `POST /offers/{offerId}/counter` (`CounterOfferRequest`)
  - `POST /offers/{offerId}/accept` (`OfferDecisionRequest`, optional)
  - `POST /offers/{offerId}/reject` (`OfferDecisionRequest`, optional)
  - `POST /offers/{offerId}/withdraw` (`OfferDecisionRequest`, optional)

**Milestone 11 Contract Behaviour Guarantees:**
- All mutating endpoints acquire `PESSIMISTIC_WRITE` on `BuyerOffer` first, then lock `SupplyListing` during acceptance (`OrderCreationService.createConfirmedOrderFromOffer`).
- Duplicate active offer guard: submitting a new offer when the buyer already has a non-terminal active offer on the same supply/requirement returns `409 Conflict`.
- Concurrent `/accept` after order conversion or expiry returns `409 Conflict` (never silently creates a second order or `500` unhandled `DataIntegrityViolationException` — map constraint collision safely via `GlobalExceptionHandler`).
- Acceptance involving a `BuyerRequirement` updates `BuyerRequirement.status` (`OPEN -> PARTIALLY_FULFILLED / FULFILLED`).

---

## 3. Orders, Fulfillment, Collection Centres & Delivery Receipts

### 3.1 Existing Stage 7 Order & Logistics Endpoints

- **Farmer (`FarmerStage7Controller` — `/api/farmer/stage7` & `FarmerStage9Controller` — `/api/farmer/stage9`):**
  - `GET /orders`, `GET /orders/{orderId}`
  - `PUT /orders/{orderId}/preparation`
  - `PUT /orders/{orderId}/pickup` (`schedulePickup`)
  - `POST /orders/{orderId}/pickup/cancel`
  - `POST /orders/{orderId}/milestones` (JSON & `multipart/form-data`)
  - `GET /orders/{orderId}/delivery-proof`
  - `PATCH /orders/{orderId}/status`
  - `GET /issues`, `POST /orders/{orderId}/issues` (JSON & multipart), `PATCH /issues/{issueId}`, `GET /issues/{issueId}/evidence`
  - Stage 9 logistics: `GET /stage9/orders/{orderId}/receipt`, quantity/quality evidence downloads
- **Buyer (`BuyerStage7Controller` — `/api/buyer/stage7` & `BuyerStage9Controller` — `/api/buyer/stage9`):**
  - `GET /orders`, `GET /orders/{orderId}`
  - `POST /orders/{orderId}/cancel` — **Fixed in M11** to mark `Shipment.status = CANCELLED`, `pickupStatus = CANCELLED`, release reserved stock, recompute requirement status, and void/flag payments.
  - `POST /orders/{orderId}/confirm-delivery` (`ConfirmDeliveryReceiptRequest`) — **Fixed in M11** to handle multi-item orders (`1..N` items) and aggregate quantities accurately; wired into `BuyerOrderDetail.tsx` and `BuyerLogistics.tsx`.
  - `GET /orders/{orderId}/delivery-proof` — Wired into Buyer UI via `requestBlob` / `fileDownload`.
  - `PATCH /issues/{issueId}` — Wired into Buyer UI for Buyer confirmation/resolution.
  - `POST /stage9/orders/{orderId}/pickup`, `POST /stage9/orders/{orderId}/pickup/cancel`, `GET /stage9/orders/{orderId}/receipt`, verification & quality inspections.

### 3.2 `[PROPOSED M11]` Admin Stage 7 Order Oversight & Collection Centre Endpoints

| HTTP | Endpoint | Role | Request / Response |
|---|---|---|---|
| `GET` | `/api/admin/orders/stage7` | `ROLE_ADMIN` | Lists Stage 7 `OrderSummaryDto`/`OrderDetailDto` with filters (`status`, `hasOpenIssue`, `farmerId`, `buyerId`). Preserves `/api/admin/orders` compatibility while giving `AdminOrders.tsx` authoritative Stage 7 oversight. |
| `GET` | `/api/admin/orders/stage7/{orderId}` | `ROLE_ADMIN` | Returns full Stage 7 `OrderDetailDto` (preparation, shipment, milestones, issues, receipts). |
| `PATCH` | `/api/admin/orders/stage7/{orderId}/status` | `ROLE_ADMIN` | Executes permitted Stage 7 admin transitions / administrative cancellation cleanly through `OrderStateTransitionService`. |
| `PATCH` | `/api/admin/orders/stage7/issues/{issueId}` | `ROLE_ADMIN` | Resolves/escalates disputed `OrderIssue` records without needing `ROLE_FARMER`/`ROLE_BUYER` paths. |
| `GET` | `/api/collection-centres` | `FARMER, BUYER, FPO, ADMIN` | Returns active reference collection centres (`id`, `code`, `name`, `district`, `state`, `address`, `operatingHours`, `active`). Used by Farmer/Buyer pickup scheduling dropdowns while preserving free-text fallback. |
| `POST` | `/api/admin/collection-centres` | `ROLE_ADMIN` | Creates/registers a `CollectionCentre`. |
| `PATCH` | `/api/admin/collection-centres/{centreId}` | `ROLE_ADMIN` | Updates address, hours, or `active` flag. |

### 3.3 Additive DTO Extensions (Backward-Compatible)
- Pickup/Shipment DTOs (`SchedulePickupRequest`, `ShipmentDto`): add optional `Long collectionCentreId`; keep existing `String collectionCentre` populated automatically from `CollectionCentre.name` when `collectionCentreId` is supplied, preserving backward compatibility for callers sending only `collectionCentre`.
- `OrderCreationService`: initializes non-null `Shipment.trackingReference = "TRK-" + orderNumber` upon order creation.

---

## 4. Finance & Settlement Eligibility Contracts

### 4.1 Hardened Existing Endpoints

| HTTP | Endpoint | Enforced Preconditions in `FinanceService` |
|---|---|---|
| `POST` | `/api/farmer/finance/settlements` | Requires: (1) `Order.status` in `{DELIVERED, COMPLETED}`; (2) settled/successful payment coverage; (3) **zero open `OrderIssue` / `FinancialDispute` / pending `Refund`**; (4) `settlementHoldDays` elapsed if configured (`PlatformFeeConfig`); (5) target `FarmerPayoutAccount.verificationStatus == VERIFIED`. Returns `409 Conflict` with machine code (`ORDER_NOT_DELIVERED`, `ACTIVE_DISPUTE_BLOCK`, `PAYOUT_ACCOUNT_UNVERIFIED`, `HOLD_PERIOD_ACTIVE`) on violation. |
| `GET` | `/api/admin/finance/settlements` `[PROPOSED M11]` | Paginated/filtered list of settlements for Admin review/release (pairs with existing `PATCH /api/admin/finance/settlements/{id}`). |
| `GET` | `/api/admin/finance/refunds` `[PROPOSED M11]` | Lists refund requests for Admin (`PATCH /api/admin/finance/refunds/{id}`). |
| `GET` | `/api/admin/finance/disputes` `[PROPOSED M11]` | Lists financial disputes (`PATCH /api/admin/finance/disputes/{id}`). |
| `GET` | `/api/admin/finance/payout-accounts` `[PROPOSED M11]` | Lists payout accounts awaiting verification (`PATCH /api/admin/finance/payout-accounts/{id}/verify`). |

---

## 5. Error Status Code Matrix (Unified Across Milestone 11)

| HTTP Status | Trigger Scenarios |
|---|---|
| `400 Bad Request` | Invalid unit dimensions, invalid pickup schedule, missing evidence metadata, empty `collectionCentre` + null `collectionCentreId`. |
| `401 Unauthorized` | Missing/expired JWT access token (`apiClient` single-flight refresh). |
| `403 Forbidden` | Cross-farmer/cross-buyer resource access or calling another role's portal endpoint (e.g., Buyer calling `/api/farmer/**`). |
| `404 Not Found` | Non-existent offer, order, supply, requirement, issue, or collection centre. |
| `409 Conflict` | Concurrent offer accept race, `createdOrderId != null`, insufficient available supply stock, expired offer/requirement/match/supply, unverified supply offered, duplicate active offer, invalid order state transition, settlement blocked by undelivered order / active dispute / unverified payout account. |
| `503 Service Unavailable` | Live payment gateway initiation via `UnconfiguredPaymentGatewayProvider` until real provider integration milestone. |
