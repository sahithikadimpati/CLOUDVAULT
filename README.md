# ☁️ CLOUDVAULT

### Secure Cloud Storage and Backup Management Platform

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.4-brightgreen)
![PostgreSQL](https://img.shields.io/badge/Database-PostgreSQL-blue)
![Docker](https://img.shields.io/badge/Container-Docker-blue)
![Backblaze B2](https://img.shields.io/badge/Storage-Backblaze%20B2-red)
[![CI](https://github.com/sahithikadimpati/CLOUDVAULT/actions/workflows/ci.yml/badge.svg)](https://github.com/sahithikadimpati/CLOUDVAULT/actions/workflows/ci.yml)

CLOUDVAULT is a secure cloud storage and backup management platform built using Java and Spring Boot.

It enables authenticated users to upload, store, retrieve, and manage files while maintaining backup copies in separate cloud storage buckets.

The platform combines cloud object storage, automated backup management, SHA-256 integrity verification, file versioning, authentication, and disaster recovery capabilities.

---

## 🚀 Key Features

### 1. Cloud File Storage
- Upload files to cloud object storage.
- Store files using Backblaze B2.
- Download previously uploaded files.
- Maintain file metadata in PostgreSQL.
- Support authenticated file access.

### 2. Automated Cloud Backup
- Automatically create backup copies of uploaded files.
- Maintain separate primary and backup storage buckets.
- Track backup metadata and availability.
- Verify backup integrity independently.

### 3. File Integrity Verification
- Generate SHA-256 cryptographic checksums.
- Verify uploaded file integrity.
- Detect file corruption or unexpected changes through checksum comparison.
- Verify backup file integrity.

### 4. Backup Recovery
- Restore files using available backup copies.
- Recover files after primary storage loss.
- Maintain backup status information.
- Support recovery operations through REST APIs.

### 5. File Version Management
- Maintain multiple versions of files.
- Retrieve file version history.
- Track version information using database metadata.

### 6. Authentication and Security
- Spring Security integration.
- JWT-based access authentication.
- HTTP Basic Authentication support.
- BCrypt password hashing.
- Persistent refresh tokens.
- Refresh-token rotation and reuse detection.
- Logout and token revocation.
- User-specific file ownership validation.
- Multi-user data isolation.
- Protected API endpoints.

### 7. API Protection
- Configurable API rate limiting.
- Selective CSRF protection for Basic Authentication requests.
- Centralized exception handling.
- Structured authentication and authorization responses.
- Production-oriented error handling.

### 8. Containerized Deployment
- Docker-based application deployment.
- Docker Compose orchestration.
- PostgreSQL container with persistent storage.
- Application health checks.
- Separate production configuration.

### 9. API Documentation
- Interactive Swagger UI.
- OpenAPI documentation.
- Documented REST endpoints.

---

## 🏗️ System Architecture

```mermaid
flowchart TB
    U["User / Postman Client"]

    subgraph APP["CLOUDVAULT - Spring Boot Application"]
        SEC["Spring Security"]
        JWT["JWT Authentication"]
        RL["Rate Limiting"]
        FC["REST Controllers"]

        FS["File Storage Service"]
        BS["Backup Service"]
        IV["Integrity Verification"]
        RS["Recovery and Restore"]
        VS["Version Management"]
    end

    subgraph DATA["Data Layer"]
        DB[("PostgreSQL Database")]
    end

    subgraph CLOUD["Backblaze B2 Cloud Storage"]
        P[("Primary Storage Bucket")]
        B[("Backup Storage Bucket")]
    end

    U --> SEC
    SEC --> JWT
    JWT --> RL
    RL --> FC

    FC --> FS
    FC --> BS
    FC --> IV
    FC --> RS
    FC --> VS

    FS --> P
    FS --> DB

    BS --> P
    BS --> B
    BS --> DB

    IV --> P
    IV --> B

    RS --> B
    RS --> P
    RS --> DB

    VS --> DB
```

### Architecture Components

| Component | Responsibility |
|---|---|
| Spring Boot | Backend application framework |
| Spring Security | Authentication and authorization |
| JWT | Access-token authentication |
| PostgreSQL | User accounts and file metadata |
| Backblaze B2 | Cloud object storage |
| Primary Bucket | Main file storage |
| Backup Bucket | Backup file storage |
| SHA-256 | File integrity verification |
| Docker | Application containerization |
| Docker Compose | Multi-container orchestration |
| Flyway | Database schema migrations |
| SpringDoc OpenAPI | API documentation |
| Spring Boot Actuator | Application health monitoring |

---

## 🛠️ Technology Stack

| Category | Technology |
|---|---|
| Programming Language | Java 21 |
| Backend Framework | Spring Boot 4.1.4 |
| Security | Spring Security |
| Authentication | JWT |
| Password Hashing | BCrypt |
| Database | PostgreSQL |
| ORM | Spring Data JPA / Hibernate |
| Database Migrations | Flyway |
| Cloud Storage | Backblaze B2 |
| Storage Integration | AWS SDK for Java v2 (S3 API) |
| API Architecture | REST |
| API Documentation | Swagger / OpenAPI |
| Containerization | Docker |
| Orchestration | Docker Compose |
| Build Tool | Maven |
| Testing | JUnit |
| CI/CD | GitHub Actions |
| Version Control | Git / GitHub |

---

## 📂 Project Structure

```text
cloudvault/
│
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/cloudvault/
│   │   │       ├── config/
│   │   │       ├── controller/
│   │   │       ├── dto/
│   │   │       ├── entity/
│   │   │       ├── exception/
│   │   │       ├── repository/
│   │   │       ├── security/
│   │   │       └── service/
│   │   │
│   │   └── resources/
│   │       ├── db/
│   │       │   └── migration/
│   │       ├── application.properties
│   │       └── application-prod.properties
│   │
│   └── test/
│
├── .github/
│   └── workflows/
│
├── Dockerfile
├── docker-compose.yml
├── .gitignore
├── mvnw
├── mvnw.cmd
├── pom.xml
└── README.md
```

---

## ⚙️ Running the Project

### Prerequisites

- Java 21
- Docker Desktop
- Git
- Backblaze B2 account
- Configured primary and backup storage buckets

### 1. Clone the Repository

```bash
git clone https://github.com/sahithikadimpati/CLOUDVAULT.git
```

### 2. Navigate to the Project

```bash
cd CLOUDVAULT
```

### 3. Configure Environment Variables

Create a `.env` file in the project root.

Configure the required database credentials, JWT secret, and Backblaze B2 access credentials according to the environment variable names used in the application configuration.

**Security:** Never commit `.env` files, passwords, JWT secrets, or cloud access credentials to GitHub.

### 4. Start the Application

```bash
docker compose up -d --build
```

### 5. Check Container Status

```bash
docker compose ps
```

### 6. Check Application Health

Open:

```text
http://localhost:8080/actuator/health
```

A successful response should report:

```json
{
  "status": "UP"
}
```

---

## 📡 REST API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/auth/register` | Register a new user |
| POST | `/api/auth/login` | Authenticate a user |
| POST | `/api/auth/refresh` | Refresh an access token |
| POST | `/api/auth/logout` | Logout and revoke refresh tokens |
| GET | `/api/csrf` | Retrieve CSRF token information |
| POST | `/api/files/upload` | Upload a file |
| GET | `/api/files` | Retrieve user's files |
| GET | `/api/files/{storageId}` | Download a file |
| GET | `/api/files/{storageId}/verify` | Verify file integrity |
| GET | `/api/files/{storageId}/backup/verify` | Verify backup integrity |
| POST | `/api/files/{storageId}/restore` | Restore a file from backup |
| POST | `/api/files/{storageId}/simulate-primary-loss` | Simulate primary storage loss for recovery testing |
| GET | `/api/files/versions` | Retrieve file version history |

All protected endpoints require appropriate authentication and authorization.

The primary-loss simulation endpoint is intended for controlled recovery testing and should remain disabled in production environments.

For the complete API specification, refer to Swagger UI.

---

## 📖 API Documentation

CLOUDVAULT provides interactive API documentation through SpringDoc OpenAPI.

**Swagger UI:**

```text
http://localhost:8080/swagger-ui/index.html
```

**OpenAPI JSON:**

```text
http://localhost:8080/v3/api-docs
```

Swagger UI allows developers to explore available endpoints, inspect request and response structures, and execute API operations.

---

## 🔐 Security Architecture

CLOUDVAULT incorporates multiple security mechanisms:

- JWT-based access authentication.
- Persistent refresh-token management.
- Refresh-token rotation and reuse detection.
- BCrypt password hashing.
- User-level file ownership validation.
- Multi-user data isolation.
- Protected REST endpoints.
- Configurable API rate limiting.
- Private cloud storage buckets.
- Environment-based credential configuration.
- Database schema validation.
- Centralized exception handling.

### CSRF Protection

CLOUDVAULT implements selective Cross-Site Request Forgery (CSRF) protection:

- CSRF tokens are provided through the `/api/csrf` endpoint.
- Tokens are stored in the `XSRF-TOKEN` cookie.
- Basic Authentication requests that modify server state must include the `X-XSRF-TOKEN` header.
- JWT Bearer authentication requests do not require CSRF tokens under the configured security rules.
- This mechanism provides additional protection against cross-site request forgery in browser-based authentication scenarios.

---

## 🧪 Testing

The project includes automated tests using JUnit.

Run the complete Maven verification lifecycle on Windows:

```powershell
.\mvnw.cmd clean verify
```

API functionality can also be tested using Postman.

Important operations include:

- User registration and authentication.
- JWT access and refresh-token operations.
- File upload and download.
- Automatic cloud backup.
- File integrity verification.
- Backup integrity verification.
- File restoration.
- File version retrieval.
- User-level access isolation.
- Authentication and rate-limit enforcement.

---

## 🔄 Continuous Integration

CLOUDVAULT uses GitHub Actions for continuous integration.

The CI workflow automates project validation when changes are pushed to the repository.

**CI Workflow:**

[View GitHub Actions](https://github.com/sahithikadimpati/CLOUDVAULT/actions)

---

## 💡 Engineering Concepts Demonstrated

CLOUDVAULT demonstrates practical implementation of:

- Cloud object storage architecture.
- RESTful API development.
- Authentication and authorization.
- JWT and refresh-token lifecycle management.
- Database persistence and schema migrations.
- Cryptographic file integrity verification.
- Automated cloud backup strategies.
- Disaster recovery and restoration.
- File version management.
- Multi-user access isolation.
- API rate limiting.
- CSRF protection.
- Docker-based deployment.
- Automated testing and continuous integration.

---

## 🔮 Future Enhancements

Potential improvements include:

- Pre-signed download URLs.
- Configurable backup retention policies.
- Scheduled backup verification.
- Advanced audit logging.
- Cloud deployment.
- Distributed caching.
- Advanced monitoring and observability.
- Additional recovery automation.

---

## 👩‍💻 Author

**Sahithi Kadimpati**

B.Tech – Computer Science and Engineering

GitHub: [sahithikadimpati](https://github.com/sahithikadimpati)

Project Repository: [CLOUDVAULT](https://github.com/sahithikadimpati/CLOUDVAULT)

---

### Project Status

**Core implementation completed.**

CLOUDVAULT is an engineering project focused on secure cloud storage, automated backup management, file integrity verification, authentication, and reliable backend recovery architecture.