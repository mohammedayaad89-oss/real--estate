-- Seed data for Real Estate Management System (Karnataka sample dataset)
-- Default Admin Login: username = admin, password = Admin@123

INSERT INTO admin (username, password_hash) VALUES
('admin', 'a1b2c3d4e5f60718293a4b5c6d7e8f90:26772a011c894bad86026e5547ed5ca5bc8a4117ae9564b880d11c9cbd47ff57');

INSERT INTO agents (name, phone, email, commission_rate) VALUES
('Imran Siddiqui', '9845123401', 'imran.siddiqui@coastalrealty.in', 2.50),
('Karthik Hegde', '9845123402', 'karthik.hegde@coastalrealty.in', 2.00),
('Raghavendra Shenoy', '9845123403', 'raghav.shenoy@coastalrealty.in', 3.00),
('Nikhil Kamath', '9845123404', 'nikhil.kamath@coastalrealty.in', 1.75),
('Farhan Damda', '9845123405', 'farhan.damda@coastalrealty.in', 2.25);

INSERT INTO properties (type, location, price, area, bedrooms, description, image_url, listing_type, status, agent_id) VALUES
('Flat', 'Nawayath Colony, Bhatkal', 3850000.00, 1250.00, 2, 'Spacious 2BHK apartment near main highway with covered parking and sea breeze.', '/images/properties/flat.jpg', 'SALE', 'AVAILABLE', 1),
('Villa', 'Sagar Road, Bhatkal', 9200000.00, 2600.00, 4, 'Independent 4BHK coastal villa with landscaped garden and solar water heater.', '/images/properties/villa.jpg', 'SALE', 'AVAILABLE', 5),
('Plot', 'Murudeshwar Highway, Bhatkal', 2400000.00, 2400.00, 0, 'NA converted residential corner plot 40x60 ft with clear title and road access.', '/images/properties/plot.jpg', 'SALE', 'AVAILABLE', 1),
('Shop', 'Main Road Market, Bhatkal', 4600000.00, 620.00, 0, 'Ground floor commercial retail space in prime Bhatkal shopping junction.', '/images/properties/shop.jpg', 'SALE', 'AVAILABLE', 5),
('Flat', 'Kadri Hills, Mangaluru', 6400000.00, 1580.00, 3, 'Modern 3BHK apartment with lift, gym, 24x7 power backup, and city view.', '/images/properties/flat.jpg', 'SALE', 'AVAILABLE', 2),
('Villa', 'Derebail, Mangaluru', 12500000.00, 3200.00, 4, 'Luxury duplex villa in gated community close to schools and airport road.', '/images/properties/villa.jpg', 'SALE', 'AVAILABLE', 3),
('Plot', 'Manipal End Point Road, Udupi', 4100000.00, 2200.00, 0, 'Elevated residential site ideal for family home near Manipal campus.', '/images/properties/plot.jpg', 'SALE', 'AVAILABLE', 2),
('Flat', 'Indiranagar 2nd Stage, Bengaluru', 14800000.00, 1750.00, 3, 'Premium 3BHK flat walking distance to Indiranagar Metro station.', '/images/properties/flat.jpg', 'SALE', 'AVAILABLE', 4),
('Flat', 'Bunts Hostel Road, Mangaluru', 22000.00, 1180.00, 2, 'Semi-furnished 2BHK family flat for rent with modular kitchen and balcony.', '/images/properties/flat.jpg', 'RENT', 'AVAILABLE', 2),
('Flat', 'Kunjibettu, Udupi', 16500.00, 1050.00, 2, 'Well-ventilated 2BHK apartment near Udupi town center and bus stand.', '/images/properties/flat.jpg', 'RENT', 'AVAILABLE', 3),
('Flat', 'Bejai Kapikad, Mangaluru', 5800000.00, 1450.00, 3, 'East-facing 3BHK apartment booked with confirmed buyer.', '/images/properties/flat.jpg', 'SALE', 'BOOKED', 2),
('Villa', 'Sultan Street, Bhatkal', 8500000.00, 2450.00, 4, 'Heritage-style 4BHK modern villa sold with full registration.', '/images/properties/villa.jpg', 'SALE', 'SOLD', 1),
('Plot', 'Malpe Beach Road, Udupi', 3200000.00, 1800.00, 0, 'Residential plot near Malpe coastal belt under booking visit stage.', '/images/properties/plot.jpg', 'SALE', 'BOOKED', 3),
('Flat', 'HSR Layout Sector 2, Bengaluru', 28000.00, 1320.00, 2, 'Fully furnished 2BHK corporate rental with high-speed fiber readiness.', '/images/properties/flat.jpg', 'RENT', 'RENTED', 4),
('Shop', 'Shamsuddin Circle, Bhatkal', 18000.00, 480.00, 0, 'Commercial office/showroom unit on first floor overlooking main circle.', '/images/properties/shop.jpg', 'RENT', 'RENTED', 5);

INSERT INTO customers (name, phone, email, address, preferences) VALUES
('Amaanulla Shabandri', '9900112201', 'amaan.shabandri@example.com', 'Bunder Road, Bhatkal', '3BHK Flat in Mangaluru or Bhatkal'),
('Prakash Alva', '9900112202', 'prakash.alva@example.com', 'Falnir, Mangaluru', 'Independent Villa near Bhatkal/Mangaluru'),
('Suresh Pai', '9900112203', 'suresh.pai@example.com', 'Brahmagiri, Udupi', 'Residential Plot near Udupi coast'),
('Mahesh Nair', '9900112204', 'mahesh.nair@example.com', 'Koramangala, Bengaluru', '2BHK Furnished Flat for Rent in Bengaluru'),
('Zaid Motia', '9900112205', 'zaid.motia@example.com', 'Jali Road, Bhatkal', 'Commercial Shop for Rent in Bhatkal'),
('Deepak Shetty', '9900112206', 'deepak.shetty@example.com', 'Kinnigoli, Mangaluru', '2BHK Rental in Udupi/Mangaluru'),
('Arif Kola', '9900112207', 'arif.kola@example.com', 'Makhdoom Colony, Bhatkal', '2BHK Flat under 45 Lakhs in Bhatkal'),
('Vikram Kulkarni', '9900112208', 'vikram.kulkarni@example.com', 'Jayanagar, Bengaluru', '3BHK Flat in Indiranagar'),
('Rohan Bhat', '9900112209', 'rohan.bhat@example.com', 'Chitpadi, Udupi', 'NA Plot in Udupi or Manipal'),
('Faisal Kazia', '9900112210', 'faisal.kazia@example.com', 'Tengina Gundi, Bhatkal', '4BHK Villa with garden in Bhatkal');

INSERT INTO bookings (property_id, customer_id, booking_date, visit_date, advance, status) VALUES
(11, 1, '2026-10-05', '2026-10-08', 500000.00, 'CONFIRMED'),
(12, 2, '2026-09-01', '2026-09-04', 1000000.00, 'COMPLETED'),
(13, 3, '2026-11-12', '2026-11-18', 200000.00, 'VISIT_SCHEDULED'),
(1, 7, '2026-08-15', '2026-08-18', 100000.00, 'CANCELLED');

INSERT INTO rentals (property_id, tenant_id, monthly_rent, start_date, end_date, status) VALUES
(14, 4, 28000.00, '2026-09-01', NULL, 'ACTIVE'),
(15, 5, 18000.00, '2026-10-01', NULL, 'ACTIVE'),
(10, 6, 16500.00, '2026-04-01', '2026-09-30', 'ENDED');

INSERT INTO payments (customer_id, property_id, type, amount, payment_date, remarks) VALUES
(1, 11, 'ADVANCE', 500000.00, '2026-10-05', 'Initial booking advance for Bejai 3BHK Flat'),
(1, 11, 'SALE', 1000000.00, '2026-10-25', 'First milestone sale installment'),
(2, 12, 'ADVANCE', 1000000.00, '2026-09-01', 'Booking advance for Sultan Street Villa'),
(2, 12, 'SALE', 7500000.00, '2026-09-28', 'Final settlement upon sale completion'),
(3, 13, 'ADVANCE', 200000.00, '2026-11-12', 'Token advance for Malpe Beach Road Plot'),
(4, 14, 'RENT', 28000.00, '2026-09-05', 'September 2026 rent'),
(4, 14, 'RENT', 28000.00, '2026-10-05', 'October 2026 rent'),
(5, 15, 'RENT', 18000.00, '2026-10-05', 'October 2026 shop rent'),
(6, 10, 'RENT', 16500.00, '2026-09-02', 'September 2026 final month rent');
