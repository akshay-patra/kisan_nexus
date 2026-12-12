-- ==============================================================================
-- Migration 015: Stage 9 Notifications, Messaging, Support, Preferences & Security
-- ==============================================================================

ALTER TABLE notifications
    ADD COLUMN IF NOT EXISTS category VARCHAR(40) NOT NULL DEFAULT 'SYSTEM',
    ADD COLUMN IF NOT EXISTS related_route VARCHAR(255),
    ADD COLUMN IF NOT EXISTS archived_at TIMESTAMPTZ;

CREATE TABLE IF NOT EXISTS notification_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE REFERENCES users(id),
    in_app_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    email_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    sms_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    push_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    buyer_inquiries_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    negotiations_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    orders_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    delivery_updates_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    payment_updates_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    settlement_updates_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    supply_verification_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    support_tickets_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    announcements_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS conversations (
    id BIGSERIAL PRIMARY KEY,
    conversation_reference VARCHAR(64) NOT NULL UNIQUE,
    farmer_id BIGINT NOT NULL REFERENCES farmers(id),
    buyer_id BIGINT NOT NULL REFERENCES buyers(id),
    supply_listing_id BIGINT REFERENCES supply_listings(id),
    order_id BIGINT REFERENCES orders(id),
    inquiry_id BIGINT REFERENCES buyer_inquiries(id),
    subject VARCHAR(200),
    status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','ARCHIVED','BLOCKED')),
    last_message_preview VARCHAR(300),
    last_message_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE(farmer_id, buyer_id)
);
CREATE INDEX IF NOT EXISTS ix_conversations_farmer ON conversations(farmer_id);
CREATE INDEX IF NOT EXISTS ix_conversations_buyer ON conversations(buyer_id);

CREATE TABLE IF NOT EXISTS conversation_messages (
    id BIGSERIAL PRIMARY KEY,
    conversation_id BIGINT NOT NULL REFERENCES conversations(id),
    sender_user_id BIGINT NOT NULL REFERENCES users(id),
    sender_role VARCHAR(24) NOT NULL,
    idempotency_key VARCHAR(120) UNIQUE,
    body VARCHAR(2000) NOT NULL,
    attachment_storage_key VARCHAR(500),
    attachment_name VARCHAR(255),
    attachment_content_type VARCHAR(120),
    read_at TIMESTAMPTZ,
    reported BOOLEAN NOT NULL DEFAULT FALSE,
    report_reason VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS ix_conv_messages_conv ON conversation_messages(conversation_id, created_at);

CREATE TABLE IF NOT EXISTS faqs (
    id BIGSERIAL PRIMARY KEY,
    category VARCHAR(80) NOT NULL,
    question VARCHAR(400) NOT NULL,
    answer VARCHAR(3000) NOT NULL,
    helpful_count INTEGER NOT NULL DEFAULT 0,
    not_helpful_count INTEGER NOT NULL DEFAULT 0,
    view_count INTEGER NOT NULL DEFAULT 0,
    published BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO faqs (category, question, answer, published)
SELECT 'Supply Management', 'How do I submit a verified harvest listing?', 'Go to Supply Management > Add New Supply, link your registered farm and crop, capture live camera photos with GPS coordinates, and submit for quality verification.', TRUE
WHERE NOT EXISTS (SELECT 1 FROM faqs WHERE question = 'How do I submit a verified harvest listing?');

INSERT INTO faqs (category, question, answer, published)
SELECT 'Bids & Negotiations', 'How do counter-offers convert into confirmed orders?', 'When you counter a buyer offer or a buyer accepts your offer, mutual agreement (both farmer and buyer acceptance) atomically reserves your supply and creates a CONFIRMED order.', TRUE
WHERE NOT EXISTS (SELECT 1 FROM faqs WHERE question = 'How do counter-offers convert into confirmed orders?');

INSERT INTO faqs (category, question, answer, published)
SELECT 'Payments & Settlements', 'When do settlements become eligible for payout?', 'Orders become eligible for settlement after buyer payment is verified on the backend. Platform fees and deductions follow the configured admin fee rules.', TRUE
WHERE NOT EXISTS (SELECT 1 FROM faqs WHERE question = 'When do settlements become eligible for payout?');

INSERT INTO faqs (category, question, answer, published)
SELECT 'Language & Account Settings', 'How do I switch between English, Hindi, and Marathi?', 'Use the language selector in the top header or Account > Language & Region. Your preference is saved in NEXT_LOCALE and synced to your profile.', TRUE
WHERE NOT EXISTS (SELECT 1 FROM faqs WHERE question = 'How do I switch between English, Hindi, and Marathi?');

CREATE TABLE IF NOT EXISTS support_tickets (
    id BIGSERIAL PRIMARY KEY,
    ticket_reference VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL REFERENCES users(id),
    user_role VARCHAR(24) NOT NULL,
    category VARCHAR(48) NOT NULL,
    related_module VARCHAR(80),
    related_order_id BIGINT REFERENCES orders(id),
    subject VARCHAR(200) NOT NULL,
    description VARCHAR(2000) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN' CHECK (status IN (
        'OPEN','ASSIGNED','IN_PROGRESS','WAITING_FOR_FARMER','RESOLVED','CLOSED','REOPENED'
    )),
    assigned_admin_user_id BIGINT REFERENCES users(id),
    resolution_notes VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS ix_support_tickets_user ON support_tickets(user_id);

CREATE TABLE IF NOT EXISTS support_ticket_messages (
    id BIGSERIAL PRIMARY KEY,
    ticket_id BIGINT NOT NULL REFERENCES support_tickets(id),
    sender_user_id BIGINT NOT NULL REFERENCES users(id),
    sender_role VARCHAR(24) NOT NULL,
    message VARCHAR(2000) NOT NULL,
    attachment_storage_key VARCHAR(500),
    attachment_name VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS user_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE REFERENCES users(id),
    date_format VARCHAR(32) NOT NULL DEFAULT 'DD/MM/YYYY',
    number_format VARCHAR(32) NOT NULL DEFAULT 'en-IN',
    currency_display VARCHAR(8) NOT NULL DEFAULT 'INR',
    timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
    profile_public BOOLEAN NOT NULL DEFAULT TRUE,
    allow_buyer_messages BOOLEAN NOT NULL DEFAULT TRUE,
    high_contrast BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS account_deactivation_requests (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    reason VARCHAR(1000) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','APPROVED','REJECTED','CANCELLED')),
    reviewed_by_user_id BIGINT REFERENCES users(id),
    review_note VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    reviewed_at TIMESTAMPTZ
);
