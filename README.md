# CLOUDVAULT ☁️

### Secure Cloud Storage and Backup Management Platform

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.10-brightgreen)
![PostgreSQL](https://img.shields.io/badge/Database-PostgreSQL-blue)
![Docker](https://img.shields.io/badge/Containerization-Docker-2496ED)
![GitHub Actions](https://github.com/sahithikadimpati/CLOUDVAULT/actions/workflows/ci.yml/badge.svg)

CLOUDVAULT is a Java-based cloud storage and backup management platform designed to provide secure file storage, automated backup, data integrity verification, and recovery capabilities.

The project combines Spring Boot, PostgreSQL, Backblaze B2 cloud object storage, and Docker to demonstrate practical backend engineering and cloud infrastructure concepts.

---

## 🚀 Key Features

### 1. Cloud File Storage
- Upload files to cloud object storage.
- Store file metadata in PostgreSQL.
- Download stored files.
- Manage file versions.

### 2. Automated Backup and Recovery
- Maintain primary and backup cloud storage.
- Automatically back up uploaded files.
- Verify backup availability.
- Restore files from backup storage.

### 3. Data Integrity
- Generate SHA-256 file checksums.
- Verify file integrity.
- Detect changes through checksum comparison.

### 4. Authentication and Security
- User registration and authentication.
- Role-based access control.
- User-specific file ownership.
- Protection against unauthorized file access.

### 5. Database Management
- PostgreSQL for persistent metadata.
- Spring Data JPA for database operations.
- Flyway for database migration management.

### 6. Application Monitoring
- Spring Boot Actuator health endpoints.
- Docker container health checks.
- Automated application build and testing.

---

## 🛠️ Technology Stack

| Category | Technologies |
|---|---|
| Programming Language | Java 21 |
| Backend Framework | Spring Boot 4.0.10 |
| Security | Spring Security |
| Database | PostgreSQL |
| ORM | Spring Data JPA, Hibernate |
| Database Migrations | Flyway |
| Cloud Storage | Backblaze B2 |
| Cloud Integration | AWS SDK for Java (S3-compatible API) |
| Containerization | Docker, Docker Compose |
| API Documentation | SpringDoc OpenAPI |
| Build Tool | Maven |
| Testing | JUnit, Spring Boot Test |
| CI/CD | GitHub Actions |

---

## 🏗️ System Architecture

```mermaid
flowchart TB
    USER["User / Client"]

    subgraph APP["CLOUDVAULT — Spring Boot Application"]
        API["REST API"]
        SECURITY["Spring Security"]
        AUTH["Authentication and Authorization"]
        CONTROLLER["REST Controllers"]
        STORAGE_SERVICE["File Storage Service"]
        BACKUP_SERVICE["Backup and Recovery Service"]
        INTEGRITY["SHA-256 Integrity Verification"]
    end

    subgraph DATABASE["Metadata Layer"]
        DB[("PostgreSQL Database")]
        FLYWAY["Flyway Migrations"]
    end

    subgraph CLOUD["Cloud Object Storage"]
        PRIMARY[("Backblaze B2 Primary Bucket")]
        BACKUP[("Backblaze B2 Backup Bucket")]
    end

    USER --> API
    API --> SECURITY
    SECURITY --> AUTH
    SECURITY --> CONTROLLER

    CONTROLLER --> STORAGE_SERVICE
    CONTROLLER --> BACKUP_SERVICE

    STORAGE_SERVICE --> DB
    STORAGE_SERVICE --> PRIMARY
    STORAGE_SERVICE --> INTEGRITY

    BACKUP_SERVICE --> PRIMARY
    BACKUP_SERVICE --> BACKUP
    BACKUP_SERVICE --> DB

    INTEGRITY --> PRIMARY
    INTEGRITY --> BACKUP

    FLYWAY --> DB
```

### Main Components

- **Controllers:** Handle incoming REST API requests.
- **Services:** Implement storage, backup, integrity, and recovery operations.
- **Repositories:** Manage persistent database operations.
- **PostgreSQL:** Stores file metadata and application data.
- **Backblaze B2:** Provides cloud object storage.
- **Docker:** Runs the application and database in containers.
- **GitHub Actions:** Automates application builds and testing.

---

## 🔐 Data Integrity and Recovery

CLOUDVAULT uses SHA-256 checksums to verify file integrity.

The backup and recovery workflow supports:

1. Uploading a file to primary storage.
2. Creating a backup copy.
3. Verifying file integrity using SHA-256.
4. Checking backup availability.
5. Restoring a file from backup storage when required.

This demonstrates practical concepts related to data durability, backup management, and disaster recovery.

---

## 🐳 Running with Docker

### Prerequisites

- Docker Desktop
- Docker Compose
- Backblaze B2 credentials and configured storage buckets

### 1. Clone the repository

```bash
git clone https://github.com/sahithikadimpati/CLOUDVAULT.git
cd CLOUDVAULT
```

### 2. Configure environment variables

Create a `.env` file in the project root.

Configure the database and Backblaze B2 credentials using the environment variable names expected by `application.properties` and `docker-compose.yml`.

Never commit `.env` or expose cloud credentials.

### 3. Start the application

```bash
docker compose up -d --build
```

### 4. Check container status

```bash
docker compose ps
```

### 5. Check application health

```bash
curl http://localhost:8080/actuator/health
```

Expected response:

```json
{
  "status": "UP"
}
```

### 6. Stop the application

```bash
docker compose down
```

This stops the containers without deleting the persistent database volume.

---

## 🧪 Automated Testing

The project includes tests covering important application functionality, including:

- File storage operations.
- Backup and recovery.
- File integrity.
- Multi-user isolation.
- File ownership.
- Concurrent metadata operations.

Run tests locally:

```bash
./mvnw clean verify
```

On Windows PowerShell:

```powershell
.\mvnw.cmd clean verify
```

---

## ⚙️ Continuous Integration

CLOUDVAULT uses GitHub Actions for automated build and testing.

The CI workflow:

1. Checks out the repository.
2. Configures Java 21.
3. Enables Maven dependency caching.
4. Builds the application.
5. Executes automated tests.

Every push to `main` and pull request targeting `main` triggers the workflow.

**Latest CI status:**

[![CLOUDVAULT CI](https://github.com/sahithikadimpati/CLOUDVAULT/actions/workflows/ci.yml/badge.svg)](https://github.com/sahithikadimpati/CLOUDVAULT/actions/workflows/ci.yml)

[View GitHub Actions Workflow](https://github.com/sahithikadimpati/CLOUDVAULT/actions/workflows/ci.yml)

---

## 📖 API Documentation

CLOUDVAULT exposes REST APIs for application operations.

When the application is running, Swagger UI is available at:

```text
http://localhost:8080/swagger-ui/index.html
```

The API documentation can be used to explore available endpoints and their request and response formats.

---

## 🎯 Engineering Concepts Demonstrated

- REST API development
- Object-oriented programming with Java
- Cloud object storage integration
- Database persistence and migrations
- Authentication and authorization
- File integrity verification
- Backup and recovery strategies
- Multi-user data isolation
- Concurrent database operations
- Containerization
- Automated testing and CI

---

## 👩‍💻 Author

**Sahithi K**

B.Tech — Computer Science and Engineering

GitHub: [@sahithikadimpati](https://github.com/sahithikadimpati)

---

## 📌 Project Status

CLOUDVAULT is an actively developed backend engineering project.

The current implementation includes cloud file storage, automated backup, integrity verification, recovery functionality, user authentication, Docker deployment, and automated CI testing.