-- 021_mvp_integrity_locks.sql
-- MVP-1: Data Integrity & Marketplace Trust
-- Notes:
--   1. Partial unique index ux_orders_source_offer ON orders(source_offer_id) WHERE source_offer_id IS NOT NULL
--      was already created in 013_stage6_7_offers_orders_fulfilment.sql and is intentionally NOT duplicated here.
--   2. Adds optimistic-locking version column matching @Version Order.version.

ALTER TABLE orders
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
