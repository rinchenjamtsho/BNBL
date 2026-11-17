# Modular Monolith Data Boundaries

BNB-PMS uses feature-oriented packages inside one Spring Boot WAR and a shared JPA model; package names are not evidence of independent service or bounded-context isolation.

## What Happened
For BNB-PMS task t1, source inspection confirmed one Maven WAR, feature packages under `com.pms.system`, and shared persistence entities under `system.pms` alongside separate user/menu models. The SRS synthesis distinguishes ERP-owned employee master data from PMS-owned performance/workflow data, while the current integration feature area provides status/logging but no evidenced inbound employee event flow.

## Takeaway
When documenting or implementing this codebase, describe package families as observed module groupings, not committed bounded contexts. Preserve the ERP/PMS ownership boundary and verify event-ingestion behavior before claiming integration support; do not turn the global overview into per-entity or per-controller contracts.

## History
- 2026-11-17 (BNB-PMS/t1): initial
