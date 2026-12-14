# Kisan Nexus — MVP Scope and Architecture

**Audit Basis:** Direct inspection of the current Spring Boot 4 / Java 25 backend, Next.js 16 / React 19 frontend, PostgreSQL SQL migrations (`001`–`020`), and integration/unit test suites.  
**Audit Date:** 2026-12-14  
**Scope:** Focused Farmer–Buyer Examination MVP (11-step agricultural trading workflow + minimal authorized Admin supply verification).

---

## 1. Objective & Core 11-Step Demonstration Workflow

The immediate MVP demonstrates one complete, tamper-resistant, end-to-end agricultural trade between a Farmer, an authorized Admin verifier, and a Buyer against PostgreSQL:

```
[1. Farmer creates supply] -> [2. Farmer attaches evidence & submits] -> [3. Admin verifies & approves]
         |
         v
[4. Buyer discovers verified supply] -> [5. Buyer submits formal offer]
         |
         v
[6. Farmer accepts / rejects / counteroffers] <-> [7. Buyer responds to counteroffer]
         |
         v (mutual acceptance under pessimistic lock)
[8. CONFIRMED Order created + Atomic inventory reserved + Shipment/Prep initialized]
         |
         v
[9. Farmer prepares, schedules pickup, records transit & delivery + proof upload]
         |
         v
[10. Buyer inspects delivery proof & confirms receipt -> Order COMPLETED]
         |
         v
[11. Both Farmer & Buyer portals display consistent synchronized status, quantities, and timeline]
```

---

## 2. Preserved Foundations (Do Not Redesign)

1. **Authentication & Session Security (Milestones 1–7 & 10A.5):**
   - `AuthController`, `RegistrationController`, `OtpController`, `AccountRecoveryController`, `SecurityConfig`, `JwtService`, `RefreshTokenService`, `CookieCsrfOriginFilter`.
   - Frontend in-memory `tokenStore`, HttpOnly refresh cookie rotation via `/api/auth/refresh`, `AuthContext.tsx`, `apiClient.ts` single-flight refresh & safe retry rules, and Next.js proxy `frontend/src/app/api/[...path]/route.ts` (`proxyHandler.ts`).
2. **Hardened Farmer Portal Foundations (Milestones 10A–10D):**
   - `SupplyStage5Controller` / `SupplyStage5Service` (nonce-bound `CaptureSession`, per-item evidence metadata, Farmer cannot self-transition `DRAFT -> AVAILABLE`).
   - `UnitConverter.java` & `frontend/src/lib/quantityUnits.ts` (8 units across 5 dimensions: `KG/QUINTAL/TON`, `PIECE/DOZEN`, `LITRE`, `BAG`, `BOX`).
   - `PrivateStorageService.java` (magic-byte + MIME + size + SHA-256 validation on local private storage `./uploads/private`, served via authorized endpoints).
   - `FarmerStage7Controller` / `OfferManagementService` / `OrderCreationService` / `FarmerOrderFulfilmentService` / `OrderStateTransitionService`.
   - `ErrorResponse` and `GlobalExceptionHandler` + `apiError.ts`.

---

## 3. Current-State Audit Findings by Severity

### P0 — Blocks or Compromises the Core Transaction

| ID | Area | Verified Code Evidence | Impact on Core Workflow |
|---|---|---|---|
| **MVP-P0-01** | **Legacy Unverified Supply Creation Bypass** | `FarmerSupplyController` (`POST /api/farmer/supply`) calls `SupplyService.createSupply` (`SupplyService.java:112`), which sets `status = SupplyStatus.AVAILABLE` with `verificationStatus = NOT_SUBMITTED`. | Allows bypassing Stage 5 evidence submission and Admin verification completely. |
| **MVP-P0-02** | **Missing Verification Gate on Marketplace & Recommendations** | `SupplyRepository.searchMarketplace` (`48-103`), `findMarketplaceListingById` (`199-221`), `findMarketplaceListingsByProductId` (`223-246`), `findMarketplaceCategories` (`248-265`), `findMarketplaceSuppliers` (`273-327`), `SupplyService.isMarketplaceAvailable` (`199-212`), `BuyerDashboardService.getBuyerDashboardOverview` (`231-242`), and `SupplyMatchingService.isSupplyEligibleForMatching` (`309-313`) do **not** require `verificationStatus == EVIDENCE_ACCEPTED`. | Unverified, rejected, or under-review listings appear in Buyer Marketplace, Buyer Dashboard recommendations, and matching! |
| **MVP-P0-03** | **Missing Verification Gate on Offers & Reservations** | `OfferManagementService.ensureOfferableSupply` (`516-531`) and `SupplyReservationService.reserveSupply` (`34-44`) only check `SupplyStatus` (`AVAILABLE`/`PARTIALLY_ALLOCATED`), ignoring `verificationStatus == EVIDENCE_ACCEPTED` and `inspectionStatus != FAILED`. | Buyers can submit offers on—and orders can reserve—unverified or re-reviewing supply. |
| **MVP-P0-04** | **Unsafe Listing Updates & Admin Verification Transitions** | 1) `SupplyStage5Service.updateSupply` (`271-274`) downgrades `verificationStatus` to `UNDER_REVIEW` on material edits while keeping `status = AVAILABLE`! 2) `applyAdminVerificationDecision` (`648-699`) promotes `PENDING_VERIFICATION -> AVAILABLE` even if `inspectionStatus == FAILED`, ignores `EVIDENCE_REJECTED` when `status` is `PAUSED`/`PARTIALLY_ALLOCATED`, and does not check whether evidence or active reservations exist. 3) `AdminService.moderateSupplyListing` (`257-278`) mutates `status` directly without `verificationStatus` or `SupplyStatusHistory`. | Edited or failed-inspection listings stay live in marketplace; Admin rejection leaves `PAUSED` listings reusable. |
| **MVP-P0-05** | **Concurrent Offer Acceptance & Duplicate Order Risk** | `BuyerOfferRepository.findByIdAndFarmerId` and `findByIdAndBuyerId` (`BuyerOfferRepository.java:44-46`) lack `@Lock(LockModeType.PESSIMISTIC_WRITE)`. `Order.sourceOfferId` (`Order.java:71-72`) has **no JPA `unique = true` constraint** (the partial unique index `ux_orders_source_offer` exists only in SQL migration `013`, not in Hibernate `ddl-auto=update`). `Order` also lacks `@Version`. | Concurrent `POST .../offers/{id}/accept` calls can create duplicate orders or throw unhandled race errors instead of clean `409`/idempotency. |
| **MVP-P0-06** | **Minimal Authorized Supply Verification UI & Admin Read Endpoints Missing** | `AdminListings.tsx` is a 14-line placeholder stub. `AdminController` has `PATCH /api/admin/supply/{listingId}/verify` (`85-94`), **but zero Admin endpoints to list supplies, inspect listing details, or download private supply evidence images** (`SupplyStage5Service.loadSupplyImageFile` enforces `@supplyGuard.isOwner` for Farmers only). `PermissionConstants.ADMIN_SUPPLY_READ` is unused. | Step 2 of the MVP ("Listing passes authorized verification") **cannot be demonstrated in the browser** without manual curl/DB edits! |
| **MVP-P0-07** | **Buyer Delivery Confirmation & Delivery Proof Download Missing in UI** | `BuyerStage7Controller` exposes `POST /api/buyer/stage7/orders/{orderId}/confirm-delivery` (`126-133`) and `GET /api/buyer/stage7/orders/{orderId}/delivery-proof` (`167-182`), **but neither `BuyerOrderDetail.tsx` nor `BuyerLogistics.tsx` nor `buyerPortalApi.ts` calls them**. | Step 10 of the MVP ("Buyer confirms delivery") **cannot be completed in the Buyer UI**! |
| **MVP-P0-08** | **Unit-Conversion Rounding & Cross-Unit Price/Qty Bugs** | 1) `UnitConverter.convert(0.4, KG, TON)` rounds to `0.000` at scale 3, so `SupplyReservationService.reserveQuantityIfAvailable` could reserve `0.000` TON while creating an order for `0.4 KG`! 2) `OfferManagementService.toDto` (`608`) returns `supplyListing.getUnreservedQuantity()` in **supply unit** while `BuyerOfferDetail.tsx:155` sets `max={offer.supplyRemainingQuantity}` against `proposedQuantity` in **offer unit**. 3) `BuyerOffer` / `CreateBuyerOffer.tsx` locks unit to `supply.unit` (safe) or allows compatible units without converting `max` in UI. | Cross-unit offers (`KG` on `QUINTAL`/`TON`) can fail validation or mis-reserve tiny fractions. |
| **MVP-P0-09** | **Broken Buyer Dashboard Navigation Links & Disabled Review Offer Button** | `BuyerDashboard.tsx:474-482` renders `"Review Offer"` as `disabled`; `:403` links to `/buyer/requirements?id=${r.id}` (page ignores `?id=`); `:785` links to `/buyer/orders?orderId=${d.orderId}` (`BuyerOrders.tsx` ignores `?orderId=`); `:757` links to `/buyer/orders` instead of `/buyer/orders/${o.orderId}`. | Examiners clicking offers or orders from Buyer Dashboard hit dead ends or disabled buttons. |

### P1 — Required for a Professional, Reliable Demonstration

| ID | Area | Verified Code Evidence | Impact on MVP Demo |
|---|---|---|---|
| **MVP-P1-01** | **Farmer Offer Turn-Taking Bug (`OfferDetailModule.tsx`)** | `OfferDetailModule.tsx:82` computes `canFarmerAcceptOrCounter` using `offer?.status === "PENDING"` without checking `offer?.farmerAcceptedAt == null`. When the **Farmer** initiates an offer (`initiatedBy = FARMER`, `status = PENDING`, `farmerAcceptedAt != null`), the UI shows Accept/Counter buttons that fail on backend with `"Waiting for buyer acceptance"`. | Confusing error if Farmer opens a sent offer before Buyer responds. |
| **MVP-P1-02** | **Delivery Proof Filename & Content-Disposition Proxy Stripping** | 1) `FarmerOrderFulfilmentService.loadDeliveryProof` (`683`) & `loadIssueEvidence` (`705`) hardcode `.bin` for all non-PDFs (including JPEG/PNG images!). 2) `proxyHandler.ts:30-36` omits `content-disposition` from `FORWARDED_RESPONSE_HEADERS`, so `fileDownload.ts` always falls back to generic filenames without extensions. | Downloaded delivery proofs save as `.bin` or extensionless files on Windows during demo. |
| **MVP-P1-03** | **Null `trackingReference` & Missing Shipment/Prep/Issues in Buyer Order Detail** | `Shipment.trackingReference` is never populated anywhere in Java (`setTrackingReference` has 0 callers). `OrderDetailModule.tsx:264` displays `Delivery Tracking ()`. `BuyerOrderDetail.tsx` omits `order.preparation`, `order.shipment`, `order.issues`, and `confirm-delivery` / `delivery-proof`. | Buyer & Farmer order views look inconsistent and incomplete (violates Step 11). |
| **MVP-P1-04** | **Buyer Cancellation Logistics Sync** | `FarmerOrderFulfilmentService.buyerCancelOrder` (`124-149`) transitions `Order` to `CANCELLED` (when `PENDING`) or `CANCELLATION_REQUESTED` without updating `ShipmentStatus.CANCELLED` / `PickupStatus.CANCELLED` (unlike `transitionOrderStatus` at `:560-566`). | Cancelled orders show stale `PLANNED` shipment status. |
| **MVP-P1-05** | **Multi-Item Delivery Confirmation Guard & FPO Null Safety** | `FarmerOrderFulfilmentService.buyerConfirmDeliveryReceipt` (`513`) rejects `order.getItems().size() != 1`. Also `OrderStateTransitionService:147` & `FarmerOrderFulfilmentService:935` dereference `item.getSupplyListing().getFarmer()` without null guard. | Multi-item or non-listing order items throw `500` / `IllegalStateException`. |
| **MVP-P1-06** | **Requirement Fulfillment Sync & Expired Requirement Filtering** | `OrderCreationService.createConfirmedOrderFromOffer` never updates `BuyerRequirement` (`OPEN -> PARTIALLY_FULFILLED / FULFILLED`). `RequirementService.listPublicOpenRequirements()` (`241`) returns expired `OPEN` requirements. `BuyerDashboardService.buildMarketIntelligence` (`323`) reads all `OPEN` requirements without expiry check. | Requirements stay `OPEN` forever after order conversion; expired requirements pollute Farmer views. |
| **MVP-P1-07** | **Farmer & Buyer Navigation Bloat & Stub/Non-MVP Exposure** | `farmerNavigation.ts` exposes 40+ links across 9 groups including Finance (7 pages), Intelligence (8 pages), and `Collection Centres` (`PlannedModuleView` placeholder!). `buyerNavigation.ts` exposes 11 disabled `implemented: false` items plus Finance (unconfigured gateway `503`), Supplier Network, and Support. `AdminLayout.tsx` exposes 5 empty 14-line stubs (`AdminUsers`, `AdminListings`, `AdminOrders`, `AdminImpact`, `AdminProfile`). | Examiners clicking sidebar links see "Planned Module", `503 Payment Gateway Not Configured`, or 14-line empty stubs. |
| **MVP-P1-08** | **Lazy Expiry Only & Stale Marketplace/Offer Filtering** | No `@Scheduled` expiry sweep exists (`@EnableScheduling` is absent); `BuyerOffer` / `SupplyListing` / `BuyerRequirement` stay `OPEN`/`PENDING`/`AVAILABLE` in DB after expiry until lazily touched. | Admin/Farmer dashboards can show inflated active/pending counts for expired rows. |
| **MVP-P1-09** | **PostgreSQL Schema vs Hibernate `ddl-auto=update` Parity & Seed Data** | Flyway is not enabled (`pom.xml`); DB uses `ddl-auto=update` + manual SQL files (`001`–`020`). Partial unique index `ux_orders_source_offer` (`013_bids_...sql:37`) is absent from JPA `Order.java`. Only `001_reference_products.sql` exists as seed; no deterministic demo Farmer/Buyer/Admin seed script or verification against live PostgreSQL has been executed yet. | Fresh PostgreSQL boot lacks `ux_orders_source_offer` and demo accounts. |
| **MVP-P1-10** | **Production/Demo Test Coverage Gaps** | Existing backend tests run only against H2 (`MODE=PostgreSQL`), not real PostgreSQL; no concurrency test for double-accept offer; no full Farmer -> Admin -> Buyer end-to-end integration test; no real-browser Playwright/Cypress E2E test executed. | Regressions in real PostgreSQL locks or browser cookies/downloads go undetected. |

### P2 — Postponed Beyond the Examination MVP

| ID | Area | Reason to Defer |
|---|---|---|
| **MVP-P2-01** | Real Payment Gateway, Invoices, Settlements, Payouts, Financial Disputes | Explicitly excluded from MVP (`UnconfiguredPaymentGatewayProvider` returns `503`). |
| **MVP-P2-02** | SMS & Push Notification Providers (`Brevo` email OTP only in prod; `DemoOtpService` in dev) | Explicitly excluded; In-App `Notification` records already work in PostgreSQL. |
| **MVP-P2-03** | Full Analytics, Forecasting, Demand Reports & AI Service (`ai_service/`) | Explicitly excluded; `FarmerIntelligence` and Buyer Analytics can be hidden. |
| **MVP-P2-04** | Full FPO Aggregation, Hybrid Network & FPO Portal (`/fpo/*`) | Explicitly excluded; keep `Fpo` code intact in backend, hide `/fpo` from MVP demo scope. |
| **MVP-P2-05** | First-Class `CollectionCentre` Entity & GPS/Mandi External Integrations | Explicitly excluded (`Shipment.collectionCentre` free-text suffices for pickup window). |
| **MVP-P2-06** | Cloud Object Storage (S3/R2) Migration (Milestone 16) | Explicitly excluded; local `PrivateStorageService` (`./uploads/private`) works for local/single-instance demo. |
| **MVP-P2-07** | Buyer Staff Permissions & Full Admin User/Impact CMS | Explicitly excluded; Admin needs only Supply Verification (+ optional Buyer/User overview) for MVP. |

---

## 4. Target MVP Architecture & Portal Boundaries

### 4.1 Preserved Layered Architecture
- **Browser (Next.js 16 App Router, React 19)** -> **Next.js Same-Origin Proxy (`/api/[...path]` -> `proxyHandler.ts`)** -> **Spring Boot 4 REST API (`/api/**`)** -> **PostgreSQL**.
- Authentication stays untouched: `POST /api/auth/login`, `POST /api/auth/role/select` (if multi-role), HttpOnly `KISAN_REFRESH_TOKEN` cookie + `X-Requested-With` CSRF header, in-memory JWT Bearer token.

### 4.2 Authoritative MVP Portal Surfaces

1. **Farmer Portal (`/farmer/*`) — MVP Visible Navigation (4 Focused Groups):**
   - **Overview:** `/farmer/dashboard`
   - **My Farm & Profile:** `/farmer/profile`, `/farmer/farms`, `/farmer/crops`, `/farmer/documents` (only if needed for KYC; optional in simplified nav)
   - **Supply Management:** `/farmer/supply`, `/farmer/supply/add`, `/farmer/harvest`, `/farmer/supply/verification`
   - **Orders & Offers:** `/farmer/bids`, `/farmer/bids/sent`, `/farmer/negotiations`, `/farmer/orders`, `/farmer/orders/history`, `/farmer/logistics/preparation`, `/farmer/logistics/pickups`, `/farmer/logistics`, `/farmer/logistics/issues`, `/farmer/requirements` (optional if requirement-to-offer included)
   - **Account:** `/farmer/notifications`, `/farmer/messages` (optional), `/farmer/settings`, `/farmer/security`, Logout

2. **Buyer Portal (`/buyer/*`) — MVP Visible Navigation (4 Focused Groups):**
   - **Overview:** `/buyer/dashboard`
   - **Marketplace:** `/buyer/marketplace`, `/buyer/marketplace/verified`, `/buyer/marketplace/saved`, `/buyer/marketplace/suppliers`
   - **Procurement & Offers:** `/buyer/requirements`, `/buyer/requirements/create` (for requirement sync), `/buyer/offers`
   - **Orders & Delivery:** `/buyer/orders`, `/buyer/logistics`
   - **Account:** `/buyer/profile`, `/buyer/addresses`, `/buyer/settings`, `/buyer/security`, Logout

3. **Admin Portal (`/admin/*`) — Minimal Authorized Verification Surface:**
   - `/admin/dashboard` (existing live overview)
   - `/admin/listings` (**upgraded from 14-line stub** to real Supply Verification Queue: view pending/flagged/all listings, inspect private evidence images via Admin endpoint, Approve `EVIDENCE_ACCEPTED` + `PASSED` or Reject `EVIDENCE_REJECTED` + remarks).
   - Hide or label non-MVP Admin tabs (`/admin/users`, `/admin/orders`, `/admin/impact`, `/admin/profile`) or keep minimal read-only `/admin/orders` Stage 7 summary if trivial; hide stubs from nav.

4. **Hidden / Excluded Routes During Demo:**
   - All `implemented: false` Buyer sidebar links (11 items).
   - Farmer `Collection Centres` (`PlannedModuleView`), `Farm Intelligence` (8 pages), `Finance` (7 pages: earnings/payments/settlements/transactions/invoices/refunds/payout-settings), `Complaints`, `Help Center/Support`.
   - Buyer `Finance` (unconfigured gateway), `Reports & Analytics`, `Staff Permissions`, `Supplier Connections`.
   - FPO Portal routes (`/fpo/*`) — preserved in codebase, not part of Farmer–Buyer–Admin demo walkthrough.
