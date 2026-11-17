# t1 — Global Architecture, Domain, and Data-Boundary Overview

## Scope and evidence

This is a package-level view of the existing BNB-PMS application and the high-level ownership boundaries established by the SRS synthesis. It intentionally excludes per-controller/API contracts, per-entity field or table contracts, target redesign, and implementation sequencing.

Observed repository evidence: `pom.xml`; `src/main/java/com/pms/**`; `src/main/resources/**`; and the root Maven wrapper. The source inventory at task time contained 309 Java production files, 29 Java test files, 10 JavaScript files, and 87 HTML templates. These are repository counts, not SRS acceptance results.

## Existing architecture shape

| Concern | Current structure |
|---|---|
| Deployable | One Maven project packaged as a WAR. No separate deployable modules or service boundaries were identified. Spring Boot starts from `com.pms.PmsApplication`; `ServletInitializer` supports servlet-container deployment. |
| Web/UI | Spring MVC controllers are organized under feature packages and render Thymeleaf templates. JavaScript and CSS are served from `src/main/resources/static`; no separate SPA build/package manifest is present at the repository root. |
| Application layers | Feature packages generally use controller → service/implementation → repository → JPA model organization, with DTOs/mappers in some areas. This is a package convention inside one application, not evidence of independently deployable domain services. |
| Persistence | Spring Data JPA/Hibernate and the MySQL JDBC driver connect the application to a relational store. The main shared persistence model is under `com.pms.system.pms.entity` and its repositories under `com.pms.system.pms.repository`; identity and navigation models also exist under `user` and `menu`. |
| Cross-cutting runtime | Security/configuration, global controller advice, email, notifications, audit, system configuration, and shared enums/utilities live alongside feature packages. Scheduled reminder processing and several startup initializers are present. |
| Configuration | `application.properties` and `application-dev.properties` define application/profile configuration. The development profile includes database, JPA, and mail settings; mail credentials use environment-variable placeholders. Secret values are intentionally not reproduced here. |

## Major functional domains in the current code

These are observed feature-package families, not committed bounded contexts or separate services.

| Domain family | Representative package areas | Architectural role |
|---|---|---|
| Employee and organization | `employee`, `department`, `designation`, `organization`, employee/group/reporting-history models | Employee profiles, organizational structure, reporting links, and supporting employee-document functions. |
| Identity and access | `user`, `menu`, `master` | Accounts, roles, role/menu association, permission-oriented configuration, and login-related flows. Access control is cross-cutting rather than isolated to one business feature. |
| Strategic and individual planning | `bsc`, `strategicobjective`, `goalsheet`, `goal`, `keyresult`, `okr`, `performanceplan`, `performancecycle` | Strategy/cycle setup and employee or group performance-planning records. |
| Appraisal and feedback | `appraisal`, `performancereview`, `ratingscale`, `calibration`, `competency`, `feedback`, `feedbackrequest`, `checkin` | Review and feedback workflows, rating/calibration records, and supporting appraisal inputs. |
| Reporting and operations | `dashboard`, `analytics`, `reports`, `notification`, `audit`, `integration`, `systemconfig`, `workflow`, `email` | User-facing summaries, reporting pages, notifications/reminders, audit and integration logs/status, and system-level settings. |

## Domain and data boundaries

### Persisted data families

- **Employee/organization data** is represented in the shared JPA model and related organization, designation, employee-group, and reporting-history areas.
- **Access-control data** is represented separately through user, role, role-assignment, menu, and role/menu association models.
- **Performance data** includes planning/cycle, objective/goal, review/rating/calibration, and feedback families. These share the central `pms` persistence package rather than having isolated data stores.
- **Operational data** includes audit/performance-audit, notification, system configuration, and integration-log records.
- `EmployeeDocument` and a repository-level `uploads/` directory indicate document-related persistence/storage. The physical-file lifecycle and its relationship to persisted metadata are not established by this package-level inspection.

JPA relationships connect portions of these families (for example employee/reporting, goal/task, and user/role/navigation relationships). Exact table mappings, fields, cardinalities, and transaction contracts are deliberately outside this artifact.

### SRS ownership boundary and current implementation gap

Per `t2-pm.md`’s full-SRS synthesis, ERP is authoritative for employee master data: PMS consumes employee changes and retains PMS-specific workflow/performance data, but must not write employee master data back to ERP. The existing source contains employee models plus integration status/logging areas; the coverage map did not find an inbound ERP employee-event processing flow. Treat ERP ingestion, validation, idempotency, acknowledgements, retry, and employee-master write protection as an unimplemented integration boundary to be addressed from the SRS, not as an existing contract.

The SRS also makes role/data-scope enforcement a cross-cutting boundary: employee, supervisor, management, and HR views and their reports/exports must not be treated as isolated feature-local access checks. The coverage snapshot reports incomplete evidence for deny-by-default authorization and role-scoped data access; this overview does not make a per-route security finding.

The SRS requires confirmed baseline scoring and routing values where specified. Keep those values as an explicit configuration/approval boundary and block finalization where required confirmations are absent; this overview does not select or infer business policy.

## Technology stack (as declared in the repository)

| Area | Declared technology |
|---|---|
| Language/runtime | Java 17 (`java.version` and compiler release in `pom.xml`). |
| Framework/build | Spring Boot parent 4.1.1; Maven wrapper; single root Maven project; WAR packaging. Tomcat starter is `provided`. |
| Web/presentation | Spring MVC, Thymeleaf, Thymeleaf Spring Security extras; static JavaScript/CSS assets. |
| Security | Spring Security OAuth2 client starter is declared; the current security configuration includes form-login wiring. The dependency declaration alone does not establish an active external OAuth provider. |
| Data | Spring Data JPA, Hibernate through Spring Boot dependency management, MySQL Connector/J at runtime. |
| Messaging/utility libraries | Spring Mail; MapStruct 1.6.3; Lombok 1.18.44; ZXing core/javase 3.5.3; OpenPDF 2.0.4; Apache POI OOXML 5.4.1; Spring validation. |
| Tests | Spring Boot JPA, security OAuth2 client, Thymeleaf, and MVC test starters are declared. |

Spring Boot-managed dependencies do not carry individual versions in the project POM; resolved transitive versions are therefore not asserted here. `application-dev.properties` sets Hibernate schema handling to `update`; production schema-management policy must be checked against the actual deployment configuration rather than inferred from the development profile.

## Architecture-level constraints for downstream work

1. Preserve the observed single-application, shared-relational-data context unless a later approved design explicitly changes it; package names alone do not prove bounded-context isolation.
2. Keep ERP-owned employee attributes distinct from PMS-owned workflow/performance records and do not implement ERP write-back.
3. Enforce data scope consistently across pages, APIs, dashboards, reports, and exports; do not assume menu visibility is the data authorization boundary.
4. Do not invent unresolved SRS scoring or routing values; use only approved values and maintain the SRS-required finalization block.
5. Treat the inbound ERP event path and its operational guarantees as missing from the current integration feature area until implemented and validated.

## Upstream Artifacts Consumed

- `.github/modernize/rearchitecture/artifacts/project-profile.yaml` — confirmed root Maven application, technology scope, and source-size baseline.
- `.github/modernize/rearchitecture/artifacts/t2-pm.md` — source for the SRS-level actor/data ownership boundary, domain families, and coverage gaps; this task did not re-extract the full SRS.

## Evidence Mapping

- `project-profile.yaml#project` → Existing architecture shape and repository scope in this overview.
- `t2-pm.md#Actors and data boundary` → SRS ownership and core domain boundary statements above.
- `t2-pm.md#Requirements Inventory and Source Coverage` rows “Employee sync/ownership” and “ERP interface” → Missing inbound ERP integration boundary.
- `t2-pm.md#Requirements Inventory and Source Coverage` rows “User permissions and authentication” and “Appraisal scoring and release” → Cross-cutting authorization and unresolved scoring/finalization constraints.
- `pom.xml`, `PmsApplication.java`, `ServletInitializer.java`, `system/pms/**`, `system/user/**`, `system/menu/**`, and `src/main/resources/**` → Current stack, package/layer shape, persistence families, and runtime entry-point categories.
