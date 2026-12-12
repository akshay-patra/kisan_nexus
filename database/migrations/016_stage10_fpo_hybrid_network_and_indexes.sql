-- ==============================================================================
-- Migration 016: Stage 10 FPO Hybrid Network (Model C) & Performance Indexes
-- ==============================================================================

CREATE TABLE IF NOT EXISTS fpo_collaborations (
    id BIGSERIAL PRIMARY KEY,
    collaboration_reference VARCHAR(64) NOT NULL UNIQUE,
    requester_fpo_id BIGINT NOT NULL REFERENCES fpos(id),
    partner_fpo_id BIGINT NOT NULL REFERENCES fpos(id),
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','ACTIVE','REJECTED','REVOKED')),
    share_supply_visibility BOOLEAN NOT NULL DEFAULT FALSE,
    share_procurement_demand BOOLEAN NOT NULL DEFAULT FALSE,
    request_note VARCHAR(500),
    response_note VARCHAR(500),
    initiated_by_user_id BIGINT NOT NULL REFERENCES users(id),
    responded_by_user_id BIGINT REFERENCES users(id),
    responded_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (requester_fpo_id <> partner_fpo_id)
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_fpo_collab_pair
    ON fpo_collaborations(LEAST(requester_fpo_id, partner_fpo_id), GREATEST(requester_fpo_id, partner_fpo_id))
    WHERE status IN ('PENDING','ACTIVE');

CREATE TABLE IF NOT EXISTS fpo_shared_opportunities (
    id BIGSERIAL PRIMARY KEY,
    owner_fpo_id BIGINT NOT NULL REFERENCES fpos(id),
    opportunity_type VARCHAR(32) NOT NULL CHECK (opportunity_type IN ('SURPLUS_SUPPLY','JOINT_PROCUREMENT','LOGISTICS_SHARE')),
    crop_name VARCHAR(120) NOT NULL,
    quantity NUMERIC(12,3) NOT NULL CHECK (quantity > 0),
    unit VARCHAR(24) NOT NULL,
    target_price NUMERIC(12,2),
    visibility VARCHAR(24) NOT NULL DEFAULT 'COLLABORATORS_ONLY' CHECK (visibility IN ('COLLABORATORS_ONLY','PRIVATE')),
    notes VARCHAR(500),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS ix_fpo_shared_opp_owner ON fpo_shared_opportunities(owner_fpo_id, active);

-- Stage 10 Performance Indexes for hot query paths
CREATE INDEX IF NOT EXISTS ix_orders_status_placed ON orders(status, placed_at DESC);
CREATE INDEX IF NOT EXISTS ix_supply_status_crop ON supply_listings(status, product_id);
CREATE INDEX IF NOT EXISTS ix_offers_farmer_status ON buyer_offers(farmer_id, status);
CREATE INDEX IF NOT EXISTS ix_fin_tx_farmer_created ON financial_transactions(farmer_id, created_at DESC);
CREATE INDEX IF NOT EXISTS ix_notif_user_read_cat ON notifications(user_id, read_at, category);
