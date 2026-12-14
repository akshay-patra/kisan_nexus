# Kisan Nexus — MVP API & Route Dependency Matrix

**Audit Basis:** Actual controller mappings in `backend/src/main/java/com/kisannexus/**`, `SecurityConfig.java`, and frontend route/API modules in `frontend/src/**`.

---

## 1. End-to-End 11-Step Workflow API & Route Matrix

| Step | Actor | Frontend Route | Frontend API Call | Backend Endpoint | Security / Ownership Boundary | Current Status | MVP Action |
|---|---|---|---|---|---|---|---|
| **0. Auth** | All | `/login`, `/register` | `authApi.ts` | `POST /api/auth/login`, `/role/select`, `/refresh`, `/logout` | Public login/refresh; `HttpOnly` cookie + `X-Requested-With`; `PRE_AUTH` -> `ROLE_*` | **WORKING** | Preserve untouched |
| **1a. Create Supply** | Farmer | `/farmer/supply/add` | `createSupplyStage5` (`farmerStage5Api.ts`) | `POST /api/farmer/supply-portal` (`SupplyStage5Controller`) | `ROLE_FARMER` + `supply:create` + `DomainIdentityResolver` | **WORKING** (`DRAFT` / `PENDING_VERIFICATION`) | Reuse |
| **1b. Legacy Supply** | Farmer | *(none in UI)* | *(unused by Stage 5 UI)* | `POST /api/farmer/supply` (`FarmerSupplyController`) | `ROLE_FARMER` + `supply:create` | **BYPASS (`AVAILABLE` + `NOT_SUBMITTED`)** | **FIX (MVP-1):** Force `PENDING_VERIFICATION` |
| **1c. Capture Evidence** | Farmer | `/farmer/supply/add`, `/farmer/harvest` | `createCaptureSession`, `submitCaptureEvidence` | `POST /api/farmer/supply-portal/capture-sessions`, `POST /api/farmer/supply-portal/{id}/evidence` | `ROLE_FARMER` + `supply:update:own` + `@supplyGuard.isOwner` + nonce/TTL check | **WORKING** (hardened in 10D) | Reuse |
| **2a. Admin List/Detail** | Admin | `/admin/listings` (**stub**) | **MISSING** | **MISSING** (`GET /api/admin/supply`, `GET /api/admin/supply/{id}`, `GET .../images/{imageId}`) | `ROLE_ADMIN` + `admin:supply:read` | **MISSING** | **CREATE (MVP-2)** |
| **2b. Admin Verify** | Admin | `/admin/listings` (**stub**) | **MISSING** | `PATCH /api/admin/supply/{listingId}/verify` (`AdminController`) | `ROLE_ADMIN` + `admin:supply:moderate` | **BACKEND PARTIAL** (accepts `FAILED` inspection, no evidence check); **NO UI** | **FIX + WIRE UI (MVP-1/2)** |
| **3. Buyer Discovery** | Buyer | `/buyer/marketplace`, `/buyer/marketplace/verified`, `/buyer/marketplace/[id]`, `/buyer/dashboard` | `fetchMarketplaceSupplies`, `fetchMarketplaceSupply`, `fetchBuyerDashboardOverview` | `GET /api/buyer/marketplace/supplies`, `GET .../supplies/{id}`, `GET /api/buyer/dashboard/overview`, `GET /api/marketplace/supply/{id}/image` | `ROLE_BUYER` / `marketplace:browse` | **BROKEN GATE:** Returns unverified (`NOT_SUBMITTED`/`UNDER_REVIEW`) listings! | **FIX (MVP-1):** Require `EVIDENCE_ACCEPTED` |
| **4. Buyer Offer** | Buyer | `/buyer/offers/create?listingId=...` | `submitBuyerOffer` (`buyerPortalApi.ts`) | `POST /api/buyer/stage7/offers` (`BuyerStage7Controller`) | `ROLE_BUYER` + `DomainIdentityResolver` | **PARTIAL:** Allows offers on unverified listings; `ensureOfferableSupply` skips verification check | **FIX (MVP-1):** Require `EVIDENCE_ACCEPTED` |
| **5. Farmer Offer Response** | Farmer | `/farmer/bids`, `/farmer/bids/[id]`, `/farmer/negotiations` | `getFarmerBidsOverview`, `getOfferDetail`, `acceptOffer`, `rejectOffer`, `counterOffer`, `withdrawOffer` | `GET /api/farmer/stage7/offers*`, `POST /api/farmer/stage7/offers/{id}/{accept\|reject\|counter\|withdraw}` | `ROLE_FARMER` + `supply:read:own` + `findByIdAndFarmerId` | **PARTIAL:** Lacks `PESSIMISTIC_WRITE` lock; `OfferDetailModule.tsx` shows Accept on Farmer-initiated `PENDING` offer | **FIX (MVP-1 & MVP-2)** |
| **6. Buyer Counter Response** | Buyer | `/buyer/offers`, `/buyer/offers/[id]` | `fetchBuyerOffersList`, `fetchBuyerOfferDetail`, `acceptBuyerOffer`, `submitBuyerCounterOffer`, `rejectBuyerOffer` | `GET /api/buyer/stage7/offers*`, `POST /api/buyer/stage7/offers/{id}/{accept\|counter\|reject\|withdraw}` | `ROLE_BUYER` + `findByIdAndBuyerId` | **PARTIAL:** `BuyerDashboard` disables `"Review Offer"`; lacks `PESSIMISTIC_WRITE` lock; `supplyRemainingQuantity` unit mismatch | **FIX (MVP-1 & MVP-2)** |
| **7–8. Order & Reserve** | System | *(auto on mutual accept)* | *(from step 5/6)* | `OfferManagementService` -> `OrderCreationService.createConfirmedOrderFromOffer` -> `SupplyReservationService.reserveSupply` | Transactional + `PESSIMISTIC_WRITE` on `SupplyListing` | **PARTIAL:** Missing lock on `BuyerOffer`, missing JPA `unique` on `Order.sourceOfferId`, missing `@Version` on `Order`, requirement status not synced | **FIX (MVP-1 & MVP-2)** |
| **9a. Order Prep** | Farmer | `/farmer/logistics/preparation` | `updateOrderPreparation` | `PUT /api/farmer/stage7/orders/{orderId}/preparation` | `ROLE_FARMER` + `order:status:farmer` + `requireFarmerOrder` | **WORKING** | Reuse |
| **9b. Pickup Schedule** | Farmer / Buyer | `/farmer/logistics/pickups`, `/buyer/logistics` | `scheduleOrderPickup`, `requestBuyerPickup` | `PUT /api/farmer/stage7/orders/{id}/pickup`, `POST /api/buyer/stage9/orders/{id}/pickup` | `order:status:farmer` / `order:create` + participant check | **PARTIAL:** `Shipment.trackingReference` stays `null` | **FIX (MVP-2)** |
| **9c. Delivery & Proof** | Farmer | `/farmer/logistics`, `/farmer/orders/[id]` | `recordDeliveryMilestone`, `transitionFarmerOrderStatus`, `downloadFarmerDeliveryProof` | `POST /api/farmer/stage7/orders/{id}/milestones` (JSON & multipart), `PATCH .../status`, `GET .../delivery-proof` | `ROLE_FARMER` + `order:status:farmer` + `PrivateStorageService` | **PARTIAL:** Non-PDF proof gets `.bin` ext; proxy drops `Content-Disposition` | **FIX (MVP-2)** |
| **10. Buyer Confirm Delivery** | Buyer | `/buyer/orders/[id]` (and `/buyer/logistics`) | **MISSING IN UI** | `POST /api/buyer/stage7/orders/{id}/confirm-delivery`, `GET /api/buyer/stage7/orders/{id}/delivery-proof` | `ROLE_BUYER` + `findByIdAndBuyerRoleAccountId` | **BACKEND EXISTS, UI MISSING** (`BuyerOrderDetail.tsx` omits both!) | **FIX UI (MVP-2)** |
| **11. Order Sync & Issues** | Both | `/farmer/orders/[id]`, `/buyer/orders/[id]` | `getFarmerOrderDetail`, `fetchBuyerOrderDetail`, `reportOrderIssue`, `updateOrderIssue` | `GET /api/farmer/stage7/orders/{id}`, `GET /api/buyer/stage7/orders/{id}`, `POST .../issues`, `PATCH .../issues/{issueId}` | Strict Farmer/Buyer ownership + `reportingParty` cannot self-resolve | **PARTIAL:** `BuyerOrderDetail` omits prep/shipment/issues; `BuyerDashboard` uses broken `?orderId=`; `buyerCancelOrder` skips shipment cancel | **FIX (MVP-2)** |

---

## 2. Secondary & Existing Routes Classification (Keep, Simplify, or Hide)

### 2.1 Farmer Portal Routes (`frontend/src/app/farmer/**`)

| Route | Backend Dependency | Classification | MVP Action |
|---|---|---|---|
| `/farmer/dashboard` | `GET /api/farmer/portal/overview` | **CORE MVP** | Keep; hide Finance/Intelligence quick links |
| `/farmer/profile`, `/farmer/farms`, `/farmer/crops`, `/farmer/documents` | `/api/farmer/profile`, `/farms`, `/crops`, `/documents` | **SUPPORTING** | Keep `/profile`, `/farms`, `/crops`; `/documents` optional |
| `/farmer/supply`, `/farmer/supply/add`, `/farmer/supply/[id]`, `/farmer/harvest`, `/farmer/supply/verification`, `/farmer/supply/history` | `/api/farmer/supply-portal/*` | **CORE MVP** | Keep all; primary supply workflow |
| `/farmer/bids`, `/farmer/bids/sent`, `/farmer/bids/[id]`, `/farmer/negotiations`, `/farmer/negotiations/[id]` | `/api/farmer/stage7/offers*` | **CORE MVP** | Keep; fix `OfferDetailModule.tsx` turn-taking |
| `/farmer/orders`, `/farmer/orders/[id]`, `/farmer/orders/history` | `/api/farmer/stage7/orders*` | **CORE MVP** | Keep; fix null `trackingReference` rendering |
| `/farmer/logistics/preparation`, `/pickups`, `/logistics`, `/logistics/issues` | `/api/farmer/stage7/orders/*/preparation\|pickup\|milestones`, `/issues` | **CORE MVP** | Keep; complete fulfilment workflow |
| `/farmer/logistics/centres` | `PlannedModuleView` (**No Backend**) | **NON-MVP STUB** | **HIDE from nav** (route can show clean MVP notice or redirect) |
| `/farmer/requirements`, `/requirements/[id]`, `/matches`, `/matches/[id]` | `/api/farmer/marketplace/*` | **OPTIONAL MVP** | Keep if requirement->offer demoed, ensure verified-supply gate |
| `/farmer/buyers`, `/buyers/[id]`, `/inquiries`, `/connections` | `/api/farmer/marketplace/buyers*`, `inquiries`, `connections` | **DEFER (P2)** | Hide from simplified nav to avoid demo clutter |
| `/farmer/intelligence*` (8 routes) | `/api/farmer/portal/intelligence` | **EXCLUDE (MVP)** | Hide from nav |
| `/farmer/earnings`, `/payments`, `/settlements`, `/transactions`, `/invoices`, `/refunds`, `/payout-settings` (7 routes) | `/api/farmer/finance/*` | **EXCLUDE (MVP)** | Hide from nav (`UnconfiguredPaymentGatewayProvider`) |
| `/farmer/notifications`, `/messages`, `/settings`, `/settings/notifications`, `/security` | `/api/notifications*`, `/api/farmer/stage9/*` | **SUPPORTING** | Keep `Notifications`, `Settings`, `Security` |
| `/farmer/help`, `/support`, `/complaints` | `/api/farmer/stage9/tickets`, `faqs`, `complaints` | **DEFER (P2)** | Hide from simplified nav |

### 2.2 Buyer Portal Routes (`frontend/src/app/buyer/**`)

| Route | Backend Dependency | Classification | MVP Action |
|---|---|---|---|
| `/buyer/dashboard` | `GET /api/buyer/dashboard/overview` | **CORE MVP** | Fix broken `?id=`, `?orderId=`, disabled `"Review Offer"`, hide Finance widget |
| `/buyer/marketplace`, `/verified`, `/[id]`, `/saved`, `/suppliers` | `/api/buyer/marketplace/*`, `/api/marketplace/supply/{id}/image` | **CORE MVP** | Enforce `EVIDENCE_ACCEPTED` in backend; keep routes |
| `/buyer/offers`, `/create`, `/[id]` | `/api/buyer/stage7/offers*` | **CORE MVP** | Keep; verify unit alignment |
| `/buyer/orders`, `/[id]` | `/api/buyer/stage7/orders*` | **CORE MVP** | Upgrade `[id]` with delivery confirm, proof download, prep, shipment, issues |
| `/buyer/logistics` | `/api/buyer/stage9/orders/*/pickup\|receipt`, `/stage7/orders/*/issues` | **CORE MVP** | Add `confirm-delivery` & `delivery-proof` or link clearly to `/buyer/orders/[id]` |
| `/buyer/requirements`, `/create`, `/[id]` | `/api/buyer/requirements*` | **OPTIONAL MVP** | Keep if requirement sync is demoed; fix expired public requirement filter |
| `/buyer/profile`, `/addresses`, `/verification`, `/settings`, `/security` | `/api/buyer/stage4/*`, `/api/buyer/stage9/preferences` | **SUPPORTING** | Keep `Profile`, `Addresses`, `Settings`, `Security` |
| `/buyer/messages`, `/supplier-network`, `/support` | `/api/buyer/stage9/*` | **DEFER (P2)** | Hide from simplified nav (or keep `Messages` if needed) |
| `/buyer/finance` | `/api/buyer/finance/*` (`503` unconfigured gateway) | **EXCLUDE (MVP)** | Hide from nav |
| 11 `implemented: false` items in `buyerNavigation.ts` | None | **NON-MVP DISABLED** | **REMOVE from sidebar** in MVP-3 |

### 2.3 Admin & FPO Portal Routes

| Route | Backend Dependency | Classification | MVP Action |
|---|---|---|---|
| `/admin/dashboard` | `GET /api/admin/overview` | **CORE MVP** | Keep; remove broken stub quick links |
| `/admin/listings` | Currently 14-line stub -> needs `GET /api/admin/supply*` + `PATCH /api/admin/supply/{id}/verify` | **CORE MVP** | **Implement Supply Verification Queue** |
| `/admin/users`, `/admin/orders`, `/admin/impact`, `/admin/profile` | 14-line empty stubs (`AdminOrders` -> legacy `OrderService` blocked by `SecurityConfig` on Stage 7!) | **NON-MVP STUBS** | Hide from Admin nav for MVP demo |
| `/fpo/*` (all 7 FPO routes) | `/api/fpo/*` | **EXCLUDE (MVP)** | Do not include in MVP demo; leave code untouched |

---

## 3. Required New & Modified API Contracts

1. **New Admin Supply Verification Endpoints (`AdminController.java`):**
   - `GET /api/admin/supply?status=&verificationStatus=` -> `200 OK` `List<SupplyStage5Dtos.SupplyDetailDto>` (requires `admin:supply:read`)
   - `GET /api/admin/supply/{listingId}` -> `200 OK` `SupplyStage5Dtos.SupplyDetailDto` (requires `admin:supply:read`)
   - `GET /api/admin/supply/{listingId}/images/{imageId}` -> `200 OK` `byte[]` with `Content-Type` + `Cache-Control: no-store` (requires `admin:supply:read`)
2. **Existing Admin Verify Endpoint (`PATCH /api/admin/supply/{listingId}/verify`):**
   - Tighten validation: reject `EVIDENCE_ACCEPTED` when `inspectionStatus == FAILED` or when no evidence/inspection exists (`400 Bad Request`). Reject verifying `DRAFT` listings (`409 Conflict` / `400`).
3. **Existing Offer DTO (`FarmerStage7Dtos.OfferDto`):**
   - Optionally add `QuantityUnit supplyUnit` or convert `supplyRemainingQuantity` to `OfferDto.unit()` so `BuyerOfferDetail.tsx` and `OfferDetailModule.tsx` validate counter-offer quantities in the offer's own unit without breaking existing fields.
4. **Proxy Response Header Pass-Through (`proxyHandler.ts`):**
   - Forward `content-disposition` from backend responses to browser clients.
