# ADR-0006: Single Angular Application Partitioned by Routes

- **Status:** Accepted
- **Date:** 2026-12-14

## Context

The frontend serves three distinct user areas: touch-friendly shop-floor kiosks (`/kiosk`), backoffice administration (`/admin`), and quality reports (`/reports`). These could be split into separate frontend repositories or combined into one application.

## Decision

Build a **single Angular (TypeScript) application** inside `frontend/`, partitioned by lazy-loaded route modules (`kiosk`, `admin`, `reports`) sharing a `core` module (HTTP interceptors, auth, and the `ScanSource` abstraction).

## Consequences

- **Positive:** One build pipeline, shared TypeScript models and API clients, and lower maintenance overhead for a single developer.
- **Trade-off:** Initial setup must keep kiosk and backoffice layouts cleanly separated and use route-level lazy loading so kiosk tablets do not download backoffice charting bundles.
