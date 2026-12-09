# Database

Database schemas, non-destructive PostgreSQL migrations, and controlled seed data for Kisan Nexus.

## Migration Order

1. `migrations/001_identity_and_role_accounts.sql`
2. `migrations/002_profiles_and_fpos.sql`
3. `migrations/003_products_supply_requirements_matches.sql`
4. `migrations/004_aggregations_orders_logistics.sql`
5. `migrations/005_forecasting_verification_notifications_audit.sql`

## Seed Order

1. `seed/001_reference_products.sql`

> Note: Flyway is intentionally deferred until schema v1 is finalized. Do not drop, truncate, or recreate production tables.
