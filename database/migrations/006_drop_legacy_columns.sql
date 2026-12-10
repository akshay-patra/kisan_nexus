-- 006_drop_legacy_columns.sql
-- Optional cleanup script to remove retired v1 columns AFTER 001-005 have been applied
-- and once you have confirmed no required legacy data remains in those columns.

ALTER TABLE IF EXISTS users
    DROP COLUMN IF EXISTS role,
    DROP COLUMN IF EXISTS email,
    DROP COLUMN IF EXISTS email_verified,
    DROP COLUMN IF EXISTS location,
    DROP COLUMN IF EXISTS active;

ALTER TABLE IF EXISTS farmers
    DROP COLUMN IF EXISTS user_id,
    DROP COLUMN IF EXISTS farm_size_acres;

ALTER TABLE IF EXISTS buyers
    DROP COLUMN IF EXISTS user_id;

ALTER TABLE IF EXISTS fpos
    DROP COLUMN IF EXISTS user_id;

ALTER TABLE IF EXISTS fpo_members
    DROP COLUMN IF EXISTS farmer_id,
    DROP COLUMN IF EXISTS active;

ALTER TABLE IF EXISTS supply_listings
    DROP COLUMN IF EXISTS quantity,
    DROP COLUMN IF EXISTS expected_price,
    DROP COLUMN IF EXISTS available_date;

ALTER TABLE IF EXISTS buyer_requirements
    DROP COLUMN IF EXISTS quantity,
    DROP COLUMN IF EXISTS target_price,
    DROP COLUMN IF EXISTS quality,
    DROP COLUMN IF EXISTS required_date;

ALTER TABLE IF EXISTS aggregations
    DROP COLUMN IF EXISTS total_quantity;

ALTER TABLE IF EXISTS orders
    DROP COLUMN IF EXISTS delivery_location;

ALTER TABLE IF EXISTS order_items
    DROP COLUMN IF EXISTS price_per_unit;
