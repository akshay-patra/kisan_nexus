# MVP-3 PostgreSQL Validation Report

**Target Database Engine:** Local PostgreSQL 18 (`localhost:5432`)  
**Databases Tested:** `kisan_nexus_test` (clean migration-built integration schema) and `kisan_nexus` (local application database)  
**Neon / Production Databases:** Untouched (no migrations or demo records applied to Neon or Render).

---

## 1. Schema & Migration Inspection

- **Migration `013_bids_negotiations_orders_fulfilment.sql` & `ux_orders_source_offer`:**
  - Verified unique partial index exists cleanly on PostgreSQL `orders`:
    `CREATE UNIQUE INDEX ux_orders_source_offer ON public.orders USING btree (source_offer_id) WHERE (source_offer_id IS NOT NULL)`
- **Migration `021_mvp_integrity_locks.sql`:**
  - Verified `orders.version` (`bigint NOT NULL DEFAULT 0`) exists cleanly on both `kisan_nexus` and `kisan_nexus_test`.
  - Confirmed zero duplicate `orders.source_offer_id` values or duplicate indexes.
- **Migration `022_mvp3_status_history_and_shipment_event_checks.sql` (Created & Applied in MVP-3):**
  - **Issue discovered during live Chrome E2E testing on local PostgreSQL:** Order `#2` (`KN-2026-4C1FF348`) failed transitions (`CONFIRMED` -> `PREPARING`, `PUT /preparation`, `PUT /pickup`) with HTTP `409 Conflict` (`DATA_CONFLICT`).
  - **Root cause:** Legacy CHECK constraints in PostgreSQL (`order_status_history_previous_status_check`, `order_status_history_new_status_check`, and `shipment_events_event_type_check`) only permitted Stage 4 statuses/events and had not been updated when Stage 7 added `PREPARING`, `READY_FOR_PICKUP`, `PICKUP_SCHEDULED`, `PICKED_UP`, `IN_TRANSIT`, `COMPLETED`, `PICKUP_CONFIRMED`, etc.
  - **Fix applied:** Created [022_mvp3_status_history_and_shipment_event_checks.sql](file:///d:/NEXUS/LAB/KISAN%20NEXUS%20COMMERCE/kisan_nexus/database/migrations/022_mvp3_status_history_and_shipment_event_checks.sql) and applied it to both `kisan_nexus` and `kisan_nexus_test`.

---

## 2. Clean Migration Replay (`001`–`022`) & `ddl-auto=validate` Findings

- **Clean schema build on `kisan_nexus_test`:**
  - Dropped and recreated `public` schema, applied all SQL migrations (`001`–`022`) and `database/seed/001_reference_products.sql` via `psql.exe` (`ON_ERROR_STOP=1`).
  - Result: **69 tables created cleanly with exit code `0`**.
- **PostgreSQL `ddl-auto=validate` check:**
  - Booting against pure SQL-migrated `kisan_nexus_test` with `spring.jpa.hibernate.ddl-auto=validate` reported schema drift: `missing column [language_preference_explicit] in table [users]` (added to `User.java` in Stage 10 without a corresponding SQL migration script).
  - Running with `ddl-auto=update` (as configured in `application.properties` and `application-prod.properties`) resolves the column automatically.
- **`001_reference_products.sql` vs Hibernate-created `kisan_nexus`:**
  - Running `001_reference_products.sql` directly on the older Hibernate-created `kisan_nexus` schema failed because `products.created_at` / `updated_at` lack DB-level `DEFAULT now()` there. [002_mvp_demo_dataset.sql](file:///d:/NEXUS/LAB/KISAN%20NEXUS%20COMMERCE/kisan_nexus/database/seed/002_mvp_demo_dataset.sql) inserts reference products idempotently with explicit `now(), now()` timestamps so it succeeds on both Hibernate-initialized and SQL-migrated databases.

---

## 3. PostgreSQL Query Compatibility Fix

- **Issue discovered running integration tests on `kisan_nexus_test`:**
  - `GET /api/buyer/marketplace/supplies` returned `500` with `PSQLException: ERROR: function lower(bytea) does not exist` when nullable string filters (`:q`, `:category`, `:variety`, `:district`, `:state`, `:crop`) were `null` under Hibernate 7 / PostgreSQL 18 (H2 did not reject this).
- **Fix applied:**
  - Updated [SupplyRepository.java](file:///d:/NEXUS/LAB/KISAN%20NEXUS%20COMMERCE/kisan_nexus/backend/src/main/java/com/kisannexus/supply/SupplyRepository.java) (`searchMarketplace` value + `countQuery`, and `findMarketplaceSuppliers` value + `countQuery`) to explicitly wrap nullable string parameters with `CAST(:param AS string)`.

---

## 4. PostgreSQL Integration Test Execution Results

After applying `001`–`022` on a cleanly reset `kisan_nexus_test` database and setting `SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/kisan_nexus_test`, `SPRING_DATASOURCE_DRIVER_CLASS_NAME=org.postgresql.Driver`, `SPRING_JPA_DATABASE_PLATFORM=org.hibernate.dialect.PostgreSQLDialect`, and `SPRING_JPA_HIBERNATE_DDL_AUTO=update`:

```powershell
mvn -f 'backend\pom.xml' -B -o test "-DargLine=-javaagent:C:/Users/KARTIK/.m2/repository/net/bytebuddy/byte-buddy-agent/1.18.11/byte-buddy-agent-1.18.11.jar" "-Dtest=Mvp1MarketplaceTrustIntegrationTest,Mvp2TransactionWorkflowIntegrationTest,FarmerStage7IntegrationTest,SchemaWorkflowIntegrationTest,Stage3BuyerDashboardIntegrationTest,RbacAndOwnershipIntegrationTest,SupplyStage5IntegrationTest"
```

| Test Class | Tests Run | Passed | Failed | Errors | Skipped | Verified Scope on PostgreSQL 18 |
| :--- | :---: | :---: | :---: | :---: | :---: | :--- |
| `Mvp1MarketplaceTrustIntegrationTest` | 4 | 4 | 0 | 0 | 0 | Verification gates, concurrent offer acceptance (`PESSIMISTIC_WRITE`), stock reservation, unit conversion precision, requirement expiry |
| `Mvp2TransactionWorkflowIntegrationTest` | 3 | 3 | 0 | 0 | 0 | Admin supply queue/image/verify, proof download, strict `DELIVERED` guard (`409` on `IN_TRANSIT`), requirement fulfillment sync |
| `RbacAndOwnershipIntegrationTest` | 4 | 4 | 0 | 0 | 0 | Cross-role & ownership isolation |
| `Stage3BuyerDashboardIntegrationTest` | 3 | 3 | 0 | 0 | 0 | Buyer marketplace filtering, search, pagination (`lower(bytea)` fix verified) |
| `FarmerStage7IntegrationTest` | 5 | 5 | 0 | 0 | 0 | Offers, counteroffers, preparation, pickup, delivery milestones, receipt confirmation |
| `SchemaWorkflowIntegrationTest` | 4 | 4 | 0 | 0 | 0 | Multi-role identity, transactional rollback, concurrent supply reservations, aggregation snapshots |
| `SupplyStage5IntegrationTest` | 1 | 1 | 0 | 0 | 0 | Supply lifecycle updates |
| **Total** | **24** | **24** | **0** | **0** | **0** | **Exit Code 0 (`BUILD SUCCESS`)** |

**Distinction vs H2:** Both the full 154-test H2 suite (`mvn -f backend\pom.xml -B -o test`) and the 24-test PostgreSQL 18 integration suite were executed independently after final backend/SQL changes. Real-browser workflows were additionally executed end-to-end against live Spring Boot + local PostgreSQL `kisan_nexus`.
