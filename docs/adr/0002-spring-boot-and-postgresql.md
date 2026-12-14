# ADR-0002: Spring Boot + PostgreSQL Instead of an ERP Framework

- **Status:** Accepted
- **Date:** 2026-12-14

## Context

Garment QC workflows could be assembled on top of a low-code or ERP platform, or built directly using a general-purpose backend stack and relational database.

## Decision

Implement the backend with **Java 25, Spring Boot 4, and PostgreSQL 17** (with Flyway migrations).

## Consequences

- **Positive:** Full control over domain invariants, concurrency guarantees (PostgreSQL partial unique indexes, `btree_gist` exclusion constraints, optimistic locking), authentication flows, and custom shop-floor kiosk UX without fighting framework abstractions.
- **Trade-off:** Standard CRUD screens, role-based access control, and master-data management must be built and maintained explicitly rather than generated automatically.
