-- Stage 6 buyer requirement drafts, procurement details, and private delivery data.
-- Farmer-facing requirement APIs must continue to expose only delivery_location.

ALTER TABLE buyer_requirements
    ALTER COLUMN product_id DROP NOT NULL,
    ALTER COLUMN requested_quantity DROP NOT NULL,
    ALTER COLUMN unit DROP NOT NULL,
    ALTER COLUMN min_quality DROP NOT NULL,
    ALTER COLUMN required_by DROP NOT NULL;

ALTER TABLE buyer_requirements
    ADD COLUMN IF NOT EXISTS target_price_min_per_unit NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS target_price_max_per_unit NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS minimum_acceptable_quantity NUMERIC(14, 3),
    ADD COLUMN IF NOT EXISTS price_preference VARCHAR(24),
    ADD COLUMN IF NOT EXISTS delivery_from DATE,
    ADD COLUMN IF NOT EXISTS delivery_address VARCHAR(1000),
    ADD COLUMN IF NOT EXISTS delivery_instructions VARCHAR(1000),
    ADD COLUMN IF NOT EXISTS quality_specifications VARCHAR(1000),
    ADD COLUMN IF NOT EXISTS moisture_max_percent NUMERIC(5, 2),
    ADD COLUMN IF NOT EXISTS quality_inspection_required BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS buyer_notes TEXT;

CREATE INDEX IF NOT EXISTS idx_buyer_req_stage6_owner_status_created
    ON buyer_requirements (buyer_id, status, created_at DESC);
