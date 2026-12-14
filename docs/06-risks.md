# Risk Register

Reviewed at every milestone gate (`M0`–`M5`).

## Engineering, Security & Operational Risks

| ID | Risk | Likelihood | Impact | Mitigation | Trigger / Signal |
| --- | --- | --- | --- | --- | --- |
| `R-01` | **Scope creep:** pulling Phase M2/M6 features into M1 delays a working core slice | High | High | Split backend into M1 (core) and M2 (shop-floor); defer non-MVP items to M6 until M5 is complete | Active work falls outside the current milestone |
| `R-02` | **Secret exposure:** committing DB passwords, JWT secrets, or cloud credentials | Medium | High | Externalize secrets via environment variables, keep `.env` in `.gitignore`, enable GitHub secret scanning | Any secret string detected in commit diff or scanner alert |
| `R-03` | **Cloud cost overrun:** exceeding free-tier/student credits on Azure | Medium | Medium | Configure budget alerts, use minimal compute/DB tiers, stop non-demo environments when idle | Unexpected daily spend spike |
| `R-04` | **Concurrency / race conditions:** simultaneous scans binding one tag to two items or creating overlapping inspection plans | Medium | High | Enforce invariants in PostgreSQL (partial unique index `BR-01`, `btree_gist` exclusion constraint `BR-09`, `@Version`, sequences) and verify with concurrency tests in CI | Intermittent failures in concurrency integration tests |
| `R-05` | **Framework version drift:** Spring Boot 4 breaking changes vs. older Boot 3 examples (`tools.jackson`, `@MockitoBean`, modular starters) | High | Low | Pin versions in `pom.xml` and `README.md`; verify against official Spring Boot 4 / Spring Framework 7 documentation | Compile or autoconfiguration failures after dependency changes |

## Hardware & Shop-Floor Risks (Physical RFID Rollout)

| ID | Risk | Mitigation |
| --- | --- | --- |
| `R-06` | **UHF stray reads:** reader picks up tags on adjacent garments | Use short-range antennas with tuned power (or HF/NFC), select the strongest RSSI read, and benchmark on a physical inspection table before procurement |
| `R-07` | **Reader returns EPC only (no TID):** hardware lacks TID readout support | Confirm TID support before hardware selection; keep `tag.tid` abstraction decoupled from business logic |
| `R-08` | **Metal-table RF interference:** steel workbenches degrade read reliability | Test on-site with antenna spacers or non-metallic shielding pads |
| `R-09` | **Unstable shop-floor Wi-Fi:** duplicate submissions or dropped requests | Enforce `Idempotency-Key` on kiosk write endpoints (M2); add browser-side offline queueing in M6 |
| `R-10` | **Bulk tag removal on defective garments:** defective pieces accidentally packed | Enforce poka-yoke blocking at release kiosks (`BR-10`): reject and alert on any non-`PASSED` item |
