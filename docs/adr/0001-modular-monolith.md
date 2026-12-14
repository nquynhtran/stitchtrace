# ADR-0001: Modular Monolith Instead of Microservices

- **Status:** Accepted
- **Date:** 2026-12-14

## Context

stitchtrace spans several business capabilities (master catalog, production planning, device/kiosk management, identity, core traceability, inspection, repair, and reporting). Because this is a solo-built system targeting a single factory deployment initially, operational complexity directly impacts delivery speed and reliability.

## Decision

Build the backend as a **modular monolith**: one Spring Boot application backed by one PostgreSQL database, structured into domain-focused packages (`catalog`, `production`, `traceability`, `inspection`, `repair`, `device`, `identity`, `reporting`, `shared`).

Each module is divided into four layers (`api`, `application`, `domain`, `infrastructure`). Cross-module communication goes through application services rather than direct repository access.

## Consequences

- **Positive:** Single deployment artifact, local ACID transactions across domain workflows (e.g., recording an inspection and transitioning item state atomically), simpler debugging, testing, and CI.
- **Trade-off:** Independent horizontal scaling of individual modules is not available out of the box. Preserving clean module boundaries from day one keeps future extraction feasible if scaling needs arise.
