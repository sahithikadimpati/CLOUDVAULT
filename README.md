# ☁️ CLOUDVAULT

### Secure Cloud Storage and Backup Management Platform

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.10-brightgreen)
![PostgreSQL](https://img.shields.io/badge/Database-PostgreSQL-blue)
![Docker](https://img.shields.io/badge/Containerization-Docker-2496ED)
![Prometheus](https://img.shields.io/badge/Monitoring-Prometheus-orange)
![Grafana](https://img.shields.io/badge/Dashboard-Grafana-F46800)
![GitHub Actions](https://github.com/sahithikadimpati/CLOUDVAULT/actions/workflows/ci.yml/badge.svg)

CLOUDVAULT is a Java-based cloud storage and backup management platform designed to provide secure file storage, automated backup, data integrity verification, and recovery capabilities.

The platform combines Spring Boot, PostgreSQL, Backblaze B2 cloud object storage, Docker, and monitoring tools to demonstrate practical backend engineering, cloud infrastructure, security, and system reliability concepts.

---

## 🚀 Key Features

### 1. Cloud File Storage
- Upload files to cloud object storage.
- Store file metadata in PostgreSQL.
- Download stored files.
- Manage file versions.
- Integrate with Backblaze B2 through its S3-compatible API.

### 2. Automated Backup and Recovery
- Maintain primary and backup cloud storage.
- Automatically back up uploaded files.
- Verify backup availability.
- Support file restoration from backup storage.

### 3. Data Integrity Verification
- Generate SHA-256 file checksums.
- Verify stored file integrity.
- Detect unexpected file modifications through checksum comparison.
- Verify backup integrity.

### 4. Authentication and Security
- User registration and authentication.
- Spring Security integration.
- Password hashing.
- User-specific file ownership.
- Protection against unauthorized file access.
- Stateless HTTP Basic authentication.

### 5. Database Management
- PostgreSQL for persistent metadata.
- Spring Data JPA for database operations.
- Hibernate ORM.
- Flyway for database schema migrations.

### 6. Containerization and Deployment
- Docker-based application deployment.
- Docker Compose for multi-container orchestration.
- Persistent database storage using Docker volumes.
- Container health checks.

### 7. Monitoring and Observability
- Spring Boot Actuator health endpoints.
- Prometheus for application metrics collection.
- Grafana for monitoring dashboards.
- Docker container health monitoring.

### 8. Continuous Integration
- GitHub Actions workflow.
- Automated Maven builds.
- Automated test execution.
- CI verification on pushes and pull requests.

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
| Monitoring | Prometheus |
| Visualization | Grafana |
| API Documentation | SpringDoc OpenAPI, Swagger UI |
| Build Tool | Maven |
| Testing | JUnit, Spring Boot Test |
| CI/CD | GitHub Actions |

---

## 🏗️ System Architecture

```mermaid
flowchart TB
    USER["User / Client"]

    subgraph DOCKER["Docker Compose Environment"]
        subgraph APP["CLOUDVAULT - Spring Boot Application"]
            API["REST API"]
            SECURITY["Spring Security"]
            AUTH["Authentication and Authorization"]
            CONTROLLERS["REST Controllers"]
            STORAGE["File Storage Service"]
            BACKUP["Backup and Recovery Service"]
            INTEGRITY["SHA-256 Integrity Verification"]
            ACTUATOR["Spring Boot Actuator"]
        end

        DB[("PostgreSQL Database")]
        PROM["Prometheus"]
        GRAFANA["Grafana"]
    end

    subgraph CLOUD["Backblaze B2 Cloud Storage"]
        PRIMARY[("Primary Bucket")]
        SECONDARY[("Backup Bucket")]
    end

    USER --> API
    API --> SECURITY
    SECURITY --> AUTH
    SECURITY --> CONTROLLERS

    CONTROLLERS --> STORAGE
    CONTROLLERS --> BACKUP

    STORAGE --> DB
    STORAGE --> PRIMARY
    STORAGE --> INTEGRITY

    BACKUP --> PRIMARY
    BACKUP --> SECONDARY
    BACKUP --> DB

    INTEGRITY --> PRIMARY
    INTEGRITY --> SECONDARY

    ACTUATOR --> PROM
    PROM --> GRAFANA
```

### Main Components

| Component | Responsibility |
|---|---|
| REST Controllers | Handle incoming API requests |
| Spring Security | Handle authentication and access protection |
| File Storage Service | Manage file uploads and downloads |
| Backup Service | Manage backup and recovery operations |
| Integrity Service | Verify files using SHA-256 |
| Repositories | Manage database operations |
| PostgreSQL | Store application metadata |
| Backblaze B2 | Provide cloud object storage |
| Docker | Run application infrastructure in containers |
| Prometheus | Collect application metrics |
| Grafana | Visualize monitoring metrics |
| GitHub Actions | Automate builds and testing |

---

## 🔐 Data Integrity and Recovery

CLOUDVAULT uses SHA-256 checksums to verify file integrity.

### Backup and Recovery Workflow

1. A user uploads a file through the REST API.
2. The application stores the file in primary cloud storage.
3. File metadata and checksum information are stored in PostgreSQL.
4. A backup copy is maintained in secondary cloud storage.
5. The application verifies file integrity using SHA-256.
6. Backup availability and integrity can be checked.
7. The recovery endpoint supports restoring files from backup storage when required.

This demonstrates practical concepts related to data durability, integrity verification, backup management, and disaster recovery.

---

## 🔐 Security Architecture

CLOUDVAULT implements multiple security mechanisms:

- Spring Security authentication.
- Password hashing using BCrypt.
- Stateless HTTP Basic authentication.
- User-specific resource ownership.
- Protection against unauthorized file access.
- Environment-based configuration for sensitive credentials.
- Git exclusion of environment and secret files.

Cloud credentials and database passwords are supplied through environment variables rather than committed to the repository.

---

## 📡 API Documentation

CLOUDVAULT exposes REST APIs for authentication, file management, integrity verification, backup operations, and system health.

### Main API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/auth/register` | Register a user |
| POST | `/api/files/upload` | Upload a file |
| GET | `/api/files` | List accessible files |
| GET | `/api/files/{storageId}` | Download a file |
| GET | `/api/files/{storageId}/verify` | Verify file integrity |
| GET | `/api/files/{storageId}/backup/verify` | Verify backup |
| POST | `/api/files/{storageId}/restore` | Restore a file |
| GET | `/api/files/versions` | Retrieve file versions |
| GET | `/api/health` | Application health |
| GET | `/actuator/health` | Actuator health status |

Authenticated endpoints require valid credentials.

### Swagger UI

Interactive API documentation is available when the application is running:

`http://localhost:8080/swagger-ui/index.html`

OpenAPI specification:

`http://localhost:8080/v3/api-docs`

---

## 🐳 Running with Docker

### Prerequisites

- Java 21 (for local development)
- Docker Desktop
- Docker Compose
- Backblaze B2 credentials and configured storage buckets

### 1. Clone the Repository

```bash
git clone https://github.com/sahithikadimpati/CLOUDVAULT.git
cd CLOUDVAULT
```

### 2. Configure Environment Variables

Create a `.env` file in the project root.

Configure the database, application security, and Backblaze B2 credentials using the environment variable names expected by `application.properties` and `docker-compose.yml`.

Never commit `.env` or expose cloud credentials.

### 3. Start the Application

```bash
docker compose up -d --build
```

### 4. Check Container Status

```bash
docker compose ps
```

### 5. Check Application Health

```bash
curl http://localhost:8080/actuator/health
```

Expected response:

```json
{
  "status": "UP"
}
```

### 6. Access Monitoring

| Service | Address |
|---|---|
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3000 |

Grafana login credentials are configured through the project's environment settings.

### 7. Stop the Application

```bash
docker compose down
```

This stops the containers without deleting the persistent database volume.

---

## 📊 Monitoring and Observability

CLOUDVAULT integrates Prometheus and Grafana to demonstrate application monitoring.

### Prometheus
- Collects Spring Boot application metrics.
- Scrapes the Actuator Prometheus endpoint.
- Tracks application availability and operational metrics.

### Grafana
- Visualizes collected application metrics.
- Provides monitoring dashboards.
- Helps observe application health and performance.

Monitoring architecture:

```text
Spring Boot Application
         |
         v
Spring Boot Actuator
         |
         v
Prometheus
         |
         v
Grafana Dashboard
```

---

## 🧪 Automated Testing

The project includes automated tests for core application functionality.

Testing areas include:

- File storage operations.
- Backup-related functionality.
- File integrity verification.
- Authentication and authorization.
- File ownership and access isolation.

Run the verification suite locally:

**Linux / macOS**

```bash
./mvnw clean verify
```

**Windows PowerShell**

```powershell
.\mvnw.cmd clean verify
```

---

## ⚙️ Continuous Integration

CLOUDVAULT uses GitHub Actions for automated build and testing.

### CI Workflow

1. Checks out the repository.
2. Configures Java 21.
3. Enables Maven dependency caching.
4. Builds the application.
5. Executes automated tests.

Every push to `main` and pull request targeting `main` triggers the configured workflow.

**Latest CI Status**

[![CLOUDVAULT CI](https://github.com/sahithikadimpati/CLOUDVAULT/actions/workflows/ci.yml/badge.svg)](https://github.com/sahithikadimpati/CLOUDVAULT/actions/workflows/ci.yml)

[View GitHub Actions Workflow](https://github.com/sahithikadimpati/CLOUDVAULT/actions/workflows/ci.yml)

---

## 🎯 Engineering Concepts Demonstrated

- Object-oriented programming with Java.
- REST API development.
- Backend application architecture.
- Cloud object storage integration.
- Database persistence and migrations.
- Authentication and authorization.
- File integrity verification.
- Backup and recovery strategies.
- Multi-user data isolation.
- Containerization and orchestration.
- Application monitoring and observability.
- Automated testing.
- Continuous integration.

---

## 🚀 Future Enhancements

Potential improvements include:

- Role-based administrative dashboard.
- Advanced file-sharing permissions.
- Configurable backup scheduling.
- Automated recovery testing.
- Cloud storage usage analytics.
- Rate limiting and advanced API security.
- Distributed caching.
- More comprehensive integration and load testing.

---

## 👩‍💻 Author

**Sahithi K**

B.Tech — Computer Science and Engineering

GitHub: [@sahithikadimpati](https://github.com/sahithikadimpati)

---

## 📌 Project Status

CLOUDVAULT is an actively developed backend engineering project.

The current implementation includes cloud file storage, automated backup, SHA-256 integrity verification, recovery functionality, user authentication, PostgreSQL persistence, Docker deployment, application monitoring, API documentation, and automated CI testing.

---

**Built with Java, Spring Boot, PostgreSQL, Docker, and Cloud Infrastructure.**