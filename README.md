# MyShowPal - Spring Boot Backend

This repository contains the archive for the backend application **MyShowPal**. It was my Capstone project during my apprenticeship. It is built using Spring Boot. It provides the core APIs and business logic to power the Angular frontend, facilitating event browsing and ticket booking with integrated payments using Razorpay.

---

## Table of Contents

1.  [About The Project](#1-about-the-project)
2.  [Key Features](#2-key-features)
3.  [Basic Project Structure](#3-basic-project-structure)
4.  [Technologies & Libraries Used](#4-technologies--libraries-used)
5.  [Getting Started](#5-getting-started)
    * [Prerequisites](#prerequisites)
    * [Configuration](#configuration)
    * [Build and Run](#build-and-run)
6.  [API Endpoints](#6-api-endpoints)
7.  [Future Enhancements](#7-future-enhancements)
8.  [Contact](#8-contact)

---

## 1. About The Project

This Spring Boot backend serves as the robust foundation for an event booking platform. It's designed to handle user authentication, event lifecycle management and secure payment processing. The core functionalities are centered around:

* **Secure User & Admin Management:** Separate roles and authentication mechanisms for users and event hosts.
* **Comprehensive Event Management:** APIs for creating, listing, updating, and deleting events.
* **Integrated Payment Gateway:** Seamless integration with Razorpay for handling online payments, including advanced features like split payments (Razorpay Route) to distribute funds to event hosts.

The application adheres to RESTful principles, providing a clean and predictable API for consumption by the frontend.

## 2. Key Features

* **User & Admin Authentication:**
    * Registration and Login for both regular users and administrative roles.
    * JWT (JSON Web Token) based authentication for stateless API security.
    * Spring Security for authorization and protecting API endpoints.
* **Event Management:**
    * CRUD (Create, Read, Update, Delete) operations for events.
    * Create Multiple Listings for Different Categories of Events
* **Payment Gateway Integration (Razorpay):**
    * Creation of Razorpay Orders for secure payment initiation.
    * Implementation of Razorpay Route for automatic split payments (platform commission, event host payout).
    * Linked Account onboarding using Razorpay-hosted forms for hosts' KYC and bank details.
* **Role-Based Access Control:** Differentiates access rights for users and administrators.
* **API Security:** CSRF protection disabled (common for stateless REST APIs), session management set to stateless.
* **Data Persistence:** Uses PostgreSQL for relational data storage with Spring Data JPA.

## 3. Basic Project Structure

The project follows a standard Spring Boot application structure, organized into logical packages:

````
src/main/java/com/evergreen/bookings/
├── configuration/           # Spring Security, JWT and other application configurations
├── controller/              # REST API endpoints (e.g., UserController, EventController, PaymentController etc)
├── converter/               # Converting Complex Java Data Structures to Postgres Data Types
├── DTO/                     # Data Transfer Objects for request/response bodies and Enums
├── entity/                  # JPA Entities (e.g., User, Event, Booking)
├── exception/               # Custom Exception Types to handle Application-Specific Edge Cases
├── repository/              # Data access layer (Spring Data JPA interfaces for entities)
├── service/                 # Business logic and coordination (e.g., UserService, EventService, RazorpayService)
└── [BookingApplication.java] # Main Spring Boot application class
src/main/resources/
└── application.properties   # Application configurations (database, Razorpay keys, JWT)
````
## 4. Technologies & Libraries Used

The backend is built with the following key technologies and libraries:

* **Java 24**
* **Spring Boot 4.0**: The core framework for rapid application development.
* **Spring Security**: For authentication (JWT) and authorization (role-based access control).
* **Spring Data JPA**: Simplifies database interactions with ORM (Hibernate as default provider).
* **[PostgreSQL]**: Relational database for storing application data.
* **`java-jwt` (or `nimbus-jose-jwt` via Spring Security OAuth2)**: For JWT token generation and validation.
* **Razorpay Java SDK**: Official library for integrating with Razorpay APIs (Orders, Payments, Route, Linked Accounts).
* **`org.json`**: Used internally by Razorpay SDK for JSON payload construction.
* **Maven**: Dependency management and build automation.

## 5. Getting Started

Follow these steps to get the Spring Boot backend up and running on your local machine.

### Prerequisites

* **Java Development Kit (JDK) 24**
* **Apache Maven 3.8.7+**
* **[PostgreSQL] Database**: Ensure a PostgreSQL instance is running (locally or via Docker).
* **Razorpay Account**:
    * A Razorpay account (you can use a free developer account).
    * **Test Mode API Keys** (Key ID and Key Secret) for integration.
    * At least one **Test Linked Account** created in your RazorpayX dashboard (under Route -> Linked Accounts) with status `activated` for testing split payments.

### Configuration

1.  **Clone the repository:**
    ```bash
    git clone https://github.com/git@gitlab.com:capstone-project8080/booking-application.git

    cd bookings
    ```
2.  **Database Setup:**
    * Create a new database in PostgreSQL named `capstonedb`.
    * Update `src/main/resources/application.properties` with your database connection details:
        ```properties
        spring.datasource.url=jdbc:postgresql://localhost:5432/capstonedb
        spring.datasource.username=your_db_user
        spring.datasource.password=your_db_password
        spring.jpa.hibernate.ddl-auto=update # Or 'create' for fresh start
        spring.jpa.show-sql=true
        ```
3.  **Razorpay Configuration:**
    * Add your Razorpay Test API Keys to `application.properties`:
        ```properties
        razorpay.key.id=rzp_test_YOUR_RAZORPAY_TEST_KEY_ID
        razorpay.key.secret=YOUR_RAZORPAY_TEST_KEY_SECRET
        ```
4.  **JWT Keys Configuration:**
    * Ensure your `JWTService` correctly loads RSA public and private keys. These are typically generated and stored securely (e.g., in `application.properties` as Base64 encoded strings).

### Build and Run

1.  **Build the project:**
    ```bash
    mvn clean install
    ```
2.  **Run the application:**
    ```bash
    mvn spring-boot:run
    ```
    The application should start on `http://localhost:8443`.

## 6. API Endpoints

The backend exposes a set of RESTful APIs.

**Some key endpoint categories:**

* **Authentication:**
    * `POST /api/user/register`
    * `POST /api/user/login`
    * `POST /api/admin/register`
    * `POST /api/admin/login`
    * `POST /api/user/refresh`
* **Event Management:**
    * `POST /api/admin/listing/create`
    * `PUT /api/admin/listing/edit/{listing-id}`
    * `DELETE /api/admin/listing/edit/{listing-id}`
* **Customer-specific APIs:**
    * `GET /api/user/events`
    * `GET /api/user/event/{event-id}`
    * `GET /api/booking`
    * `POST /api/booking/create`
    * `POST /api/booking/verify-payment`

## 7. Future Enhancements

* Implement robust logging and monitoring.
* Integrate with a dedicated email service for notifications.
* Add comprehensive validation for all incoming requests.
* Implement pagination and filtering for list endpoints.
* Explore caching mechanisms for frequently accessed data.
* Add more detailed error handling and custom exceptions.
* Implement CI/CD pipeline for automated deployments.

## 8. Contact

**Team 7**
* Shashank Salian @shash786
* Varun Handu @varunhandu

---
