# Attendance Management System - Backend API

A robust Spring Boot-based backend system for managing user attendance records, meetings, and access control with JWT authentication.

## 📋 Table of Contents
- [Technologies Used](#-technologies-used)
- [System Features](#-system-features)
- [🚀 Setup & Installation](#-setup--installation)
- [🔧 Configuration](#-configuration)
- [📚 API Documentation](#-api-documentation)
- [🔐 Authentication Flow](#-authentication-flow)
- [⚙️ Rate Limiting](#️-rate-limiting)
- [🧪 Testing Guidelines](#-testing-guidelines)
- [🐳 Deployment](#-deployment)
- [🚨 Troubleshooting](#-troubleshooting)
- [📞 Contact](#-contact)

## 🛠 Technologies Used
- **Core Framework**: Spring Boot 3.4.2
- **Database**: H2 (In-memory/File-based)
- **Security**: JWT Authentication/Authorization
- **API Docs**: OpenAPI 3 + Swagger UI
- **QR Generation**: ZXing 3.5.0
- **Rate Limiting**: Google Guava 33.4.0
- **Validation**: Bean Validation 3.0
- **Build Tool**: Gradle 8.4

## 🌟 System Features
- JWT-based authentication system
- Role-based access control (USER/ADMIN/SYSADMIN)
- QR code generation for meeting attendance
- Rate limiting on sensitive endpoints
- Comprehensive attendance tracking
- Absence request management
- Real-time meeting management
- Detailed API documentation
- H2 database console access

## 🚀 Setup & Installation

### Prerequisites
- Java JDK 17+
- Gradle 8.4+
- Postman (recommended for testing)

### Installation Steps
1. **Clone Repository**
   ```bash
   git clone https://git.yquan162.dev/yquan162/restAPI_EOC.git
   cd restAPI_EOC
   ```

2. **Build Project**
   ```bash
   ./gradlew clean build
   ```

3. **Run Application**
   ```bash
   ./gradlew bootRun
   ```

4. **Verify Setup**
    - Application starts on `http://localhost:8080`
    - H2 Console: `http://localhost:8080/h2-console`
        - JDBC URL: `jdbc:h2:file:./attendance`
        - User: `sa`
        - Password: (empty)

## 🔧 Configuration

Modify `application.properties` for different environments:

```properties
# Server Configuration
server.port=8080

# H2 Database
spring.datasource.url=jdbc:h2:file:./attendance
spring.datasource.driverClassName=org.h2.Driver
spring.datasource.username=sa
spring.datasource.password=
spring.h2.console.enabled=true

# JWT Configuration
jwt.secret=9833b6a1242171bfac376500c20ab9f01705b45a1f474db17b58c319125c9d82da8aee3cebaab74741f11722f8c2d49b4007d59872e5f982768c75cef89ebf3c
jwt.expiration=14400000  # 4 hours

# Rate Limiting
app.rate-limits.login=5/s
app.rate-limits.registration=2/s
```

## 📚 API Documentation

Access interactive documentation at runtime:

- **Swagger UI**: `http://localhost:8080/swagger-ui.html`
- **OpenAPI JSON**: `http://localhost:8080/v3/api-docs`

### Key Endpoints

#### Authentication

```http
POST /api/auth/login
Content-Type: application/json

{
  "username": "admin",
  "password": "password"
}
```

#### User Registration (When Enabled)

```http
POST /api/auth/register
Content-Type: application/json

{
  "username": "new_user",
  "password": "SecurePass123!"
}
```

#### Record Attendance

```http
POST /api/attendance/scan/{token}
Authorization: Bearer <JWT_TOKEN>
```

## 🔐 Authentication Flow

```mermaid
sequenceDiagram
    Frontend->>Backend: POST /api/auth/login
    Backend-->>Frontend: JWT Token
    Frontend->>Backend: Subsequent requests with JWT
    Backend->>Backend: Validate token
    Backend-->>Frontend: Protected resources
```

**Security Headers**

```http
Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...
X-Requested-With: XMLHttpRequest
```

## ⚙️ Rate Limiting

| Endpoint                | Rate Limit      | Header Feedback                  |
|-------------------------|----------------|----------------------------------|
| /api/auth/login        | 5 requests/s    | X-RateLimit-Remaining: 4        |
| /api/auth/register     | 2 requests/s    | X-RateLimit-Reset: 1592420453   |
| /api/users/me/absences | 3 requests/s    | Retry-After: 2                   |

## 🚦 CORS Configuration

Allowed Origins: `http://localhost:3000`
Allowed Methods: GET, POST, PUT, DELETE, PATCH
Allowed Headers: Authorization, Content-Type

## 🧪 Testing Guidelines

### Automated Tests

```bash
./gradlew test

# Generate test coverage report
./gradlew jacocoTestReport
```

### Manual Testing (Postman)

1. Import Postman Collection:
    - Download from `docs/postman_collection.json`

2. Environment Setup:

```json
   {
     "baseUrl": "http://localhost:8080",
     "jwtToken": "{{loginToken}}"
   }
```

3. Test Sequence:
    1. Authentication → Get Token
    2. User Management (Admin Role)
    3. Attendance Recording
    4. Meeting Management

### API Test Examples

**Successful Attendance Recording**

```bash
curl -X POST "http://localhost:8080/api/attendance/scan/550e8400" \
  -H "Authorization: Bearer eyJhbGci..."
```

**Error Response (401 Unauthorized)**

```json
{
  "timestamp": "2024-02-24T09:30:45.123Z",
  "status": 401,
  "error": "Unauthorized",
  "message": "Full authentication required",
  "path": "/api/attendance/scan/abc123"
}
```

## 🐳 Deployment

### Docker Setup

```dockerfile
FROM eclipse-temurin:17-jdk-jammy
COPY build/libs/*.jar app.jar
ENTRYPOINT ["java","-jar","/app.jar"]
```

Build and run:

```bash
docker build -t attendance-system .
docker run -p 8080:8080 attendance-system
```

### Cloud Deployment (AWS)

1. Create ECR Repository
2. Configure Elastic Beanstalk
3. Set environment variables:

```bash
SPRING_DATASOURCE_URL=jdbc:postgresql://...
JWT_SECRET=your-production-secret
```

## 🚨 Troubleshooting

| Issue                           | Solution                                 |
|---------------------------------|-----------------------------------------|
| 401 Unauthorized                | Check JWT token in Authorization header |
| 429 Too Many Requests           | Respect X-RateLimit headers            |
| Validation Errors               | Review error details in response body  |
| H2 Console Access Denied        | Enable `spring.h2.console.enabled=true`|
| Missing JWT in Swagger          | Click "Authorize" button in Swagger UI |

## 📞 Contact

For backend support:

- **Lead Developer**: Yi Cheng Quan
- **Email**: yquan162@tamu.edu
- **Discord**: icosmix

