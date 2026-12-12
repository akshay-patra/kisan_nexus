-- ==============================================================================
-- Migration 014: Stage 8 Payments, Earnings, Settlements & Financial Management
-- ==============================================================================

CREATE TABLE IF NOT EXISTS platform_fee_configs (
    id BIGSERIAL PRIMARY KEY,
    config_key VARCHAR(80) NOT NULL UNIQUE,
    platform_fee_percent NUMERIC(5,2) NOT NULL DEFAULT 0.00 CHECK (platform_fee_percent >= 0 AND platform_fee_percent <= 50),
    tax_percent NUMERIC(5,2) NOT NULL DEFAULT 0.00 CHECK (tax_percent >= 0 AND tax_percent <= 50),
    settlement_hold_days INTEGER NOT NULL DEFAULT 0 CHECK (settlement_hold_days >= 0),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    updated_by_user_id BIGINT REFERENCES users(id),
    notes VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO platform_fee_configs (config_key, platform_fee_percent, tax_percent, settlement_hold_days, active, notes)
VALUES ('DEFAULT', 0.00, 0.00, 0, TRUE, 'Initial unconfigured default fee rule; configure via Admin Finance Controls')
ON CONFLICT (config_key) DO NOTHING;

CREATE TABLE IF NOT EXISTS payments (
    id BIGSERIAL PRIMARY KEY,
    payment_reference VARCHAR(64) NOT NULL UNIQUE,
    idempotency_key VARCHAR(120) UNIQUE,
    order_id BIGINT NOT NULL REFERENCES orders(id),
    buyer_id BIGINT NOT NULL REFERENCES buyers(id),
    farmer_id BIGINT NOT NULL REFERENCES farmers(id),
    gross_order_amount NUMERIC(14,2) NOT NULL CHECK (gross_order_amount > 0),
    payment_amount NUMERIC(14,2) NOT NULL CHECK (payment_amount > 0),
    refunded_amount NUMERIC(14,2) NOT NULL DEFAULT 0.00 CHECK (refunded_amount >= 0),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    payment_method VARCHAR(40),
    gateway_provider VARCHAR(40) NOT NULL DEFAULT 'UNCONFIGURED',
    gateway_order_ref VARCHAR(120),
    gateway_payment_ref VARCHAR(120) UNIQUE,
    status VARCHAR(32) NOT NULL DEFAULT 'CREATED' CHECK (status IN (
        'CREATED','INITIATED','PROCESSING','SUCCESSFUL','FAILED','CANCELLED',
        'REFUND_PENDING','PARTIALLY_REFUNDED','REFUNDED'
    )),
    failure_reason VARCHAR(500),
    initiated_at TIMESTAMPTZ,
    verified_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS ix_payments_order_id ON payments(order_id);
CREATE INDEX IF NOT EXISTS ix_payments_farmer_id ON payments(farmer_id);
CREATE INDEX IF NOT EXISTS ix_payments_buyer_id ON payments(buyer_id);

CREATE TABLE IF NOT EXISTS payment_webhook_events (
    id BIGSERIAL PRIMARY KEY,
    provider VARCHAR(40) NOT NULL,
    event_id VARCHAR(160) NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    payload_sha256 VARCHAR(64) NOT NULL,
    signature_valid BOOLEAN NOT NULL,
    processed BOOLEAN NOT NULL DEFAULT FALSE,
    processing_note VARCHAR(500),
    received_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    processed_at TIMESTAMPTZ,
    UNIQUE(provider, event_id)
);

CREATE TABLE IF NOT EXISTS payout_accounts (
    id BIGSERIAL PRIMARY KEY,
    farmer_id BIGINT NOT NULL REFERENCES farmers(id),
    account_holder_name VARCHAR(160) NOT NULL,
    bank_name VARCHAR(160) NOT NULL,
    ifsc_code VARCHAR(20) NOT NULL,
    account_number_masked VARCHAR(32) NOT NULL,
    account_number_last4 VARCHAR(4) NOT NULL,
    account_number_hash VARCHAR(128) NOT NULL,
    upi_id_masked VARCHAR(120),
    verification_status VARCHAR(24) NOT NULL DEFAULT 'PENDING' CHECK (verification_status IN ('PENDING','VERIFIED','REJECTED')),
    verification_note VARCHAR(500),
    is_primary BOOLEAN NOT NULL DEFAULT TRUE,
    verified_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS ix_payout_accounts_farmer_id ON payout_accounts(farmer_id);

CREATE TABLE IF NOT EXISTS settlements (
    id BIGSERIAL PRIMARY KEY,
    settlement_reference VARCHAR(64) NOT NULL UNIQUE,
    idempotency_key VARCHAR(120) UNIQUE,
    farmer_id BIGINT NOT NULL REFERENCES farmers(id),
    payout_account_id BIGINT REFERENCES payout_accounts(id),
    period_label VARCHAR(80),
    gross_amount NUMERIC(14,2) NOT NULL CHECK (gross_amount >= 0),
    platform_fee_amount NUMERIC(14,2) NOT NULL DEFAULT 0.00 CHECK (platform_fee_amount >= 0),
    deduction_amount NUMERIC(14,2) NOT NULL DEFAULT 0.00 CHECK (deduction_amount >= 0),
    adjustment_amount NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    net_payable_amount NUMERIC(14,2) NOT NULL CHECK (net_payable_amount >= 0),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    payout_provider VARCHAR(40) NOT NULL DEFAULT 'UNCONFIGURED',
    payout_reference VARCHAR(120) UNIQUE,
    status VARCHAR(24) NOT NULL DEFAULT 'ELIGIBLE' CHECK (status IN (
        'NOT_ELIGIBLE','ELIGIBLE','PENDING','PROCESSING','COMPLETED','FAILED','ON_HOLD','REVERSED'
    )),
    failure_reason VARCHAR(500),
    initiated_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS ix_settlements_farmer_id ON settlements(farmer_id);

CREATE TABLE IF NOT EXISTS settlement_items (
    id BIGSERIAL PRIMARY KEY,
    settlement_id BIGINT NOT NULL REFERENCES settlements(id),
    order_id BIGINT NOT NULL REFERENCES orders(id),
    payment_id BIGINT REFERENCES payments(id),
    gross_amount NUMERIC(14,2) NOT NULL,
    fee_amount NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    deduction_amount NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    net_amount NUMERIC(14,2) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE(order_id)
);

CREATE TABLE IF NOT EXISTS financial_transactions (
    id BIGSERIAL PRIMARY KEY,
    transaction_reference VARCHAR(64) NOT NULL UNIQUE,
    order_id BIGINT REFERENCES orders(id),
    payment_id BIGINT REFERENCES payments(id),
    settlement_id BIGINT REFERENCES settlements(id),
    farmer_id BIGINT REFERENCES farmers(id),
    buyer_id BIGINT REFERENCES buyers(id),
    category VARCHAR(32) NOT NULL CHECK (category IN (
        'BUYER_PAYMENT','FARMER_EARNING','PLATFORM_FEE','AUTHORIZED_DEDUCTION',
        'SETTLEMENT','REFUND','ADJUSTMENT','REVERSAL'
    )),
    direction VARCHAR(10) NOT NULL CHECK (direction IN ('CREDIT','DEBIT')),
    amount NUMERIC(14,2) NOT NULL CHECK (amount >= 0),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    description VARCHAR(500) NOT NULL,
    external_reference VARCHAR(120),
    status VARCHAR(32) NOT NULL DEFAULT 'POSTED',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS ix_fin_tx_farmer_id ON financial_transactions(farmer_id);
CREATE INDEX IF NOT EXISTS ix_fin_tx_buyer_id ON financial_transactions(buyer_id);
CREATE INDEX IF NOT EXISTS ix_fin_tx_order_id ON financial_transactions(order_id);

CREATE TABLE IF NOT EXISTS invoices (
    id BIGSERIAL PRIMARY KEY,
    invoice_number VARCHAR(64) NOT NULL UNIQUE,
    order_id BIGINT NOT NULL REFERENCES orders(id),
    payment_id BIGINT REFERENCES payments(id),
    farmer_id BIGINT NOT NULL REFERENCES farmers(id),
    buyer_id BIGINT NOT NULL REFERENCES buyers(id),
    document_type VARCHAR(24) NOT NULL DEFAULT 'ORDER_INVOICE' CHECK (document_type IN ('ORDER_INVOICE','PAYMENT_RECEIPT','SETTLEMENT_STATEMENT')),
    seller_name VARCHAR(200) NOT NULL,
    buyer_name VARCHAR(200) NOT NULL,
    gross_amount NUMERIC(14,2) NOT NULL,
    fee_amount NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    tax_amount NUMERIC(14,2) NOT NULL DEFAULT 0.00,
    total_amount NUMERIC(14,2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    payment_status VARCHAR(32) NOT NULL,
    issued_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS ix_invoices_farmer_id ON invoices(farmer_id);
CREATE INDEX IF NOT EXISTS ix_invoices_buyer_id ON invoices(buyer_id);

CREATE TABLE IF NOT EXISTS refunds (
    id BIGSERIAL PRIMARY KEY,
    refund_reference VARCHAR(64) NOT NULL UNIQUE,
    idempotency_key VARCHAR(120) UNIQUE,
    payment_id BIGINT NOT NULL REFERENCES payments(id),
    order_id BIGINT NOT NULL REFERENCES orders(id),
    farmer_id BIGINT NOT NULL REFERENCES farmers(id),
    buyer_id BIGINT NOT NULL REFERENCES buyers(id),
    requested_by_user_id BIGINT NOT NULL REFERENCES users(id),
    refund_amount NUMERIC(14,2) NOT NULL CHECK (refund_amount > 0),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'REQUESTED' CHECK (status IN (
        'REQUESTED','UNDER_REVIEW','APPROVED','REJECTED','PROCESSING','COMPLETED','FAILED'
    )),
    provider_refund_ref VARCHAR(120),
    resolution_note VARCHAR(500),
    resolved_by_user_id BIGINT REFERENCES users(id),
    resolved_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS ix_refunds_farmer_id ON refunds(farmer_id);
CREATE INDEX IF NOT EXISTS ix_refunds_buyer_id ON refunds(buyer_id);

CREATE TABLE IF NOT EXISTS financial_disputes (
    id BIGSERIAL PRIMARY KEY,
    dispute_reference VARCHAR(64) NOT NULL UNIQUE,
    order_id BIGINT NOT NULL REFERENCES orders(id),
    payment_id BIGINT REFERENCES payments(id),
    farmer_id BIGINT NOT NULL REFERENCES farmers(id),
    buyer_id BIGINT NOT NULL REFERENCES buyers(id),
    raised_by_user_id BIGINT NOT NULL REFERENCES users(id),
    raised_by_role VARCHAR(24) NOT NULL,
    subject VARCHAR(200) NOT NULL,
    description VARCHAR(1500) NOT NULL,
    disputed_amount NUMERIC(14,2),
    status VARCHAR(24) NOT NULL DEFAULT 'OPEN' CHECK (status IN (
        'OPEN','UNDER_REVIEW','AWAITING_INFO','RESOLVED','REJECTED','CLOSED'
    )),
    resolution_note VARCHAR(1000),
    resolved_by_user_id BIGINT REFERENCES users(id),
    resolved_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS ix_fin_disputes_farmer_id ON financial_disputes(farmer_id);
CREATE INDEX IF NOT EXISTS ix_fin_disputes_buyer_id ON financial_disputes(buyer_id);
