# Real Estate Management System

A full-stack Java web application for managing properties, customers, agents, bookings, sales, rentals, payments, and analytical reports using **Spring Boot 3**, **Plain JDBC (`PreparedStatement` + DAO pattern)**, **MySQL 8**, and **Vanilla HTML/CSS/JavaScript**.

---

## Academic Details
- **Institution:** Anjuman Institute of Technology and Management (AITM), Bhatkal
- **Department:** Computer Science and Engineering (CSE)
- **Project Type:** Java Mini-Project
- **Team Members:**
  - Mohammed Ayad
  - Hamdan
  - Fouad Ikkeri
  - Suhaim Musba
- **Project Guide:** Mr. Syed Nooreain

---

## Key Features
1. **Admin Authentication & Security**
   - Session-based authentication (`HttpSession`) protecting all `/api/**` routes (except `/api/auth/login`).
   - SHA-256 password hashing with per-user 16-byte random salt (`PasswordUtil`).
   - Supports admin login, registering new admin accounts, changing passwords, and logout.
2. **Property Management & Advanced Search**
   - Add, update, delete, view, and update status (`AVAILABLE`, `BOOKED`, `SOLD`, `RENTED`) in grid or table view.
   - Multi-criteria search by location, property type, listing type (`SALE`/`RENT`), availability, bedroom count, and price range.
3. **Customer Management**
   - Full CRUD operations and instant keyword search across name, phone, email, address, and preferences.
4. **Agent Management & Commission Tracking**
   - Manage agent records, inspect assigned properties, and automatically calculate commissions (`commission_rate %` of payments received on that agent's properties).
5. **Booking & Sale Workflow (Transactional)**
   - Enforces `AVAILABLE` status before booking (prevents double booking).
   - Saves booking, marks property `BOOKED`, and records the `ADVANCE` payment inside the **same database transaction**.
   - Supports scheduling visits (`VISIT_SCHEDULED`), confirming bookings (`CONFIRMED`), cancelling (restores property to `AVAILABLE`), and completing sales (`COMPLETED` / `SOLD`).
6. **Rental Lease Management (Transactional)**
   - Start active leases (prevents double-renting, marks property `RENTED`) and end leases (restores property to `AVAILABLE`).
7. **Payments & Outstanding Balances**
   - Record `ADVANCE`, `SALE`, and `RENT` payments with overpayment prevention.
   - Live calculation: `Outstanding Balance = Property Price - (Advance + Sale Payments by Customer for Property)`.
8. **Reports, Charts & Exports**
   - Interactive Dashboard with KPI cards and HTML5 Canvas charts.
   - 7 dedicated reports: Availability, Sales & Bookings, Rentals, Customers, Payments, Outstanding Balances, and Agent Commissions.
   - One-click **CSV Export** and **Print-friendly** formatting.

---

## Architecture & Package Structure

```text
backend/
├── README.md                           # Java backend overview
└── java/com/realestate/
    ├── RealEstateApplication.java      # Spring Boot entry point
    ├── config/
    │   ├── AuthInterceptor.java        # Enforces HttpSession auth on /api/**
    │   ├── WebConfig.java              # Registers AuthInterceptor & /uploads/**
    │   └── GlobalExceptionHandler.java # Clean JSON error responses
    ├── controller/                     # Thin REST controllers calling DAOs
    │   ├── AuthController.java
    │   ├── PropertyController.java
    │   ├── CustomerController.java
    │   ├── AgentController.java
    │   ├── BookingController.java
    │   ├── RentalController.java
    │   ├── PaymentController.java
    │   └── ReportController.java
    ├── dao/                            # All SQL (PreparedStatement) & business rules
    │   ├── AdminDAO.java
    │   ├── PropertyDAO.java
    │   ├── CustomerDAO.java
    │   ├── AgentDAO.java
    │   ├── BookingDAO.java
    │   ├── RentalDAO.java
    │   ├── PaymentDAO.java
    │   └── ReportDAO.java
    ├── model/                          # Domain POJOs
    │   ├── Admin.java
    │   ├── Agent.java
    │   ├── Booking.java
    │   ├── Customer.java
    │   ├── Payment.java
    │   ├── Property.java
    │   └── Rental.java
    └── util/
        ├── DBConnection.java           # Plain JDBC DriverManager connection provider
        ├── Db.java                     # Reusable query/insert/update & transaction helpers
        ├── PasswordUtil.java           # Salted SHA-256 hashing & verification
        └── AppException.java           # Domain/HTTP status exception

src/main/resources/
├── application.properties              # Primary config (env vars / application-local.properties)
├── application-demo.properties         # H2 MySQL-compatibility mode demo profile
├── schema.sql                          # MySQL 8 DDL (tables, FKs, checks, indexes)
├── seed.sql                            # Karnataka sample dataset + default admin
└── static/                             # Vanilla HTML + CSS + JS frontend
    ├── login.html
    ├── index.html
    ├── css/styles.css
    └── js/
        ├── api.js
        ├── charts.js
        └── app.js
```

---

## Database Schema
Defined in [`schema.sql`](src/main/resources/schema.sql):
- `admin (admin_id, username, password_hash)`
- `agents (agent_id, name, phone, email, commission_rate)`
- `properties (property_id, type, location, price, area, bedrooms, description, listing_type, status, agent_id)`
- `customers (customer_id, name, phone, email, address, preferences)`
- `bookings (booking_id, property_id, customer_id, booking_date, visit_date, advance, status)`
- `rentals (rental_id, property_id, tenant_id, monthly_rent, start_date, end_date, status)`
- `payments (payment_id, customer_id, property_id, type, amount, payment_date, remarks)`

---

## Prerequisites
- **Java 17+** (tested with OpenJDK 26 using `--release 17`)
- **Apache Maven 3.9+**
- **MySQL 8.x** (or Docker with `docker-compose.yml`, or use the built-in H2 `demo` profile)

---

## Local Setup & Run Instructions

### Option A: Local MySQL 8 (Primary)
1. Create the database and load schema + seed data:
   ```sql
   CREATE DATABASE IF NOT EXISTS real_estate_db;
   ```
   ```bash
   mysql -u root -p real_estate_db < src/main/resources/schema.sql
   mysql -u root -p real_estate_db < src/main/resources/seed.sql
   ```
2. Configure database credentials using **either** environment variables or an untracked `application-local.properties` file:
   - Copy `application-local.properties.example` to `application-local.properties` and fill in your MySQL username and password.
   - Or set environment variables:
     ```bash
     export DB_URL="jdbc:mysql://localhost:3306/real_estate_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
     export DB_USERNAME="root"
     export DB_PASSWORD="your_mysql_password"
     ```
3. Build and run:
   ```bash
   mvn clean package
   mvn spring-boot:run
   ```

### Option B: Docker Compose (MySQL 8)
```bash
DB_PASSWORD=your_mysql_password docker compose up -d
DB_PASSWORD=your_mysql_password mvn spring-boot:run
```

### Option C: Quick H2 Demo Profile (No MySQL Setup Needed)
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=demo
```

Open **http://localhost:8080** in your browser.

---

## Default Login Credentials
- **Username:** `admin`
- **Password:** `Admin@123`

---

## REST API Overview

| Module | Endpoints |
| :--- | :--- |
| **Auth** | `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/auth/me`, `POST /api/auth/register`, `POST /api/auth/change-password` |
| **Properties** | `GET /api/properties` (supports filters), `GET /api/properties/{id}`, `POST /api/properties`, `PUT /api/properties/{id}`, `PATCH /api/properties/{id}/status`, `DELETE /api/properties/{id}` |
| **Customers** | `GET /api/customers?q=`, `GET /api/customers/{id}`, `POST /api/customers`, `PUT /api/customers/{id}`, `DELETE /api/customers/{id}` |
| **Agents** | `GET /api/agents`, `GET /api/agents/{id}`, `GET /api/agents/{id}/properties`, `POST /api/agents`, `PUT /api/agents/{id}`, `DELETE /api/agents/{id}` |
| **Bookings** | `GET /api/bookings`, `POST /api/bookings`, `PUT /api/bookings/{id}/schedule-visit`, `PUT /api/bookings/{id}/confirm`, `PUT /api/bookings/{id}/cancel`, `PUT /api/bookings/{id}/complete-sale` |
| **Rentals** | `GET /api/rentals`, `POST /api/rentals`, `PUT /api/rentals/{id}/end` |
| **Payments** | `GET /api/payments`, `POST /api/payments`, `GET /api/payments/outstanding` |
| **Reports** | `GET /api/reports/dashboard`, `availability`, `sales`, `rentals`, `customers`, `payments`, `outstanding`, `commissions` |

---

## Screenshots
Add screenshots of the running application in `docs/screenshots/` after deployment:
- `Login Page` — Admin sign-in view
- `Dashboard` — KPI summary cards, property status donut chart, payment breakdown bar chart, and recent bookings
- `Properties & Search` — Filterable Karnataka property grid/table view
- `Bookings & Sales` — Workflow controls (`Schedule Visit`, `Confirm`, `Complete Sale`, `Cancel`)
- `Reports & Exports` — Tabbed reporting with CSV export and print layout
