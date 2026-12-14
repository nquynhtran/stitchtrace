# ADR-0003: Separate Kiosk `device_token` and User JWT Authentication

- **Status:** Accepted
- **Date:** 2026-12-14

## Context

Two distinct client types access the API:

1. **Backoffice users** (QC managers, admins) operating personal browser sessions.
2. **Shared shop-floor kiosks** (tablets at inspection, repair, and release stations) that must display the assigned line's active inspection plan on the idle screen *before* any operator signs in, and must be individually revocable if a device is lost or replaced.

## Decision

Use two authentication mechanisms:

- **Backoffice users (`/api/v1/**`):** Short-lived stateless JWTs with role-based authorization (`INSPECTOR`, `REPAIR_WORKER`, `QC_MANAGER`, `ADMIN`).
- **Kiosks (`/api/v1/kiosk/**`):** A per-device `device_token` (stored hashed as `kiosk.token_hash` with `revoked_at` support), paired with an operator badge session (`kiosk_session`) for attributing actions to the active employee.

For incremental delivery, Phase M1 temporarily uses short-lived JWTs for `/api/v1/kiosk/**` while the core state machine is built; `device_token` and `kiosk_session` are introduced in Phase M2. Self-service 6-digit pairing codes are deferred to Phase M6.

## Consequences

- **Positive:** Kiosks work immediately on idle screens without exposing backoffice user credentials; individual devices can be revoked immediately without invalidating all users.
- **Trade-off:** Security configuration maintains two parallel authentication paths and requires dedicated integration tests for each.
