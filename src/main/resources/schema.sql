-- Real Estate Management System Database Schema (MySQL 8 / H2 MySQL Mode)

CREATE TABLE IF NOT EXISTS admin (
    admin_id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL
);

CREATE TABLE IF NOT EXISTS agents (
    agent_id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    phone VARCHAR(20) NOT NULL UNIQUE,
    email VARCHAR(120) NOT NULL UNIQUE,
    commission_rate DECIMAL(5,2) NOT NULL DEFAULT 2.00,
    CONSTRAINT chk_agent_commission CHECK (commission_rate >= 0 AND commission_rate <= 100)
);

CREATE TABLE IF NOT EXISTS properties (
    property_id INT AUTO_INCREMENT PRIMARY KEY,
    type VARCHAR(40) NOT NULL,
    location VARCHAR(150) NOT NULL,
    price DECIMAL(14,2) NOT NULL,
    area DECIMAL(10,2) NOT NULL,
    bedrooms INT NOT NULL DEFAULT 0,
    description TEXT,
    image_url VARCHAR(500),
    listing_type VARCHAR(10) NOT NULL,
    status VARCHAR(15) NOT NULL DEFAULT 'AVAILABLE',
    agent_id INT NOT NULL,
    CONSTRAINT chk_property_price CHECK (price > 0),
    CONSTRAINT chk_property_area CHECK (area > 0),
    CONSTRAINT chk_property_bedrooms CHECK (bedrooms >= 0),
    CONSTRAINT chk_property_listing_type CHECK (listing_type IN ('SALE', 'RENT')),
    CONSTRAINT chk_property_status CHECK (status IN ('AVAILABLE', 'BOOKED', 'SOLD', 'RENTED')),
    CONSTRAINT fk_property_agent FOREIGN KEY (agent_id) REFERENCES agents(agent_id)
        ON UPDATE CASCADE ON DELETE RESTRICT
);

CREATE TABLE IF NOT EXISTS customers (
    customer_id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    phone VARCHAR(20) NOT NULL UNIQUE,
    email VARCHAR(120) NOT NULL UNIQUE,
    address VARCHAR(255),
    preferences VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS bookings (
    booking_id INT AUTO_INCREMENT PRIMARY KEY,
    property_id INT NOT NULL,
    customer_id INT NOT NULL,
    booking_date DATE NOT NULL,
    visit_date DATE,
    advance DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    status VARCHAR(20) NOT NULL DEFAULT 'ENQUIRY',
    CONSTRAINT chk_booking_advance CHECK (advance >= 0),
    CONSTRAINT chk_booking_status CHECK (status IN ('ENQUIRY', 'VISIT_SCHEDULED', 'CONFIRMED', 'CANCELLED', 'COMPLETED')),
    CONSTRAINT fk_booking_property FOREIGN KEY (property_id) REFERENCES properties(property_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_booking_customer FOREIGN KEY (customer_id) REFERENCES customers(customer_id)
        ON UPDATE CASCADE ON DELETE RESTRICT
);

CREATE TABLE IF NOT EXISTS rentals (
    rental_id INT AUTO_INCREMENT PRIMARY KEY,
    property_id INT NOT NULL,
    tenant_id INT NOT NULL,
    monthly_rent DECIMAL(12,2) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE,
    status VARCHAR(15) NOT NULL DEFAULT 'ACTIVE',
    CONSTRAINT chk_rental_amount CHECK (monthly_rent > 0),
    CONSTRAINT chk_rental_status CHECK (status IN ('ACTIVE', 'ENDED')),
    CONSTRAINT fk_rental_property FOREIGN KEY (property_id) REFERENCES properties(property_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_rental_tenant FOREIGN KEY (tenant_id) REFERENCES customers(customer_id)
        ON UPDATE CASCADE ON DELETE RESTRICT
);

CREATE TABLE IF NOT EXISTS payments (
    payment_id INT AUTO_INCREMENT PRIMARY KEY,
    customer_id INT NOT NULL,
    property_id INT NOT NULL,
    type VARCHAR(15) NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    payment_date DATE NOT NULL,
    remarks VARCHAR(255),
    CONSTRAINT chk_payment_type CHECK (type IN ('ADVANCE', 'SALE', 'RENT')),
    CONSTRAINT chk_payment_amount CHECK (amount > 0),
    CONSTRAINT fk_payment_customer FOREIGN KEY (customer_id) REFERENCES customers(customer_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_payment_property FOREIGN KEY (property_id) REFERENCES properties(property_id)
        ON UPDATE CASCADE ON DELETE RESTRICT
);

CREATE INDEX idx_properties_location ON properties(location);
CREATE INDEX idx_properties_type ON properties(type);
CREATE INDEX idx_properties_status ON properties(status);
CREATE INDEX idx_properties_listing ON properties(listing_type);
CREATE INDEX idx_properties_agent ON properties(agent_id);
CREATE INDEX idx_customers_name ON customers(name);
CREATE INDEX idx_bookings_property ON bookings(property_id);
CREATE INDEX idx_bookings_customer ON bookings(customer_id);
CREATE INDEX idx_bookings_status ON bookings(status);
CREATE INDEX idx_rentals_property ON rentals(property_id);
CREATE INDEX idx_rentals_tenant ON rentals(tenant_id);
CREATE INDEX idx_rentals_status ON rentals(status);
CREATE INDEX idx_payments_customer_prop ON payments(customer_id, property_id);
CREATE INDEX idx_payments_date ON payments(payment_date);
