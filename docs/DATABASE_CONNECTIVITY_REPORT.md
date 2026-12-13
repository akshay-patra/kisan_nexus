# Kisan Nexus — Milestone 9: Database Connectivity & Persistence Report (`docs/DATABASE_CONNECTIVITY_REPORT.md`)

**Milestone:** Milestone 9 — System Integration Foundation  
**Scope:** Spring Boot JPA/Hibernate persistence layer, SQL migrations (`database/migrations/001`–`017`), reference seeds (`database/seed/`), Neon PostgreSQL production configuration, Farmer ownership queries, and transaction boundaries.  
**Verification Policy:** Strictly distinguishes **inspected source/config** from **tested live DB behavior**. No destructive commands were run and no Neon production records were read or altered.

---

## 1. Database Architecture

- **ORM & Driver:** Spring Boot Data JPA (`spring-boot-starter-data-jpa`, Hibernate ORM) with `org.postgresql:postgresql` (`backend/pom.xml:33-36, 66-70`) and `com.h2database:h2` scoped to `test` (`lines 87-91`).
- **Schema Evolution Strategy:** Manual, forward-only SQL migration scripts under `database/migrations/` (`001` through `017`) paired with Hibernate `spring.jpa.hibernate.ddl-auto=update` (`application.properties:12` and `application-prod.properties:4`). `database/README.md:19` explicitly notes that Flyway is deferred.
- **Seed Scripts:** `database/seed/001_reference_products.sql` seeds 8 reference agricultural products idempotently (`ON CONFLICT (name) DO NOTHING`). No other SQL seed files or Spring `CommandLineRunner` seeders exist.

---

## 2. Neon Connectivity Configuration

Inspected configuration files (values redacted per Rule 4):

1. **`backend/src/main/resources/application.properties` (`lines 5-16`):**
   - `spring.config.import=optional:file:.env[.properties],optional:file:backend/.env[.properties]`
   - `spring.datasource.url=${SPRING_DATASOURCE_URL:jdbc:postgresql://localhost:5432/kisan_nexus}`
   - `spring.datasource.username=${SPRING_DATASOURCE_USERNAME:postgres}`
   - `spring.datasource.password=${SPRING_DATASOURCE_PASSWORD:}`
   - `spring.jpa.open-in-view=false` (`line 15` — disables OSIV; prevents accidental lazy-loading queries in web controllers, requiring explicit fetch joins / transactional DTO mapping).
2. **`backend/src/main/resources/application-prod.properties` (`lines 1-4`):**
   - Disables SQL logging (`spring.jpa.show-sql=${SPRING_JPA_SHOW_SQL:false}`, `hibernate.format_sql=false`) and sets `spring.jpa.hibernate.ddl-auto=${SPRING_JPA_DDL_AUTO:update}`.
3. **`backend/.env.example` (`lines 38-43`):**
   - Documents Render production environment variables binding `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` to Neon PostgreSQL.
4. **Local `backend/.env` Inspection (key names & host type only):**
   - Present on disk with `SPRING_DATASOURCE_URL` targeting `LOCALHOST` (local PostgreSQL), not Neon.
5. **Connection Pool Configuration:**
   - No explicit `spring.datasource.hikari.*` tuning (`maximum-pool-size`, `connection-timeout`, `idle-timeout`, `max-lifetime`, `keepalive-time`) is configured in `application.properties` or `application-prod.properties`; Spring Boot relies on HikariCP defaults (default pool size 10, maxLifetime 30m).

---

## 3. Connection Verification Status

| Verification Stage | Status | Basis & Details |
|---|---|---|
| **Configuration Inspected** | **VERIFIED** | `application.properties`, `application-prod.properties`, `.env.example`, `pom.xml`, `database/migrations/001`–`017`, and `backend/.env` key presence inspected. |
| **Local PostgreSQL Connection Tested** | **NOT TESTED** | Not executed in this read-only audit (`backend/.env` targets `LOCALHOST`). Prior Milestone/Stage 10 doc (`docs/STAGE10_ARCHITECTURE_AND_DEPLOYMENT.md:46`) records a local `pg_dump` of 64 tables, not independently re-verified here. |
| **H2 Test-Profile Persistence Tested** | **NOT TESTED (in this session)** | `frontend` unit suite (`npm test`) ran and passed 15/15. Backend `mvnw.cmd`/`mvn` runs against H2 (`application-test.properties`: `jdbc:h2:mem:kisan_nexus_test;MODE=PostgreSQL`) timed out in the sandbox without output and were cancelled. Pre-existing Surefire XML reports exist in `backend/target/surefire-reports/`, and test source code (`FarmerPortalStage3IntegrationTest`, `FarmerStage6/7/8/9IntegrationTest`, etc.) uses `@ActiveProfiles("test")` + H2. |
| **Neon Production DB Behavior Verified** | **NOT TESTED** | No Neon connection string was used or queried, respecting Rule 1 and Rule 4. |

---

## 4. Entity & Repository Overview (Farmer Portal Scope)

| Domain | JPA Entities | Repositories |
|---|---|---|
| Identity & Auth | `User`, `RoleAccount`, `RefreshToken`, `OtpVerification`, `PasswordResetToken`, `RateLimitBucket`, `AuditLog` | `UserRepository`, `RoleAccountRepository`, `RefreshTokenRepository`, `OtpRepository`, `PasswordResetTokenRepository`, `RateLimitRepository`, `AuditLogRepository` |
| Farmer Profile & Stage 4 | `Farmer`, `FarmerFarm`, `FarmerCrop`, `CultivationActivity`, `VerificationDocument` | `FarmerRepository`, `FarmerFarmRepository`, `FarmerCropRepository`, `CultivationActivityRepository`, `VerificationDocumentRepository` |
| Supply & Harvest (Stage 5) | `Product`, `SupplyListing`, `SupplyListingImage`, `CaptureSession`, `LocationEvidence`, `SupplyStatusHistory`, `QualityInspection` | `ProductRepository`, `SupplyRepository`, `SupplyListingImageRepository`, `CaptureSessionRepository`, `LocationEvidenceRepository`, `SupplyStatusHistoryRepository`, `QualityInspectionRepository` |
| Marketplace (Stage 6) | `Buyer`, `BuyerCropPreference`, `BuyerDeliveryAddress`, `BuyerRequirement`, `Match`, `BuyerInquiry`, `InquiryMessage`, `BuyerConnection` | `BuyerRepository`, `BuyerCropPreferenceRepository`, `BuyerDeliveryAddressRepository`, `RequirementRepository`, `MatchRepository`, `BuyerInquiryRepository`, `InquiryMessageRepository`, `BuyerConnectionRepository` |
| Offers, Orders & Logistics (Stage 7) | `BuyerOffer`, `OfferHistory`, `Order`, `OrderItem`, `OrderParticipant`, `OrderStatusHistory`, `OrderPreparation`, `Shipment`, `ShipmentEvent`, `OrderIssue`, `OrderIssueEvent` | `BuyerOfferRepository`, `OfferHistoryRepository`, `OrderRepository`, `OrderItemRepository`, `OrderParticipantRepository`, `OrderStatusHistoryRepository`, `OrderPreparationRepository`, `ShipmentRepository`, `ShipmentEventRepository`, `OrderIssueRepository`, `OrderIssueEventRepository` |
| Finance (Stage 8) | `PlatformFeeConfig`, `Payment`, `PaymentWebhookEvent`, `Settlement`, `SettlementItem`, `FinancialTransaction`, `Invoice`, `Refund`, `FinancialDispute`, `PayoutAccount` | `PlatformFeeConfigRepository`, `PaymentRepository`, `PaymentWebhookEventRepository`, `SettlementRepository`, `SettlementItemRepository`, `FinancialTransactionRepository`, `InvoiceRepository`, `RefundRepository`, `FinancialDisputeRepository`, `PayoutAccountRepository` |
| Communication & Account (Stage 9) | `Notification`, `NotificationPreference`, `Conversation`, `ConversationMessage`, `Faq`, `SupportTicket`, `SupportTicketMessage`, `UserPreference`, `AccountDeactivationRequest` | `NotificationRepository`, `NotificationPreferenceRepository`, `ConversationRepository`, `ConversationMessageRepository`, `FaqRepository`, `SupportTicketRepository`, `SupportTicketMessageRepository`, `UserPreferenceRepository`, `AccountDeactivationRequestRepository` |
| Intelligence | `DemandForecast`, `ForecastActual` | `DemandForecastRepository`, `ForecastActualRepository` |
| Logistics Centres | **None** | **None** (`/farmer/logistics/centres` is unimplemented `PlannedModuleView`) |

---

## 5. Farmer Data Ownership Verification

| Module / Entity | How Authenticated Farmer Identity is Resolved | Verified Ownership Enforcement | Gaps Found |
|---|---|---|---|
| `Farmer` (`/api/farmer/profile`) | `DomainIdentityResolver.requireActiveFarmer(principal)` (`roleAccountId` + `userId` + `ACTIVE`) | Read/update scoped strictly to authenticated `Farmer` | None |
| `FarmerFarm`, `FarmerCrop`, `VerificationDocument` | `DomainIdentityResolver.requireActiveFarmer(principal)` | `findByIdAndFarmerId` on every GET/PUT/DELETE/download | None |
| `SupplyListing`, `SupplyListingImage`, `CaptureSession` | `DomainIdentityResolver.requireActiveFarmer(principal)` + `@supplyGuard.isOwner(#listingId, principal)` | Owner checks on detail, update, status, delete, evidence submit, image download/delete | Legacy `SupplyService` checks `farmerId` manually; unused by UI |
| `Match`, `BuyerInquiry`, `BuyerConnection` | `DomainIdentityResolver.requireActiveFarmer(principal)` | Scoped by `farmer.id`; `supplyListing` verified on inquiry create | None |
| `BuyerOffer`, `Order`, `OrderPreparation`, `Shipment`, `OrderIssue` | `DomainIdentityResolver.requireActiveFarmer(principal)` | `offer.farmer.id == farmer.id`; `orderItemRepository` / `orderRepository` verifies farmer supply items in order | `OrderController` (`OrderService`) uses `OrderGuard`; unused by Stage 7 UI |
| `Payment`, `Settlement`, `FinancialTransaction`, `Invoice`, `Refund`, `PayoutAccount` | `DomainIdentityResolver.requireActiveFarmer(principal)` | Filtered by `farmer.id` or `resolveOrderFarmer(order).id == farmer.id` | **`FinanceService.createDispute` (`lines 608-610`)** attaches `paymentId` without verifying `payment.order.id == order.id` or farmer ownership |
| `Conversation`, `ConversationMessage` | `DomainIdentityResolver.requireActiveFarmer` + `requireParticipantConversation` | Checks `c.farmer.id == farmer.id` for reads/messages/archive | **`startOrGetConversation` (`lines 232-239`)** attaches `supplyListingId`/`orderId` without checking ownership |
| `SupportTicket`, `Notification`, `UserPreference`, `NotificationPreference`, `RefreshToken`, `AccountDeactivationRequest` | `principal.userId()` | Checks `ticket.user.id`, `notification.user.id`, `rt.user.id` | **`createTicket` (`lines 401-403`)** attaches `relatedOrderId` without verifying user order access |

---

## 6. CRUD & Relationship Review

- **Foreign Keys & Cascading (`database/migrations/001`–`017`):**
  - Migrations enforce foreign keys with `ON DELETE RESTRICT` on `farms.farmer_id` (`010_farmer_profile_farm_crops_documents.sql:21`) and protect dependent records in service logic (e.g., `FarmerStage4Service` blocks farm deletion if `cropRepository.countByFarmId(farmId) > 0`; `SupplyStage5Service` blocks supply deletion if `quantityReserved > 0` and deletes dependent `QualityInspection`, `SupplyStatusHistory`, `LocationEvidence`, `SupplyListingImage`, and unlinks `CaptureSession` before deleting `SupplyListing`).
- **Schema & Code Consistency Issues Found:**
  1. **Unpopulated Reference Tables:** Fresh PostgreSQL/Neon DBs have 0 `faqs`, 0 `demand_forecasts`, 0 `platform_fee_configs`, and 0 `products` unless `database/seed/001_reference_products.sql` is executed manually or admin creates records.
  2. **`SettlementStatus.ELIGIBLE` Never Written:** `FinanceService.getFarmerSettlements` queries `ELIGIBLE` settlements, but `requestSettlement` inserts `PENDING` directly; no scheduler or order-delivery hook inserts `ELIGIBLE` rows.
  3. **`OrderPreparation` / `Shipment` Dependency:** `FarmerOrderFulfilmentService` expects every order to have `OrderPreparation` and `Shipment` rows (created by `OrderCreationService.createConfirmedOrderFromOffer`). Orders created via legacy `OrderService.placeOrder` omit both rows and cause `"Shipment record missing for order"` errors in Stage 7 logistics.
  4. **Unique Constraint on `Conversation`:** `findByFarmerIdAndBuyerId` prevents multiple distinct conversations (e.g., per order/supply) between the same farmer and buyer.
  5. **`FarmerDocumentDto.replacedById`:** Column mapped, never populated (replacements overwrite the existing row in place).

---

## 7. Transaction-Boundary Review

1. **CONFIRMED BUG — Write Inside `@Transactional(readOnly = true)` (`FinanceService.java:97, 106, 793-803`):**
   - `getFarmerEarningsOverview` is annotated `@Transactional(readOnly = true)` (`line 97`), yet calls `getDefaultFeeConfig()` (`line 106`), which invokes `feeConfigRepository.save(c)` (`line 801`) whenever the `"DEFAULT"` config row is absent.
   - **Impact:** On a fresh PostgreSQL/Neon database, the first farmer visiting `/farmer/earnings` triggers a write inside a read-only transaction, which PostgreSQL rejects (`cannot execute INSERT in a read-only transaction`).
2. **Audit / Token Isolation:** `RefreshTokenService` correctly uses `TransactionTemplate` with `PROPAGATION_REQUIRES_NEW` (`lines 73-74`) so reuse-detection family revocations commit even when the outer `rotateToken` transaction throws `RefreshTokenException` and rolls back.
3. **Open-In-View Disabled (`spring.jpa.open-in-view=false`):** Proper practice for Neon/PostgreSQL connection efficiency; however, list methods without `JOIN FETCH` incur N+1 queries inside transactions (`FarmerMarketplaceService.toRequirementItemDto` calling `supplyRepository.findWithProductByFarmerIdOrderByCreatedAtDesc` inside the requirement loop at `line 855`; `toInquiryDto` querying messages per inquiry at `line 920`; `AdminService.getPlatformOverview` calling `findAll()` multiple times).
4. **Full-Table In-Memory Filtering (`FarmerMarketplaceService.java:117-388`):** `discoverBuyers` and `exploreRequirements` load all buyers and all requirements into JVM memory before filtering and pagination, which degrades as Neon tables grow.

---

## 8. Persistence Test Results & Restart Persistence

- **Safe Test Execution in This Session:**
  - Frontend tests (`cd frontend; npm test`): **PASSED (15/15)** — verified memory-only `tokenStore`, single-flight 401 refresh, BFF proxy cookie/header forwarding, and zero `localStorage`/`sessionStorage` leaks.
  - Backend Maven tests (`cd backend; .\mvnw.cmd test` and `mvn test -o -Dtest=FarmerPortalStage3IntegrationTest`): **NOT COMPLETED (timed out after 60–120s in sandbox)** — marked **NOT TESTED** in this session. Note that existing `backend/src/test/resources/application-test.properties` configures H2 in-memory PostgreSQL mode (`create-drop`), meaning automated JUnit tests do not verify real Neon PostgreSQL DDL/SQL compatibility.
- **Restart Persistence Assessment:**
  - **Structured Database Entities:** Persist across backend restarts in PostgreSQL/Neon (verified by entity/repository wiring across all Stage 3–9 services).
  - **Uploaded Binary Files (`PrivateStorageService.java:55`):** Persist to local container filesystem (`app.storage.private-dir:./uploads/private`). **RISK:** On Render (ephemeral container filesystem), avatars, KYC documents, harvest evidence photos, delivery proofs, issue evidence, and chat attachments **will be lost on redeploy or container restart** unless mounted on a persistent disk or migrated to S3/R2/GCS.

---

## 9. Database Risks & Recommended Improvements

1. **Immediate (Milestone 10):**
   - Fix `FinanceService.getFarmerEarningsOverview` write-inside-`readOnly` bug (seed `"DEFAULT"` `platform_fee_configs` row in migration/startup or remove `readOnly = true`).
   - Add ownership validation before linking `supplyListingId`, `orderId`, `paymentId`, and `relatedOrderId` in `CommunicationAndAccountService` and `FinanceService`.
   - Fix `FarmerMarketplaceService` N+1 queries and move buyer/requirement filtering/pagination to JPA Specifications or native/JPQL queries.
2. **Short-Term (Milestone 11):**
   - Tune HikariCP properties for Neon serverless PostgreSQL (connection pool size, `max-lifetime`, `keepalive-time`, `connection-timeout`, `sslmode=require`).
   - Adopt Flyway (or deterministic migration runner) instead of relying on `spring.jpa.hibernate.ddl-auto=update` in production.
   - Add idempotent seeds for `faqs`, `platform_fee_configs`, and `collection_centres` (new table for `/farmer/logistics/centres`).
   - Replace ephemeral local `./uploads/private` storage with object storage (S3/R2/GCS) for Render production durability.
   - Execute a controlled non-destructive JDBC/CRUD smoke test against a staging Neon branch before production rollout.
