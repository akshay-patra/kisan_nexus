# Milestone 10 — Task Status & Remaining Issues (After Phase 10D)

**Updated:** 2026-12-13  

---

## 1. Milestone 10 Task Classification

| Task | Description | Status | Notes |
|---|---|---|---|
| **10A.1** | Conversation ownership & messaging permission enforcement | **COMPLETED AND VERIFIED** | Verified in `Milestone10ASecurityAndDataIntegrityIntegrationTest` |
| **10A.2** | Dispute payment ownership, state & duplicate prevention | **COMPLETED AND VERIFIED** | Verified in `Milestone10ASecurityAndDataIntegrityIntegrationTest` |
| **10A.3** | Support ticket `relatedOrderId` ownership check | **COMPLETED AND VERIFIED** | Verified in `Milestone10ASecurityAndDataIntegrityIntegrationTest` |
| **10A.4** | Supply verification lifecycle closure & UI update | **COMPLETED AND VERIFIED** | Verified in `Milestone10ASecurityAndDataIntegrityIntegrationTest` & `SupplyStage5IntegrationTest` |
| **10A.5** | Password-change refresh-token revocation | **COMPLETED AND VERIFIED** | Verified in `Milestone10ASecurityAndDataIntegrityIntegrationTest` |
| **10B.1** | Transactions CSV export via shared `apiClient.requestBlob` | **COMPLETED AND VERIFIED** | Verified in `Milestone10BApiIntegrationTest` & `apiClientAndSession.test.ts` |
| **10B.2** | Safe refresh/retry audit & Stage 8/9 `idempotencyKey` propagation | **COMPLETED AND VERIFIED** | Verified in `Milestone10BApiIntegrationTest` & `apiClientAndSession.test.ts` |
| **10B.3** | `OrderIssueCategory` frontend/backend/i18n alignment | **COMPLETED AND VERIFIED** | Verified in `Milestone10BApiIntegrationTest` & `npx tsc --noEmit` |
| **10B.4** | `QualityGrade` `"PREMIUM"` removal & A/B/C validation | **COMPLETED AND VERIFIED** | Verified in `Milestone10BApiIntegrationTest` & `OrderPreparationModule.tsx` |
| **10B.5** | Safe PDF upload (magic bytes, MIME, size, SHA-256) & retrieval | **COMPLETED AND VERIFIED** | Local disk storage tested (`10B.5`); Render durable cloud storage deferred to **Milestone 16** |
| **10B.6** | Error response consistency (`ErrorResponse`, handlers, `apiError.ts`) | **COMPLETED AND VERIFIED** | Verified across `400`/`401`/`403`/`404`/`409`/`413`/`500` in backend & frontend tests |
| **10C.1** | Dashboard settlements, Stage 7 order statuses, listing verification & profile completeness | **COMPLETED AND VERIFIED** | Verified in `Milestone10CBusinessCorrectnessIntegrationTest` |
| **10C.2** | Read-only transaction DB write removal (`FinanceService` + `PlatformFeeConfigInitializer`) | **COMPLETED AND VERIFIED** | Verified in `Milestone10CBusinessCorrectnessIntegrationTest` |
| **10C.3** | 8-unit dimension-aware conversion rules (`UnitConverter`, `quantityUnits.ts`, Stage 4/5/6/i18n) | **COMPLETED AND VERIFIED** | Verified in `UnitConverterTest`, `Milestone10CBusinessCorrectnessIntegrationTest`, `milestone10C.test.ts` & `npm run test:i18n` |
| **10C.4** | `discoverBuyers` `verifiedFirst` comparator fix | **COMPLETED AND VERIFIED** | Verified in `Milestone10CBusinessCorrectnessIntegrationTest` |
| **10C.5** | `BuyerRequirement` missing fields (`varietyPreference`, `packagingRequirements`, `deliveryOrPickupMode`, `expiresAt`, `currency`) | **COMPLETED AND VERIFIED** | Verified in `Milestone10CBusinessCorrectnessIntegrationTest` |
| **10C.6** | Inquiry unit price conversion, compatible default qty (`Math.min` fix) & `OPEN`/`PARTIALLY_FULFILLED` gating | **COMPLETED AND VERIFIED** | Verified in `Milestone10CBusinessCorrectnessIntegrationTest` & `milestone10C.test.ts` |
| **10D.1** | Custom product name override fix (`AddFarmerSupply.tsx`, `SupplyStage5Service`) | **COMPLETED AND VERIFIED** | Verified in `Milestone10DRemainingWorkflowsIntegrationTest` & `npx tsc --noEmit` |
| **10D.2** | Capture session binding & single-use `challengeNonce` integrity | **COMPLETED AND VERIFIED** | Verified in `Milestone10DRemainingWorkflowsIntegrationTest` & `SupplyStage5IntegrationTest` |
| **10D.3** | Mixed camera & file upload batch per-item source/timestamp integrity | **COMPLETED AND VERIFIED** | Verified in `Milestone10DRemainingWorkflowsIntegrationTest` |
| **10D.4** | Expired, exhausted & cancelled match restrictions without deleting history | **COMPLETED AND VERIFIED** | Verified in `Milestone10DRemainingWorkflowsIntegrationTest` |
| **10D.5** | Formal Farmer offer integration (`SendFormalOfferPanel`, `OfferManagementService`) | **COMPLETED AND VERIFIED** | Verified in `Milestone10DRemainingWorkflowsIntegrationTest` & `FarmerStage7IntegrationTest` |
| **10D.6** | Order lifecycle sync (`PICKUP_SCHEDULED`, milestone guards, Stage 7 summaries) | **COMPLETED AND VERIFIED** | Verified in `Milestone10DRemainingWorkflowsIntegrationTest` |
| **10D.7** | Private attachment download UI (delivery proof, issue evidence, chat & ticket attachments) | **COMPLETED AND VERIFIED** | Verified in `Milestone10DRemainingWorkflowsIntegrationTest` & `milestone10D.test.ts` |

---

## 2. Production / Environment Dependencies Remaining

- **Milestone 16 — Persistent Cloud Object Storage (Deferred):** `PrivateStorageService` persists uploaded evidence, proofs, and attachments to local disk (`./uploads/private`). Ephemeral container filesystems (e.g., Render) will not retain uploaded files across restarts or redeploys until migrated to S3-compatible object storage.
- **Live Neon PostgreSQL Database (`NOT VERIFIED`):** All Milestone 10 persistence tests executed against the isolated in-memory H2 PostgreSQL-mode test profile (`application-test.properties`); production Neon connectivity and schema state remain untested here.
- **Live Browser E2E Verification (`NOT VERIFIED`):** Frontend verification covered `tsc --noEmit`, headless `npm test` (`23/23`), and `npm run test:i18n` (`4/4`); interactive browser click/camera/file-download runs against live Spring Boot + Next.js servers were not executed.
- **Future Milestones (Out of Scope for Milestone 10):** Full Buyer Portal completion, Admin Portal moderation extensions, live payment gateway settlement webhooks, SMS/push delivery, and deployment hardening remain assigned to subsequent milestones.
