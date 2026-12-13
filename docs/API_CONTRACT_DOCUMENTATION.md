# Kisan Nexus — Milestone 9: Farmer Portal API Contract Documentation (`docs/API_CONTRACT_DOCUMENTATION.md`)

**Milestone:** Milestone 9 — System Integration Foundation  
**Scope:** Actual verified backend REST API contracts for the Farmer Portal (Controllers, DTOs, Security, Validation, Pagination, Multipart Uploads, and Compatibility Notes).  
**Source Authority:** Spring Boot controllers and DTO records under `backend/src/main/java/com/kisannexus/**`.

---

## 1. API Architecture Overview

- **Browser Base Path:** Same-origin `/api/*` via Next.js App Router BFF proxy (`frontend/src/app/api/[...path]/route.ts` → `proxyHandler.ts`), forwarding to `${BACKEND_API_URL}/api/*` (defaults to `http://localhost:8080`).
- **Content Format:** `application/json` for standard RPC/CRUD endpoints; `multipart/form-data` for file uploads; `text/csv` for transaction export; raw binary (`image/*`, `application/pdf`, `application/octet-stream`) for file downloads with `Cache-Control: no-store`.
- **Observability:** `CorrelationIdFilter` accepts or generates `X-Correlation-Id` and echoes it on responses.

---

## 2. Authentication Requirements

All Farmer Portal domain endpoints require an authenticated **ACCESS JWT** sent as `Authorization: Bearer <accessToken>` (`JwtAuthenticationFilter.java`):

- `PRE_AUTH` JWTs (lifetime `300,000 ms` = 5 min) are strictly rejected on `/api/farmer/**` and `/api/notifications/**` (`401 InsufficientAuthenticationException`) and allowed only on `POST /api/auth/role/select`.
- `ACCESS` JWTs (lifetime `900,000 ms` = 15 min) are validated against PostgreSQL via `ActiveSessionPrincipalCheckerImpl` (`userId`, `roleAccountId`, `activeRole`, `tokenVersion`, `IdentityStatus.ACTIVE`, `RoleStatus.ACTIVE`).
- Session renewal uses `POST /api/auth/refresh` with `HttpOnly` cookie `KISAN_REFRESH_TOKEN` (`path=/api/auth`, rolling `14 days`, absolute `30 days`) and header `X-Requested-With: XMLHttpRequest`.
- Public auth endpoints (`/api/auth/login`, `/api/auth/register`, `/api/auth/otp/*`, `/api/auth/forgot-password*`, `/api/auth/reset-password`, `/api/health`) do not require a Bearer token.

---

## 3. Authorization & Permission Requirements

1. **HTTP Security Layer (`SecurityConfig.java:76-81`):**
   - `/api/farmer/**` → requires `ROLE_FARMER` (`hasRole("FARMER")`).
   - `/api/notifications/**`, `/api/user/**`, `/api/auth/me` → requires any authenticated platform role (`FARMER`, `BUYER`, `FPO`, `ADMIN`).
2. **Role Permission Registry (`RolePermissionRegistry.java:25-36`):**
   `UserRole.FARMER` grants exactly 10 authorities:
   - `farmer:profile:read`, `farmer:profile:update`
   - `supply:create`, `supply:read:own`, `supply:update:own`, `supply:delete:own`
   - `marketplace:browse`
   - `aggregation:contribute`
   - `order:read:own`, `order:status:farmer`
3. **Method-Level Enforcement Differences:**
   - Stage 4, 5, 6, 7 services enforce fine-grained `@PreAuthorize("hasAuthority('...')")`.
   - Stage 3 (`FarmerPortalController`) relies on `SecurityConfig` `ROLE_FARMER` + `FarmerPortalService.requireAuthenticatedFarmer`.
   - Stage 8 (`FinanceService`) uses `@PreAuthorize("hasRole('FARMER')")` + `DomainIdentityResolver.requireActiveFarmer`.
   - Stage 9 (`CommunicationAndAccountService`) uses `@PreAuthorize("isAuthenticated()")`, `hasAnyRole('FARMER','BUYER')`, or `hasRole('FARMER')`.

---

## 4. Complete Farmer API Endpoint Reference

### 4.1 Stage 3 — Overview & Farm Intelligence (`FarmerPortalController` — `/api/farmer`)

| Method | Path | Auth & Permission | Params / Request Body | Response DTO | Success | Ownership | Caller |
|---|---|---|---|---|---|---|---|
| `GET` | `/api/farmer/dashboard` | `ROLE_FARMER` | None | `FarmerPortalOverviewResponse` (`farmer`, `kpis`, `supplySummary`, `orderSummary`, `earningsSummary`, `supplies`, `orders`, `matches`, `recentActivity`) | `200` | `requireAuthenticatedFarmer` (`userId`) | `farmerPortalApi.fetchFarmerDashboardOverview` |
| `GET` | `/api/farmer/intelligence` | `ROLE_FARMER` | None | `FarmerIntelligenceResponse` (`cropsSummary`, `statusDistribution`, `listingTimeline`, `earningsTrends`, `buyerDemand`, `demandByCrop`, `priceInsights`, `demandForecasts`, `externalMarketPriceConnected`, `recommendations`, `alerts`) | `200` | `requireAuthenticatedFarmer` (`userId`) | `farmerPortalApi.fetchFarmerIntelligence` |

### 4.2 Stage 4 — Profile, Photo, Farms, Crops & Documents (`ProfileController`, `FarmerStage4Controller` — `/api/farmer`)

| Method | Path | Permission | Path/Query/Body | Response DTO | Success | Validation & Ownership | Caller |
|---|---|---|---|---|---|---|---|
| `GET` | `/api/farmer/profile` | `farmer:profile:read` | None | `ProfileController.FarmerProfileResponse` | `200` | `requireActiveFarmer` | `farmerStage4Api.fetchFarmerProfile` |
| `PUT` | `/api/farmer/profile` | `farmer:profile:update` | `FarmerProfileUpdateRequest` (`fullName`, `email`, `preferredLanguage`, `dateOfBirth`, `gender`, `village`, `taluka`, `district`, `state`, `pinCode`, `residentialAddress`, `communicationAddress`, `contactPreference`, `farmLocation`, `farmSize`, `farmSizeUnit`, `farmingType`) | `FarmerProfileResponse` | `200` | `fullName` 2–150, `@Email`, `@Past`, `pinCode` `^[1-9][0-9]{5}$`, `contactPreference` `MOBILE\|EMAIL\|WHATSAPP\|ANY`, `farmSize >= 0.01`, email uniqueness check | `farmerStage4Api.updateFarmerProfile` |
| `POST` | `/api/farmer/profile/photo` | `farmer:profile:update` | `multipart/form-data`: part `file` | `FarmerProfileResponse` | `200` | Image only (`jpeg/png/webp`), `<= 6MB` | `farmerStage4Api.uploadFarmerPhoto` |
| `GET` | `/api/farmer/profile/photo` | `farmer:profile:read` | None | `byte[]` (`image/*`) | `200` (or `404` if none) | `requireActiveFarmer` | `farmerStage4Api.fetchFarmerPhotoBlobUrl` |
| `DELETE` | `/api/farmer/profile/photo` | `farmer:profile:update` | None | `FarmerProfileResponse` | `200` | `requireActiveFarmer` | `farmerStage4Api.deleteFarmerPhoto` |
| `GET` | `/api/farmer/farms` | `farmer:profile:read` | None | `FarmListResponse` (`summary`, `farms`) | `200` | `farmer.id` | `farmerStage4Api.fetchFarmerFarms` |
| `POST` | `/api/farmer/farms` | `farmer:profile:update` | `FarmUpsertRequest` (`farmName`*, `totalArea`*, `ownershipType`*, optional location/area/irrigation/infra) | `FarmItemDto` | `201` | Unique `farmName` per farmer; `cultivatedArea <= totalArea`; `availableArea <= totalArea`; paired lat/lng | `farmerStage4Api.createFarmerFarm` |
| `PUT` | `/api/farmer/farms/{farmId}` | `farmer:profile:update` | Path `farmId: Long`; `FarmUpsertRequest` | `FarmItemDto` | `200` | `findByIdAndFarmerId` | `farmerStage4Api.updateFarmerFarm` |
| `PUT` | `/api/farmer/farms/{farmId}/location` | `farmer:profile:update` | Path `farmId: Long`; `FarmLocationUpdateRequest` | `FarmItemDto` | `200` | `findByIdAndFarmerId`; lat `[-90,90]`, lng `[-180,180]`, accuracy `[1,50000]` | `farmerStage4Api.updateFarmerFarmLocation` |
| `DELETE` | `/api/farmer/farms/{farmId}` | `farmer:profile:update` | Path `farmId: Long` | `{"message":"Farm removed"}` | `200` | `findByIdAndFarmerId`; blocked (`409`) if `linkedCropsCount > 0` | `farmerStage4Api.deleteFarmerFarm` |
| `GET` | `/api/farmer/crops` | `farmer:profile:read` | None | `FarmerCropListResponse` (`summary`, `crops`, `productOptions`) | `200` | `farmer.id` | `farmerStage4Api.fetchFarmerCrops` |
| `POST` | `/api/farmer/crops` | `farmer:profile:update` | `CropUpsertRequest` (`cropName`*, `season`*, optional `farmId`, `productId`, dates, status, harvest) | `FarmerCropDto` | `201` | `farmId` & `productId` validated; auto-logs `SOWING` activity if sown | `farmerStage4Api.createFarmerCrop` |
| `PUT` | `/api/farmer/crops/{cropId}` | `farmer:profile:update` | Path `cropId: Long`; `CropUpsertRequest` | `FarmerCropDto` | `200` | `findByIdAndFarmerId` | `farmerStage4Api.updateFarmerCrop` |
| `POST` | `/api/farmer/crops/{cropId}/activities` | `farmer:profile:update` | Path `cropId: Long`; `CultivationActivityRequest` (`activityDate`*, `activityType`*, `growthStage`, `description`*) | `CultivationActivityDto` | `201` | `findByIdAndFarmerId`; `activityDate >= sowingDate` | `farmerStage4Api.addCultivationActivity` |
| `DELETE` | `/api/farmer/crops/{cropId}` | `farmer:profile:update` | Path `cropId: Long` | `{"message":"Crop record removed"}` | `200` | `findByIdAndFarmerId`; deletes child activities | `farmerStage4Api.deleteFarmerCrop` |
| `GET` | `/api/farmer/documents` | `farmer:profile:read` | None | `FarmerDocumentListResponse` (`categorySummary`, `documents`) | `200` | `farmer.id` | `farmerStage4Api.fetchFarmerDocuments` |
| `POST` | `/api/farmer/documents` | `farmer:profile:update` | `multipart/form-data`: `documentType`*, `documentCategory`, `documentName`, `expiryDate` (ISO date), `farmId`, `file`* | `FarmerDocumentDto` | `201` | `storeDocument` (JPG/PNG/WEBP/PDF `<= 6MB`); `farmId` owned by farmer | `farmerStage4Api.uploadFarmerDocument` |
| `POST` | `/api/farmer/documents/{docId}/replace` | `farmer:profile:update` | Path `docId: Long`; multipart `documentName`, `expiryDate`, `file`* | `FarmerDocumentDto` | `200` | `findByIdAndFarmerId`; resets `reviewStatus = PENDING` | `farmerStage4Api.replaceFarmerDocument` |
| `GET` | `/api/farmer/documents/{docId}/file` | `farmer:profile:read` | Path `docId: Long` | `byte[]` (inline) | `200` | `findByIdAndFarmerId` | `farmerStage4Api.fetchFarmerDocumentBlob` |
| `DELETE` | `/api/farmer/documents/{docId}` | `farmer:profile:update` | Path `docId: Long` | `{"message":"Document deleted"}` | `200` | `findByIdAndFarmerId` | `farmerStage4Api.deleteFarmerDocument` |

### 4.3 Stage 5 — Verified Harvest & Supply Management (`SupplyStage5Controller` — `/api/farmer/supply-portal`)

| Method | Path | Permission | Params / Body | Response DTO | Success | Validation & Ownership | Caller |
|---|---|---|---|---|---|---|---|
| `GET` | `/api/farmer/supply-portal` | `supply:read:own` | None | `FarmerSupplyPortalListResponse` (`summary`, `supplies`, `recentActivity`) | `200` | `farmer.id` | `farmerStage5Api.fetchSupplyPortalOverview` |
| `GET` | `/api/farmer/supply-portal/{listingId}` | `supply:read:own` + `@supplyGuard.isOwner` | Path `listingId: Long` | `SupplyDetailDto` | `200` | `existsByIdAndFarmerRoleAccountId` | `farmerStage5Api.fetchSupplyDetail` |
| `POST` | `/api/farmer/supply-portal` | `supply:create` | `SupplyStage5CreateRequest` (`quantityAvailable`*, `unit`*, `expectedPricePerUnit`*, `quality`*, `cropId`/`farmId`/`productId`/`productName`, `saveAsDraft`, dates) | `SupplyDetailDto` | `201` | `quantity >= 0.001`, `price >= 0.01`; `availableUntil >= availableFrom` & `>= harvestDate` | `farmerStage5Api.createSupplyStage5` |
| `PUT` | `/api/farmer/supply-portal/{listingId}` | `supply:update:own` + `@supplyGuard.isOwner` | Path `listingId: Long`; `SupplyStage5UpdateRequest` | `SupplyDetailDto` | `200` | `quantityAvailable >= quantityReserved`; resets `EVIDENCE_ACCEPTED` to `UNDER_REVIEW` if core fields change | `farmerStage5Api.updateSupplyStage5` |
| `PATCH` | `/api/farmer/supply-portal/{listingId}/status` | `supply:update:own` + `@supplyGuard.isOwner` | Path `listingId: Long`; `SupplyStatusTransitionRequest` (`targetStatus`*, `reason`) | `SupplyDetailDto` | `200` | Rejects `RESERVED`/`SOLD`; `isPermittedFarmerTransition` | `farmerStage5Api.transitionSupplyStatus` |
| `DELETE` | `/api/farmer/supply-portal/{listingId}` | `supply:delete:own` + `@supplyGuard.isOwner` | Path `listingId: Long` | `{"message":"Supply listing deleted"}` | `200` | Blocked (`409`) if `quantityReserved > 0`; cleans child records & disk images | `farmerStage5Api.deleteSupplyStage5` |
| `POST` | `/api/farmer/supply-portal/capture-sessions` | `supply:update:own` | Optional `CaptureSessionCreateRequest` (`supplyListingId`, `farmId`, `cropId`) | `CaptureSessionDto` | `201` | Validates ownership of `supplyListingId`/`farmId`/`cropId`; 15-min TTL | `farmerStage5Api.createCaptureSession` |
| `POST` | `/api/farmer/supply-portal/{listingId}/evidence` | `supply:update:own` + `@supplyGuard.isOwner` | Path `listingId`; multipart: `sessionToken`*, `evidenceSource` (default `CAMERA_CAPTURE`), `latitude`, `longitude`, `accuracyMeters`, `locationSource`, `deviceCapturedAt`, `files`* (`List<MultipartFile>`) | `SubmitEvidenceResponse` (`supply`, `session`, `validationWarnings`) | `201` | Open non-expired session; max 8 images/listing; SHA-256 duplicate block; lat/lng bounds; `storeHashedImage` (`<= 6MB` image only) | `farmerStage5Api.submitCaptureEvidence` |
| `GET` | `/api/farmer/supply-portal/{listingId}/images/{imageId}` | `supply:read:own` + `@supplyGuard.isOwner` | Path `listingId`, `imageId` | `byte[]` | `200` | `image.supplyListing.id == listingId` + `@supplyGuard` | `farmerStage5Api.fetchSupplyImageBlobUrl` |
| `DELETE` | `/api/farmer/supply-portal/{listingId}/images/{imageId}` | `supply:update:own` + `@supplyGuard.isOwner` | Path `listingId`, `imageId` | `{"message":"Evidence image removed"}` | `200` | `image.supplyListing.id == listingId` + `@supplyGuard` | `farmerStage5Api.deleteSupplyImage` |

### 4.4 Stage 6 — Buyer Discovery, Requirements, Smart Matching, Inquiries & Connections (`FarmerMarketplaceController` — `/api/farmer/marketplace`)

| Method | Path | Permission | Query / Path / Body | Response DTO | Success | Ownership / Notes | Caller |
|---|---|---|---|---|---|---|---|
| `GET` | `/api/farmer/marketplace/buyers` | `marketplace:browse` | Query: `q`, `buyerCategory`, `crop`, `variety`, `location`, `verifiedOnly=false`, `sort=nameAsc`, `page=1`, `size=12` | `DiscoverBuyersResponse` | `200` | Public discoverable buyers (`profilePublic=true`, `ACTIVE`) | `farmerStage6Api.discoverBuyers` |
| `GET` | `/api/farmer/marketplace/buyers/{buyerId}` | `marketplace:browse` | Path `buyerId: Long` | `PublicBuyerDetailDto` | `200` | Discoverable buyer check | `farmerStage6Api.fetchBuyerProfileDetail` |
| `GET` | `/api/farmer/marketplace/requirements` | `marketplace:browse` | Query: `q`, `cropCategory`, `variety`, `buyerCategory`, `location`, `status`, `minQty`, `maxQty` (unused in UI), `requiredBefore`, `sort=requiredByAsc`, `page=1`, `size=12` | `ExploreRequirementsResponse` | `200` | Active buyers only | `farmerStage6Api.exploreBuyerRequirements` |
| `GET` | `/api/farmer/marketplace/requirements/{requirementId}` | `marketplace:browse` | Path `requirementId: Long` | `RequirementDetailResponse` | `200` | Scoped eligible supplies & matches to farmer | `farmerStage6Api.fetchRequirementDetail` |
| `GET` | `/api/farmer/marketplace/eligible-supplies` | `marketplace:browse` | None | `List<EligibleSupplyOptionDto>` | `200` | `farmer.id` | `farmerStage6Api.fetchEligibleSupplies` |
| `GET` | `/api/farmer/marketplace/matches` | `marketplace:browse` | Query: `crop`, `location`, `tier`, `minQty`, `refresh=true` | `SmartMatchingDashboardResponse` | `200` | `farmer.id` | `farmerStage6Api.fetchSmartMatchesDashboard` |
| `POST` | `/api/farmer/marketplace/matches/evaluate` | `marketplace:browse` | None | `SmartMatchingDashboardResponse` | `200` | `farmer.id` | **Unused by UI** |
| `GET` | `/api/farmer/marketplace/matches/{matchId}` | `marketplace:browse` | Path `matchId: Long` | `MatchDetailResponse` | `200` | `match.supplyListing.farmer.id == farmer.id` | `farmerStage6Api.fetchMatchDetail` |
| `GET` | `/api/farmer/marketplace/inquiries` | `marketplace:browse` | None | `List<BuyerInquiryDto>` | `200` | `farmer.id` | `farmerStage6Api.fetchMyInquiries` |
| `POST` | `/api/farmer/marketplace/inquiries` | `supply:read:own` | `BuyerInquiryCreateRequest` (`buyerId`*, `requirementId`, `supplyListingId`*, `proposedQuantity`*, `unit`*, `proposedPricePerUnit`, `message`*) | `BuyerInquiryDto` | `201` | `supplyListing` belongs to farmer; `proposedQuantity` `>= 0.001`; `message` `<= 1200` | `farmerStage6Api.submitBuyerInquiry` |
| `GET` | `/api/farmer/marketplace/inquiries/{inquiryId}` | `marketplace:browse` | Path `inquiryId: Long` | `BuyerInquiryDto` | `200` | `inquiry.farmer.id == farmer.id` | **Unused by UI** (`fetchInquiryDetail`) |
| `POST` | `/api/farmer/marketplace/inquiries/{inquiryId}/messages` | `marketplace:browse` | Path `inquiryId`; `InquiryMessageSendRequest` (`body`* max 1200) | `BuyerInquiryDto` | `201` | `inquiry.farmer.id == farmer.id` | `farmerStage6Api.sendInquiryMessage` |
| `PATCH` | `/api/farmer/marketplace/inquiries/{inquiryId}/withdraw` | `marketplace:browse` | Path `inquiryId` | `BuyerInquiryDto` | `200` | `inquiry.farmer.id == farmer.id`; blocks `ACCEPTED`/`CLOSED` | `farmerStage6Api.withdrawInquiry` |
| `GET` | `/api/farmer/marketplace/connections` | `marketplace:browse` | None | `List<BuyerConnectionDto>` | `200` | `farmer.id` | `farmerStage6Api.fetchMyConnections` |
| `POST` | `/api/farmer/marketplace/connections` | `marketplace:browse` | `BuyerConnectionCreateRequest` (`buyerId`*, `requestNote` max 500) | `BuyerConnectionDto` | `201` | `farmer.id` + discoverable buyer | `farmerStage6Api.requestBuyerConnection` |
| `PATCH` | `/api/farmer/marketplace/connections/{connectionId}/status` | `marketplace:browse` | Path `connectionId`; `BuyerConnectionStatusUpdateRequest` (`status`*, `note` max 500) | `BuyerConnectionDto` | `200` | `conn.farmer.id == farmer.id`; farmer cannot set `ACCEPTED` | `farmerStage6Api.closeBuyerConnection` |

### 4.5 Stage 7 — Bids/Offers, Orders & Logistics (`FarmerStage7Controller` — `/api/farmer/stage7`)

| Method | Path | Permission | Params / Body | Response DTO | Success | Ownership / Notes | Caller |
|---|---|---|---|---|---|---|---|
| `GET` | `/api/farmer/stage7/offers` | `supply:read:own` | None | `BidsOverviewResponse` | `200` | `farmer.id` | `farmerStage7Api.getFarmerBidsOverview` |
| `GET` | `/api/farmer/stage7/offers/{offerId}` | `supply:read:own` | Path `offerId: Long` | `OfferDto` | `200` | `offer.farmer.id == farmer.id` | `farmerStage7Api.getFarmerOfferDetail` |
| `POST` | `/api/farmer/stage7/offers` | `supply:update:own` | `FarmerSubmitOfferRequest` (`requirementId`*, `supplyListingId`*, `offeredQuantity`*, `unit`*, `offeredPricePerUnit`*, `deliveryTerms`, `message`, `expiresAt`) | `OfferDto` | `201` | `supply.farmer.id == farmer.id` | **Unused by UI** (`submitFarmerOffer`) |
| `POST` | `/api/farmer/stage7/offers/{offerId}/counter` | `supply:update:own` | Path `offerId`; `CounterOfferRequest` (`proposedPricePerUnit`*, `proposedQuantity`, `deliveryTerms`, `message`*) | `OfferDto` | `200` | `offer.farmer.id == farmer.id` | `farmerStage7Api.counterOffer` |
| `POST` | `/api/farmer/stage7/offers/{offerId}/accept` | `supply:update:own` | Path `offerId`; optional `OfferDecisionRequest` (`note`) | `OfferDto` | `200` | `offer.farmer.id == farmer.id`; triggers `OrderCreationService` on mutual acceptance | `farmerStage7Api.acceptOffer` |
| `POST` | `/api/farmer/stage7/offers/{offerId}/reject` | `supply:update:own` | Path `offerId`; optional `OfferDecisionRequest` | `OfferDto` | `200` | `offer.farmer.id == farmer.id` | `farmerStage7Api.rejectOffer` |
| `POST` | `/api/farmer/stage7/offers/{offerId}/withdraw` | `supply:update:own` | Path `offerId`; optional `OfferDecisionRequest` | `OfferDto` | `200` | `offer.farmer.id == farmer.id` & `initiatedBy == "FARMER"` | `farmerStage7Api.withdrawOffer` |
| `GET` | `/api/farmer/stage7/orders` | `order:read:own` | None | `OrdersDashboardResponse` | `200` | Orders containing farmer's supply items | `farmerStage7Api.getFarmerOrdersDashboard` |
| `GET` | `/api/farmer/stage7/orders/{orderId}` | `order:read:own` | Path `orderId: Long` | `OrderDetailDto` | `200` | `orderItemRepository` farmer ownership check | `farmerStage7Api.getFarmerOrderDetail` |
| `PUT` | `/api/farmer/stage7/orders/{orderId}/preparation` | `order:status:farmer` | Path `orderId`; `UpdatePreparationRequest` (`preparedQuantity`*, `qualityGradeConfirmed`, `packagingNotes`, `preparationStatus`*, `remarks`) | `OrderDetailDto` | `200` | Farmer order check; blocks `CANCELLED`/`COMPLETED` | `farmerStage7Api.updateOrderPreparation` |
| `PUT` | `/api/farmer/stage7/orders/{orderId}/pickup` | `order:status:farmer` | Path `orderId`; `SchedulePickupRequest` (`plannedPickupAt`*, `pickupWindow`*, optional carrier/vehicle/centre/estDelivery) | `OrderDetailDto` | `200` | Farmer order check | `farmerStage7Api.scheduleOrderPickup` |
| `POST` | `/api/farmer/stage7/orders/{orderId}/milestones` | `order:status:farmer` | JSON `DeliveryMilestoneRequest` OR multipart (`eventType`*, `locationText`, `description`, `deliveredQuantity`, `deliveryRemarks`, `proofFile`) | `OrderDetailDto` | `200` | Farmer order check; `proofFile` uses `storeHashedImage` (blocks PDF) | `farmerStage7Api.recordDeliveryMilestone` |
| `GET` | `/api/farmer/stage7/orders/{orderId}/delivery-proof` | `order:read:own` | Path `orderId: Long` | `byte[]` | `200` | Farmer order check | **Unused by UI** |
| `PATCH` | `/api/farmer/stage7/orders/{orderId}/status` | `order:status:farmer` | Path `orderId`; `OrderStatusUpdateRequest` (`nextStatus`*, `note`) | `OrderDetailDto` | `200` | Farmer order check + `OrderStateTransitionService.FARMER_TARGETS` | `farmerStage7Api.transitionFarmerOrderStatus` |
| `GET` | `/api/farmer/stage7/issues` | `order:read:own` | None | `List<OrderIssueDto>` | `200` | `orderIssueRepository.findByFarmerIdWithDetails` | `farmerStage7Api.listFarmerOrderIssues` |
| `POST` | `/api/farmer/stage7/orders/{orderId}/issues` | `order:status:farmer` | JSON `CreateOrderIssueRequest` OR multipart (`category`*, `description`*, `evidenceFile`) | `OrderIssueDto` | `201` | Farmer order check; `evidenceFile` uses `storeHashedImage` (blocks PDF) | `farmerStage7Api.reportOrderIssue` |
| `PATCH` | `/api/farmer/stage7/issues/{issueId}` | `order:status:farmer` | Path `issueId`; `ResolveOrderIssueRequest` (`status`*, `resolutionRemarks`*) | `OrderIssueDto` | `200` | Farmer order check; cannot `RESOLVE` own issue | `farmerStage7Api.updateOrderIssue` |

### 4.6 Stage 8 — Finance (`FarmerFinanceController` — `/api/farmer/finance`)

| Method | Path | Auth | Params / Body | Response DTO | Success | Validation & Ownership | Caller |
|---|---|---|---|---|---|---|---|
| `GET` | `/api/farmer/finance/earnings` | `hasRole('FARMER')` | None | `EarningsOverviewDto` | `200` | `requireActiveFarmer` (note `readOnly=true` write bug) | `farmerStage8Api.getFarmerEarningsOverview` |
| `GET` | `/api/farmer/finance/payments` | `hasRole('FARMER')` | None | `List<PaymentDto>` | `200` | `paymentRepository.findByFarmerId...` | `farmerStage8Api.listFarmerPayments` |
| `GET` | `/api/farmer/finance/settlements` | `hasRole('FARMER')` | None | `SettlementSummaryDto` | `200` | `settlementRepository.findByFarmerId...` | `farmerStage8Api.getFarmerSettlements` |
| `POST` | `/api/farmer/finance/settlements` | `hasRole('FARMER')` | `RequestSettlementRequest` (`orderId`*, `periodLabel`, `idempotencyKey`) | `SettlementDto` | `201` | `resolveOrderFarmer(order).id == farmer.id`; requires `DELIVERED`/`COMPLETED` + `PaymentStatus.SUCCESSFUL` | `farmerStage8Api.requestFarmerSettlement` |
| `GET` | `/api/farmer/finance/transactions` | `hasRole('FARMER')` | Query: `page=0`, `size=20` (clamped `[1, 100]`) | `TransactionPageDto` | `200` | `transactionRepository.findByFarmerId...` | `farmerStage8Api.listFarmerTransactions` |
| `GET` | `/api/farmer/finance/transactions/export` | `hasRole('FARMER')` | None | `String` (`text/csv`) | `200` | `farmer.id` | **Raw `fetch()`** in `TransactionsModule.tsx:46` |
| `GET` | `/api/farmer/finance/invoices` | `hasRole('FARMER')` | None | `List<InvoiceDto>` | `200` | `invoiceRepository.findByFarmerId...` | `farmerStage8Api.listFarmerInvoices` |
| `POST` | `/api/farmer/finance/invoices/order/{orderId}` | `hasRole('FARMER')` | Path `orderId: Long` | `InvoiceDto` | `201` | `resolveOrderFarmer(order).id == farmer.id` | `farmerStage8Api.generateFarmerOrderInvoice` |
| `GET` | `/api/farmer/finance/refunds` | `hasRole('FARMER')` | None | `List<RefundDto>` | `200` | `refundRepository.findByFarmerId...` | `farmerStage8Api.listFarmerRefunds` |
| `POST` | `/api/farmer/finance/refunds` | `hasRole('FARMER')` | `CreateRefundRequest` (`paymentId`*, `refundAmount`*, `reason`*, `idempotencyKey`) | `RefundDto` | `201` | `payment.farmer.id == farmer.id`; `refundAmount <= remaining` | `farmerStage8Api.requestFarmerRefund` |
| `GET` | `/api/farmer/finance/disputes` | `hasRole('FARMER')` | None | `List<FinancialDisputeDto>` | `200` | `disputeRepository.findByFarmerId...` | `farmerStage8Api.listFarmerDisputes` |
| `POST` | `/api/farmer/finance/disputes` | `hasRole('FARMER')` | `CreateFinancialDisputeRequest` (`orderId`*, `paymentId`, `subject`*, `description`*, `disputedAmount`) | `FinancialDisputeDto` | `201` | Order farmer verified; **`paymentId` NOT validated** | `farmerStage8Api.createFarmerDispute` |
| `GET` | `/api/farmer/finance/payout-accounts` | `hasRole('FARMER')` | None | `List<PayoutAccountDto>` | `200` | `payoutAccountRepository.findByFarmerId...` | `farmerStage8Api.listFarmerPayoutAccounts` |
| `POST` | `/api/farmer/finance/payout-accounts` | `hasRole('FARMER')` | `SavePayoutAccountRequest` (`accountHolderName`*, `bankName`*, `ifscCode` `^[A-Z]{4}0[A-Z0-9]{6}$`, `accountNumber` `^[0-9]{9,18}$`, `upiId`) | `PayoutAccountDto` | `201` | `farmer.id`; masks & SHA-256 hashes account number | `farmerStage8Api.saveFarmerPayoutAccount` |

### 4.7 Stage 9, Notifications & Language (`FarmerStage9Controller`, `NotificationController`, `UserLanguageController`)

| Method | Path | Auth | Params / Body | Response DTO | Success | Ownership / Notes | Caller |
|---|---|---|---|---|---|---|---|
| `GET` | `/api/notifications` | `ROLE_FARMER` (via SecurityConfig) | None | `NotificationListResponse` (`unreadCount`, `items`) | `200` | `principal.userId()` | `farmerPortalApi.fetchNotifications` |
| `POST` | `/api/notifications/{id}/read` | Authenticated | Path `id: Long` | `NotificationItemDto` | `200` | `notification.user.id == userId` | `farmerPortalApi` & `farmerStage9Api` |
| `POST` | `/api/notifications/read-all` | Authenticated | None | `{"updatedCount": int}` | `200` | `principal.userId()` | `farmerPortalApi` & `farmerStage9Api` |
| `GET` | `/api/farmer/stage9/notifications` | `isAuthenticated()` | Query: `category`, `unreadOnly=false`, `includeArchived=false` | `NotificationFeedDto` | `200` | `principal.userId()` | `farmerStage9Api.getFarmerNotifications` |
| `POST` | `/api/farmer/stage9/notifications/{id}/archive` | `isAuthenticated()` | Path `id: Long` | `NotificationDto` | `200` | `notification.user.id == userId` | `farmerStage9Api.archiveNotification` |
| `GET` / `PUT` | `/api/farmer/stage9/notification-preferences` | `isAuthenticated()` | `UpdateNotificationPreferenceRequest` (13 booleans) | `NotificationPreferenceDto` | `200` | `principal.userId()` | `farmerStage9Api.*NotificationPreferences` |
| `GET` | `/api/farmer/stage9/conversations` | `hasAnyRole('FARMER','BUYER')` | Query: `includeArchived=false` | `List<ConversationDto>` | `200` | `farmer.id` | `farmerStage9Api.listFarmerConversations` |
| `POST` | `/api/farmer/stage9/conversations` | `hasAnyRole('FARMER','BUYER')` | `StartConversationRequest` (`counterpartyId`*, `supplyListingId`, `orderId`, `subject`) | `ConversationDto` | `201` | **`supplyListingId`/`orderId` NOT ownership-checked** | `farmerStage9Api.startFarmerConversation` |
| `GET` | `/api/farmer/stage9/conversations/{id}` | `hasAnyRole('FARMER','BUYER')` | Path `id: Long` | `ConversationDto` | `200` | `conv.farmer.id == farmer.id` | `farmerStage9Api.getFarmerConversation` |
| `POST` | `/api/farmer/stage9/conversations/{id}/messages` | `hasAnyRole('FARMER','BUYER')` | JSON `SendMessageRequest` OR multipart (`body`*, `idempotencyKey`, `attachment`) | `ConversationMessageDto` | `201` | Participant check; `attachment` rejects PDF (`storeHashedImage`); no download endpoint | `farmerStage9Api.sendFarmerMessage` |
| `POST` | `/api/farmer/stage9/conversations/{id}/archive` | `hasAnyRole('FARMER','BUYER')` | Path `id: Long` | `ConversationDto` | `200` | Participant check | `farmerStage9Api.archiveFarmerConversation` |
| `POST` | `/api/farmer/stage9/messages/{messageId}/report` | `hasAnyRole('FARMER','BUYER')` | Path `messageId`; `ReportMessageRequest` (`reason`*) | `{"reported": true}` | `200` | Participant check | `farmerStage9Api.reportConversationMessage` |
| `GET` | `/api/farmer/stage9/faqs` | `isAuthenticated()` | Query: `q`, `category` | `List<FaqDto>` | `200` | Published FAQs | `farmerStage9Api.listFaqs` |
| `POST` | `/api/farmer/stage9/faqs/{id}/feedback` | `isAuthenticated()` | Path `id`; Query `helpful=true` | `FaqDto` | `200` | No vote deduplication | `farmerStage9Api.sendFaqFeedback` |
| `GET` / `POST` | `/api/farmer/stage9/tickets` | `isAuthenticated()` | `CreateTicketRequest` (`category`*, `relatedModule`, `relatedOrderId`, `subject`*, `description`*) | `SupportTicketDto` | `200`/`201` | **`relatedOrderId` NOT ownership-checked** | `farmerStage9Api.listFarmerTickets` / `createFarmerTicket` |
| `POST` | `/api/farmer/stage9/tickets/{id}/reply` | `isAuthenticated()` | Path `id`; `ReplyTicketRequest` (`message`*) | `SupportTicketDto` | `200` | `ticket.user.id == userId` | `farmerStage9Api.replyFarmerTicket` |
| `GET` | `/api/farmer/stage9/complaints` | `hasRole('FARMER')` | None | `List<UnifiedComplaintDto>` | `200` | `farmer.id` | `farmerStage9Api.listUnifiedComplaints` |
| `GET` / `PUT` | `/api/farmer/stage9/preferences` | `isAuthenticated()` | `UpdateUserPreferenceRequest` (`preferredLanguage`, `dateFormat`*, `numberFormat`*, `currencyDisplay`*, `timezone`*, booleans) | `UserPreferenceDto` | `200` | `principal.userId()` | `farmerStage9Api.*UserPreferences` |
| `GET` | `/api/farmer/stage9/security/sessions` | `isAuthenticated()` | None | `List<ActiveSessionDto>` | `200` | `principal.userId()` | `farmerStage9Api.listActiveSessions` |
| `DELETE` | `/api/farmer/stage9/security/sessions/{sessionId}` | `isAuthenticated()` | Path `sessionId: Long` | `{"revoked": true}` | `200` | `rt.user.id == userId` | `farmerStage9Api.revokeSession` |
| `POST` | `/api/farmer/stage9/security/sessions/revoke-all` | `isAuthenticated()` | None | `{"revokedAll": true}` | `200` | `principal.userId()` | `farmerStage9Api.revokeAllSessions` |
| `POST` | `/api/farmer/stage9/security/change-password` | `isAuthenticated()` | `ChangePasswordRequest` (`currentPassword`*, `newPassword`* 12–72) | `{"changed": true}` | `200` | `principal.userId()` + `PasswordPolicyValidator` | `farmerStage9Api.changeFarmerPassword` |
| `GET` / `POST` | `/api/farmer/stage9/security/deactivation-requests` | `isAuthenticated()` | `CreateDeactivationRequest` (`reason`*, `currentPassword`*) | `List<DeactivationRequestDto>` / `DeactivationRequestDto` | `200`/`201` | `principal.userId()` | `farmerStage9Api.*Deactivation*` |
| `GET` / `PUT` | `/api/user/language` | Authenticated | `UserLanguageRequest` (`preferredLanguage` in `en\|hi\|mr`) | `UserLanguageResponse` | `200` | `principal.userId()` | `I18nProvider.tsx` |

---

## 5. Error Codes & Status Semantics

Observed responses from `GlobalExceptionHandler.java`, `RestAuthenticationEntryPoint.java`, `RestAccessDeniedHandler.java`, and `CookieCsrfOriginFilter.java`:

| HTTP Status | Triggered By | Actual Body Format |
|---|---|---|
| `400 Bad Request` | `IllegalArgumentException`, `MethodArgumentNotValidException` (first field error only) | `{"message": "..."}` |
| `401 Unauthorized` | `AuthenticationFailedException`, `BadCredentialsException`, `AuthenticationException`, `JwtAuthenticationFilter` failure | `{"message": "..."}` |
| `403 Forbidden` | `AccessDeniedException`, `AccountStatusException`, `CookieCsrfOriginFilter`, `RestAccessDeniedHandler` | `{"message": "..."}` |
| `409 Conflict` | `IllegalStateException` | `{"message": "..."}` |
| `429 Too Many Requests` | `OtpRateLimitException` (+ `Retry-After` header) | `{"message": "..."}` |
| `503 Service Unavailable` | `OtpDeliveryException` or BFF proxy connection refusal (`proxyHandler.ts:116`) | `{"message": "..."}` |
| Unhandled (`404`, Jackson `400`, `413`, `500`) | Missing handlers in `GlobalExceptionHandler` | Default Spring Boot `/error` JSON (`timestamp`, `status`, `error`, `path` — no `message`) |

---

## 6. Enum Definitions (Backend Java Authoritative)

- `UserRole`: `FARMER`, `FPO`, `BUYER`, `ADMIN`
- `IdentityStatus`: `ACTIVE`, `SUSPENDED`, `DEACTIVATED`
- `RoleStatus`: `ACTIVE`, `INACTIVE`, `SUSPENDED`
- `FarmingType`: `CONVENTIONAL`, `ORGANIC`, `NATURAL`, `MIXED`
- `VerificationStatus`: `PENDING`, `UNDER_REVIEW`, `VERIFIED`, `REJECTED`, `RESUBMISSION_REQUIRED`
- `VerificationDocumentType`: `AADHAAR`, `PAN`, `LAND_RECORD`, `FARM_DOCUMENT`, `LEASE_AGREEMENT`, `FPO_REGISTRATION_CERT`, `GST_CERT`, `FSSAI_LICENSE`, `INCORPORATION_CERT`, `UDYAM_REGISTRATION`, `BANK_PROOF`, `CERTIFICATE`, `OTHER`
- `QuantityUnit`: `KG`, `QUINTAL`, `TON`, `LITRE`, `PIECE`, `DOZEN`, `BAG`, `BOX`
- `QualityGrade`: `A`, `B`, `C`
- `SupplyStatus`: `DRAFT`, `PENDING_VERIFICATION`, `AVAILABLE`, `PAUSED`, `RESERVED`, `PARTIALLY_ALLOCATED`, `SOLD`, `REJECTED`, `EXPIRED`, `CANCELLED`
- `SupplyEvidenceStatus`: `NOT_SUBMITTED`, `CAPTURE_IN_PROGRESS`, `EVIDENCE_SUBMITTED`, `UNDER_REVIEW`, `EVIDENCE_ACCEPTED`, `EVIDENCE_FLAGGED`, `EVIDENCE_REJECTED`
- `InspectionStatus`: `NOT_INSPECTED`, `SCHEDULED`, `IN_PROGRESS`, `PASSED`, `FAILED`
- `BuyerType`: `RETAIL`, `WHOLESALE`, `BULK`, `PROCESSOR`, `EXPORTER`, `INSTITUTIONAL`, `GROCERY`, `RESTAURANT_HOTEL`, `TRADER`, `FPO_ORG`
- `RequirementStatus`: `OPEN`, `MATCHED`, `PARTIALLY_FULFILLED`, `FULFILLED`, `CANCELLED`, `EXPIRED`
- `MatchTier`: `STRONG_MATCH`, `GOOD_MATCH`, `PARTIAL_MATCH`, `NOT_SUITABLE`
- `MatchStatus`: `SUGGESTED`, `VIEWED`, `ACCEPTED`, `REJECTED`, `EXPIRED`, `CONVERTED`
- `InquiryStatus`: `SENT`, `VIEWED`, `RESPONDED`, `ACCEPTED`, `DECLINED`, `WITHDRAWN`, `EXPIRED`, `CLOSED`
- `ConnectionStatus`: `PENDING`, `ACCEPTED`, `DECLINED`, `CLOSED`
- `OfferStatus`: `PENDING`, `COUNTERED`, `ACCEPTED`, `REJECTED`, `WITHDRAWN`, `EXPIRED`, `CONVERTED_TO_ORDER`
- `OfferEventType`: `CREATED`, `COUNTER_OFFER`, `MESSAGE`, `ACCEPTED`, `REJECTED`, `WITHDRAWN`, `EXPIRED`, `ORDER_CREATED`
- `OrderStatus`: `PENDING`, `CONFIRMED`, `AGGREGATING`, `PREPARING`, `READY_FOR_PICKUP`, `PICKUP_SCHEDULED`, `PICKED_UP`, `DISPATCHED`, `IN_TRANSIT`, `DELIVERED`, `COMPLETED`, `CANCELLATION_REQUESTED`, `CANCELLED`, `DELIVERY_FAILED`, `DISPUTED`, `ON_HOLD`
- `PreparationStatus`: `NOT_STARTED`, `IN_PROGRESS`, `READY`
- `ShipmentStatus`: `PLANNED`, `PICKUP_SCHEDULED`, `IN_TRANSIT`, `DELIVERED`, `DELAYED`, `CANCELLED`
- `ShipmentEventType`: `CREATED`, `PICKUP_STARTED`, `PICKED_UP`, `IN_TRANSIT`, `ARRIVED_HUB`, `OUT_FOR_DELIVERY`, `DELIVERED`, `DELAY_REPORTED`, `CANCELLED`
- `OrderIssueCategory`: `MISSING_QUANTITY`, `DAMAGED_PRODUCE`, `QUALITY_MISMATCH`, `PICKUP_DELAY`, `DELIVERY_DELAY`, `INCORRECT_PRODUCT`, `CANCELLATION_REQUEST`, `OTHER`
- `OrderIssueStatus`: `SUBMITTED`, `UNDER_REVIEW`, `AWAITING_RESPONSE`, `RESOLUTION_PROPOSED`, `RESOLVED`, `REJECTED`, `CLOSED`
- `PaymentStatus`: `CREATED`, `INITIATED`, `PROCESSING`, `SUCCESSFUL`, `FAILED`, `CANCELLED`, `REFUND_PENDING`, `PARTIALLY_REFUNDED`, `REFUNDED`
- `SettlementStatus`: `NOT_ELIGIBLE`, `ELIGIBLE`, `PENDING`, `PROCESSING`, `COMPLETED`, `FAILED`, `ON_HOLD`, `REVERSED`
- `FinancialTransactionCategory`: `BUYER_PAYMENT`, `FARMER_EARNING`, `PLATFORM_FEE`, `AUTHORIZED_DEDUCTION`, `SETTLEMENT`, `REFUND`, `ADJUSTMENT`, `REVERSAL`
- `EntryDirection`: `CREDIT`, `DEBIT`
- `RefundStatus`: `REQUESTED`, `UNDER_REVIEW`, `APPROVED`, `REJECTED`, `PROCESSING`, `COMPLETED`, `FAILED`
- `FinancialDisputeStatus`: `OPEN`, `UNDER_REVIEW`, `AWAITING_INFO`, `RESOLVED`, `REJECTED`, `CLOSED`
- `PayoutVerificationStatus`: `PENDING`, `VERIFIED`, `REJECTED`
- `ConversationStatus`: `ACTIVE`, `ARCHIVED`, `BLOCKED`
- `SupportTicketStatus`: `OPEN`, `ASSIGNED`, `IN_PROGRESS`, `WAITING_FOR_FARMER`, `RESOLVED`, `CLOSED`, `REOPENED`
- `DeactivationRequestStatus`: `PENDING`, `APPROVED`, `REJECTED`, `CANCELLED`
- `NotificationChannel`: `IN_APP`, `SMS`, `EMAIL`, `PUSH`

---

## 7. Pagination & File Upload/Download Contracts

### 7.1 Pagination Inconsistency Across Modules
- **Stage 6 (`GET /api/farmer/marketplace/buyers`, `/requirements`):** **1-based** (`page` defaults to `1`, `size` defaults to `12`). Response fields: `totalCount`, `page`, `pageSize`, `totalPages`. Implemented via in-memory `subList` in `FarmerMarketplaceService`.
- **Stage 8 (`GET /api/farmer/finance/transactions`):** **0-based** (`page` defaults to `0`, `size` defaults to `20`, clamped `1..100`). Response `TransactionPageDto`: `items`, `page`, `size`, `totalElements`, `totalPages`. Uses Spring Data `PageRequest`.

### 7.2 File Upload & Download Contracts
- **Multipart Limits (`application.properties:20-25`):** `max-file-size=6MB`, `max-request-size=8MB`; `PrivateStorageService` enforces `6 * 1024 * 1024` bytes (`6 MB`) and stores under `app.storage.private-dir` (`./uploads/private`).
- **Allowed MIME/Extensions (`PrivateStorageService.java:31-48`):**
  - `storeImage` / `storeHashedImage`: `image/jpeg`, `image/png`, `image/webp` ONLY.
  - `storeDocument`: `image/jpeg`, `image/png`, `image/webp`, `application/pdf`.
- **Active Contract Mismatches:**
  - `FarmerProfile.tsx` advertises 2 MB (`en.json:1280`), `FarmerDocumentsModule.tsx:148` enforces 5 MB, backend enforces 6 MB.
  - `DeliveryTrackingModule.tsx:240`, `DeliveryIssuesModule.tsx:199`, and `MessagesModule.tsx:253` accept `.pdf` in HTML `accept`, but backend calls `storeHashedImage` (which rejects PDFs).
  - `OrderIssue` evidence, `ConversationMessage` attachments, and `SupportTicketMessage` attachments have no `GET` download endpoints.
