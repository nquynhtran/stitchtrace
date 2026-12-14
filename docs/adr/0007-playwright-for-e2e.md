# ADR-0007: Playwright (TypeScript) for End-to-End Testing

- **Status:** Accepted
- **Date:** 2026-12-14

## Context

The system requires automated end-to-end tests covering the full inspection → repair → re-inspection → hold/release flow across the Angular kiosk/backoffice UI and Spring Boot backend, executable reliably in GitHub Actions CI.

## Decision

Adopt **Playwright (TypeScript)** inside `e2e/` for end-to-end browser testing.

## Consequences

- **Positive:** Shares TypeScript with the Angular frontend, provides built-in auto-waiting, trace/report artifacts on failure, viewport emulation for 10-inch kiosk tablets (`NFR-06`), and fast headless execution in CI.
- **Trade-off:** Adds Node/Playwright browser dependencies to the E2E CI job (kept lightweight via a focused sanity suite under 2 minutes).
