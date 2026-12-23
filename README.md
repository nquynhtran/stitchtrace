# stitchtrace

[![CI](https://github.com/nquynhtran/stitchtrace/actions/workflows/ci.yml/badge.svg)](https://github.com/nquynhtran/stitchtrace/actions/workflows/ci.yml)

RFID-based quality control & traceability for garment production — Spring Boot · Angular · PostgreSQL

> 🚧 **Work in progress** — Milestone M1 (core backend).

## What it does

Garment inspectors record defects on paper, so nobody can tell what went wrong with a specific piece, who repaired it, or how many times. stitchtrace tracks every item through **inspection → repair → re-inspection** using reusable RFID tags. The tag is recycled; the item keeps its full history.

Planned MVP:

- Inspection and repair kiosks (touch-friendly web app)
- Reusable tag lifecycle with full per-item history
- Defect catalog, production lines, inspection plans
- Reports: DHU, First Pass Yield, defect Pareto
- Role-based access (inspector, repair worker, QC manager, admin)

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 25 (Temurin), Spring Boot 4.2.0 |
| Database | PostgreSQL 17, Flyway |
| Frontend | Angular, TypeScript |
| Testing | JUnit 5, Mockito, Testcontainers, Playwright |
| DevOps | Docker Compose, GitHub Actions, Azure |

## Getting started

### Prerequisites

- **JDK 25** (e.g. Eclipse Temurin via SDKMAN)
- **Docker** with Docker Compose

### Run locally

1. Start PostgreSQL (optional: copy `.env.example` to `.env` to customize defaults):
   ```bash
   docker compose up -d
   ```

2. Run the Spring Boot backend:
   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```

3. Verify the health endpoints:
   ```bash
   curl http://localhost:8080/api/v1/health
   # {"status":"UP","service":"stitchtrace"}

   curl http://localhost:8080/actuator/health
   # {"status":"UP"}
   ```

### Run tests

Requires Docker running (Testcontainers starts an ephemeral PostgreSQL 17 container automatically):

```bash
cd backend
./mvnw verify
```

### Stop services

```bash
docker compose down
```

## Documentation

Design docs and architecture decision records live in [`docs/`](docs/).
