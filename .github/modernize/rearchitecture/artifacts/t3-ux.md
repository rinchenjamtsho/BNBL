# t3 — SRS User Journeys and Interaction Requirements

**Role:** UX
**Status:** Interaction specification for downstream implementation; not evidence that the SRS behaviors are implemented or validated.
**Source of truth:** `PMS_SRS_V4_review. Final.docx` (read-only). Preserve its requirement IDs, role boundaries, configured values, and unresolved decisions.

## Upstream Artifacts Consumed
- `.github/modernize/rearchitecture/artifacts/t2-pm.md` — SRS journey anchors, requirement inventory, coverage snapshot, ID integrity warnings, and pending decisions.
- `PMS_SRS_V4_review. Final.docx` — direct source checks for the employee, user, goal, appraisal, reporting, accessibility, and usability interaction clauses; not modified.

## Evidence Mapping
- `t2-pm.md#User journeys and acceptance anchors` → the six end-to-end journey specs below and the journey-to-ID map.
- `t2-pm.md#SRS Ambiguities and Baseline Constraints` → explicit decision gates and prohibited assumptions in goal planning, 360, transfer routing, and rating release.
- SRS Table 4 and Appendix B/Table 66 → role visibility/action boundaries in the role matrix and screen behavior.
- SRS Tables 11, 14, 16, 19–21, 36–49, 50–51, 57, 62, and 64–66 → journey steps, displayed information, error/authorization behavior, accessibility, and open-decision constraints below.

## UX Scope and Status

This deliverable maps user-visible behavior and information organization for the required SRS journeys. It is documentation only: frontend implementation, backend contracts, and runtime verification remain with their assigned roles. No SRS requirement is marked implemented or validated by this UX task; the map is an implementation and test oracle, not a parity sign-off.

SRS identifiers are preserved as written. In particular, do not merge the two distinct `FAM-360-004` meanings or silently resolve the repeated `GM-VAL-004`, the `Cs-006` source-case variant, or blank Must requirement descriptions `GM-ASN-004`, `GM-CRW-002`, and `GM-TKS-002`.

## Role and Data-Scope Interaction Matrix

Render only the portals, records, fields, actions, and approval controls granted to the signed-in role and its current organizational scope. Enforce the same scope on direct navigation, drill-downs, and exports—not just by hiding menu items.

| Role | Primary portal and visible scope | Permitted primary interactions from the SRS |
|---|---|---|
| Employee | Own profile, goals, dashboard, feedback, self-assessment, released results, and history | Edit own goals/progress where permitted; request feedback; accept or request goal revisions; submit self-assessment; acknowledge and view released final ratings. |
| Supervisor | Own work plus direct-subordinate goals, feedback, reviews, pending tasks, and dashboard | Assign/approve goals, review progress, coach/provide feedback, assess direct reports, and provide initial supervisor ratings. |
| Chief / Branch Manager | Own records and direct reports; own department/branch scope | Approve subordinate goals/appraisals and participate in authorized rating convergence. |
| Vertical Director | Assigned vertical visibility, plus own executive workflow as configured | Review/approve goals and ratings within the authorized vertical; convergence review. Read-only visibility is required for the general vertical scope. |
| CEO | Company-wide visibility and direct-report supervisory scope | Approve executive goals and perform authorized final convergence review; amendments require remarks and history. |
| OSM | Strategy/goal-alignment workspace with authorized company/vertical scope | Facilitate corporate scorecard and goals for CEO, Directors, and Chiefs; monitor alignment and approval workflows. |
| Board / Company Secretary | Approved governance and executive-level records only | Review/approve the specifically authorized CEO, IAD Chief, corporate-scorecard, and governance sign-off items. |
| HR Administrator | Employee administration, cycle/configuration, monitoring, exceptions, reports, and audit within approved scope | Configure approved cycles/forms/roles, select eligible 360 reviewers, monitor exceptions, manage access, and perform the mandatory final-rating release. |
| System Administrator / Super Admin | Technical or explicitly configured system administration | Technical support, operational/integration logs, and authorized configuration; System Administrator has no business approval authority. Super Admin configuration is privileged and auditable. |

Reference: SRS role summary, Table 4, Appendix B role-permission matrix (Table 66), and `UM-EMP-015..021`, `UM-VAL-001..005`, `GM-VAL-006`, `RA-EXP-003`.

## Proposed Information Architecture

This is a navigation organization proposal, not a new business workflow. Resolve menus from role and scope after authentication; do not expose links to unauthorized operations.

1. **Home / My work:** role-specific dashboard, pending tasks, due dates, overdue work, and notifications.
2. **Employees / Organization:** authorized employee search and profile, history, and organogram; HR-only PMS attributes and lifecycle exceptions.
3. **Goals:** cycle and goal-sheet work, assignments, acceptance/revision, progress, evidence, approval, and version history.
4. **Feedback & Appraisal:** feedback requests, self-assessment, supervisor review, 360 tasks where applicable, convergence, and released results.
5. **Reports:** permitted dashboards, filters, drill-downs, and exports.
6. **Administration:** HR cycle/form/role/access configuration, exceptions, audit; technical integration/operations pages for their authorized support roles.

Common user tasks should be reachable within three clicks where practical (`NFR-USA-001`, `OD-012`). Complex administration may have a documented, approved exception. The SRS does not require persistent filter state across navigation; do not treat persistence as baseline behavior.

## End-to-End User Journeys

### J1 — Authenticate and enter an authorized role portal

**Actors:** all authenticated users, HR Administrator, System Administrator.
**Entry:** user opens the responsive web application.

1. User submits credentials using the BNB-approved authentication mechanism. Request MFA only according to the confirmed implementation decision; do not prescribe an unapproved OTP/SSO flow.
2. On failure, deny access, record the failed attempt, apply the approved lockout/recovery policy, and give the user a clear, concise, non-sensitive error.
3. On success, resolve role, reporting scope, segregation-of-duties rules, and active account status before displaying the portal.
4. Display only authorized screens, menus, dashboards, data, and actions. Role or hierarchy changes update future access without changing completed records.
5. Record access and permission events as specified; when access ends, disable/revoke it and record the action.

**Interaction acceptance:** permissions are checked on every protected request; unauthorized access is denied even through a direct URL, drill-down, or stale notification link. The account must map to one active employee or an approved governance identity. MFA, password complexity/expiry/history, lockout values, and recovery specifics remain governed by BNB decisions `OD-001..002`.

**Trace:** `UM-UC-01..05`, `UM-EMP-001`, `UM-EMP-006..009`, `UM-EMP-015..021`, `UM-UMP-010..011`, `UM-VAL-001..005`, `EMP-UC-01`, `EMP-DM-014..019`, `EMP-SEC-020`, `NFR-SEC-001..003`, `NFR-USA-002`.

### J2 — HR and authorized management view employee data; HR resolves lifecycle exceptions

**Actors:** Employee, Supervisor, Vertical Director, CEO, HR Administrator, System Administrator/support.
**Entry:** authorized user opens Employee/Organization or an employee-linked workflow.

1. Search or open an employee within the caller's authorized scope. Support the SRS-required combined employee search/filter and role-scoped results; show current and historical information and the authorized reporting hierarchy.
2. HR may maintain only PMS-owned attributes/configuration. Identify ERP-owned attributes as source-controlled and do not present them as editable PMS fields.
3. For an ERP onboarding/change/transfer/exit, show the processed result and affected future routing/access where authorized. Keep completed goals, appraisals, and historical records intact.
4. For a rejected/conflicting synchronization item, HR/support can review the failure and retry after the source or mapping problem is corrected. Present a clear error/status without creating a duplicate or partially advancing the workflow.
5. Allow profile or organogram navigation only to records permitted by the resolved organizational scope. Log designated sensitive-data access.

**Interaction acceptance:** do not allow employee, HR, or administrator screens to edit ERP-owned master fields directly; do not allow an exited employee to receive new work after the effective exit date. Current and historical employee data are distinct in presentation where needed to prevent history from appearing as current state.

**Trace:** `EMP-UC-01..05`, `EMP-DM-011..012`, `EMP-DM-014..019`, `EMP-SEC-020`, `EMP-HIR-021..022`, `EMP-INT-023`, `EMP-VAL-001..005`, `EMP-INT-025..026`, `EMP-VAL-024`, `INT-001..010`, `UM-EMP-005`, `UM-EMP-007`, `NFR-SEC-002..003`, `NFR-USA-002`, `OD-009`.

### J3 — OSM/management cascade goals; employee accepts or requests revision

**Actors:** OSM, CEO, Directors, Board/Company Secretary as authorized, Chiefs/Branch Managers, Supervisor, Employee, HR Administrator.
**Entry:** HR opens a configured performance cycle; an authorized assigning user starts the applicable goal-sheet workflow.

1. OSM and authorized executives establish corporate/strategic goals and scorecard inputs. The CEO, Director, and Chief assignment paths are separate; standard employees use the common goal-sheet header facility.
2. The assignment header displays the SRS fields: version, cycle, category, template, employee ID/name, band, grade, designation, department, branch, supervisor, assigned-by user, assignment date, due date, and status. Assign only active, eligible employees and prevent duplicate active sheets for a cycle, subject to the stated executive corporate-scorecard exception.
3. The sheet presents the approved BSC perspective and goal/KPI fields: objective, parent strategic objective, KPI/measure, target, unit, baseline, evidence source, sub-milestones, weightage, method, dates, actual, progress, status, evidence, comments, and blockers. Rating guideline text is editable during goal setting. Do not invent additional business fields beyond the approved format.
4. Validate one primary BSC perspective per goal, required measurable KPI data, and exactly 100% active weightage before assignment/final acceptance. Clearly identify fields needing correction and prevent progression while invalid.
5. Employee reviews the assigned sheet and either accepts it or requests revision with mandatory justification and proposed changes. Preserve prior comments; return it to the supervisor for revision and reassignment.
6. Apply the confirmed approval authority. On acceptance and required approval, lock the approved version and show its status/history. A post-approval goal change remains pending until employee and supervisor approval and creates a new version.
7. Support search/monitor filters by employee, unit, timeline, category, or status within the authorized scope.

**Status path:** Draft → Assigned → Revision Requested / Resubmitted → Accepted → Locked → Revised → Closed, subject to the SRS state model. Each state should show the responsible next actor and due date when provided by the configured workflow; do not invent new states.

**Decision gate:** exact CEO/Director/Chief/CS/IAD and other executive routes require the confirmed authority matrix (`OD-010`, `OD-013`). Do not substitute a guessed route for `GM-ASN-004` (blank) or any unresolved decision. Corporate-scorecard automatic vs manual KPI entry conflict remains unresolved; support only the approved configuration, and block finalization where required inputs or rules remain unresolved.

**Trace:** `GP-01..16`, `GM-UC-01..16`, `GM-FRA-001..002`, `GM-ASN-001..006`, `GM-APR-001..006`, `GM-FMT-001..004`, `GM-RTG-001`, `GM-CAL-001`, `GM-CRW-001..003`, `GM-VAL-001..012`, `CS-001..015`, `Cs-006`, `BVR-CS-001..003`, `BVR-CS-005`, `BVR-CS-012`, `CAL-BNB-08`, `CAL-BNB-10..12`, `UM-EMP-013..014`, `NFR-USA-001..002`.

### J4 — Employee and supervisor track progress, feedback, and approved revisions

**Actors:** Employee, Supervisor, HR Administrator.
**Entry:** an approved, active goal sheet is available for the configured cycle.

1. Employee sees own active goals, progress indicators, deadlines, evidence, milestones, blockers, and comments; records progress and supporting evidence.
2. Employee and supervisor review progress and record continuous or scheduled/ad-hoc feedback against the applicable goal. Show feedback status and the relevant cycle.
3. Enforce progress between 0 and 100%; a completed goal needs evidence or a completion comment. Keep the goal sheet locked unless an approved revision is initiated.
4. Employee requests a mid-cycle change with a reason; the supervisor decides. Approved changes create a version and preserve prior values; for an additional post-approval goal, require both employee and supervisor approval.
5. Allow a deadline-extension request and configured decision. Send configured reminders/escalations; opening a notification rechecks record authorization.
6. Return validation errors in context, clearly identify the required correction, and preserve the prior valid state if submission fails.

**Trace:** `GM-UC-11..14`, `GM-VAL-003..006`, `GM-VAL-011`, `GM-CRW-003`, `GM-TKS-001..004`, `FAM-CYC-001`, `FAM-CF-001`, `GM-FMT-003`, `GM-APR-005..006`, `NOT-001..004`, `NFR-DAT-001`, `NFR-USA-002`.

### J5 — Self-assessment, confidential 360, review, convergence, and HR release

**Actors:** HR Administrator, Employee, selected 360 reviewer, Supervisor, Chief/Branch Manager, Vertical Director, CEO/authorized rating authorities.
**Entry:** HR opens a configured appraisal/review cycle and approved goals are ready.

1. Employee opens the applicable assessment, sees approved goals/progress/feedback, enters actual achievements, configured 1–5 ratings, narrative comments, development information, and required evidence, then submits self-assessment.
2. The system routes by configured employee category. Apply the SRS transfer rule: previous supervisor rates when service in the prior department exceeds six months; otherwise route to the new supervisor for the stated cycle. Do not invent other transfer-year rules (`OD-006`).
3. Determine 360 applicability from the configured/approved designation rules, not band alone. Where applicable, HR selects eligible 360 reviewers. Reviewer identity and individual answers remain confidential from the assessed employee and unauthorized users; only the approved aggregate is exposed. Do not leak identities through screen details, APIs, logs, drill-downs, or exports. Applicability, thresholds, or scope that are still open remain configurable/decision-blocked (`FAM-VAL-005`, `EMP-VAL-006`, `OD-004`, `OD-016`).
4. Supervisor reviews the submitted information and records the initial rating/comments. The initial/preliminary supervisor rating is not the final rating and is not visible to employees. Show the authorized calculation breakdown only to roles allowed to see it.
5. Route the preliminary result through the authorized convergence sequence. Each authorized amendment requires a reason/remarks and preserves the previous rating plus actor/time. A refusal/return for correction keeps the workflow pending rather than silently finalizing.
6. Show preliminary ratings to authorized users with two decimal places. Show final ratings as whole numbers on the approved 1–5 scale only after approved convergence; do not infer missing thresholds, caps, component weights, rounding rules, or not-applicable treatment.
7. Prevent finalization/release if a required component, weight, rating rule, sign-off, or mandatory value is unresolved or missing. HR performs the mandatory release. Only after release can the employee view the final result and release remarks; send the configured in-app/email notification and make completed history retrievable under access/retention rules.

**Decision gates:** final-score weights, thresholds, achievement cap, rounding, 360 applicability/threshold, Dy CEO classification, N/A/incomplete treatment, and detailed executive approval matrix are not UX choices. Display configured/approved values only. Keep the finalization action unavailable or return an actionable blocking reason while `CAL-BNB-12` applies. See `OD-003..006`, `OD-010`, `OD-013..017`.

**Trace:** `PR-01..12`, `FAM-UC-01..14`, `FAM-P01..P12`, `FAM-WF-001..003`, `FAM-TRF-004`, `FAM-WF-005`, `FAM-STR-006`, `FAM-WF-007`, `FAM-CAL-001`, `FAM-360-001..004` (both meanings of `FAM-360-004` preserved in the SRS inventory), `FAM-CAL-006`, `FAM-CON-001..003`, `FAM-CAL-004`, `FAM-RAT-001`, `FAM-SEC-001`, `FAM-VAL-001`, `FAM-VAL-005`, `FAM-VAL-006`, `FAM-VAL-008`, `FAM-VAL-011`, `EMP-VAL-006`, `GM-CAL-004`, `GM-CAL-007`, `CAL-BNB-01..12`, `NOT-005`, `NFR-SEC-002..003`, `NFR-USA-002`.

### J6 — Role-scoped dashboard, analysis, and report export

**Actors:** Employee, Supervisor, HR Administrator, authorized management users.
**Entry:** user chooses a report/dashboard available to the role.

1. Provide a personal dashboard for own goals/progress, due dates, feedback status, and released appraisal history; a supervisor dashboard for direct-report progress, pending actions, ratings, and overdue work; and an HR dashboard for cycle completion, stage duration, exceptions/delays, and projected completion.
2. Allow authorized users to select a report and applicable cycle, employee, organizational unit, and other supported filters. Check data scope before retrieving data or rendering drill-downs.
3. Show applicable bar, line, pie, and table visualizations; Gantt/calendar/pivot views where applicable. Support the specified measures/groupings for appraisal count/average, distribution, goal completion, historical trends, bottlenecks, status, and feedback engagement.
4. Keep dashboard totals and exports on the same active filters and security scope. Only finalized records are labeled/shown as final outcomes. Prevent anonymous 360 reviewer identity inference in small groups and drill-downs.
5. Allow authorized exports in the specified Excel/PDF/Word formats and finalized goal sheet formats. Show report title, generation timestamp, active filters, and generating user in exported reports. Audit report views and export activity with the required actor/time/type/format metadata.
6. If access is denied, display an appropriate concise error and do not return data. Do not offer an export control when the role is not permitted to export.

**Trace:** `RA-UC-01..05`, `RA-DSH-001..002`, `RA-FIL-001..005`, `RA-ANA-001..003`, `RA-EXP-001..003`, `RA-VAL-001..005`, `UM-EMP-008`, `UM-UMP-010`, `UM-EMP-021`, `NFR-PER-001..003`, `NFR-SEC-002..003`, `NFR-USA-002`.

## Cross-Cutting Interaction Requirements

- **Navigation and responsive behavior:** responsive web UI for approved desktop browsers and common tablet/mobile browser sizes; no native iOS/Android app. Keep common tasks within three clicks where practical, and record exceptions for complex administration (`NFR-COM-001`, `NFR-USA-001`, `OD-012`).
- **Accessibility:** label controls; support keyboard navigation; maintain readable contrast; provide accessible, field-associated validation feedback where supported (`NFR-ACC-001`). Do not encode state only by color.
- **Errors and continuity:** errors are clear, concise, actionable, and non-sensitive. A failed operation must not create duplicates, partial state advancement, or loss of prior history (`NFR-USA-002`, module acceptance conditions).
- **Authorization and confidentiality:** screen visibility is not the security boundary. Recheck scope on every protected request, detail view, report, export, and notification deep link. Restrict employee and appraisal information to role scope. Keep reviewer identity confidential across the entire presentation and export chain.
- **Workflow state and history:** show current state and preserve transitions/history across logout, reassignment, retries, and approved revisions. Completed records are not silently changed.
- **Notifications:** in-app inbox and official email where applicable; message includes required action, related employee/goal sheet, and due date. Do not include confidential appraisal content in email unless BNB explicitly approves the template. Recheck authorization when opening a link.
- **Configured policy:** render only approved cycle dates, authorities, rating rules, component weights, 360 applicability, and retention behavior. Do not present an unconfirmed value as a final policy.

## Journey-to-Requirement Coverage Index

This is interaction-spec coverage only; every listed SRS ID remains **not implemented/not validated by t3**.

| Journey / cross-cutting area | SRS IDs mapped |
|---|---|
| J1 Authentication, portals, and role scope | `UM-UC-01..05`; `UM-EMP-001`, `UM-EMP-006..009`, `UM-EMP-015..021`; `UM-UMP-010..011`; `UM-VAL-001..005`; `EMP-UC-01`; `EMP-DM-014..019`; `EMP-SEC-020`; `GM-VAL-006`; `RA-EXP-003`; `NFR-SEC-001..003`; `NFR-USA-002` |
| J2 Employee data and sync exceptions | `EMP-UC-01..05`; `EMP-DM-011..012`, `EMP-DM-014..019`; `EMP-SEC-020`; `EMP-HIR-021..022`; `EMP-INT-023`, `EMP-INT-025..026`; `EMP-VAL-001..005`, `EMP-VAL-024`; `INT-001..010`; `UM-EMP-005`, `UM-EMP-007`; `OD-009` |
| J3 Goals and corporate scorecard | `GP-01..16`; `GM-UC-01..16`; `GM-FRA-001..002`; `GM-ASN-001..006`; `GM-APR-001..006`; `GM-FMT-001..004`; `GM-RTG-001`; `GM-CAL-001`; `GM-CRW-001..003`; `GM-VAL-001..012`; `CS-001..015` (including source spelling `Cs-006`); `BVR-CS-001..003`, `BVR-CS-005`, `BVR-CS-012`; `CAL-BNB-08`, `CAL-BNB-10..12`; `UM-EMP-013..014` |
| J4 Tracking, feedback, revision, reminders | `GM-UC-11..14`; `GM-VAL-003..006`, `GM-VAL-011`; `GM-CRW-003`; `GM-TKS-001..004`; `FAM-CYC-001`; `FAM-CF-001`; `NOT-001..004` |
| J5 Appraisal, 360, convergence, release | `PR-01..12`; `FAM-UC-01..14`; `FAM-P01..P12`; `FAM-WF-001..003`, `FAM-WF-005`, `FAM-WF-007`; `FAM-TRF-004`; `FAM-STR-006`; `FAM-CAL-001`, `FAM-CAL-006`; `FAM-360-001..004`; `FAM-CON-001..003`; `FAM-CAL-004`; `FAM-RAT-001`; `FAM-SEC-001`; `FAM-VAL-001`, `FAM-VAL-005`, `FAM-VAL-006`, `FAM-VAL-008`, `FAM-VAL-011`; `EMP-VAL-006`; `GM-CAL-004`, `GM-CAL-007`; `CAL-BNB-01..12`; `NOT-005`; `OD-003..006`, `OD-010`, `OD-013..017` |
| J6 Dashboards and reports | `RA-UC-01..05`; `RA-DSH-001..002`; `RA-FIL-001..005`; `RA-ANA-001..003`; `RA-EXP-001..003`; `RA-VAL-001..005`; `UM-EMP-008`, `UM-UMP-010`, `UM-EMP-021` |
| Cross-cutting usability / accessibility / performance | `NFR-USA-001..002`; `NFR-ACC-001`; `NFR-COM-001`; `NFR-PER-001..003`; `NFR-SEC-002..003`; `NFR-DAT-001`; `NFR-LOG-001`; `OD-012` |

### IDs requiring downstream crosswalk, preserved as supplied

- `FAM-360-004` is used for both archive/retrieval and reviewer-confidentiality meanings; preserve both source rows and cover both interactions until the SRS owner provides a canonical crosswalk.
- `GM-VAL-004` repeats the progress/evidence rule; cite both source sections in test evidence rather than treating one citation as a different rule.
- `Cs-006` is the case variant for `CS-006`; do not normalize the source identifier silently.
- `GM-ASN-004`, `GM-CRW-002`, and `GM-TKS-002` are blank Must rows. No interaction is inferred from those IDs.

## Decision and Implementation Handoffs

- `frontend`: implement the screens, actions, states, errors, responsive behavior, accessibility, and role-specific information presentation specified above; do not invent routes or visual policy for unresolved decisions.
- `backend`: protect every described view/action/export with server-side role and data-scope checks; provide lifecycle, routing, state/history, notification-link, and decision-gate behavior needed for these interactions.
- `teamlead`: turn journey steps and decision gates into acceptance scenarios; map each exact SRS ID (including duplicate/blank/case-variant warnings) to test evidence.
- `HR/BNB decision owners`: approve authentication/password policy, role/scope matrix, executive approval paths, rating configuration, 360 applicability/threshold, transfer-year cases, and three-click exceptions before corresponding finalization/configuration.

## Validation and Completion Status

- Source check: read the relevant interaction requirements and tables from the supplied DOCX; the DOCX remains read-only.
- Documentation check: six end-to-end journeys, actor/scope boundaries, cross-cutting interaction rules, decision gates, and exact requirement-ID mappings are recorded above.
- Implementation status attributable to t3: **0 requirements implemented or runtime-validated**. All mapped IDs remain for the implementation and test batches.
- Tests/build/runtime: **not applicable to this documentation-only UX task**; no production files were changed.
