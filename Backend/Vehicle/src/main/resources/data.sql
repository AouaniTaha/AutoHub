INSERT INTO brands (name, country, description) VALUES
    ('Toyota', 'Japan', 'Reliable passenger and hybrid vehicles'),
    ('Volkswagen', 'Germany', 'German passenger cars'),
    ('Peugeot', 'France', 'French passenger cars');

INSERT INTO models (name, model_year, fuel_type, transmission, engine_capacity, brand_id) VALUES
    ('Corolla', '2022', 'Hybrid', 'Automatic', 1800, 1),
    ('Yaris', '2021', 'Petrol', 'Manual', 1500, 1),
    ('Golf', '2023', 'Diesel', 'Automatic', 2000, 2),
    ('208', '2022', 'Petrol', 'Manual', 1200, 3);

INSERT INTO vehicles (vin, license_plate, mileage, price, color, status, description, is_available, model_id) VALUES
    ('JTDBR32E720012345', 'TUN-101', 18500, 24500.00, 'White', 'AVAILABLE', 'Well-maintained hybrid sedan', TRUE, 1),
    ('JTDBT923X00123456', 'TUN-102', 32000, 16800.00, 'Blue', 'AVAILABLE', 'Compact city car', TRUE, 2),
    ('WVWZZZ1KZPW123456', 'TUN-103', 12000, 28900.00, 'Black', 'AVAILABLE', 'Recent automatic hatchback', TRUE, 3),
    ('VF3CCBHZ0NT123456', 'TUN-104', 27000, 15400.00, 'Red', 'RESERVED', 'Economical urban vehicle', FALSE, 4);
