# Domain Model & Business Rules

## 1. Core Design Principle

**stitchtrace** decouples the physical **RFID tag** from the **garment item**:

- A **tag** is reusable hardware circulated across thousands of garments (`FREE → IN_USE → FREE`).
- An **item** represents one physical garment with a unique serial code (`ST-YYYYMMDD-NNNNNN`) and a permanent, append-only audit trail (`item_event`).
- Every active binding between a tag and an item is tracked in `tag_assignment`.

## 2. Garment Lifecycle (State Machine)

```mermaid
stateDiagram-v2
    [*] --> PASSED: Scan 2 submit — First inspection PASS (item created, tag -> IN_USE)
    [*] --> WAITING_REPAIR: Scan 2 submit — First inspection FAIL (item created, tag -> IN_USE)

    WAITING_REPAIR --> WAITING_REINSPECTION: All defects FIXED
    WAITING_REPAIR --> ON_HOLD: Any defect UNFIXABLE

    WAITING_REINSPECTION --> PASSED: Re-inspection PASS
    WAITING_REINSPECTION --> WAITING_REPAIR: Re-inspection FAIL (fail_count <= N)
    WAITING_REINSPECTION --> ON_HOLD: Re-inspection FAIL (fail_count > N)

    ON_HOLD --> WAITING_REPAIR: QC Manager approves rework (reason logged)
    ON_HOLD --> SCRAPPED: QC Manager scraps item (reason logged, tag -> FREE)

    PASSED --> COMPLETED: Release kiosk scan (tag -> FREE)
    COMPLETED --> [*]
    SCRAPPED --> [*]
```

> **Note:** Neither `WAITING_INSPECTION` nor `IN_REPAIR` is persisted in the database. Both inspection of a `FREE` tag (`UC-03`) and repair (`UC-04`) use a **read-only first scan** (returning context and a server-side `openedAt` timestamp) followed by a **second confirmation scan** that persists changes atomically. This eliminates orphaned items or stuck-in-progress records if an operator abandons a station mid-task.

### Item Statuses

| Status | Meaning | Valid Next States |
| --- | --- | --- |
| `WAITING_REPAIR` | Failed QC, awaiting repair | `WAITING_REINSPECTION`, `ON_HOLD` |
| `WAITING_REINSPECTION` | Repaired, awaiting re-inspection | `PASSED`, `WAITING_REPAIR`, `ON_HOLD` |
| `ON_HOLD` | Quarantined pending QC manager review | `WAITING_REPAIR`, `SCRAPPED` |
| `PASSED` | Passed QC, waiting for tag removal at packing | `COMPLETED` |
| `COMPLETED` | Finished garment; tag recycled to `FREE` | _(terminal)_ |
| `SCRAPPED` | Written off; tag immediately recycled to `FREE` | _(terminal)_ |

### Tag Statuses

- `FREE` → `IN_USE` (when bound to an item) → `FREE` (when the item reaches `COMPLETED` or `SCRAPPED`).
- `LOST` and `DAMAGED`: set manually by an admin or QC manager (e.g., during damaged-tag replacement).
- Tags are keyed by their hardware-burned, read-only **TID** (Transponder ID), not by writable **EPC** memory.

## 3. Business Rules

| ID | Rule |
| --- | --- |
| `BR-01` | One tag may be bound to at most one active item at a time. Enforced in PostgreSQL via a partial unique index on `tag_assignment(tag_id) WHERE released_at IS NULL` (and symmetrically on `item_id`). |
| `BR-02` | Station routing: **Inspection kiosks** accept `FREE` tags (new item created atomically on confirmation scan) and items in `WAITING_REINSPECTION`; **Repair kiosks** accept `WAITING_REPAIR`; **Release kiosks** accept only `PASSED`. |
| `BR-03` | An inspection result is `FAIL` if and only if at least one defect is recorded. |
| `BR-04` | Every inspection has a sequential `round` number (`1, 2, 3, ...`) per item and links `previous_repair_id` for re-inspections. `item.fail_count` is only incremented inside the same transaction as a `FAIL` inspection. |
| `BR-05` | A repair must record an explicit outcome (`FIXED` or `UNFIXABLE`) for every defect from the preceding inspection. If any defect is `UNFIXABLE`, the item moves to `ON_HOLD`. |
| `BR-06` | When an item exceeds the configured failure limit (default `3`), it automatically transitions to `ON_HOLD` for QC manager resolution. If a manager approves rework (`ON_HOLD → WAITING_REPAIR`) and the item fails again, every subsequent failure above the threshold returns it to `ON_HOLD` for explicit manager sign-off. |
| `BR-07` | Every state transition appends an immutable record to `item_event` (actor, timestamp, kiosk, `from_status`, `to_status`, `ref_id`, and `note`). A non-empty `note` (audit reason) is required for manual exception actions (`ON_HOLD` rework/scrap decisions and damaged-tag replacements). |
| `BR-08` | An `INSPECTION` kiosk requires a `production_line` (`line_id NOT NULL`) and uses that line's active inspection plan **only for first-time inspections (`FREE` tags)**; re-inspections (`UC-05`) always use the item's existing `product_id` and `plan_id`, even after the original plan ends. `REPAIR` and `RELEASE` kiosks may have `line_id = NULL` when shared across multiple lines. |
| `BR-09` | Each inspection plan maps **1 line + 1 SKU (`product_id`) + time range**. Overlapping active plans on the same line are blocked by a PostgreSQL exclusion constraint (`btree_gist`, ignoring `CANCELLED`). Closing a plan early updates `ends_at = LEAST(ends_at, now())`. |
| `BR-10` | **Defect-escape prevention (poka-yoke):** release stations reject and raise an alert whenever a scanned item is not in `PASSED` status. |
| `BR-11` | **Pre-registered tags only:** all garment tags (`tag.tid`) and employee badges (`employee.badge_uid`) must be registered in advance; unknown TIDs are rejected. |
| `BR-12` | **No hard deletes on master data:** catalog, employee, line, shift, kiosk, and tag records are never hard-deleted; they are deactivated (`active = false`, `revoked_at`, or terminal tag status) to preserve foreign-key integrity and historical traceability. |

## 4. Shop-Floor Interaction Rules (Phase M2)

### Two-Scan Confirmation at Kiosks

- **Inspection:** Scan 1 is read-only—for a `FREE` tag it validates the tag and active line plan and returns product images, SKU, defect list, and server `openedAt` (for `WAITING_REINSPECTION` it loads the existing item and prior repaired defects). Scan 2 (same tag) atomically commits the inspection (and creates the item + `tag_assignment` on round 1).
- **Repair:** Scan 1 is read-only and returns defects plus server `openedAt`. Scan 2 (same tag) submits `openedAt` + defect outcomes; the server sets `finished_at = now()`.
- **Release:** Single scan commits `COMPLETED` and frees the tag (or blocks with alert per `BR-10`).

### Kiosk Session Edge Cases

| Scenario | Behavior |
| --- | --- |
| Garment tag scanned while signed out | Prompt operator to scan employee badge first |
| Same operator scans their badge mid-task | Confirmation dialog: discard unsaved work and sign out? |
| Another operator scans their badge | Confirmation dialog: hand over kiosk session to new operator? |
| Idle timeout exceeded (default 15 min) | Auto sign-out and discard unsaved draft |
| Operator signs in on a second kiosk | Automatically close active session on the previous kiosk |
| Unregistered TID scanned | Reject with "Unknown tag" (`BR-11`) |

### Product Images, Defect Coordinates & Tag Exceptions

- **Product images (`product_image`):** Attached to `(style_code, color)` so all sizes share the same image views (`front`, `back`, `inside`, etc.), with optional SKU-level override (`product_id`). Files are stored through a `StorageService` abstraction (local disk in M2, cloud object storage in M6).
- **Defect locations:** Stored as `jsonb` with screen-independent normalized coordinates in `[0, 1]`, e.g. `{"view":"back","x":0.42,"y":0.31}`.
- **Damaged vs. lost tags:** For a readable/identified garment with a damaged tag, a manager runs **Replace Tag** (marks old tag `DAMAGED`, binds new tag to the same item, preserving history). For lost tags on unidentified garments, stuck items are surfaced by the **Stuck Items** report (non-terminal items idle longer than `N` hours).

## 5. Quality Metrics & Night-Shift Attribution

| Metric | Formula | Notes |
| --- | --- | --- |
| **DHU** (Defects per Hundred Units) | `(Total defects recorded at round = 1) / (Total items inspected at round = 1) × 100` | Calculated on first-time inspections (`round = 1`) to measure sewing-line quality accurately |
| **FPY** (First Pass Yield) | `(Items passing at round = 1) / (Total items inspected at round = 1) × 100%` | Standard garment manufacturing KPI |
| **Defect Pareto** | Top defects ranked by count + cumulative percentage | Filterable by line, `production_date`, and `shift` |

- **Night-shift `production_date`:** Every shift belongs to the calendar date on which the shift started (e.g., an inspection at `02:00` on Nov 18 during a `22:00–06:00` night shift is attributed to `production_date = 2026-11-17`). Timestamps are persisted in UTC; `production_date` and `shift_id` are computed in `Asia/Ho_Chi_Minh` and stored on the `inspection` row so future shift-schedule edits never alter historical reports.

## 6. Entity-Relationship Diagram (ERD)

```mermaid
erDiagram
    production_line ||--o{ inspection_plan : "schedules"
    production_line ||--o{ kiosk : "hosts"
    product ||--o{ inspection_plan : "targeted by"
    product ||--o{ item : "defines SKU"
    product ||--o{ product_image : "overrides (M2)"

    inspection_plan ||--o{ item : "produces"
    tag ||--o{ tag_assignment : "assigned via"
    item ||--o{ tag_assignment : "bound via"
    item ||--o{ item_event : "logs"
    item ||--o{ inspection : "undergoes"
    item ||--o{ repair : "receives"

    inspection ||--o{ inspection_defect : "records"
    inspection ||--o| repair : "triggers"
    repair ||--o{ repair_line : "resolves"
    inspection_defect ||--o{ repair_line : "addressed by"

    defect_category ||--o{ defect : "groups"
    defect_severity ||--o{ defect : "classifies"
    defect ||--o{ inspection_defect : "referenced by"

    employee ||--o| app_user : "links"
    employee ||--o{ inspection : "inspects"
    employee ||--o{ repair : "repairs"
    employee ||--o{ kiosk_session : "opens (M2)"
    kiosk ||--o{ kiosk_session : "tracks (M2)"
    shift ||--o{ inspection : "attributes (M2)"

    item {
        bigint id PK
        varchar code UK
        bigint product_id FK
        bigint plan_id FK
        varchar status
        int fail_count
        bigint version
        timestamptz created_at
        timestamptz updated_at
    }

    tag {
        bigint id PK
        varchar tid UK
        varchar status
    }

    tag_assignment {
        bigint id PK
        bigint tag_id FK
        bigint item_id FK
        timestamptz assigned_at
        timestamptz released_at
    }

    item_event {
        bigint id PK
        bigint item_id FK
        varchar type
        varchar from_status
        varchar to_status
        bigint actor_id FK
        bigint kiosk_id FK
        bigint ref_id
        text note
        timestamptz at
    }

    inspection_plan {
        bigint id PK
        varchar code UK
        bigint line_id FK
        bigint product_id FK
        timestamptz starts_at
        timestamptz ends_at
        varchar status
    }

    inspection {
        bigint id PK
        bigint item_id FK
        int round
        bigint inspector_id FK
        bigint kiosk_id FK
        varchar result
        bigint previous_repair_id FK
        date production_date
        bigint shift_id FK
        timestamptz at
    }

    inspection_defect {
        bigint id PK
        bigint inspection_id FK
        bigint defect_id FK
        bigint severity_id FK
        jsonb location
        text note
    }

    repair {
        bigint id PK
        bigint item_id FK
        bigint inspection_id FK
        bigint worker_id FK
        bigint kiosk_id FK
        timestamptz started_at
        timestamptz finished_at
    }

    repair_line {
        bigint id PK
        bigint repair_id FK
        bigint inspection_defect_id FK
        varchar outcome
        text note
    }
```

### Key Database Integrity Constraints

- **`BR-01` (Single active tag/item binding):** Partial unique indexes on `tag_assignment(tag_id) WHERE released_at IS NULL` and `tag_assignment(item_id) WHERE released_at IS NULL`.
- **`BR-09` (Non-overlapping inspection plans):** PostgreSQL exclusion constraint using `btree_gist`: `EXCLUDE USING gist (line_id WITH =, tstzrange(starts_at, ends_at) WITH &&) WHERE (status <> 'CANCELLED')`.
- **Optimistic locking:** `item.version` (`@Version`) prevents lost updates from concurrent mutations on the same garment.
- **Unique serial generation:** `item.code` (`ST-YYYYMMDD-NNNNNN`) uses a PostgreSQL sequence rather than `MAX() + 1` to remain concurrency-safe.
- **Kiosk line assignment (`BR-08`):** `CHECK (type <> 'INSPECTION' OR line_id IS NOT NULL)` on `kiosk` ensures inspection kiosks always belong to a line while repair/release stations may serve multiple lines.
- **Uniqueness per round:** `UNIQUE (item_id, round)` on `inspection` and `UNIQUE (repair_id, inspection_defect_id)` on `repair_line`.
