# Kisan Nexus — Milestone 9: Frontend–Backend Integration Baseline (`docs/FRONTEND_BACKEND_INTEGRATION_BASELINE.md`)

**Milestone:** Milestone 9 — System Integration Foundation  
**Purpose:** Evidence-based baseline assessment across Frontend (Farmer Portal), Backend (Spring Boot REST APIs), Authentication/Authorization, and Neon PostgreSQL Database before executing Milestone 10 remediation.

---

## 1. Milestone Objective

Establish an accurate, read-only, source-verified integration baseline connecting:
1. Next.js Farmer Portal (`58` routes under `frontend/src/app/farmer/**/page.tsx`).
2. Spring Boot REST APIs (`30` total backend controllers; `10` active Farmer-used controllers + `2` legacy unused controllers).
3. Existing JWT + HttpOnly refresh-cookie authentication & RBAC authorization system.
4. PostgreSQL / Neon persistence layer (`database/migrations/001`–`017`).

---

## 2. Existing System Architecture

- **Frontend (`frontend/`):** Next.js `16.4.6` (App Router), React `19.2.8`, TypeScript `5`, Tailwind CSS v4, custom i18n (`en`, `hi`, `mr`), memory-only `tokenStore`, single-flight `apiClient`, and same-origin BFF proxy (`/api/[...path]/route.ts` → `proxyHandler.ts`).
- **Backend (`backend/`):** Spring Boot `4.1.1` (Java `25`), Spring Security, Spring Data JPA/Hibernate (`open-in-view=false`), JJWT `0.12.6`, `PrivateStorageService` (`./uploads/private`).
- **Database (`database/`):** PostgreSQL 18 migrations `001`–`017` + `001_reference_products.sql`. Production targets Neon PostgreSQL via env vars (`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`).
- **Auxiliary (`ai_service/`):** FastAPI service exists in repo; not integrated into Farmer Portal request flows.

---

## 3. Overall Integration Health Summary

| Area | Status | Findings | Required Action |
|---|---|---|---|
| **API clients** | **PARTIALLY VERIFIED** | `apiClient` + `proxyHandler` verified by 15/15 passing frontend tests. However, `TransactionsModule` CSV export bypasses `apiClient` via raw `fetch()`, `POST`/`PATCH` mutations do not auto-retry after 401 refresh, and 4 Stage wrappers rethrow stripped error classes. | Route CSV export through `apiClient.requestBlob`; support safe refresh-retry on mutations; consolidate duplicate error wrappers. |
| **Page-to-endpoint mapping** | **VERIFIED** | 57 of 58 Farmer routes trace to real Spring Boot endpoints; 1 route (`/farmer/logistics/centres`) is a static `PlannedModuleView` placeholder; `POST /api/farmer/stage7/offers` & `GET .../delivery-proof` are unused by UI; missing download endpoints for issue evidence & chat/ticket attachments. | Implement `/farmer/logistics/centres`, wire unused Stage 7 endpoints, and add attachment download endpoints. |
| **DTO contracts** | **FAILED** | Confirmed runtime crashes & data defects: `OrderIssueCategory` mismatch, `QualityGrade` `"PREMIUM"` mismatch, `QuantityUnit` 3-vs-8 mismatch, `FarmerPortalService` wrong `verificationStatus`/`profileCompletionPct`/`settlementsSupported=false`/status omissions, `discoverBuyers` inverted `verifiedFirst` sort, `BuyerRequirement` missing matching fields. | Fix all P1 contract mismatches in Milestone 10 (see `API_INTEGRATION_AUDIT.md`). |
| **Enum consistency** | **FAILED** | 4 invalid `OrderIssueCategory` strings + `"PREMIUM"` fail Jackson `400`; `FarmingType`, `VerificationStatus`, `OrderStatus`, `SupplyStatus`, `RequirementStatus`, and Stage 8/9 enums render raw uppercase codes or raw i18n keys in UI. | Align all TS/UI enum literals with Java enums and complete `en`/`hi`/`mr` translation dictionaries. |
| **Authentication** | **VERIFIED** | Memory-only access JWT (`15m`), `PRE_AUTH` isolation (`5m`), `HttpOnly` `KISAN_REFRESH_TOKEN` cookie (`14d` rolling / `30d` absolute), SHA-256 hash persistence, single-use rotation, and reuse detection intact. Minor gap: `changePassword` leaves `RefreshToken` rows unrevoked; `POST`/`PATCH` lack 401 retry. | Preserve core auth intact; revoke `RefreshToken` rows in `CommunicationAndAccountService.changePassword`; fix `apiClient` mutation retry. |
| **Authorization** | **PARTIALLY VERIFIED** | `SecurityConfig` (`/api/farmer/**` → `ROLE_FARMER`), `DomainIdentityResolver`, `@supplyGuard`, `@orderGuard` properly isolate core farmer data. **3 ownership gaps** allow linking arbitrary `supplyListingId`/`orderId`/`paymentId`/`relatedOrderId` in conversations, disputes, and tickets. | Add strict ownership/participation checks in `CommunicationAndAccountService` & `FinanceService`. |
| **Resource ownership** | **PARTIALLY VERIFIED** | `Farmer`, `FarmerFarm`, `FarmerCrop`, `VerificationDocument`, `SupplyListing`, `BuyerOffer`, `Order`, `Payment`, `PayoutAccount` enforce farmer ownership on read/write/delete; foreign-ref links in `startOrGetConversation`, `createDispute`, `createTicket` lack ownership validation. | Enforce ownership on all foreign-key references supplied by clients. |
| **Database connectivity** | **PARTIALLY VERIFIED** | Config (`application.properties`, `application-prod.properties`, `.env.example`) and SQL migrations `001`–`017` verified; local `backend/.env` targets `LOCALHOST`. Live Neon connection & staging behavior not executed in read-only audit. | Tune HikariCP for Neon serverless and run controlled non-destructive smoke tests on a Neon staging branch. |
| **CRUD persistence** | **NOT TESTED** | Source code implements real JPA CRUD across all Stage 4–9 tables; however, live PostgreSQL/Neon CRUD and backend Maven H2 tests (`mvnw.cmd`/`mvn` timed out in sandbox) did not complete in this session. | Run full `./mvnw test` + controlled CRUD/restart smoke test in local/staging environment. |
| **Transactions** | **FAILED** | `FinanceService.getFarmerEarningsOverview` is `@Transactional(readOnly = true)` yet calls `feeConfigRepository.save(c)` when `"DEFAULT"` fee config is missing. N+1 queries and in-memory filtering present in `FarmerMarketplaceService`. | Remove `readOnly = true` or pre-seed `"DEFAULT"` fee config; optimize `FarmerMarketplaceService` queries. |
| **Error handling** | **PARTIALLY VERIFIED** | `GlobalExceptionHandler` handles 10 exception types with `{"message": "..."}`, while `apiError.ts` expects `errors[]` for `fieldErrors` (always `{}`). Unhandled Jackson enum errors, upload size errors, `404`s, and `500`s fall back to Spring `/error`. Several Stage 9 UI actions lack `try/catch`. | Standardize `ErrorResponse` (`status`, `code`, `message`, `fieldErrors`) safely without breaking existing `message` readers; add missing exception handlers and UI `try/catch`. |

---

## 4. Detailed Baseline Breakdown

### 4.1 Frontend Integration Status
- **Pages Inspected:** **58** `page.tsx` routes + `FarmerLayout.tsx` + `FarmerPortalGate.tsx` + `PlannedModuleView.tsx` + `8` shared Farmer component files + `7` Farmer API client files.
- **Working Baseline:** Auth guard (`RequireAuth`), sidebar navigation (`farmerNavigation.ts`), BFF proxy (`proxyHandler.ts`), and Stage 4–9 UI modules load real API responses.
- **Defects Blocking Production Readiness:** `OrderIssueCategory` and `QualityGrade` (`"PREMIUM"`) runtime `400` errors, PDF upload mismatches, `FarmerMatches` keystroke `refresh=true` storm, `TransactionsModule` raw `fetch()`, `/farmer/logistics/centres` placeholder, missing `submitFarmerOffer` UI, raw enum/i18n fallback strings, and ignored `UserPreference` / `NotificationPreference` toggles.

### 4.2 Authentication & Authorization Status
- **Core Auth System (Milestone 3–6):** **Healthy & Preserved.** No Farmer-specific business logic pollutes the core auth stack; `tokenStore` stays strictly in RAM; `frontend` unit suite (`npm test`) verified **15/15** auth/proxy/security checks.
- **Integration Gaps:** `apiClient` `POST`/`PATCH` 401 retry behavior, `TransactionsModule` raw `fetch()`, `changePassword` not revoking `RefreshToken` rows, and 3 unvalidated foreign-ID attachment paths (`INT-P0-01`..`INT-P0-03`).

### 4.3 API Contract & Error-Handling Status
- **Contract Alignment:** Majority of URL paths and field names match, **except** the `P0`/`P1` mismatches documented in `docs/API_INTEGRATION_AUDIT.md` (Sections 6–7) and `docs/API_CONTRACT_DOCUMENTATION.md`.
- **Error Payload Alignment:** Existing `ErrorResponse` only returns `{"message": "..."}`. Adopting the proposed structured error payload (`timestamp`, `status`, `error`, `code`, `message`, `path`, `fieldErrors`) is **backward-compatible** because `apiError.ts:extractErrorMessage` reads `record.message` first, provided `message` remains populated and `apiError.ts:extractFieldErrors` is later updated to read `fieldErrors` (or `errors`).

### 4.4 Database Connectivity & Persistence Status
- **PostgreSQL / Neon Config:** Ready via environment variables (`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`); `open-in-view=false` enabled.
- **Ephemeral File Risk:** `PrivateStorageService` stores uploads in `./uploads/private`, which does not survive Render container restarts.
- **Cross-Portal Blockers Affecting DB State:** Admin lacks Farmer verification, Farmer document review, and deactivation review endpoints; Buyer frontend lacks Stage 6–9 interactive UI; `faqs` and `demand_forecasts` start empty on fresh DBs.

---

## 5. Summary of P0–P3 Findings

Full issue details, line numbers, impact, dependencies, and solutions are in **`docs/API_INTEGRATION_AUDIT.md` Section 11**:

- **P0 — Critical (4 issues):** `INT-P0-01` (unvalidated conversation listing/order link), `INT-P0-02` (unvalidated dispute paymentId link), `INT-P0-03` (unvalidated ticket orderId link), `INT-P0-04` (`DRAFT -> AVAILABLE` verification bypass).
- **P1 — High (14 issues):** `INT-P1-01` (`OrderIssueCategory` mismatch), `INT-P1-02` (`"PREMIUM"` grade crash), `INT-P1-03` (PDF uploads rejected by `storeHashedImage`), `INT-P1-04` (`TransactionsModule` raw `fetch()`), `INT-P1-05` (`POST`/`PATCH` 401 retry), `INT-P1-06` (write inside `readOnly` tx in `FinanceService`), `INT-P1-07` (`FarmerPortalService` hardcoded `settlementsSupported=false`/wrong verification/profile completion/status sets), `INT-P1-08` (unit conversion & 8-unit gaps), `INT-P1-09` (inverted `verifiedFirst` sort), `INT-P1-10` (Buyer requirement DTO missing matching fields), `INT-P1-11` (`GlobalExceptionHandler` gaps & `fieldErrors`), `INT-P1-12` (`logistics/centres` placeholder), `INT-P1-13` (missing attachment/proof download endpoints), `INT-P1-14` (missing Admin farmer/doc/deactivation endpoints & Buyer Stage 6–9 UI).
- **P2 — Medium (8 issues):** `INT-P2-01` (`FarmerMatches` `refresh=true` per keystroke), `INT-P2-02` (raw enums & missing i18n keys), `INT-P2-03` (dead `UserPreference`/`NotificationPreference`), `INT-P2-04` (`totalEligibleAmount` always 0 & missing payout verification check), `INT-P2-05` (`AddFarmerSupply` `productOptions[0]` bug & capture `key`), `INT-P2-06` (duplicate error wrappers & legacy controllers), `INT-P2-07` (`submitFarmerOffer` unused + `changePassword` refresh tokens), `INT-P2-08` (milestone/order status sync & `PICKUP_STARTED` bug).
- **P3 — Low (2 issues):** `INT-P3-01` (empty `faqs`/`demand_forecasts` & hardcoded `false` external flags), `INT-P3-02` (hardcoded `"en-IN"`/`"INR"` & missing `try/catch`).

---

## 6. Critical Dependencies & Recommended Implementation Order

1. **Milestone 10A (Security, Transactions & Critical Contracts — P0 + Core P1):**
   - Fix `INT-P0-01`..`INT-P0-04` (ownership checks + supply verification bypass).
   - Fix `INT-P1-01`..`INT-P1-06` (`OrderIssueCategory`, `"PREMIUM"` grade, PDF `storeDocument`, `TransactionsModule` `apiClient.requestBlob`, `apiClient` retry, `FinanceService` `readOnly` tx).
   - Fix `INT-P1-07`..`INT-P1-11` (`FarmerPortalService` real settlements/verification/completion/statuses, unit conversions, `verifiedFirst` sort, Buyer requirement DTO fields, `GlobalExceptionHandler` standardization).
2. **Milestone 10B (Missing Flows, Performance & Localization — P1/P2):**
   - Fix `INT-P2-01`, `INT-P2-02`, `INT-P2-05`, `INT-P2-07`, `INT-P2-08` (`FarmerMatches` manual evaluate, complete `en`/`hi`/`mr` enum maps, `submitFarmerOffer` UI, milestone status sync, `changePassword` token revocation).
   - Add attachment download endpoints (`INT-P1-13`).
3. **Milestone 11 (Cross-Portal Completion, Persistence Hardening & External Integrations — Remaining P1/P2/P3):**
   - Implement Collection Centres DB/API (`INT-P1-12`), Admin Farmer/Document/Deactivation & Stage 8/9 UI + Buyer Stage 6–9 UI (`INT-P1-14`), preference enforcement (`INT-P2-03`), settlement eligibility automation (`INT-P2-04`), FAQ seeding (`INT-P3-01`), HikariCP Neon tuning, Flyway adoption, and object storage migration.

---

## 7. Explicit List of Items Not Verified in This Session

1. **Live Neon PostgreSQL Connection & Query Execution:** Not tested (audit was strictly read-only; local `backend/.env` points to `LOCALHOST`).
2. **Backend JUnit / H2 Integration Suite Execution in Current Session:** `./mvnw.cmd test` and `mvn test -o` timed out in the sandbox without completing (`NOT TESTED` live in this session; existing Surefire XML files from prior runs exist in `backend/target/surefire-reports/`).
3. **Live Browser End-to-End Flow Execution:** Not run against live Next.js + Spring Boot + PostgreSQL servers in this read-only audit.
4. **Live Brevo OTP, External Mandi Price Feeds, Payment Gateway Webhooks, SMS/Push Delivery:** `UnconfiguredPaymentGatewayProvider` and SMS/Push flags are unconfigured/disabled in the codebase (`NOT APPLICABLE` / `NOT TESTED` live).
5. **Render Ephemeral Storage Behavior & Restart Persistence:** Identified via inspection of `PrivateStorageService.java` (`./uploads/private`); not tested on Render.

---

## 8. Final Acceptance Assessment

**Milestone 9 Status: COMPLETE (Audit & Baseline Established — Code Untouched)**

- All **58** Farmer Portal routes, **7** Farmer API modules, **12** Farmer/Shared backend controllers (`10` active + `2` legacy), **45** backend enums, authentication/RBAC guards, database configs/migrations, and error handlers were audited without modifying application code, DTOs, schemas, or dependencies.
- **Deliverables Created:**
  1. `docs/API_INTEGRATION_AUDIT.md`
  2. `docs/API_CONTRACT_DOCUMENTATION.md`
  3. `docs/DATABASE_CONNECTIVITY_REPORT.md`
  4. `docs/FRONTEND_BACKEND_INTEGRATION_BASELINE.md`
- **Readiness Gate:** Application code remediation should proceed into **Milestone 10** only after user review and approval of the P0/P1 findings in this baseline.
