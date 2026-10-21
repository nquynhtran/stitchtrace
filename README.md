# stitchtrace

RFID-based quality control & traceability for garment production — Spring Boot · Angular · PostgreSQL

> 🚧 **Work in progress** — Phase 0 (foundation & walking skeleton).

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
| Backend | Java 25, Spring Boot 4 |
| Database | PostgreSQL, Flyway |
| Frontend | Angular, TypeScript |
| Testing | JUnit 5, Mockito, Testcontainers |
| DevOps | Docker Compose, GitHub Actions, Azure |

Exact versions will be pinned here once the project is initialized.

## Getting started

_Coming soon_ — the goal is a single `docker compose up`.

## Documentation

Design docs and architecture decision records live in [`docs/`](docs/).
