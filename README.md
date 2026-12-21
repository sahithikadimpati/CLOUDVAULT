# ☁️ CLOUDVAULT

### Secure Cloud Storage and Backup Management Platform

[![Java](https://img.shields.io/badge/Java-21-orange)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.10-brightgreen)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/Database-PostgreSQL-blue)](https://www.postgresql.org/)
[![Docker](https://img.shields.io/badge/Container-Docker-blue)](https://www.docker.com/)
[![Storage](https://img.shields.io/badge/Storage-Backblaze%20B2-red)](https://www.backblaze.com/cloud-storage)
[![CI](https://github.com/sahithikadimpati/CLOUDVAULT/actions/workflows/ci.yml/badge.svg)](https://github.com/sahithikadimpati/CLOUDVAULT/actions/workflows/ci.yml)

CLOUDVAULT is a secure cloud storage and backup management platform built using Java and Spring Boot.

It enables authenticated users to upload, store, retrieve, and manage files while maintaining backup copies in separate cloud storage buckets.

The platform incorporates file integrity verification, backup verification, version management, user-level access isolation, and containerized deployment.

---

## 🚀 Key Features

### 1. Cloud File Storage
- Upload files to cloud object storage.
- Store files using Backblaze B2.
- Download previously uploaded files.
- Maintain file metadata in PostgreSQL.

### 2. Automated Backup
- Automatically create backup copies of uploaded files.
- Maintain separate primary and backup storage buckets.
- Track backup metadata and availability.

### 3. File Integrity Verification
- Generate SHA-256 checksums.
- Verify file integrity.
- Detect changes through checksum comparison.
- Verify backup file integrity.

### 4. Backup Recovery
- Restore files using available backup copies.
- Maintain backup status information.
- Support recovery operations through REST APIs.

### 5. File Version Management
- Maintain multiple versions of files.
- Retrieve file version history.
- Track version information using database metadata.

### 6. Authentication and Security
- Spring Security authentication.
- HTTP Basic Authentication.
- BCrypt password hashing.
- User-specific file ownership.
- Multi-user data isolation.
- Protected API endpoints.

### 7. Containerized Deployment
- Docker-based application deployment.
- Docker Compose orchestration.
- PostgreSQL container with persistent storage.
- Application health checks.

### 8. API Documentation
- Interactive Swagger UI.
- OpenAPI documentation.
- Documented REST endpoints.

---

## 🏗️ System Architecture

```mermaid
flowchart TB
    U[Client / Postman]
    S[Spring Security]
    A[Spring Boot REST API]

    subgraph Application Layer
        FC[File Controller]
        AC[Authentication Controller]
        FS[File Storage Service]
        BS[Backup Service]
        IV[Integrity Verification]
        VS[Version Management]
    end

    DB[(PostgreSQL)]
    P[(Backblaze B2 Primary Bucket)]
    B[(Backblaze B2 Backup Bucket)]

    U --> S
    S --> A
    A --> FC
    A --> AC

    FC --> FS
    FC --> BS
    FC --> IV
    FC --> VS

    FS --> P
    BS --> P
    BS --> B
    IV --> P
    IV --> B

    FC --> DB
    AC --> DB
    FS --> DB
    BS --> DB
    VS --> DB
```

### Architecture Components

| Component | Responsibility |
|---|---|
| Spring Boot | Backend application framework |
| Spring Security | Authentication and authorization |
| PostgreSQL | User accounts and file metadata |
| Backblaze B2 | Cloud object storage |
| Primary Bucket | Main file storage |
| Backup Bucket | Backup file storage |
| Docker | Application containerization |
| Docker Compose | Multi-container orchestration |
| Flyway | Database schema migrations |
| SpringDoc OpenAPI | API documentation |
| Spring Boot Actuator | Application health endpoints |

---

## 🛠️ Technology Stack

| Category | Technology |
|---|---|
| Programming Language | Java 21 |
| Backend Framework | Spring Boot 4 |
| Security | Spring Security |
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
- Backblaze B2 account and configured storage buckets

### 1. Clone the Repository

```bash
git clone https://github.com/sahithikadimpati/CLOUDVAULT.git
```

```bash
cd CLOUDVAULT
```

### 2. Configure Environment Variables

Create a `.env` file in the project root.

Configure the required database credentials and Backblaze B2 access credentials according to the environment variable names used in the application configuration.

**Important:** Never commit `.env` or cloud access credentials to GitHub.

### 3. Start the Application

```bash
docker compose up -d --build
```

### 4. Check Container Status

```bash
docker compose ps
```

### 5. Check Application Health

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
| POST | `/api/files/upload` | Upload a file |
| GET | `/api/files` | Retrieve user's files |
| GET | `/api/files/{storageId}` | Download a file |
| GET | `/api/files/{storageId}/verify` | Verify file integrity |
| GET | `/api/files/{storageId}/backup/verify` | Verify backup integrity |
| POST | `/api/files/{storageId}/restore` | Restore a file |
| GET | `/api/files/versions` | Retrieve file version history |

All protected endpoints require authentication.

For the complete API specification, use Swagger UI.

---

## 📖 API Documentation

Interactive API documentation is available through Swagger UI.

**Swagger UI:**

```text
http://localhost:8080/swagger-ui/index.html
```

**OpenAPI JSON:**

```text
http://localhost:8080/v3/api-docs
```

---

## 🔐 Security Architecture

CLOUDVAULT incorporates multiple security mechanisms:

- Authenticated access to protected endpoints.
- BCrypt password hashing.
- User-level file ownership validation.
- Multi-user data isolation.
- Private cloud storage buckets.
- Environment-based credential configuration.
- Database schema validation.
- Production-oriented error handling.

---

## 🧪 Testing

The project includes automated tests using JUnit.

Run the Maven verification lifecycle on Windows:

```powershell
.\mvnw.cmd clean verify
```

The project also supports API testing through Postman.

Key API operations include:

- User registration and authentication.
- File upload and download.
- File integrity verification.
- Backup verification.
- File version retrieval.
- User-level access isolation.

---

## 🔄 Continuous Integration

GitHub Actions is used for continuous integration.

The workflow automates project validation whenever changes are pushed to the repository.

**CI Workflow:**

[View GitHub Actions](https://github.com/sahithikadimpati/CLOUDVAULT/actions)

---

## 💡 Engineering Concepts Demonstrated

CLOUDVAULT demonstrates practical implementation of:

- Object storage architecture.
- REST API development.
- Authentication and authorization.
- Database persistence and migrations.
- File integrity using cryptographic hashing.
- Cloud backup strategies.
- File version management.
- Multi-user access isolation.
- Docker-based deployment.
- Automated testing and CI.

---

## 🔮 Future Enhancements

Potential improvements include:

- Role-based access control.
- Pre-signed download URLs.
- Configurable backup retention policies.
- Scheduled backup verification.
- Advanced audit logging.
- Cloud deployment.
- Distributed caching.
- Advanced recovery automation.

---

## 👩‍💻 Author

**Sahithi Kadimpati**

B.Tech – Computer Science and Engineering

GitHub: [sahithikadimpati](https://github.com/sahithikadimpati)

Project Repository: [CLOUDVAULT](https://github.com/sahithikadimpati/CLOUDVAULT)

---

### Project Status

**Core implementation completed.**

CLOUDVAULT is an ongoing engineering project focused on secure cloud storage, backup management, file integrity, and reliable backend architecture.