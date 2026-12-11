-- 001_reference_products.sql
-- Idempotent controlled reference catalog seed for core agricultural products (no fake user transactions).

INSERT INTO products (name, category, description, base_unit, default_grade, active)
VALUES
    ('Tomato', 'Vegetables', 'Fresh market tomato', 'KG', 'A', TRUE),
    ('Onion', 'Vegetables', 'Red/Nashik dry bulb onion', 'KG', 'A', TRUE),
    ('Potato', 'Vegetables', 'Table and processing potato', 'KG', 'A', TRUE),
    ('Wheat', 'Grains', 'Food-grade wheat grain', 'QUINTAL', 'A', TRUE),
    ('Soybean', 'Oilseeds', 'Whole dry soybean', 'QUINTAL', 'A', TRUE),
    ('Tur Dal', 'Pulses', 'Pigeon pea / Arhar pulse', 'QUINTAL', 'A', TRUE),
    ('Pomegranate', 'Fruits', 'Bhagwa / fresh pomegranate', 'KG', 'A', TRUE),
    ('Banana', 'Fruits', 'Fresh Cavendish banana', 'KG', 'A', TRUE)
ON CONFLICT (name) DO NOTHING;
