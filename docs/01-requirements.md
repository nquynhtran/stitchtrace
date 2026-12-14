# Requirements Specification

## 1. Problem Statement

Garment quality control (QC) inspectors commonly record defects on paper sheets. As a result, supervisors cannot trace which defects occurred on a specific garment, who repaired it, how many times it failed re-inspection, or what the real-time defect rate is per production line.

**stitchtrace** digitizes garment QC and piece-level traceability across **inspection → repair → re-inspection → hold review → tag release** using reusable RFID tags. Each tag is recycled after completion, while every garment retains its complete audit history.

## 2. User Roles

| Role | Interface | Responsibilities |
| --- | --- | --- |
| **QC Inspector** | Inspection kiosk (tablet) | Scan garment tags, view product images, mark defect locations, submit `PASS` or `FAIL` |
| **Repair Worker** | Repair kiosk (tablet) | Scan garment tags to inspect marked defects, repair garments, record `FIXED` / `UNFIXABLE` per defect |
| **Release Operator** | Release kiosk (ironing/packing) | Scan `PASSED` garments to mark them `COMPLETED` and recycle RFID tags |
| **QC Manager** | Web backoffice | Manage defect catalog and inspection plans, resolve `ON_HOLD` items, replace damaged tags, review stuck items, analyze reports |
| **Admin** | Web backoffice | Manage users, employees, kiosk devices, production lines, RFID tag batches, work shifts, and product images |

## 3. Scope

### MVP — Phase M1 (Core Backend)

- End-to-end garment lifecycle: first-time inspection → repair → re-inspection → `ON_HOLD` (on `UNFIXABLE` or repeated failures) → tag release with defect-escape blocking (`BR-10`).
- Inspection plans scoped to `1 production line + 1 SKU + time window`, preventing overlapping active windows at the database level (`BR-09`).
- Master data for defects, products, production lines, and RFID tags; full item event timeline (`item_event`); JWT authentication with 4 roles.

### MVP — Phase M2 (Shop-Floor Readiness)

- Kiosk authentication via `device_token` (admin provisions a kiosk and receives a one-time token) so the idle screen displays the line's active plan before any operator logs in.
- Employee badge sign-in (`kiosk_session`), handling edge cases (mid-task sign-out, shift handover, inactivity auto-logout, single-device session enforcement).
- Product image sets keyed by `(style_code, color)` with optional SKU-level override stored via `StorageService`, plus normalized `(x, y)` defect coordinates on images.
- Work shifts (`shift`) and night-shift `production_date` attribution; DHU (first-pass), FPY, and Pareto reports.
- `Idempotency-Key` support for kiosk write operations, damaged tag replacement, and stuck-item monitoring.

### Out of Scope for MVP (Planned for Phase M6+)

- Self-service kiosk pairing via expiring 6-digit codes.
- Camera-based defect photo capture and cloud object storage (MinIO / Azure Blob).
- Real-time TV dashboard over WebSocket.
- Bundle-ticket scanning for lines running multiple SKUs simultaneously.
- Offline kiosk queueing, multi-step inspection stages, multi-tenant factories, and external ERP integrations.

## 4. Core Use Cases

| ID | Use Case | Summary |
| --- | --- | --- |
| `UC-01` | Configure Kiosk | Admin registers a kiosk (line + station type: `INSPECTION`, `REPAIR`, or `RELEASE`) and obtains a one-time `device_token` (M2). |
| `UC-02` | Kiosk Operator Sign-In | Kiosk idle screen displays the assigned line and active plan; operator scans their employee badge to start/end a session, with inactivity auto-logout (default 15 min) (M2). |
| `UC-03` | First-Time Inspection | Inspector scans a `FREE` tag (read-only preview) → system validates the tag and resolves the active plan's SKU, showing product images and defect catalog → inspector records defects (or none for `PASS`) and scans the same tag again to atomically create the item, bind the tag, and save the inspection. |
| `UC-04` | Garment Repair | Repair worker scans a `WAITING_REPAIR` tag (read-only) to review defects and locations → repairs the garment → marks each defect `FIXED` or `UNFIXABLE` → scans the same tag again to save. |
| `UC-05` | Re-Inspection | Inspector scans a `WAITING_REINSPECTION` tag → screen shows the re-inspection round and repaired defects → inspector scans the same tag again to record `PASS` or `FAIL` (exceeding max failures moves the item to `ON_HOLD`). |
| `UC-06` | Tag Release | Operator at the ironing/packing station scans a `PASSED` tag → item becomes `COMPLETED` and tag returns to `FREE`. Scanning a non-`PASSED` item triggers a defect-escape alert (`BR-10`). |
| `UC-07` | Traceability & Exception Handling | QC manager searches an item by code or tag to view its full event history, resolves `ON_HOLD` items (re-queue for repair or mark `SCRAPPED`), replaces `DAMAGED` tags, and reviews stuck items. |
| `UC-08` | Quality Reporting | QC manager views DHU (based on `round = 1`), FPY, and defect Pareto filtered by production line, `production_date`, and shift. |

## 5. Non-Functional Requirements

| ID | Requirement | Verification |
| --- | --- | --- |
| `NFR-01` | Tag scan to inspection screen response time under 500 ms (p95) | API latency logging and basic load verification |
| `NFR-02` | One RFID tag is never bound to two active items simultaneously, even under concurrent scans | PostgreSQL partial unique index + concurrency integration tests |
| `NFR-03` | Kiosk endpoints require a valid, non-revoked `device_token` (M2; short-lived JWT in M1) | API security integration tests |
| `NFR-04` | Local environment starts cleanly via Docker Compose + documented README steps | Clean-machine verification against `README.md` |
| `NFR-05` | Service-layer unit/integration test coverage ≥ 70% | JaCoCo report in CI |
| `NFR-06` | Kiosk UI is usable on a 10-inch touchscreen with touch-friendly controls | Manual and Playwright viewport testing |

## 6. Acceptance Criteria (Given–When–Then)

The scenarios below serve as the contract for backend integration tests and Playwright E2E tests.

### UC-03 — First-Time Inspection

- **Pass on first inspection:**
  - **Given** production line `L1` has an active inspection plan for SKU `TSH-BLK-M` and tag `T-001` has status `FREE`
  - **When** an inspector scans `T-001` at `L1`'s inspection kiosk (read-only preview, no DB write yet), selects no defects, and scans `T-001` a second time to submit `PASS`
  - **Then** in a single transaction, a new item is created with SKU `TSH-BLK-M` and status `PASSED`, tag `T-001` becomes `IN_USE` with an active `tag_assignment`, an inspection record (`round = 1`, `result = PASS`) is saved, and an `item_event` is appended.

- **Abandoned first scan creates no orphan item:**
  - **Given** tag `T-001` has status `FREE`
  - **When** an inspector scans `T-001` at an inspection kiosk and abandons the screen without performing the confirmation scan
  - **Then** no `item` or `tag_assignment` is created and tag `T-001` remains `FREE`.

- **Fail on first inspection:**
  - **Given** production line `L1` has an active inspection plan and tag `T-002` has status `FREE`
  - **When** an inspector scans `T-002`, selects defect `OPEN_SEAM` with normalized coordinates `{"view":"back","x":0.42,"y":0.31}`, and scans `T-002` again to submit `FAIL`
  - **Then** the new item transitions to `WAITING_REPAIR` with `fail_count = 1`, `inspection` (`round = 1`, `result = FAIL`) and `inspection_defect` are saved, and tag `T-002` becomes `IN_USE`.

- **Fail without defects rejected (`BR-03`):**
  - **Given** an inspection is in progress for tag `T-002`
  - **When** the inspector attempts to submit `FAIL` with an empty defect list
  - **Then** the request is rejected with `400 Bad Request` (RFC 9457 Problem Details) and no state change is persisted.

- **No active plan on the line (`BR-08`):**
  - **Given** production line `L2` has no active inspection plan at the current timestamp
  - **When** an inspector scans a `FREE` tag at `L2`'s inspection kiosk
  - **Then** the request is rejected with a clear error indicating no active inspection plan exists for `L2`.

- **Concurrent scan on the same free tag (`BR-01`, `NFR-02`):**
  - **Given** tag `T-003` has status `FREE`
  - **When** two inspection kiosks attempt to bind `T-003` simultaneously
  - **Then** exactly one request succeeds and the other fails with `409 Conflict` (`TAG_ALREADY_IN_USE`), leaving only one active `tag_assignment`.

- **Unregistered tag rejected (`BR-11`):**
  - **Given** TID `UNKNOWN-999` does not exist in `tag` or `employee`
  - **When** `UNKNOWN-999` is scanned at any kiosk
  - **Then** the system rejects the scan with `404 Not Found` (`UNKNOWN_TAG`).

### UC-04 — Garment Repair

- **All defects repaired (`FIXED`):**
  - **Given** item `ST-20261214-000001` (tag `T-002`) has status `WAITING_REPAIR` with two defects from inspection round 1
  - **When** a repair worker scans `T-002` (read-only, receiving defect details and server `openedAt`), marks both defects as `FIXED`, and scans `T-002` again to submit
  - **Then** a `repair` record is saved with `started_at = openedAt` and `finished_at = now()`, both `repair_line` records have `outcome = FIXED`, and the item transitions to `WAITING_REINSPECTION`.

- **At least one defect unfixable (`BR-05`):**
  - **Given** item `ST-20261214-000002` (tag `T-004`) has status `WAITING_REPAIR` with two defects
  - **When** a repair worker marks one defect `FIXED` and the other `UNFIXABLE`, then scans `T-004` again to submit
  - **Then** the repair record is saved and the item automatically transitions to `ON_HOLD` awaiting QC manager decision.

- **Incomplete defect outcomes rejected (`BR-05`):**
  - **Given** an item in `WAITING_REPAIR` has two open defects
  - **When** a repair submission includes an outcome for only one defect
  - **Then** the system rejects the submission with `400 Bad Request` and leaves the item in `WAITING_REPAIR`.

- **Wrong station scan rejected (`BR-02`):**
  - **Given** item `ST-20261214-000003` has status `PASSED`
  - **When** its tag is scanned at a `REPAIR` kiosk
  - **Then** the system rejects the scan with `409 Conflict` (`INVALID_STATION_FOR_ITEM_STATUS`).

### UC-05 — Re-Inspection

- **Re-inspection view and pass:**
  - **Given** item `ST-20261214-000001` has status `WAITING_REINSPECTION` after failing round 1 and completing repair
  - **When** an inspector scans its tag at an inspection kiosk
  - **Then** the response indicates re-inspection `round = 2` along with the repaired defects from round 1; submitting `PASS` on the second scan transitions the item to `PASSED` and links `previous_repair_id`.

- **Re-inspection after original plan has ended (`BR-08`):**
  - **Given** item `ST-20261214-000001` has status `WAITING_REINSPECTION` and its original inspection plan has already ended (or the line has switched to a different SKU plan)
  - **When** an inspector scans its tag at an inspection kiosk
  - **Then** the system allows re-inspection using the item's originally bound `product_id` and `plan_id` rather than requiring a matching currently active plan.

- **Re-inspection fails within threshold:**
  - **Given** the configured max failure threshold is `3` and an item in `WAITING_REINSPECTION` currently has `fail_count = 1`
  - **When** the inspector submits `FAIL` with at least one defect on round 2
  - **Then** `fail_count` increments to `2` and the item transitions back to `WAITING_REPAIR`.

- **Re-inspection exceeds failure threshold (`BR-06`):**
  - **Given** the configured max failure threshold is `3` and an item in `WAITING_REINSPECTION` currently has `fail_count = 3`
  - **When** the inspector submits `FAIL` on round 4
  - **Then** `fail_count` increments to `4` and the item automatically transitions to `ON_HOLD` instead of `WAITING_REPAIR`.

- **Unrepaired item scanned at inspection kiosk (`BR-02`):**
  - **Given** item `ST-20261214-000004` has status `WAITING_REPAIR`
  - **When** an inspector scans its tag at an inspection kiosk
  - **Then** the system rejects the scan with `409 Conflict` indicating the item has not been repaired yet.

### UC-06 — Tag Release (Defect-Escape Prevention)

- **Valid release of a passed garment:**
  - **Given** item `ST-20261214-000001` has status `PASSED` and is bound to tag `T-002` (`IN_USE`)
  - **When** an operator scans `T-002` at a `RELEASE` kiosk
  - **Then** the item transitions to `COMPLETED`, the active `tag_assignment` sets `released_at = now()`, tag `T-002` returns to `FREE`, and a release `item_event` is appended.

- **Defect escape blocked (`BR-10`):**
  - **Given** item `ST-20261214-000005` has status `WAITING_REPAIR` (or `WAITING_REINSPECTION` / `ON_HOLD`) and is bound to tag `T-005` (`IN_USE`)
  - **When** an operator scans `T-005` at a `RELEASE` kiosk
  - **Then** the system rejects the release with `409 Conflict` (`DEFECT_ESCAPE_BLOCKED`), signals a station alert, leaves the item status unchanged, and keeps tag `T-005` as `IN_USE`.
