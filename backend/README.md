# Java Backend — Real Estate Management System

The entire backend of this project is written in **Java (Java 17+ / Spring Boot 3)** using **plain JDBC (`PreparedStatement`) and the DAO pattern** (without JPA/Hibernate).

## Package Structure (`backend/java/com/realestate/`)

| Package | Responsibility | Files |
| :--- | :--- | :--- |
| `com.realestate` | Application entry point | `RealEstateApplication.java` |
| `com.realestate.config` | Session auth interceptor, static resource config, JSON exception handler | `AuthInterceptor.java`, `WebConfig.java`, `GlobalExceptionHandler.java` |
| `com.realestate.controller` | Thin REST API controllers (`/api/**`) | `AuthController.java`, `PropertyController.java`, `CustomerController.java`, `AgentController.java`, `BookingController.java`, `RentalController.java`, `PaymentController.java`, `ReportController.java` |
| `com.realestate.dao` | All SQL (`PreparedStatement`), JDBC transactions, and business rules | `AdminDAO.java`, `PropertyDAO.java`, `CustomerDAO.java`, `AgentDAO.java`, `BookingDAO.java`, `RentalDAO.java`, `PaymentDAO.java`, `ReportDAO.java` |
| `com.realestate.model` | Domain POJOs | `Admin.java`, `Agent.java`, `Booking.java`, `Customer.java`, `Payment.java`, `Property.java`, `Rental.java` |
| `com.realestate.util` | JDBC connection, query/transaction helpers, salted SHA-256 hashing | `DBConnection.java`, `Db.java`, `PasswordUtil.java`, `AppException.java` |

Maven compiles directly from `backend/java` via `<sourceDirectory>backend/java</sourceDirectory>` in `../pom.xml`.
