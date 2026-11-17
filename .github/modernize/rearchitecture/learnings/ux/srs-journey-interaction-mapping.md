# SRS Journey Interaction Mapping

Map user journeys as observable role-scoped interactions, linking each action and state transition to exact SRS IDs while separating unresolved policy from UI design suggestions.

## What Happened
For BNB-PMS task t3, the SRS defined user journeys across role portals, employee data, goal assignment/revision, feedback/appraisal, 360 confidentiality, convergence/release, and dashboards/reports. UI details were distributed across use-case, workflow, role-matrix, validation, NFR, and appendix tables. The useful pattern was to trace each screen action with its actor/scope, state, error/decision gate, and source ID; use the PM artifact for the full ID inventory and check the DOCX directly for detailed interaction language.

## Takeaway
For SRS-driven UX work, distinguish normative behavior from proposed navigation, map exact IDs rather than paraphrasing them into new requirements, identify UI-level denial/confidentiality/error consequences, and explicitly mark all decision-dependent controls as blocked/configurable until approved. A UX specification is not implementation or validation evidence.

## History
- 2026-11-17 (BNB-PMS/t3): initial
