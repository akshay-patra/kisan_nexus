# Milestone 10 — Security & Data Integrity Fix Report (Phases 10A, 10B, 10C & 10D)

**Scope Covered:** Phase 10A (`10A.1`–`10A.5`) + Phase 10B (`10B.2`, `10B.5`, `10B.6`) + Phase 10C (`10C.1`–`10C.6`) + Phase 10D integrity (`10D.2`–`10D.7`)  
**Status:** Verified via `139/139` backend tests + `23/23` frontend unit tests + `4/4` i18n tests  

---

## Summary of Phase 10A Fixes (Verified Non-Regressed)
- `10A.1` Conversation ownership & `allowBuyerMessages` enforcement (`CommunicationAndAccountService.startOrGetConversation`, `sendMessage`).
- `10A.2` Dispute payment ownership, exact order match, permitted states & duplicate prevention (`FinanceService.createDispute`, `FinancialDisputeRepository`).
- `10A.3` Support ticket `relatedOrderId` validation via `OrderGuard` (`CommunicationAndAccountService.createTicket`).
- `10A.4` Supply verification lifecycle integrity (`SupplyStage5Service`, Farmer supply UI).
- `10A.5` Password-change refresh-token session revocation (`CommunicationAndAccountService.changePassword` -> `RefreshTokenService.revokeAllUserSessions`).

---

## Phase 10B Security & Integrity Hardening

### 10B.2 — Unsafe Mutation Auto-Retry Elimination
- **Vulnerability / Risk:** Explicitly passing `retryAfterRefresh: true` on non-idempotent `POST` creation operations (`uploadBuyerDocument`, `createBuyerAddress`, `requestBuyerDeactivation` in `buyerStage4Api.ts`) could duplicate resource creation after a 401 refresh, and Stage 8/9 calls lacked client-generated idempotency keys.
- **Correction:** Removed `retryAfterRefresh: true` from non-idempotent `POST` creation methods; added `createIdempotencyKey` and propagated `idempotencyKey` in `farmerStage8Api.ts` (`requestFarmerSettlement`, `requestFarmerRefund`), `farmerStage9Api.ts` (`sendFarmerMessage`), and pending submission refs (`SettlementsModule.tsx`, `RefundsDisputesModule.tsx`, `MessagesModule.tsx`). Verified `POST` and `PATCH` never auto-retry without opt-in.

### 10B.5 — Uploaded PDF / Attachment Validation, Magic Bytes & Authorized Download
- **Vulnerability / Risk:** Delivery proofs, issue evidence, and chat attachments rejected valid PDFs despite UI prompts (`storeHashedImage`), `PrivateStorageService` relied only on MIME/extension without validating file header magic bytes, `sendMessage` saved unsanitized client filenames, and issue evidence / chat / ticket attachments lacked authorized download endpoints.
- **Correction:**
  1. Added magic-byte signature validation (`%PDF-`, JPEG `FF D8 FF`, PNG `89 50 4E 47`, WEBP `RIFF....WEBP`) in `PrivateStorageService.validateMagicBytes`, SHA-256 hashing via `storeHashedDocument`, and 6 MB size checks.
  2. Sanitized filenames via `PrivateStorageService.sanitizeOriginalFileName` before persisting metadata (`sendMessage`, `replyToTicket`).
  3. Added authorized download endpoints verifying participant ownership (`FarmerStage7Controller`, `BuyerStage7Controller`, `FarmerStage9Controller`, `BuyerStage9Controller`) returning `Cache-Control: no-store` and sanitized `Content-Disposition`, never exposing storage keys or filesystem paths.

### 10B.6 — Sanitized Error Responses
- **Vulnerability / Risk:** Unhandled exceptions, malformed JSON/enums, type mismatches, and database integrity constraints lacked explicit `GlobalExceptionHandler` mappings, risking internal detail exposure or ambiguous `500` responses for client input errors.
- **Correction:** Added explicit mappings (`400`, `404`, `409`, `413`, `500` generic fallback) plus filter-level `401`/`403` structured `ErrorResponse` payloads with server-side logging only and zero stack-trace/SQL leaks.

---

## Storage Persistence Limitation Note

- Local disk storage (`PrivateStorageService`, `./uploads/private`) is non-durable across ephemeral Render deployments; persistent cloud object storage migration remains deferred to **Milestone 16**.

---

## Phase 10C Data & Transaction Integrity Notes

- **10C.2 Read-Only Transaction Safety:** Removed write side-effects (`feeConfigRepository.save`) from `@Transactional(readOnly = true)` methods in `FinanceService`; `"DEFAULT"` configuration initializes only inside write transactions (`PlatformFeeConfigInitializer`, `requestSettlement`, `updatePlatformFeeConfig`, `ensureInvoiceForOrder`).
- **10C.3 / 10C.6 Dimension & Inquiry Enforcement:** Enforced dimension compatibility (`KG`/`QUINTAL`/`TON`, `PIECE`/`DOZEN`, `LITRE`, `BAG`, `BOX`) and `OPEN` / `PARTIALLY_FULFILLED` non-expired requirement checks authoritatively on the backend (`UnitConverter`, `FarmerMarketplaceService.submitInquiry`), preventing cross-dimension unit price corruption or closed-requirement inquiries even if client validation is bypassed.

---

## Phase 10D Workflow & Verification Integrity Notes

- **10D.2 Capture Session Binding & Single-Use Nonce:** Required capture sessions to bind explicitly to an owned `supplyListingId`, validated exact single-use `challengeNonce` equality inside `SupplyStage5Service.submitCaptureEvidence`, and blocked reuse/cross-supply replay (`400`/`403`).
- **10D.3 Metadata Validation:** Validated per-file `fileSources` (`CAMERA_CAPTURE` / `FILE_UPLOAD`) and `fileCapturedAts` against future clock skew (`>5 min`) and session creation time for live camera frames so frontend flags cannot spoof live evidence metadata.
- **10D.4 / 10D.5 / 10D.6 Authoritative State & Ownership Checks:** Enforced product/unit/expiry/ownership/duplicate checks on formal offers (`OfferManagementService.submitFarmerOffer`), blocked expired/exhausted matches (`SupplyMatchingService`), and rejected invalid/backward order/shipment transitions (`FarmerOrderFulfilmentService.schedulePickup`, `recordDeliveryMilestone`).
- **10D.7 Authenticated Private Downloads:** All Farmer Portal attachment download links route through `apiClient.requestBlob` (`Authorization: Bearer` in memory), sanitize filenames without exposing backend paths, and revoke temporary object URLs immediately in `finally`.
