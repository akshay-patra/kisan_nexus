# Milestone 10 — Implementation Report (Phases 10A, 10B, 10C & 10D)

**Milestone Status:** Phases 10A, 10B, 10C & 10D Implemented and Verified via Isolated H2 Integration & Frontend Unit/Typecheck Suites (Live Neon PostgreSQL, Durable Cloud Storage, and Interactive Browser E2E Verification Pending/Deferred)  
**Date:** 2026-12-13  

---

## 1. Work Completed

### Phase 10A — Security and Data Integrity (Previously Approved)
- **10A.1:** Conversation participant/resource ownership & `allowBuyerMessages` enforcement (`CommunicationAndAccountService.startOrGetConversation`, `sendMessage`).
- **10A.2:** Dispute order/payment ownership, permitted state, and duplicate active dispute prevention (`FinanceService.createDispute`, `FinancialDisputeRepository`).
- **10A.3:** Support ticket `relatedOrderId` validation via `OrderGuard` (`CommunicationAndAccountService.createTicket`).
- **10A.4:** Supply verification lifecycle closure (`SupplyStage5Service.isPermittedFarmerTransition`, verified `PAUSED -> AVAILABLE` checks, `AddFarmerSupply.tsx`, `SupplyDetailView.tsx`, `FarmerSupply.tsx`, `en.json`/`hi.json`/`mr.json`).
- **10A.5:** Password-change refresh-token session revocation via `RefreshTokenService.revokeAllUserSessions` (`CommunicationAndAccountService.changePassword`).

### Phase 10B — API and Authentication Integration Fixes
1. **10B.1 — Transactions CSV Export (`COMPLETED AND VERIFIED`)**
   - Added `exportFarmerTransactionsCsv()` in `frontend/src/lib/farmerStage8Api.ts` wrapping `apiClient.requestBlob("/api/farmer/finance/transactions/export")`.
   - Replaced raw `fetch` + direct `tokenStore` read in `TransactionsModule.tsx` (`handleDownloadCsv`) with `exportFarmerTransactionsCsv()`, ensuring Bearer attachment, single-flight 401 refresh+retry, normalized `ApiError` handling, and cleanup of `URL.revokeObjectURL`.

2. **10B.2 — Safe Refresh and Retry (`COMPLETED AND VERIFIED`)**
   - Audited all `POST`/`PATCH` calls using `retryAfterRefresh` across `frontend/src`.
   - Removed unsafe `retryAfterRefresh: true` from non-idempotent `POST` creation operations in `buyerStage4Api.ts` (`uploadBuyerDocument`, `createBuyerAddress`, `requestBuyerDeactivation`).
   - Added `createIdempotencyKey` in `apiClient.ts` and propagated `idempotencyKey` in `farmerStage8Api.ts` (`requestFarmerSettlement`, `requestFarmerRefund`), `farmerStage9Api.ts` (`sendFarmerMessage` both JSON and multipart), and pending submission refs in `SettlementsModule.tsx`, `RefundsDisputesModule.tsx`, and `MessagesModule.tsx`.
   - Preserved `apiClient` single-flight refresh and verified `POST`/`PATCH` do not auto-retry by default.

3. **10B.3 — `OrderIssueCategory` Alignment (`COMPLETED AND VERIFIED`)**
   - Aligned `OrderIssueCategory` in `farmerStage7Api.ts`, `DeliveryIssuesModule.tsx`, and `OrdersFulfilmentUi.tsx` (`getIssueCategoryLabel`) with backend `com.kisannexus.common.enums.OrderIssueCategory` (`MISSING_QUANTITY`, `DAMAGED_PRODUCE`, `QUALITY_MISMATCH`, `PICKUP_DELAY`, `DELIVERY_DELAY`, `INCORRECT_PRODUCT`, `CANCELLATION_REQUEST`, `OTHER`).
   - Updated `farmer.stage7.issueCategory` keys across `frontend/messages/en.json`, `hi.json`, and `mr.json`.

4. **10B.4 — Quality Grade Validation (`COMPLETED AND VERIFIED`)**
   - Removed unsupported `"PREMIUM"` option from `OrderPreparationModule.tsx`, constrained state/options to `QualityGrade` (`"A" | "B" | "C"`), and narrowed `UpdatePreparationPayload.qualityGradeConfirmed` in `farmerStage7Api.ts`.
   - Verified backend `UpdatePreparationRequest` (`QualityGrade`) rejects `"PREMIUM"` with structured `400 Bad Request`.

5. **10B.5 — PDF Upload and Retrieval (`COMPLETED AND VERIFIED`)**
   - Added `PrivateStorageService.storeHashedDocument(...)` (`allowPdf = true`, 6 MB limit, MIME + magic-byte signature validation for `%PDF-`, JPEG `FF D8 FF`, PNG `89 50 4E 47`, WEBP `RIFF....WEBP`, sanitized original filenames, SHA-256 hash).
   - Switched delivery proof (`FarmerOrderFulfilmentService.recordDeliveryMilestone`), order issue evidence (`reportIssue`), and chat/support ticket attachments (`CommunicationAndAccountService.sendMessage`, `replyToTicket`) to `storeHashedDocument`.
   - Added authorized retrieval endpoints without exposing storage keys/filesystem paths (`GET /api/farmer/stage7/issues/{issueId}/evidence`, `GET /api/farmer/stage9/messages/{messageId}/attachment`, `POST /api/farmer/stage9/tickets/{id}/reply` multipart, `GET /api/farmer/stage9/tickets/messages/{messageId}/attachment`, plus participant Buyer endpoints on `BuyerStage7Controller` and `BuyerStage9Controller`).
   - Updated `PrivateStorageServiceTest.java` image/PDF test payloads to valid file headers and added spoofed-MIME rejection tests.

- **10B.6 — Error Response Consistency (`COMPLETED AND VERIFIED`)**
   - Extended `ErrorResponse.java` cleanly with optional `timestamp`, `status`, `error`, `code`, `path`, `fieldErrors` (preserving `message` backward compatibility).
   - Updated `GlobalExceptionHandler.java` with handlers for `HttpMessageNotReadableException` (`400`), `MethodArgumentTypeMismatchException` (`400`), `MissingServletRequestParameterException` (`400`), `MaxUploadSizeExceededException` (`413`), `NoSuchElementException`/`EntityNotFoundException` (`404`), `DataIntegrityViolationException` (`409`), and sanitized `Exception` fallback (`500`, zero stack trace/DB detail leaks), plus structured `RestAuthenticationEntryPoint` (`401`) and `RestAccessDeniedHandler` (`403`).
   - Updated `frontend/src/types/auth.ts` and `frontend/src/lib/api/apiError.ts` to parse `fieldErrors` while retaining `errors[]` compatibility and mapping `413`.

### Phase 10C — Business Data Correctness
1. **10C.1 — Dashboard and Earnings Correctness (`COMPLETED AND VERIFIED`)**
   - Injected `SettlementRepository` into `FarmerPortalService`; computed `completedSettlementsAmount` from persisted `SettlementStatus.COMPLETED` records and set `settlementsSupported = true` (replacing hardcoded `BigDecimal.ZERO, false`).
   - Expanded `RECEIVABLE_ORDER_STATUSES`, `REALIZED_ORDER_STATUSES` (`DELIVERED`, `COMPLETED`), and `CONFIRMED_VALUE_ORDER_STATUSES` across overview cards, sales trends, crop summaries, and price insights, excluding `CANCELLED` and `DELIVERY_FAILED`.
   - Fixed `pendingVerificationCount` (`isListingPendingVerification`) and per-listing `FarmerSupplyItem.verificationStatus` (`mapSupplyVerificationStatus`) to reflect each listing's `SupplyEvidenceStatus`/`SupplyStatus` instead of overwriting with `farmer.getVerificationStatus()`.
   - Updated `toProfileSummary` to fall back to `user.getEmail()` when `roleAccount.getEmail()` is blank and compute `profileCompleted = missing.isEmpty()`.

2. **10C.2 — Read-Only Transaction Correction (`COMPLETED AND VERIFIED`)**
   - Split `FinanceService.getDefaultFeeConfig()` into side-effect-free `readDefaultFeeConfig()` (called inside `@Transactional(readOnly = true)` `getFarmerEarningsOverview` and `getPlatformFeeConfig`) and write-enabled `getOrCreateDefaultFeeConfig()` (used by `requestSettlement`, `updatePlatformFeeConfig`, `ensureInvoiceForOrder`).
   - Added `PlatformFeeConfigInitializer` (`ApplicationRunner`) to seed the `"DEFAULT"` row during startup via an explicit write transaction.

3. **10C.3 — Quantity and Unit Conversion (`COMPLETED AND VERIFIED`)**
   - Expanded `UnitConverter` with explicit `UnitDimension` mapping (`WEIGHT`, `COUNT`, `VOLUME`, `PACKAGING_BAG`, `PACKAGING_BOX`) across all 8 `QuantityUnit` enum values (`KG`, `QUINTAL`, `TON`, `LITRE`, `PIECE`, `DOZEN`, `BAG`, `BOX`), strict cross-dimension rejection (`BAG`/`BOX` never silently convert to weight/volume), and `convertPricePerUnit(...)`.
   - Guarded `FarmerPortalService.toKg` and `pricePerKgOrNull` against coercing non-weight units into kg metrics.
   - Added shared frontend module `frontend/src/lib/quantityUnits.ts` (`ALL_QUANTITY_UNITS`, `areUnitsCompatible`, `convertQuantity`, `convertPricePerUnit`, `computeCompatibleDefaultQuantity`, `getCompatibleUnits`) and updated Stage 4/5/6 TypeScript types, `Stage3Helpers.tsx`, `FarmerCropsModule.tsx`, `AddFarmerSupply.tsx`, `SupplyDetailView.tsx`, and `en.json`/`hi.json`/`mr.json`.

4. **10C.4 — Buyer Discovery Sorting (`COMPLETED AND VERIFIED`)**
   - Fixed the inverted comparator chain in `FarmerMarketplaceService.discoverBuyers` (`sort=verifiedFirst`) so `VERIFIED` buyers appear before unverified buyers while keeping `activeRequirementsCount` descending and case-insensitive `displayName` tie-breaking.

5. **10C.5 — Buyer Requirement Fields (`COMPLETED AND VERIFIED`)**
   - Extended `RequirementService` (`RequirementCreateRequest`, `RequirementUpdateRequest`, `BuyerRequirementResponse`, `PublicRequirementSummary`, `createRequirement`, `updateMyRequirement`, `listPublicOpenRequirements`, `toResponse`) to persist and expose `varietyPreference`, `packagingRequirements`, `deliveryOrPickupMode`, `expiresAt`, and `currency` (preserving legacy-arity Java record constructors and matching existing `FarmerStage6Dtos` / `farmerStage6Api.ts`).
   - Added matching optional fields to `BuyerRequirementListItemDto` in `frontend/src/lib/buyerPortalApi.ts`.

6. **10C.6 — Inquiry Correctness (`COMPLETED AND VERIFIED`)**
   - Updated `FarmerMarketplaceService.submitInquiry` to convert `supply.getExpectedPricePerUnit()` into `request.unit()` via `UnitConverter.convertPricePerUnit` when `proposedPricePerUnit` is omitted, reject non-positive proposed prices, and enforce `OPEN` / `PARTIALLY_FULFILLED` non-expired status plus unit compatibility on both backend and frontend.
   - Replaced raw `Math.min` across mixed units in `MatchDetailModule.tsx` and raw `req.requestedQuantity` in `RequirementDetailModule.tsx` with `computeCompatibleDefaultQuantity(...)` and status gating `(OPEN | PARTIALLY_FULFILLED) && !expired`.
   - Enhanced `SendInquiryPanel` (`MarketplaceUi.tsx`) to offer compatible units (`getCompatibleUnits`), convert quantity/price automatically on unit switch, and block incompatible supply/requirement unit submissions.

### Phase 10D — Remaining Farmer Workflows
1. **10D.1 — Custom Product Name Override (`COMPLETED AND VERIFIED`)**
   - Stopped prefilling `productOptions[0]` (`selectedProductId` + `productName`) on load in `AddFarmerSupply.tsx`, cleared `selectedProductId` whenever user types a non-matching custom product name (`handleCustomProductNameChange`), and omitted `productId` when submitting custom produce names.
   - Updated `SupplyStage5Service.resolveProduct` so an explicit custom `productName` takes precedence over a stale `productId` or mismatched crop product.

2. **10D.2 — Evidence Capture Session Integrity (`COMPLETED AND VERIFIED`)**
   - Required `supplyListingId` when creating capture sessions (`createCaptureSession`), strictly verified session-to-listing binding, validated single-use `challengeNonce` equality (`submitCaptureEvidence`), and rejected consumed/expired/mismatched sessions and nonces (`SupplyStage5Controller`, `SupplyStage5Service`).
   - Added reset `useEffect` on `supply.id` in `VerifiedHarvestCapturePanel.tsx`, keyed the capture panel by listing ID in `VerifiedHarvestModule.tsx` and `AddFarmerSupply.tsx`, and sent `challengeNonce` from `farmerStage5Api.submitCaptureEvidence`.

3. **10D.3 — Mixed Camera and File Upload Evidence (`COMPLETED AND VERIFIED`)**
   - Extended `SupplyStage5Controller` and `SupplyStage5Service` with per-item `fileSources` and `fileCapturedAts` validation (strict source allowlist, future clock-skew rejection >5 min, live `CAMERA_CAPTURE` session-start timestamp bounds), preserving individual image `evidenceSource` and `capturedAt` metadata across camera-only, upload-only, and mixed batches.
   - Updated `VerifiedHarvestCapturePanel.tsx` and `farmerStage5Api.ts` to transmit per-photo `source` and `capturedAt` instead of overwriting mixed batches from `photos[0]` or `allCamera`.

4. **10D.4 — Expired and Exhausted Matches (`COMPLETED AND VERIFIED`)**
   - Added `SupplyMatchingService.isMatchActionable` and dashboard filtering (`FarmerPortalService.isOverviewSupplyMatchable` / `isOverviewRequirementOpen`), transitioned stale `SUGGESTED`/`VIEWED` matches whose supply/requirement is expired, exhausted, or cancelled to `MatchStatus.EXPIRED` without deleting historical DB records (`SupplyMatchingService`, `FarmerMarketplaceService.getMatchDetail`).
   - Updated `FarmerMatches.tsx` and `MatchDetailModule.tsx` to display `matchStatus` badges and disable actions with an explanatory banner when expired, exhausted, or closed.

5. **10D.5 — Formal Farmer Offers (`COMPLETED AND VERIFIED`)**
   - Hardened `OfferManagementService.submitFarmerOffer` (`POST /api/farmer/stage7/offers`) with requirement/supply expiry, product identity alignment, and requirement unit-compatibility checks alongside existing buyer+supply active offer duplicate protection.
   - Added `SendFormalOfferPanel` in `MarketplaceUi.tsx` and mounted it cleanly inside `RequirementDetailModule.tsx` and actionable `MatchDetailModule.tsx` views with duplicate-submission locking, compatible unit conversion, and direct `/farmer/bids/{offerId}` / `/farmer/bids/sent` navigation.

6. **10D.6 — Order Status Synchronization (`COMPLETED AND VERIFIED`)**
   - Added `PICKUP_SCHEDULED` to `ShipmentEventType` (`ShipmentEventType.java`, `farmerStage7Api.ts`, `OrdersFulfilmentUi.tsx`, `en.json`/`hi.json`/`mr.json`), updated `FarmerOrderFulfilmentService.schedulePickup` to emit `ShipmentEventType.PICKUP_SCHEDULED` instead of `PICKUP_STARTED` and forbid backward pickup scheduling after dispatch/delivery.
   - Hardened `FarmerOrderFulfilmentService.recordDeliveryMilestone` against invalid/backward shipment/order transitions, and counted `CANCELLATION_REQUESTED`, `DELIVERY_FAILED`, `DISPUTED`, `ON_HOLD` in `OrdersOverviewSummaryDto.attentionRequired` plus `FarmerOrders.tsx` status filter options.

7. **10D.7 — Private Attachment Download UI (`COMPLETED AND VERIFIED`)**
   - Added `frontend/src/lib/api/fileDownload.ts` (`downloadAuthenticatedAttachment`, `extractDownloadFilename`) wrapping `apiClient.requestBlob` with basename sanitization, error propagation, and guaranteed `URL.revokeObjectURL` cleanup.
   - Wired download wrappers (`farmerStage7Api.ts`, `farmerStage9Api.ts`) and UI download controls for delivery proofs (`OrderDetailModule.tsx`, `DeliveryTrackingModule.tsx`), issue evidence (`OrderDetailModule.tsx`, `DeliveryIssuesModule.tsx`), chat attachments (`MessagesModule.tsx`), and support ticket attachments + multipart replies (`SupportTicketsModule.tsx`).

---

## 2. Complete List of Modified and Added Files (Phases 10A, 10B, 10C & 10D)

### Backend
- `backend/src/main/java/com/kisannexus/common/enums/ShipmentEventType.java` (10D.6)
- `backend/src/main/java/com/kisannexus/communication/CommunicationAndAccountService.java` (10A.1, 10A.3, 10A.5, 10B.5)
- `backend/src/main/java/com/kisannexus/communication/FarmerStage9Controller.java` (10B.5)
- `backend/src/main/java/com/kisannexus/communication/BuyerStage9Controller.java` (10B.5)
- `backend/src/main/java/com/kisannexus/common/util/UnitConverter.java` (10C.3)
- `backend/src/main/java/com/kisannexus/farmers/FarmerPortalService.java` (10C.1, 10C.3, 10D.4)
- `backend/src/main/java/com/kisannexus/farmers/FarmerMarketplaceService.java` (10C.4, 10C.6, 10D.4)
- `backend/src/main/java/com/kisannexus/farmers/dto/FarmerStage7Dtos.java` (10D.6)
- `backend/src/main/java/com/kisannexus/finance/FinanceService.java` (10A.2, 10C.2)
- `backend/src/main/java/com/kisannexus/finance/PlatformFeeConfigInitializer.java` (Added — 10C.2)
- `backend/src/main/java/com/kisannexus/matching/SupplyMatchingService.java` (10D.4)
- `backend/src/main/java/com/kisannexus/orders/FarmerOrderFulfilmentService.java` (10B.5, 10D.6)
- `backend/src/main/java/com/kisannexus/orders/OfferManagementService.java` (10D.5)
- `backend/src/main/java/com/kisannexus/requirements/RequirementService.java` (10C.5)
- `backend/src/main/java/com/kisannexus/supply/SupplyStage5Controller.java` (10D.2, 10D.3)
- `backend/src/main/java/com/kisannexus/supply/SupplyStage5Service.java` (10A.4, 10D.1, 10D.2, 10D.3)
- `backend/src/test/java/com/kisannexus/common/storage/PrivateStorageServiceTest.java` (10B.5)
- `backend/src/test/java/com/kisannexus/common/util/UnitConverterTest.java` (Added — 10C.3)
- `backend/src/test/java/com/kisannexus/supply/SupplyStage5IntegrationTest.java` (10D.2 nonce parameter propagation)
- `backend/src/test/java/com/kisannexus/authorization/Milestone10ASecurityAndDataIntegrityIntegrationTest.java` (Added — 10A; updated for 10D.2 nonce propagation)
- `backend/src/test/java/com/kisannexus/authorization/Milestone10BApiIntegrationTest.java` (Added — 10B)
- `backend/src/test/java/com/kisannexus/authorization/Milestone10CBusinessCorrectnessIntegrationTest.java` (Added — 10C)
- `backend/src/test/java/com/kisannexus/authorization/Milestone10DRemainingWorkflowsIntegrationTest.java` (Added — 10D)

- `backend/src/main/java/com/kisannexus/finance/FinancialDisputeRepository.java` (10A.2)
- `backend/src/main/java/com/kisannexus/farmers/FarmerStage7Controller.java` (10B.5)
- `backend/src/main/java/com/kisannexus/buyers/BuyerStage7Controller.java` (10B.5)
- `backend/src/main/java/com/kisannexus/common/storage/PrivateStorageService.java` (10B.5)
- `backend/src/main/java/com/kisannexus/common/exception/ErrorResponse.java` (10B.6)
- `backend/src/main/java/com/kisannexus/common/exception/GlobalExceptionHandler.java` (10B.6)
- `backend/src/main/java/com/kisannexus/security/RestAuthenticationEntryPoint.java` (10B.6)
- `backend/src/main/java/com/kisannexus/security/RestAccessDeniedHandler.java` (10B.6)
- `frontend/src/app/farmer/harvest/VerifiedHarvestModule.tsx` (10D.2)
- `frontend/src/app/farmer/supply/FarmerSupply.tsx` (10A.4)
- `frontend/src/app/farmer/supply/[id]/SupplyDetailView.tsx` (10A.4, 10C.3)
- `frontend/src/app/farmer/supply/add/AddFarmerSupply.tsx` (10A.4, 10C.3, 10D.1, 10D.2)
- `frontend/src/app/farmer/crops/FarmerCropsModule.tsx` (10C.3)
- `frontend/src/app/farmer/matches/FarmerMatches.tsx` (10D.4)
- `frontend/src/app/farmer/matches/[id]/MatchDetailModule.tsx` (10C.6, 10D.4, 10D.5)
- `frontend/src/app/farmer/requirements/[id]/RequirementDetailModule.tsx` (10C.6, 10D.5)
- `frontend/src/app/farmer/orders/FarmerOrders.tsx` (10D.6)
- `frontend/src/app/farmer/orders/[id]/OrderDetailModule.tsx` (10D.7)
- `frontend/src/app/farmer/logistics/DeliveryTrackingModule.tsx` (10D.7)
- `frontend/src/app/farmer/logistics/issues/DeliveryIssuesModule.tsx` (10B.3, 10D.7)
- `frontend/src/app/farmer/logistics/preparation/OrderPreparationModule.tsx` (10B.4)
- `frontend/src/app/farmer/messages/MessagesModule.tsx` (10B.2, 10D.7)
- `frontend/src/app/farmer/support/SupportTicketsModule.tsx` (10D.7)
- `frontend/src/app/farmer/transactions/TransactionsModule.tsx` (10B.1)
- `frontend/src/app/farmer/settlements/SettlementsModule.tsx` (10B.2)
- `frontend/src/app/farmer/refunds/RefundsDisputesModule.tsx` (10B.2)
- `frontend/src/components/farmer/MarketplaceUi.tsx` (10C.3, 10C.6, 10D.5)
- `frontend/src/components/farmer/OrdersFulfilmentUi.tsx` (10B.3, 10D.6)
- `frontend/src/components/farmer/Stage3Helpers.tsx` (10C.3)
- `frontend/src/components/farmer/VerifiedHarvestCapturePanel.tsx` (10D.2, 10D.3)
- `frontend/src/lib/api/apiClient.ts` (10B.2, 10D.7)
- `frontend/src/lib/api/apiError.ts` (10B.6)
- `frontend/src/lib/api/fileDownload.ts` (Added — 10D.7)
- `frontend/src/lib/buyerPortalApi.ts` (10C.5)
- `frontend/src/lib/buyerStage4Api.ts` (10B.2)
- `frontend/src/lib/farmerStage4Api.ts` (10C.3)
- `frontend/src/lib/farmerStage5Api.ts` (10C.3, 10D.2, 10D.3)
- `frontend/src/lib/farmerStage6Api.ts` (10C.3)
- `frontend/src/lib/farmerStage7Api.ts` (10B.3, 10B.4, 10D.6, 10D.7)
- `frontend/src/lib/farmerStage8Api.ts` (10B.1, 10B.2)
- `frontend/src/lib/farmerStage9Api.ts` (10B.2, 10D.7)
- `frontend/src/lib/quantityUnits.ts` (Added — 10C.3, 10C.6)
- `frontend/src/types/auth.ts` (10B.6)
- `frontend/messages/en.json`, `hi.json`, `mr.json` (10A.4, 10B.3, 10C.3, 10D.6)
- `frontend/tsconfig.test.json` (10C.3)
- `frontend/tests/apiClientAndSession.test.ts` (10B unit tests added)
- `frontend/tests/milestone10C.test.ts` (Added — 10C unit tests)
- `frontend/tests/milestone10D.test.ts` (Added — 10D unit tests)

---

## 3. Database & Storage Limitations

- **Schema changes:** None (`0` DDL changes; `BuyerRequirement` entity columns for `10C.5` already existed and `ShipmentEventType.PICKUP_SCHEDULED` uses `@Enumerated(EnumType.STRING)`).
- **Local Filesystem Storage & Unverified Live Environments:** `PrivateStorageService` stores uploaded evidence, proofs, and attachments on local disk (`app.storage.private-dir`). Durable cloud object storage migration remains deferred to **Milestone 16**. Production Neon PostgreSQL connectivity and interactive browser E2E testing were not run (`NOT EXECUTED`).
