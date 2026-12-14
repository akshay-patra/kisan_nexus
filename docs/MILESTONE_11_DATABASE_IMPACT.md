# MILESTONE 11 — DATABASE IMPACT ANALYSIS
## Kisan Nexus | Schema, Constraints, Indexes, Concurrency Locks & Neon Migration Safety

> **Constraint:** Avoid unnecessary schema changes. Only introduce additive constraints, indexes, version columns, and reference tables directly required to prevent data corruption (duplicate orders per offer, oversold stock, duplicate matches, stale locking) and support explicit Milestone 11 workflows. Never run destructive operations on Neon production.

---

## 1. Current Migration & Schema Baseline

Observed SQL migrations in `database/migrations/` span `001` through `020` (most recently `019_buyer_purchase_requirements_stage6.sql` and `020_stage9_logistics_and_supplier_network.sql`).

### Current Concurrency & Constraint Inventory (Directly Inspected)

| Entity / Table | Current `@Version` | Current `@Lock(PESSIMISTIC_WRITE)` | Key Constraint / Index Gaps |
|---|---|---|---|
| `SupplyListing` | Present (`@Version Long version`, line 115) | Present (`SupplyRepository.findByIdForUpdate`, line 352) | Marketplace queries do not filter `verification_status = 'EVIDENCE_ACCEPTED'`. |
| `BuyerOffer` | Present (`@Version Long version`, line 95) | **Missing** in `BuyerOfferRepository` (`findByIdAndFarmerId` / `findByIdAndBuyerId` have no `@Lock`) | Concurrent accept/counter/reject lacks pessimistic serialization before flush; no partial unique constraint on active offer per buyer+listing/requirement. |
| `Order` (`orders`) | **Missing** | **Missing** in `OrderRepository` | `source_offer_id` is nullable `Long` **with NO `UNIQUE` constraint and NO FK** (`Order.java:71-72`). Concurrent acceptance can persist two `Order` rows referencing the same `source_offer_id`. |
| `BuyerRequirement` | **Missing** | **Missing** | Requirement `status` never updates on order conversion/cancellation; no `@Version` guard against concurrent fulfillment updates. |
| `Match` | **Missing** | **Missing** | Missing DB `UNIQUE` constraints on `(requirement_id, supply_listing_id)` and `(requirement_id, aggregation_id)`. |
| `Shipment` | **Missing** | **Missing** | `tracking_reference` (`unique = true`) left `NULL` until `schedulePickup`; `collection_centre` is plain free-text `String` without FK to an authoritative `collection_centres` reference table. |
| `Aggregation` | Present (`@Version`, line 66) | Present (`AggregationRepository.java:20`) | Missing withdrawal/completion transitions and FPO marketplace exposure. |
| `Payment` | Not audited for `@Version` | Present (`PaymentRepository.java:16, 19`) | Settlement eligibility does not join/check `orders.status`, `order_issues`, `financial_disputes`, `refunds`, or `farmer_payout_accounts.verification_status`. |

---

## 2. Proposed Additive Database Migration (`021_milestone11_integrity_and_collection_centres.sql`)

All changes are **purely additive or backwards-compatible** (zero column drops, zero table truncations):

1. **Duplicate Order Prevention (`orders`):**
   - Add unique index/constraint on non-null `source_offer_id`:
     ```sql
     CREATE UNIQUE INDEX IF NOT EXISTS uq_orders_source_offer_id
     ON orders (source_offer_id)
     WHERE source_offer_id IS NOT NULL;
     ```
   - Pre-check required before applying in Neon: verify zero existing duplicate `source_offer_id` values exist in staging/production (`SELECT source_offer_id, COUNT(*) FROM orders WHERE source_offer_id IS NOT NULL GROUP BY source_offer_id HAVING COUNT(*) > 1;`).

2. **Optimistic Locking `@Version` Columns (`orders`, `buyer_requirements`, `matches`, `shipments`):**
   - Add nullable/default-`0` `version BIGINT NOT NULL DEFAULT 0` columns to `orders`, `buyer_requirements`, `matches`, and `shipments` so Hibernate `@Version` works cleanly across existing rows without breaking legacy seed data.

3. **Match Uniqueness Constraints (`matches`):**
   - Add partial unique indexes preventing duplicate matches per requirement pair:
     ```sql
     CREATE UNIQUE INDEX IF NOT EXISTS uq_matches_req_supply
     ON matches (requirement_id, supply_listing_id)
     WHERE supply_listing_id IS NOT NULL;

     CREATE UNIQUE INDEX IF NOT EXISTS uq_matches_req_aggregation
     ON matches (requirement_id, aggregation_id)
     WHERE aggregation_id IS NOT NULL;
     ```

4. **First-Class Collection Centres (`collection_centres` + additive FK on `shipments`):**
   - Create `collection_centres` table (`id`, `code UNIQUE`, `name`, `state`, `district`, `address`, `pincode`, `contact_phone`, `operating_hours`, `fpo_id NULLABLE`, `active BOOLEAN NOT NULL DEFAULT TRUE`, `created_at`, `updated_at`).
   - Add nullable `collection_centre_id BIGINT NULL REFERENCES collection_centres(id)` to `shipments` while retaining existing `collection_centre VARCHAR(...)` text column so existing shipments remain untouched and free-text entries do not break.

5. **Performance & Expiration Indexes:**
   - Partial/composite indexes supporting scheduled expiry sweepers & verified marketplace filtering without full-table scans:
     - `supply_listings (status, verification_status, available_until)`
     - `buyer_requirements (status, expires_at)`
     - `buyer_offers (status, expires_at)`
     - `matches (status, expires_at)`

---

## 3. JPA Entity & Repository Changes (Non-Destructive)

| Component | Change | Purpose |
|---|---|---|
| `BuyerOfferRepository` | Add `@Lock(LockModeType.PESSIMISTIC_WRITE)` query variants (`findByIdAndFarmerIdForUpdate`, `findByIdAndBuyerIdForUpdate`) | Serialize concurrent accept/counter/reject/withdraw actions on the same offer. |
| `Order`, `BuyerRequirement`, `Match`, `Shipment` | Add `@Version private Long version = 0L;` | Detect lost updates under concurrent fulfillment, status transitions, and dispatch actions. |
| `OrderRepository` | Add `findByIdForUpdate` (`PESSIMISTIC_WRITE`) | Serialize status changes, buyer cancel, and delivery receipt creation. |
| `BuyerRequirementRepository` | Add `findByIdForUpdate` (`PESSIMISTIC_WRITE`) and expiry-aware `findOpenActiveRequirements(...)` | Prevent public requirement leakage of expired records and serialize fulfillment updates. |
| `CollectionCentre` / `CollectionCentreRepository` | New domain entity + repository | Authoritative active collection centre directory for pickup scheduling and Admin/FPO management. |

---

## 4. Neon & H2 Parity Notes

- All existing backend automated tests execute against an **isolated H2 in-memory profile**. PostgreSQL partial unique indexes (`WHERE ... IS NOT NULL`) require either Postgres-specific migration SQL paired with H2-compatible JPA entity tests / standard index annotations, or Hibernate DDL auto-generation adjustments in `application-test.properties` vs `database/migrations/021_*.sql` so H2 unit/integration tests remain fast while Neon runs production SQL cleanly.
- **Safety Gate:** No SQL migration script will be executed directly against Neon production without explicit user approval and pre-migration uniqueness validation queries.
