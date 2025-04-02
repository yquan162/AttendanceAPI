# Attendance System API

[![Java Version](https://img.shields.io/badge/Java-17%2B-blue.svg)](https://openjdk.java.net/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.2-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Gradle](https://img.shields.io/badge/Gradle-8.x-blue.svg)](https://gradle.org)
[![Database](https://img.shields.io/badge/Database-PostgreSQL%2017-blue.svg)](https://www.postgresql.org/)
[![License](https://img.shields.io/badge/License-MIT%20License-lightgrey.svg)](COPYING)

A robust Spring Boot application designed to manage meeting attendance, user roles, subteams, and tasks within an organization or team. It features JWT authentication with refresh tokens, TOTP-based 2FA, QR code generation for attendance scanning, fine-grained access control, and comprehensive administrative capabilities.

## Features

*   **User Management:**
    *   Registration (configurable on/off).
    *   Secure Login with JWT (Access + Refresh Tokens using RSA RS512).
    *   TOTP (Time-based One-Time Password) 2FA Setup & Verification.
    *   Password Reset using TOTP.
    *   User Profile Management (username, password, email, real name).
    *   Role-Based Access Control (SYSADMIN, ADMIN, LEAD, USER).
    *   Fine-grained Access Level Control (Levels 0-4) assignable to roles and users directly (see **Access Control** section below).
    *   Admin controls for user deletion, role changes, password resets, etc.
    *   User search/autocomplete functionality.
*   **Meeting Management:**
    *   Create, List, Update, Delete Meetings.
    *   Support for predefined (GENERAL, SUBTEAM, TEAM\_GENERAL) and CUSTOM meeting types.
    *   Meeting Scopes: GLOBAL, SUBTEAM, MULTI\_SUBTEAM.
    *   Configurable points per meeting.
    *   Activate/Deactivate meetings.
    *   Generate unique QR codes (Base64 & PNG endpoints) for each meeting token.
*   **Attendance Tracking:**
    *   Record attendance via QR code scanning (using meeting token).
    *   View attendance history for users and specific meetings.
    *   Submit and manage Absence Requests (Pending, Approved, Denied).
    *   Admin functionality to manually add/remove attendance records.
*   **Subteam & Task Management:**
    *   Create and manage Subteams with Leads, Co-Leads, and Members.
    *   Create, list, assign, update status (TODO, IN\_PROGRESS, DONE), and delete Subtasks within subteams.
    *   View tasks assigned to or created by the current user.
    *   Filter subteam tasks by status or assignee.
*   **Security:**
    *   JWT authentication with RSA RS512 signing.
    *   Secure Refresh Token mechanism with rotation and IP tracking.
    *   TOTP 2FA implementation using `googleauth` library.
    *   Password hashing using BCrypt.
    *   Rate Limiting:
        *   Per-endpoint limits (login, registration, scan, etc.).
        *   IP-based rate limiting to prevent abuse.
    *   Customizable Access Level system integrated with Spring Security method and web security.
    *   Input validation for requests and passwords.
    *   Secure handling of TOTP secrets (encrypted at rest).
*   **Administration:**
    *   Toggle user registration globally.
    *   Manage Access Levels and their assignment to roles/users.
    *   Manage system caches (clear specific/all caches).
    *   View JWT configuration details.
*   **API Documentation:**
    *   Integrated OpenAPI (Swagger UI) documentation.
*   **Build & Monitoring:**
    *   Gradle build system.
    *   Generates `build-info.properties` with version, time, Git commit/branch.
    *   Generates MD5 hash for the built JAR.
    *   Spring Boot Actuator endpoints (`/health`, `/info`, `/metrics`, `/caches`).
*   **Database:**
    *   PostgreSQL database support (tested up to v17).
    *   Flyway for automated database schema migrations.
    *   Connection pooling with HikariCP.
*   **Caching:**
    *   In-memory caching using Spring Cache and Caffeine for improved performance (User profiles, Access Levels, QR Codes, Config).

### Access Control: Roles and Access Levels

This application employs a dual-layer access control system:

1.  **Roles:** Standard Spring Security roles (`ROLE_SYSADMIN`, `ROLE_ADMIN`, `ROLE_LEAD`, `ROLE_USER`) define broad categories of users. These are assigned during user creation or updated by admins.
2.  **Access Levels:** A fine-grained numerical system (0-4) provides more specific permissions, complementing roles.
    *   `0`: SYSTEM (Highest Privilege - Typically for SysAdmin)
    *   `1`: ADMIN (Administrative Tasks)
    *   `2`: TEAM_LEAD (Subteam/Task Management Authority)
    *   `3`: MEMBER (Standard Team Member Actions)
    *   `4`: USER (Basic Read/Self-Service Actions)
    *   **Lower numbers indicate higher privileges.**
    *   Access levels are assigned to *roles* by default (see `V12__add_access_levels.sql`). For example, `ROLE_ADMIN` implicitly has levels 1, 2, 3, and 4.
    *   Admins (Level 0 or 1) can also assign specific access levels *directly* to individual users (`/api/admin/user-access`), overriding or supplementing their role-based levels.
    *   API endpoints are secured using `@RequiresAccessLevel` annotations or programmatically within security configurations (`SecurityConfig.java`, `MethodSecurityConfig.java`), checking if a user possesses the *required level or a higher one* (i.e., a lower number).

## Prerequisites

*   **Java:** JDK 17 or higher (required by Spring Boot 3.4+).
*   **Gradle:** Version 8.x recommended (compatible with the `build.gradle` script).
*   **PostgreSQL:** Version 10 or higher (Flyway 10.11.0 minimum version supports PG17).
*   **Git:** Required for cloning the repository and for the build process to capture commit information.
*   **(Optional) Compatible Terminal:** For the initial setup wizard (TUI). If the TUI fails, manual configuration is required.

## Getting Started

1.  **Clone the Repository:**
    ```bash
    git clone <repository-url>
    cd attendance-api
    ```

2.  **Initial Setup (First Run):**
    *   The application includes a Terminal User Interface (TUI) based setup wizard (`SetupWizard.java`) that runs automatically **only if `application.properties` is *not* found** in the project root directory (`<project-root>/application.properties`).
    *   **Run the application once using Gradle:**
        ```bash
        ./gradlew bootRun
        # or on Windows:
        # gradlew.bat bootRun
        ```
    *   The setup wizard will guide you through:
        *   **PostgreSQL Credentials:** Enter the username and password for your PostgreSQL server. The wizard attempts to connect and validate these credentials. Ensure the provided user has permissions to **create databases** (if `attendance_db` doesn't exist) and **manage schemas** (create/alter tables for Flyway).
        *   **RSA Key Directory:** Choose a location to store the RSA key pair used for signing JWTs. You can browse directories using the TUI. If you cancel or choose 'No', keys will be generated in a `keys` subdirectory within the project root.
    *   **Wizard Output:**
        *   Generates `application.properties` in the project root with necessary configurations (DB, JWT paths, TOTP secrets, default admin passwords, rate limits).
        *   Generates RSA private/public key pairs (`jwt_private.key`, `jwt_public.key`, `jwt_private.pem`, `jwt_public.pem`) in the chosen directory.
        *   Generates random secrets/passwords for security parameters.
    *   **Troubleshooting the Wizard:**
        *   The TUI requires a compatible terminal emulator (like Windows Terminal, WSL, standard Linux/macOS terminals). Older terminals (like `cmd.exe`) might not render correctly.
        *   If the TUI fails or you prefer manual setup, copy the `DEFAULT_PROPERTIES_TEMPLATE` from `src/main/java/org/somtech/ui/SetupWizard.java`, save it as `application.properties` in the project root, and fill in the required values (database credentials, passwords). You will also need to generate RSA keys manually (e.g., using `openssl`) and place them in the configured `jwt.key-directory`, updating the filenames in `application.properties` if necessary. Remember to also generate secure random values for `totp.encryption.key`, `totp.encryption.salt`, `app.sysadmin.password`, and `app.admin.password`.
    *   **Security:** Note down the generated `app.sysadmin.password` and `app.admin.password` from `application.properties`. **Change these passwords immediately** after logging in for the first time via the API.

3.  **Database Setup:**
    *   Ensure your PostgreSQL server is running.
    *   The application uses **Flyway** for database migrations. When the application starts for the first time after configuration, Flyway will automatically create the necessary tables and apply migrations found in `src/main/resources/db/migration`.

4.  **Run the Application:**
    ```bash
    ./gradlew bootRun
    # or on Windows:
    # gradlew.bat bootRun
    ```
    The API will typically be available at `http://localhost:8080` (or the port configured in `application.properties`).

## API Documentation

The API documentation is generated using OpenAPI 3 and is available through Swagger UI. Once the application is running, access it at:

`http://localhost:8080/swagger-ui.html`

Endpoints requiring authentication are marked with a lock icon and expect a JWT `Bearer` token in the `Authorization` header.

## Project Structure
```
.
├── build.gradle # Gradle build configuration
├── gradlew # Gradle wrapper script (Linux/macOS)
├── gradlew.bat # Gradle wrapper script (Windows)
├── gradle/ # Gradle wrapper files
├── keys/ # Default directory for generated RSA keys (created on first run)
├── src
│ ├── main
│ │ ├── java/org/somtech # Main application source code
│ │ │ ├── App.java # Spring Boot main application class
│ │ │ ├── config/ # Spring configuration classes (Security, DB, Cache, etc.)
│ │ │ ├── controller/ # API endpoint controllers
│ │ │ ├── dto/ # Data Transfer Objects for API requests/responses
│ │ │ ├── exception/ # Custom exception classes & handlers
│ │ │ ├── filter/ # Request filters (JWT Auth, IP Rate Limit)
│ │ │ ├── model/ # Data models (Entities, Enums, Requests, Responses)
│ │ │ ├── repository/ # Spring Data JPA repositories
│ │ │ ├── security/ # Security-specific classes (Services, Handlers, Aspects)
│ │ │ ├── service/ # Business logic services
│ │ │ ├── ui/ # Terminal UI classes (Setup Wizard)
│ │ │ ├── util/ # Utility classes (QR Code Generator)
│ │ │ └── validation/ # Custom validation annotations and validators
│ │ └── resources
│ │ ├── application.properties # Main application configuration (generated by wizard)
│ │ └── db/migration/ # Flyway SQL migration scripts (V1__, V2__, ...)
│ └── test # Unit and integration tests
└── README.md # This file
```


## Key Technologies

*   **Framework:** Spring Boot (Web, Data JPA, Security, Actuator, Cache)
*   **Language:** Java 17+
*   **Build Tool:** Gradle
*   **Database:** PostgreSQL
*   **Database Migrations:** Flyway
*   **Authentication:** JWT (jjwt library), Spring Security
*   **2FA:** TOTP (googleauth library)
*   **QR Codes:** ZXing ("Zebra Crossing")
*   **Caching:** Spring Cache + Caffeine
*   **API Documentation:** OpenAPI 3 (Springdoc)
*   **Utilities:** Lombok, Guava
*   **Terminal UI:** Lanterna (for Setup Wizard)
*   **Testing:** JUnit 5, Spring Boot Test

## Security Considerations

*   **JWT Keys:** The RSA private key (`jwt_private.key`/`.pem`) is the **master key** for signing tokens. Compromise of this key allows forging valid tokens. Protect it with strict file permissions (the setup wizard attempts this) and never commit it to version control. The public key (`jwt_public.key`/`.pem`) is used for verification and can be distributed more widely if needed.
*   **Default Passwords:** The initial `sysadmin` and `admin` passwords in `application.properties` (`app.sysadmin.password`, `app.admin.password`) are **randomly generated by the setup wizard**. You *must* change these via the API (`/api/users/me/password` or admin reset) after the first successful login. Do *not* leave the generated passwords in place.
*   **TOTP Secrets:** User-specific TOTP secrets are stored encrypted in the `users` table (`totp_secret` column). The encryption uses AES-CBC with a key derived from `totp.encryption.key` and `totp.encryption.salt` (found in `application.properties`). **Protect `application.properties`** as these values are needed to decrypt the secrets. Changing these values after secrets have been generated will render existing TOTP setups unusable.
*   **Rate Limiting:** The default rate limits (`app.rate-limiter.*`) are starting points. Monitor application usage and adjust these limits in `application.properties` to balance usability and protection against brute-force or denial-of-service attacks. Pay close attention to login, registration, and password reset endpoints.
*   **HTTPS:** **Crucial for production.** Never expose the API over plain HTTP in a production environment. Use a reverse proxy (Nginx, Apache, Caddy, etc.) to handle TLS termination (HTTPS). Configure CORS (`app.cors.allowed-origins`) appropriately for your frontend application's domain.
*   **Database Credentials:** Avoid hardcoding database credentials directly in `application.properties` in production. Use environment variables, Docker secrets, Kubernetes secrets, or a dedicated secrets management tool (like HashiCorp Vault).
*   **CSRF:** Currently disabled (`.csrf(AbstractHttpConfigurer::disable)` in `SecurityConfig.java`) as the primary authentication mechanism is stateless JWT via the `Authorization` header. If you introduce any session-based authentication or expect direct form submissions from browsers without JavaScript handling tokens, you **must enable and configure Spring Security's CSRF protection**.
*   **Dependencies:** Use tools like OWASP Dependency-Check or Snyk (via Gradle plugins or standalone) to regularly scan project dependencies for known security vulnerabilities and update them promptly.
*   **Input Validation:** The application uses Jakarta Bean Validation (`@Valid`, `@NotBlank`, etc.) on request DTOs. Ensure all user-controlled input is validated to prevent injection attacks and ensure data integrity. The custom `@ValidPassword` annotation enforces password complexity.

## Configuration

The main configuration file is `application.properties`, located in the project root directory. It's generated by the `SetupWizard` on the first run if it doesn't exist. Key properties include:

*   `server.port`: Port the application runs on (default: 8080).
*   `spring.datasource.url`, `username`, `password`: Database connection details.
*   `spring.flyway.locations`: Path to Flyway migration scripts.
*   `jwt.*`: JWT configuration (algorithm, key locations, expiration times).
*   `totp.encryption.*`: Keys for encrypting TOTP secrets.
*   `app.sysadmin.password`, `app.admin.password`: Initial passwords for default admin accounts.
*   `app.rate-limiter.*`: Rate limiting settings.
*   `spring.jpa.show-sql`: Set to `true` for debugging SQL queries.

**Environment Variables:** Spring Boot allows overriding properties using environment variables. This is the recommended approach for sensitive data (like passwords and keys) in production. Variable names follow a specific format: uppercase letters with underscores replacing dots and hyphens (e.g., `SPRING_DATASOURCE_PASSWORD` overrides `spring.datasource.password`).

## Database Migrations

Database schema changes are managed using Flyway. Migration scripts are located in `src/main/resources/db/migration`. They follow the naming convention `V<Version>__<Description>.sql` (e.g., `V1__Initial_schema.sql`). Flyway automatically applies pending migrations on application startup.

## Caching

The application utilizes Spring Cache with Caffeine as the provider for in-memory caching. Configured caches (see `CacheConfig.java` and `CacheManagementController`):

*   `userProfile`: Caches user profile data.
*   `userAccessLevels`: Caches resolved access levels for users.
*   `meetingQrCode`: Caches generated QR code images/bytes for meetings.
*   `accessLevels`, `accessLevelsByRole`, `usersWithAccessLevel`: Cache access level definitions and mappings.
*   `registrationConfig`: Caches the registration enabled status.

Admin endpoints are available under `/api/admin/cache` to list and clear caches.

## Rate Limiting

*   **Endpoint Limiting:** Configured in `RateLimiterConfig.java` using Guava's `RateLimiter` and controlled by `app.rate-limiter.*` properties.
*   **IP-Based Limiting:** Implemented in `IpRateLimitFilter.java` and `RateLimiterConfig.IpRateLimiterService`. Uses Caffeine caches to track request counts per IP within a time window and temporarily block IPs exceeding the limit (`app.rate-limiter.ip.*` properties).

## Build & Run Commands

*   **Run the application:**
    ```bash
    ./gradlew bootRun
    ```
*   **Build the project:**
    ```bash
    ./gradlew build
    ```
*   **Create the executable JAR:**
    ```bash
    ./gradlew bootJar
    ```
    The JAR file will be located in `build/libs/AttendanceAPI-*.jar`. An accompanying `.md5` file containing the JAR's hash will also be created.

## Contributing

Contributions are welcome! Please follow standard Fork & Pull Request workflows. Ensure code style consistency and add tests for new features.

## License

This project is governed by the MIT license.