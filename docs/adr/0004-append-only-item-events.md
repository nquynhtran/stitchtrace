# ADR-0004: Append-Only `item_event` Table for Audit and Traceability

- **Status:** Accepted
- **Date:** 2026-12-14

## Context

Every garment moves through multiple inspection, repair, hold, and release transitions while physical RFID tags are recycled across different items. Supervisors need a reliable, tamper-resistant history of everything that happened to a specific piece.

## Decision

Record every item state transition as an **immutable, append-only row** in `item_event` (storing `item_id`, `type`, `from_status`, `to_status`, `actor_id`, `kiosk_id`, `ref_id`, and UTC timestamp `at`), indexed by `(item_id, at)`. Existing rows are never updated or deleted.

## Consequences

- **Positive:** Complete piece-level audit trail regardless of tag recycling; straightforward timeline queries (`UC-07`) and downstream analytics.
- **Trade-off:** Table size grows monotonically with factory throughput, requiring an index on `(item_id, at)` and eventual archiving/partitioning at large scale.
