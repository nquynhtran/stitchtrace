# ADR-0005: Native SQL / Views for Quality Reporting

- **Status:** Accepted
- **Date:** 2026-12-14

## Context

Quality reporting (`UC-08`) computes aggregated metrics—DHU on `round = 1`, First Pass Yield (FPY), defect Pareto with cumulative percentages, and stuck-item queries—filtered by production line, `production_date`, and shift.

## Decision

Implement reporting queries in the `reporting` module using **native PostgreSQL SQL** (or database views) rather than JPA entity graphs / JPQL.

## Consequences

- **Positive:** Clear, readable analytical SQL (window functions, conditional aggregation), predictable execution plans inspectable via `EXPLAIN`, and avoids ORM N+1 or memory-overhead pitfalls.
- **Trade-off:** Reporting queries depend on PostgreSQL syntax and must be verified with real PostgreSQL integration tests (Testcontainers) rather than in-memory database substitutes.
