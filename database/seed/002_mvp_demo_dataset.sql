-- 002_mvp_demo_dataset.sql
-- Idempotent deterministic demonstration dataset for MVP-3 (local PostgreSQL only).
-- Requires psql variable: -v demo_password_hash='<bcrypt_hash>'
-- Never commit plaintext passwords or pre-known credential secrets to version control.

SELECT set_config('demo.password_hash', :'demo_password_hash', false);

DO $$
DECLARE
    v_pwd_hash TEXT := current_setting('demo.password_hash', true);

    v_admin_user_id BIGINT;
    v_farmer_user_id BIGINT;
    v_buyer_user_id BIGINT;

    v_admin_role_id BIGINT;
    v_farmer_role_id BIGINT;
    v_buyer_role_id BIGINT;

    v_farmer_id BIGINT;
    v_buyer_id BIGINT;
    v_farm_id BIGINT;

    v_onion_product_id BIGINT;
    v_tomato_product_id BIGINT;
    v_potato_product_id BIGINT;

    v_onion_crop_id BIGINT;
    v_tomato_crop_id BIGINT;
    v_potato_crop_id BIGINT;

    v_onion_supply_id BIGINT;
    v_tomato_supply_id BIGINT;
    v_potato_supply_id BIGINT;

    v_offer_id BIGINT;
    v_order_id BIGINT;
BEGIN
    IF v_pwd_hash IS NULL OR length(trim(v_pwd_hash)) < 20 THEN
        RAISE EXCEPTION 'Missing or invalid psql variable demo_password_hash';
    END IF;
    IF v_pwd_hash !~ '^\{(bcrypt|noop|pbkdf2|scrypt|argon2)\}' THEN
        v_pwd_hash := '{bcrypt}' || v_pwd_hash;
    END IF;

    INSERT INTO products (name, category, description, base_unit, default_grade, active, created_at, updated_at)
    VALUES
        ('Tomato', 'Vegetables', 'Fresh market tomato', 'KG', 'A', TRUE, now(), now()),
        ('Onion', 'Vegetables', 'Red/Nashik dry bulb onion', 'KG', 'A', TRUE, now(), now()),
        ('Potato', 'Vegetables', 'Table and processing potato', 'KG', 'A', TRUE, now(), now()),
        ('Wheat', 'Grains', 'Food-grade wheat grain', 'QUINTAL', 'A', TRUE, now(), now()),
        ('Soybean', 'Oilseeds', 'Whole dry soybean', 'QUINTAL', 'A', TRUE, now(), now()),
        ('Tur Dal', 'Pulses', 'Pigeon pea / Arhar pulse', 'QUINTAL', 'A', TRUE, now(), now()),
        ('Pomegranate', 'Fruits', 'Bhagwa / fresh pomegranate', 'KG', 'A', TRUE, now(), now()),
        ('Banana', 'Fruits', 'Fresh Cavendish banana', 'KG', 'A', TRUE, now(), now())
    ON CONFLICT (name) DO NOTHING;

    SELECT id INTO v_onion_product_id FROM products WHERE LOWER(name) = 'onion' LIMIT 1;
    SELECT id INTO v_tomato_product_id FROM products WHERE LOWER(name) = 'tomato' LIMIT 1;
    SELECT id INTO v_potato_product_id FROM products WHERE LOWER(name) = 'potato' LIMIT 1;

    IF v_onion_product_id IS NULL OR v_tomato_product_id IS NULL OR v_potato_product_id IS NULL THEN
        RAISE EXCEPTION 'Reference products missing; apply database/seed/001_reference_products.sql first.';
    END IF;

    -- 1. Demo Admin User & Role
    SELECT id INTO v_admin_user_id FROM users WHERE mobile_number = '+919000000001' LIMIT 1;
    IF v_admin_user_id IS NULL THEN
        INSERT INTO users (
            full_name, mobile_number, email, password_hash, identity_status,
            mobile_verified, email_verified, preferred_language, language_preference_explicit,
            token_version, created_at, updated_at
        ) VALUES (
            'Vikram Kulkarni (Demo Admin)', '+919000000001', 'demo.admin@kisannexus.local', v_pwd_hash,
            'ACTIVE', TRUE, TRUE, 'en', TRUE, 0, now(), now()
        ) RETURNING id INTO v_admin_user_id;
    ELSE
        UPDATE users
        SET password_hash = v_pwd_hash, identity_status = 'ACTIVE', mobile_verified = TRUE, email_verified = TRUE, updated_at = now()
        WHERE id = v_admin_user_id;
    END IF;

    SELECT id INTO v_admin_role_id FROM role_accounts WHERE user_id = v_admin_user_id AND role = 'ADMIN' LIMIT 1;
    IF v_admin_role_id IS NULL THEN
        INSERT INTO role_accounts (user_id, email, email_verified, profile_completed, role, role_status, created_at, updated_at)
        VALUES (v_admin_user_id, 'demo.admin@kisannexus.local', TRUE, TRUE, 'ADMIN', 'ACTIVE', now(), now())
        RETURNING id INTO v_admin_role_id;
    END IF;

    -- 2. Demo Farmer User, Role & Verified Profile
    SELECT id INTO v_farmer_user_id FROM users WHERE mobile_number = '+919000000002' LIMIT 1;
    IF v_farmer_user_id IS NULL THEN
        INSERT INTO users (
            full_name, mobile_number, email, password_hash, identity_status,
            mobile_verified, email_verified, preferred_language, language_preference_explicit,
            token_version, created_at, updated_at
        ) VALUES (
            'Ramesh Patil (Demo Farmer)', '+919000000002', 'demo.farmer@kisannexus.local', v_pwd_hash,
            'ACTIVE', TRUE, TRUE, 'en', TRUE, 0, now(), now()
        ) RETURNING id INTO v_farmer_user_id;
    ELSE
        UPDATE users
        SET password_hash = v_pwd_hash, identity_status = 'ACTIVE', mobile_verified = TRUE, email_verified = TRUE, updated_at = now()
        WHERE id = v_farmer_user_id;
    END IF;

    SELECT id INTO v_farmer_role_id FROM role_accounts WHERE user_id = v_farmer_user_id AND role = 'FARMER' LIMIT 1;
    IF v_farmer_role_id IS NULL THEN
        INSERT INTO role_accounts (user_id, email, email_verified, profile_completed, role, role_status, created_at, updated_at)
        VALUES (v_farmer_user_id, 'demo.farmer@kisannexus.local', TRUE, TRUE, 'FARMER', 'ACTIVE', now(), now())
        RETURNING id INTO v_farmer_role_id;
    END IF;

    SELECT id INTO v_farmer_id FROM farmers WHERE role_account_id = v_farmer_role_id LIMIT 1;
    IF v_farmer_id IS NULL THEN
        INSERT INTO farmers (
            role_account_id, verification_status, farming_type, farm_size, farm_size_unit,
            farm_location, village, taluka, district, state, pin_code,
            contact_preference, created_at, updated_at
        ) VALUES (
            v_farmer_role_id, 'VERIFIED', 'ORGANIC', 5.00, 'ACRE',
            'Ozar, Niphad, Nashik, Maharashtra', 'Ozar', 'Niphad', 'Nashik', 'Maharashtra', '422206',
            'MOBILE', now(), now()
        ) RETURNING id INTO v_farmer_id;
    ELSE
        UPDATE farmers SET verification_status = 'VERIFIED', updated_at = now() WHERE id = v_farmer_id;
    END IF;

    -- 3. Demo Buyer User, Role, Verified Profile & Delivery Address
    SELECT id INTO v_buyer_user_id FROM users WHERE mobile_number = '+919000000003' LIMIT 1;
    IF v_buyer_user_id IS NULL THEN
        INSERT INTO users (
            full_name, mobile_number, email, password_hash, identity_status,
            mobile_verified, email_verified, preferred_language, language_preference_explicit,
            token_version, created_at, updated_at
        ) VALUES (
            'Anil Deshmukh (Demo Buyer)', '+919000000003', 'demo.buyer@kisannexus.local', v_pwd_hash,
            'ACTIVE', TRUE, TRUE, 'en', TRUE, 0, now(), now()
        ) RETURNING id INTO v_buyer_user_id;
    ELSE
        UPDATE users
        SET password_hash = v_pwd_hash, identity_status = 'ACTIVE', mobile_verified = TRUE, email_verified = TRUE, updated_at = now()
        WHERE id = v_buyer_user_id;
    END IF;

    SELECT id INTO v_buyer_role_id FROM role_accounts WHERE user_id = v_buyer_user_id AND role = 'BUYER' LIMIT 1;
    IF v_buyer_role_id IS NULL THEN
        INSERT INTO role_accounts (user_id, email, email_verified, profile_completed, role, role_status, created_at, updated_at)
        VALUES (v_buyer_user_id, 'demo.buyer@kisannexus.local', TRUE, TRUE, 'BUYER', 'ACTIVE', now(), now())
        RETURNING id INTO v_buyer_role_id;
    END IF;

    SELECT id INTO v_buyer_id FROM buyers WHERE role_account_id = v_buyer_role_id LIMIT 1;
    IF v_buyer_id IS NULL THEN
        INSERT INTO buyers (
            role_account_id, name, organization_name, trade_name, buyer_type, verification_status,
            registered_location, operational_location, delivery_location, billing_address,
            profile_public, created_at, updated_at
        ) VALUES (
            v_buyer_role_id, 'Anil Deshmukh', 'Sahyadri Agro Traders', 'Sahyadri Agro Traders',
            'WHOLESALE', 'VERIFIED', 'Pune, Maharashtra', 'Market Yard, Pune',
            'APMC Warehouse Gate 4, Market Yard, Pune 411037', 'Plot 22, Gultekdi Market Yard, Pune 411037',
            TRUE, now(), now()
        ) RETURNING id INTO v_buyer_id;
    ELSE
        UPDATE buyers SET verification_status = 'VERIFIED', updated_at = now() WHERE id = v_buyer_id;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM buyer_delivery_addresses WHERE buyer_id = v_buyer_id AND label = 'APMC Warehouse Gate 4') THEN
        INSERT INTO buyer_delivery_addresses (
            buyer_id, label, contact_person, phone_number, building_premises, street_locality,
            city_town_village, district, state, country, pin_code, delivery_instructions,
            is_default, created_at, updated_at
        ) VALUES (
            v_buyer_id, 'APMC Warehouse Gate 4', 'Anil Deshmukh', '+919000000003', 'Gala No. 18',
            'Gultekdi Market Yard Road', 'Pune', 'Pune', 'Maharashtra', 'India', '411037',
            'Call gate supervisor 30 minutes prior to arrival', TRUE, now(), now()
        );
    END IF;

    -- 4. Demo Farm & Crops
    SELECT id INTO v_farm_id FROM farms WHERE farmer_id = v_farmer_id AND farm_name = 'Sahyadri Organic Farm' LIMIT 1;
    IF v_farm_id IS NULL THEN
        INSERT INTO farms (
            farmer_id, farm_name, farm_address, village, taluka, district, state, pin_code,
            total_area, cultivated_area, available_area, area_unit, ownership_type,
            latitude, longitude, location_accuracy_meters, irrigation_available,
            water_source, irrigation_type, protected_cultivation, registration_status,
            created_at, updated_at
        ) VALUES (
            v_farmer_id, 'Sahyadri Organic Farm', 'Gat No. 142, Ozar-Pimpalgaon Road',
            'Ozar', 'Niphad', 'Nashik', 'Maharashtra', '422206',
            5.00, 4.50, 4.50, 'ACRE', 'OWNED',
            19.9975000, 73.7898000, 10, TRUE, 'WELL', 'DRIP', FALSE, 'ACTIVE',
            now(), now()
        ) RETURNING id INTO v_farm_id;
    END IF;

    SELECT id INTO v_onion_crop_id FROM farmer_crops WHERE farmer_id = v_farmer_id AND plot_reference = 'DEMO-CROP-ONION-01' LIMIT 1;
    IF v_onion_crop_id IS NULL THEN
        INSERT INTO farmer_crops (
            farmer_id, farm_id, product_id, crop_name, crop_variety, plot_reference, season,
            cultivated_area, area_unit, growth_stage, crop_status, harvest_status,
            created_at, updated_at
        ) VALUES (
            v_farmer_id, v_farm_id, v_onion_product_id, 'Onion', 'Nashik Red', 'DEMO-CROP-ONION-01', 'RABI',
            2.00, 'ACRE', 'HARVEST_READY', 'ACTIVE', 'HARVESTED',
            now(), now()
        ) RETURNING id INTO v_onion_crop_id;
    END IF;

    SELECT id INTO v_tomato_crop_id FROM farmer_crops WHERE farmer_id = v_farmer_id AND plot_reference = 'DEMO-CROP-TOMATO-02' LIMIT 1;
    IF v_tomato_crop_id IS NULL THEN
        INSERT INTO farmer_crops (
            farmer_id, farm_id, product_id, crop_name, crop_variety, plot_reference, season,
            cultivated_area, area_unit, growth_stage, crop_status, harvest_status,
            created_at, updated_at
        ) VALUES (
            v_farmer_id, v_farm_id, v_tomato_product_id, 'Tomato', 'Hybrid Roma', 'DEMO-CROP-TOMATO-02', 'RABI',
            1.25, 'ACRE', 'HARVEST_READY', 'ACTIVE', 'HARVESTED',
            now(), now()
        ) RETURNING id INTO v_tomato_crop_id;
    END IF;

    SELECT id INTO v_potato_crop_id FROM farmer_crops WHERE farmer_id = v_farmer_id AND plot_reference = 'DEMO-CROP-POTATO-03' LIMIT 1;
    IF v_potato_crop_id IS NULL THEN
        INSERT INTO farmer_crops (
            farmer_id, farm_id, product_id, crop_name, crop_variety, plot_reference, season,
            cultivated_area, area_unit, growth_stage, crop_status, harvest_status,
            created_at, updated_at
        ) VALUES (
            v_farmer_id, v_farm_id, v_potato_product_id, 'Potato', 'Kufri Jyoti', 'DEMO-CROP-POTATO-03', 'RABI',
            1.25, 'ACRE', 'HARVEST_READY', 'ACTIVE', 'HARVESTED',
            now(), now()
        ) RETURNING id INTO v_potato_crop_id;
    END IF;

    -- 5. Verified AVAILABLE Supply (ready for Buyer discovery & offers)
    SELECT id INTO v_onion_supply_id FROM supply_listings WHERE farmer_id = v_farmer_id AND plot_reference = 'DEMO-SUPPLY-ONION-01' LIMIT 1;
    IF v_onion_supply_id IS NULL THEN
        INSERT INTO supply_listings (
            farmer_id, product_id, farm_id, crop_id, plot_reference, crop_variety,
            quantity_available, quantity_reserved, unit, expected_price_per_unit, currency,
            quality, available_from, available_until, harvest_date, location, packaging_details,
            description, status, verification_status, inspection_status, verified_at,
            evidence_remarks, version, created_at, updated_at
        ) VALUES (
            v_farmer_id, v_onion_product_id, v_farm_id, v_onion_crop_id, 'DEMO-SUPPLY-ONION-01', 'Nashik Red',
            1000.000, 0.000, 'KG', 28.00, 'INR',
            'A', CURRENT_DATE, CURRENT_DATE + 30, CURRENT_DATE - 2, 'Ozar, Nashik, Maharashtra',
            '50 KG ventilated mesh sacks', 'Cured export-grade Nashik Red onions ready for immediate dispatch.',
            'AVAILABLE', 'EVIDENCE_ACCEPTED', 'PASSED', now(),
            'Verified geotagged warehouse lot and moisture inspection passed.', 0, now(), now()
        ) RETURNING id INTO v_onion_supply_id;

        INSERT INTO supply_listing_images (
            listing_id, storage_key, sort_order, evidence_source, content_type,
            original_file_name, captured_at, created_at
        ) VALUES (
            v_onion_supply_id, 'demo/onion-verified.jpg', 0, 'CAMERA_CAPTURE', 'image/jpeg',
            'onion-verified.jpg', now(), now()
        );

        INSERT INTO location_evidence (
            supply_listing_id, farmer_id, farm_id, plot_reference, latitude, longitude,
            accuracy_meters, evidence_source, device_captured_at, server_received_at
        ) VALUES (
            v_onion_supply_id, v_farmer_id, v_farm_id, 'DEMO-SUPPLY-ONION-01', 19.9975000, 73.7898000,
            10, 'CAMERA_CAPTURE', now(), now()
        );
    END IF;

    -- 6. Valid Supply Awaiting Admin Verification (PENDING_VERIFICATION)
    SELECT id INTO v_tomato_supply_id FROM supply_listings WHERE farmer_id = v_farmer_id AND plot_reference = 'DEMO-SUPPLY-TOMATO-02' LIMIT 1;
    IF v_tomato_supply_id IS NULL THEN
        INSERT INTO supply_listings (
            farmer_id, product_id, farm_id, crop_id, plot_reference, crop_variety,
            quantity_available, quantity_reserved, unit, expected_price_per_unit, currency,
            quality, available_from, available_until, harvest_date, location, packaging_details,
            description, status, verification_status, inspection_status,
            evidence_remarks, version, created_at, updated_at
        ) VALUES (
            v_farmer_id, v_tomato_product_id, v_farm_id, v_tomato_crop_id, 'DEMO-SUPPLY-TOMATO-02', 'Hybrid Roma',
            500.000, 0.000, 'KG', 35.00, 'INR',
            'A', CURRENT_DATE, CURRENT_DATE + 21, CURRENT_DATE - 1, 'Ozar, Nashik, Maharashtra',
            '25 KG plastic crates', 'Freshly harvested firm Hybrid Roma tomatoes sorted for wholesale.',
            'PENDING_VERIFICATION', 'EVIDENCE_SUBMITTED', 'NOT_INSPECTED',
            'Crate lot photo and GPS coordinates submitted by farmer.', 0, now(), now()
        ) RETURNING id INTO v_tomato_supply_id;

        INSERT INTO supply_listing_images (
            listing_id, storage_key, sort_order, evidence_source, content_type,
            original_file_name, captured_at, created_at
        ) VALUES (
            v_tomato_supply_id, 'demo/tomato-pending.jpg', 0, 'CAMERA_CAPTURE', 'image/jpeg',
            'tomato-pending.jpg', now(), now()
        );

        INSERT INTO location_evidence (
            supply_listing_id, farmer_id, farm_id, plot_reference, latitude, longitude,
            accuracy_meters, evidence_source, device_captured_at, server_received_at
        ) VALUES (
            v_tomato_supply_id, v_farmer_id, v_farm_id, 'DEMO-SUPPLY-TOMATO-02', 19.9978000, 73.7901000,
            12, 'CAMERA_CAPTURE', now(), now()
        );
    END IF;

    -- 7. Reference Supply + Complete Transaction (KN-DEMO-2026-0001)
    SELECT id INTO v_potato_supply_id FROM supply_listings WHERE farmer_id = v_farmer_id AND plot_reference = 'DEMO-SUPPLY-POTATO-03' LIMIT 1;
    IF v_potato_supply_id IS NULL THEN
        INSERT INTO supply_listings (
            farmer_id, product_id, farm_id, crop_id, plot_reference, crop_variety,
            quantity_available, quantity_reserved, unit, expected_price_per_unit, currency,
            quality, available_from, available_until, harvest_date, location, packaging_details,
            description, status, verification_status, inspection_status, verified_at,
            evidence_remarks, version, created_at, updated_at
        ) VALUES (
            v_farmer_id, v_potato_product_id, v_farm_id, v_potato_crop_id, 'DEMO-SUPPLY-POTATO-03', 'Kufri Jyoti',
            500.000, 0.000, 'KG', 22.00, 'INR',
            'A', CURRENT_DATE, CURRENT_DATE + 30, CURRENT_DATE - 4, 'Ozar, Nashik, Maharashtra',
            '50 KG jute sacks', 'Graded Kufri Jyoti table potatoes stored in dry shade.',
            'AVAILABLE', 'EVIDENCE_ACCEPTED', 'PASSED', now() - interval '3 days',
            'Verified lot for completed baseline demo transaction.', 0, now() - interval '3 days', now() - interval '1 day'
        ) RETURNING id INTO v_potato_supply_id;

        INSERT INTO supply_listing_images (
            listing_id, storage_key, sort_order, evidence_source, content_type,
            original_file_name, captured_at, created_at
        ) VALUES (
            v_potato_supply_id, 'demo/potato-verified.jpg', 0, 'CAMERA_CAPTURE', 'image/jpeg',
            'potato-verified.jpg', now() - interval '3 days', now() - interval '3 days'
        );
    END IF;

    SELECT id INTO v_order_id FROM orders WHERE order_number = 'KN-DEMO-2026-0001' LIMIT 1;
    IF v_order_id IS NULL THEN
        INSERT INTO buyer_offers (
            buyer_id, farmer_id, supply_listing_id, initiated_by, offered_quantity, unit,
            original_asking_price, offered_price_per_unit, current_proposed_price, current_proposed_quantity,
            currency, delivery_terms, pickup_location, buyer_message, status, expires_at,
            farmer_accepted_at, buyer_accepted_at, version, created_at, updated_at
        ) VALUES (
            v_buyer_id, v_farmer_id, v_potato_supply_id, 'BUYER', 200.000, 'KG',
            22.00, 22.00, 22.00, 200.000,
            'INR', 'Delivered to Pune APMC Gate 4', 'Ozar, Nashik, Maharashtra',
            'Requesting 200 KG Grade A Kufri Jyoti potatoes for wholesale dispatch.',
            'CONVERTED_TO_ORDER', now() + interval '5 days',
            now() - interval '2 days', now() - interval '2 days', 1, now() - interval '2 days', now() - interval '2 days'
        ) RETURNING id INTO v_offer_id;

        INSERT INTO orders (
            order_number, buyer_id, source_offer_id, status, subtotal, logistics_fee, total_amount,
            currency, delivery_address_snapshot, delivery_terms, payment_terms, payment_status,
            expected_pickup_or_delivery_date, placed_at, confirmed_at, delivered_at, completed_at,
            version, created_at, updated_at
        ) VALUES (
            'KN-DEMO-2026-0001', v_buyer_id, v_offer_id, 'COMPLETED', 4400.00, 0.00, 4400.00,
            'INR', 'Anil Deshmukh, Gala No. 18, Gultekdi Market Yard Road, Pune, Maharashtra 411037',
            'Delivered to Pune APMC Gate 4', 'Settled post inspection', 'PENDING',
            CURRENT_DATE - 1, now() - interval '2 days', now() - interval '2 days',
            now() - interval '1 day', now() - interval '1 day',
            1, now() - interval '2 days', now() - interval '1 day'
        ) RETURNING id INTO v_order_id;

        UPDATE buyer_offers SET created_order_id = v_order_id WHERE id = v_offer_id;

        INSERT INTO order_items (
            order_id, product_id, supply_listing_id, product_name_snapshot,
            quality_grade_snapshot, quantity, unit, unit_price, line_total
        ) VALUES (
            v_order_id, v_potato_product_id, v_potato_supply_id, 'Potato',
            'A', 200.000, 'KG', 22.00, 4400.00
        );

        INSERT INTO order_participants (
            order_id, participant_type, participant_id, allocated_quantity, unit,
            agreed_amount, participation_status, created_at
        ) VALUES (
            v_order_id, 'FARMER', v_farmer_id, 200.000, 'KG',
            4400.00, 'DELIVERED', now() - interval '2 days'
        );

        INSERT INTO order_preparations (
            order_id, farmer_id, prepared_quantity, unit, quality_grade_confirmed,
            packaging_notes, preparation_status, remarks, ready_at, created_at, updated_at
        ) VALUES (
            v_order_id, v_farmer_id, 200.000, 'KG', 'A',
            '4 sealed 50 KG jute sacks weighed at farm', 'READY', 'Prepared and inspected',
            now() - interval '36 hours', now() - interval '2 days', now() - interval '36 hours'
        );

        INSERT INTO shipments (
            order_id, origin, destination, carrier_name, vehicle_type, vehicle_number,
            tracking_reference, shipment_status, pickup_status, planned_pickup_at, actual_pickup_at,
            estimated_delivery_at, delivered_at, collection_centre, pickup_window,
            delivered_quantity, quantity_discrepancy, delivery_remarks,
            delivery_proof_storage_key, delivery_proof_content_type,
            receiver_confirmed_by_user_id, receiver_confirmed_at, reschedule_count,
            created_at, updated_at
        ) VALUES (
            v_order_id, 'Ozar, Nashik, Maharashtra',
            'APMC Warehouse Gate 4, Gultekdi Market Yard, Pune 411037',
            'Sahyadri Agro Transport', 'Pickup Truck', 'MH15AB4321',
            'TRK-DEMO-2026-0001', 'DELIVERED', 'COMPLETED',
            now() - interval '36 hours', now() - interval '34 hours',
            now() - interval '24 hours', now() - interval '24 hours',
            'Nashik Collection Hub', '08:00 - 11:00',
            200.000, 0.000, 'Delivered intact with weighbridge slip and buyer receipt.',
            'demo/delivery-proof-demo.jpg', 'image/jpeg',
            v_buyer_user_id, now() - interval '23 hours', 0,
            now() - interval '36 hours', now() - interval '23 hours'
        );

        INSERT INTO order_status_history (order_id, previous_status, new_status, changed_by_user_id, note, changed_at)
        VALUES
            (v_order_id, NULL, 'PENDING', v_buyer_user_id, 'Offer accepted into order', now() - interval '2 days'),
            (v_order_id, 'PENDING', 'CONFIRMED', v_farmer_user_id, 'Order confirmed with reserved stock', now() - interval '2 days'),
            (v_order_id, 'CONFIRMED', 'DISPATCHED', v_farmer_user_id, 'Pickup dispatched to Pune APMC', now() - interval '34 hours'),
            (v_order_id, 'DISPATCHED', 'DELIVERED', v_buyer_user_id, 'Delivered and receipt confirmed by buyer', now() - interval '23 hours');
    END IF;
END $$;
