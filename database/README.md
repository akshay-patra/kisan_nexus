# Database

Database schemas, non-destructive PostgreSQL migrations, and controlled seed data for Kisan Nexus.

## Migration Order

1. `migrations/001_identity_and_role_accounts.sql`
2. `migrations/002_profiles_and_fpos.sql`
3. `migrations/003_products_supply_requirements_matches.sql`
4. `migrations/004_aggregations_orders_logistics.sql`
5. `migrations/005_forecasting_verification_notifications_audit.sql`
6. `migrations/006_drop_legacy_columns.sql` *(only after `001`–`005` when you are ready to remove retired v1 columns)*
7. `migrations/007_auth_sessions_and_otp_consumed.sql` *(adds identity-level `users.email` / `email_verified` with conflict checks, `otp_verifications.consumed_at`, and `refresh_tokens`)*

Buyer marketplace saved listings use `migrations/018_buyer_saved_supply_listings.sql`. Apply it after the existing supply and buyer migrations before enabling saved products.

Buyer purchase requirement drafts and Stage 6 procurement fields use `migrations/019_buyer_purchase_requirements_stage6.sql`. Apply it after `012_buyer_discovery_matching_inquiries_connections.sql` and the buyer profile migrations; it preserves existing requirements and keeps the private delivery address out of farmer-facing responses.

Stage 9 pickup states, buyer-reported receipt records, and preferred farmer suppliers use `migrations/020_stage9_logistics_and_supplier_network.sql`. Apply it after migrations `013` through `019`. It extends the existing shipment and order-item records; it does not create replacement orders or shipments. Buyer pickup entries are requests until a supplier confirms them; receipt and quality entries are buyer-reported observations, not independent inspection results. The schema does not provide live GPS, route calculations, or a carrier integration.

## Seed Order

1. `seed/001_reference_products.sql`

> Note: Flyway is intentionally deferred until schema v1 is finalized. Do not drop, truncate, or recreate production tables.
