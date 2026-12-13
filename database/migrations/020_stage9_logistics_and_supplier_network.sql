ALTER TABLE shipments
    ADD COLUMN IF NOT EXISTS pickup_status VARCHAR(30);

UPDATE shipments s
SET pickup_status = CASE
    WHEN s.shipment_status IN ('IN_TRANSIT', 'DELIVERED') THEN 'COMPLETED'
    WHEN s.shipment_status = 'PICKUP_SCHEDULED' THEN 'CONFIRMED'
    ELSE NULL
END
WHERE s.pickup_status IS NULL;

UPDATE shipments s
SET tracking_reference = NULL
FROM orders o
WHERE s.order_id = o.id
  AND s.tracking_reference = 'TRK-' || o.order_number;

CREATE TABLE IF NOT EXISTS order_quantity_verifications (
    id BIGSERIAL PRIMARY KEY,
    order_item_id BIGINT NOT NULL REFERENCES order_items(id) ON DELETE CASCADE,
    verified_by_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    ordered_quantity_snapshot NUMERIC(14, 3) NOT NULL,
    dispatched_quantity NUMERIC(14, 3),
    received_quantity NUMERIC(14, 3) NOT NULL,
    accepted_quantity NUMERIC(14, 3) NOT NULL,
    rejected_quantity NUMERIC(14, 3) NOT NULL,
    unit VARCHAR(20) NOT NULL,
    notes VARCHAR(1000),
    evidence_storage_key VARCHAR(500),
    evidence_content_type VARCHAR(100),
    verified_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_order_qty_verification_nonnegative CHECK (
        ordered_quantity_snapshot >= 0
        AND (dispatched_quantity IS NULL OR dispatched_quantity >= 0)
        AND received_quantity >= 0
        AND accepted_quantity >= 0
        AND rejected_quantity >= 0
    ),
    CONSTRAINT ck_order_qty_verification_total CHECK (
        accepted_quantity + rejected_quantity = received_quantity
    )
);
CREATE INDEX IF NOT EXISTS idx_order_qty_verification_item_time
    ON order_quantity_verifications(order_item_id, verified_at DESC);

CREATE TABLE IF NOT EXISTS order_quality_inspections (
    id BIGSERIAL PRIMARY KEY,
    order_item_id BIGINT NOT NULL REFERENCES order_items(id) ON DELETE CASCADE,
    inspected_by_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    inspector_role VARCHAR(24) NOT NULL,
    result VARCHAR(32) NOT NULL CHECK (result IN ('NO_ISSUE', 'ISSUE_FOUND', 'UNABLE_TO_ASSESS')),
    expected_grade VARCHAR(20),
    observed_grade VARCHAR(20),
    visual_condition VARCHAR(160),
    moisture_percent NUMERIC(5, 2),
    packaging_condition VARCHAR(160),
    notes VARCHAR(1000),
    evidence_storage_key VARCHAR(500),
    evidence_content_type VARCHAR(100),
    inspected_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_order_quality_moisture_range CHECK (
        moisture_percent IS NULL OR (moisture_percent >= 0 AND moisture_percent <= 100)
    )
);
CREATE INDEX IF NOT EXISTS idx_order_quality_inspection_item_time
    ON order_quality_inspections(order_item_id, inspected_at DESC);

CREATE TABLE IF NOT EXISTS buyer_preferred_suppliers (
    id BIGSERIAL PRIMARY KEY,
    buyer_id BIGINT NOT NULL REFERENCES buyers(id) ON DELETE CASCADE,
    farmer_id BIGINT NOT NULL REFERENCES farmers(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_buyer_preferred_supplier UNIQUE (buyer_id, farmer_id)
);
CREATE INDEX IF NOT EXISTS idx_buyer_preferred_supplier_buyer
    ON buyer_preferred_suppliers(buyer_id, created_at DESC);
