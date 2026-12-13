# Milestone 10 — Test Report (Phases 10A, 10B, 10C & 10D)

**Date:** 2026-12-13  
**Scope:** Full Milestone 10 (`10A`–`10D`) Verification & Regression Testing  

---

## 1. Execution Summary

| Suite | Command | Scope | Total | Passed | Failed | Skipped | Exit |
|---|---|---|---|---|---|---|---|
| Backend Full Suite (`test` H2 profile) | `Set-Location "backend"; mvn test` | Unit + MockMvc Integration (`10A`–`10D` + Auth/Stages 3–10) | `139` | `139` | `0` | `0` | `0` (`BUILD SUCCESS`, `56.380 s`) |
| Frontend Unit & Security Tests | `Set-Location "frontend"; npm test` | Auth/API client, `quantityUnits`, `fileDownload`, static security scan | `23` | `23` | `0` | `0` | `0` |
| Frontend i18n Parity & Key Coverage | `Set-Location "frontend"; npm run test:i18n` | `en.json`, `hi.json`, `mr.json` parity & `t(...)` key coverage | `4` | `4` | `0` | `0` | `0` |
| Frontend TypeScript Check | `Set-Location "frontend"; npx tsc --noEmit` | Full Next.js + portal static type safety | — | Pass | `0` | — | `0` |

---

## 2. Phase 10A–10C Regression Results (Inside Full Run)

- `Milestone10ASecurityAndDataIntegrityIntegrationTest` (`10A.1`–`10A.5`, updated for mandatory `challengeNonce`): **`5/5` passed** (`2.237 s`).
- `Milestone10BApiIntegrationTest` (`10B.1`–`10B.6`): **`4/4` passed** (`1.269 s`).
- `Milestone10CBusinessCorrectnessIntegrationTest` (`10C.1`–`10C.6`): **`6/6` passed** (`1.194 s`).
- `UnitConverterTest` (`10C.3`): **`2/2` passed** (`0.005 s`).
- `PrivateStorageServiceTest` (`10B.5`): **`2/2` passed** (`0.045 s`).
- `SupplyStage5IntegrationTest`: **`1/1` passed** (`0.208 s`).
- `FarmerStage7IntegrationTest`: **`1/1` passed** (`0.223 s`).

---

## 3. Phase 10D Test Coverage Breakdown

### Backend Integration Tests (`Milestone10DRemainingWorkflowsIntegrationTest` — `6/6` passed in `1.161 s`)
1. `test10D1_customProductNamePreservedOverCatalogFirstOptionAndStaleProductId`:
   - Verifies custom produce names persist unchanged whether submitted without `productId` or with a stale catalog `productId`, while selecting an explicit catalog `productId` resolves the catalog product (`201 Created`).
2. `test10D2_captureSessionSupplyBindingNonceValidationAndReplayRejection`:
   - Verifies session creation without `supplyListingId` returns `400`, submitting Supply A's session+nonce against Supply B returns `403`, missing/mismatched `challengeNonce` returns `400`, matching submission succeeds (`201`), and replay of the consumed session/nonce returns `400`.
3. `test10D3_mixedCameraAndUploadBatchPreservesIndividualMetadataAndValidatesTimestamps`:
   - Rejects future captured timestamps (`400`); verifies mixed batch (`CAMERA_CAPTURE` + `FILE_UPLOAD` with distinct timestamps) saves individual `evidenceSource` values and keeps `trustSignals.cameraCaptureEvidenceRecorded = true` (`201`).
4. `test10D4_expiredAndExhaustedMatchesBecomeExpiredAndNonActionableWithoutDeletingHistory`:
   - Verifies exhausted-supply matches are omitted from actionable dashboard cards, transition to `MatchStatus.EXPIRED` on detail view while preserving historical DB records, and cannot be used to create new offers (`400`/`409`).
5. `test10D5_formalOfferCreationValidatesRelationshipsAndPreventsDuplicateSubmissions`:
   - Verifies `POST /api/farmer/stage7/offers` validates matching crop (`400` on mismatch), supply ownership (`403` cross-farmer), persists formal farmer offer (`201`) visible to buyer `GET /api/buyer/stage7/offers`, and blocks duplicate active submissions (`409 Conflict`).
6. `test10D6_and_10D7_orderLifecycleSyncAndAuthorizedPrivateDownloads`:
   - Verifies `PUT /api/farmer/stage7/orders/{id}/pickup` emits `ShipmentEventType.PICKUP_SCHEDULED` (not `PICKUP_STARTED`), `DELIVERED` milestone advances `Order` & `Shipment` with PDF proof, backward `PICKED_UP` milestone or backward pickup scheduling after `DELIVERED` fails (`409`), and `GET /api/farmer/stage7/orders` counts `ON_HOLD` in `attentionRequired`.
   - Verifies `GET` binary downloads for delivery proof, issue evidence, conversation message attachment, and support ticket reply attachment return `200 OK` (`application/pdf`) for owning Farmer A, `403 Forbidden` for outsider Farmer B, and `401 Unauthorized` unauthenticated.

### Frontend Tests (`frontend/tests/milestone10D.test.ts` — included in `23/23` passed)
- Verified `extractDownloadFilename` strips path-traversal prefixes (`../../secret/proof.pdf` -> `proof.pdf`) and handles missing `Content-Disposition` fallbacks cleanly.
- Verified `downloadAuthenticatedAttachment` routes binary requests through `apiClient.requestBlob` compatibility fetcher and propagates `403` `ApiError` cleanly.

---

## 4. Verification Matrix & Explicit Environment Limitations

| Layer | Executed | Result |
|---|---|---|
| Backend Unit & MockMvc Integration (`test` H2 profile) | Yes (`mvn test`) | Verified (`139/139`) |
| Frontend Unit, Download Helper, Security Scan & i18n | Yes (`npm test`, `npm run test:i18n`, `tsc --noEmit`) | Verified (`23/23`, `4/4`, `exit 0`) |
| Live Neon PostgreSQL Database | **No (`NOT EXECUTED`)** | Production DB queries/migrations untested in this workspace |
| Live Interactive Browser E2E (`Next.js` + `Spring Boot`) | **No (`NOT EXECUTED`)** | Rendered UI mouse/DOM/file-download clicks untested in live browser |
| Durable Cloud Object Storage (Render / S3) | **No (`DEFERRED`)** | Deferred to **Milestone 16**; local `./uploads/private` is ephemeral |
