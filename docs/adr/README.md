# Architecture Decision Records (ADRs)

Short records explaining the key architectural choices behind **stitchtrace** using the **Context – Decision – Consequences** format.

| ADR | Title | Status |
| --- | --- | --- |
| [0001](0001-modular-monolith.md) | Modular Monolith Instead of Microservices | Accepted |
| [0002](0002-spring-boot-and-postgresql.md) | Spring Boot + PostgreSQL Instead of an ERP Framework | Accepted |
| [0003](0003-kiosk-device-token-vs-user-jwt.md) | Separate Kiosk `device_token` and User JWT Authentication | Accepted |
| [0004](0004-append-only-item-events.md) | Append-Only `item_event` Table for Audit and Traceability | Accepted |
| [0005](0005-native-sql-for-reporting.md) | Native SQL / Views for Quality Reporting | Accepted |
| [0006](0006-single-angular-app.md) | Single Angular Application Partitioned by Routes | Accepted |
| [0007](0007-playwright-for-e2e.md) | Playwright (TypeScript) for End-to-End Testing | Accepted |
