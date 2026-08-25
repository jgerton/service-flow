# ServiceFlow Coding Backlog

Status values: `TODO`, `IN PROGRESS`, `BLOCKED`, `DEFERRED`, `DONE`. Dependencies reference task IDs; `—` means the task can begin immediately. Acceptance criteria are deliberately testable.

## Foundation

| ID | Status | Task | Depends on | Acceptance criteria |
| --- | --- | --- | --- | --- |
| FND-01 | DONE | Add Actuator, Spring Security, JWT library, Testcontainers PostgreSQL, and Maven quality-plugin dependencies | — | Dependency tree resolves; application still compiles |
| FND-02 | DONE | Add application profiles for local, test, and production configuration | FND-01 | No production secret has a default; test profile is deterministic |
| FND-03 | DONE | Create PostgreSQL Testcontainers integration-test base | FND-01 | A smoke test starts the context, applies Flyway, and connects to PostgreSQL |
| FND-04 | DONE | Define DTO mapping and package-boundary conventions | — | One documented pattern is used by all initial slices |
| FND-05 | DONE | Implement page response contract and page request limits | FND-04 | Default/max sizes and deterministic sorting are tested |
| FND-06 | DONE | Implement RFC-style problem details and global exception handling | FND-04 | Validation, not-found, conflict, and unexpected errors match the contract |
| FND-07 | DONE | Add injectable `Clock` and UTC/Jackson time configuration | FND-02 | Tests can control time; API timestamps preserve offsets correctly |
| FND-08 | DONE | Add optimistic-lock `version` and update audit columns via V2 migration | — | Hibernate validation succeeds and stale updates can be detected |
| FND-09 | DONE | Add GitHub Actions Maven verification workflow | FND-03 | Clean CI executes `mvn verify` and caches dependencies |
| FND-10 | DONE | Add architecture/package-boundary test | FND-04 | Controllers cannot access another module's repository or expose entities |

## Customer vertical slice

| ID | Status | Task | Depends on | Acceptance criteria |
| --- | --- | --- | --- | --- |
| CUS-01 | DONE | Implement customer entity and repository | FND-04, FND-08 | Entity maps to Flyway schema and repository integration test passes |
| CUS-02 | DONE | Implement customer request/response DTOs and validation | FND-04, FND-06 | Names, email, and phone constraints return field violations |
| CUS-03 | DONE | Implement create/get/update application service | CUS-01, CUS-02 | Email is normalized; duplicate email returns stable conflict |
| CUS-04 | DONE | Implement paged search and active filter | CUS-01, FND-05 | Name/email/phone query and deterministic pagination are integration-tested |
| CUS-05 | DONE | Implement activate/deactivate behavior | CUS-03 | Deactivation preserves row/history and is idempotent |
| CUS-06 | DONE | Implement customer controller and OpenAPI annotations | CUS-03, CUS-04, CUS-05 | Endpoints and status codes match API contract |
| CUS-07 | DONE | Add customer unit and HTTP integration tests | CUS-06, FND-03 | Happy, validation, missing, duplicate, and stale-update paths pass |

## Technician vertical slice

| ID | Status | Task | Depends on | Acceptance criteria |
| --- | --- | --- | --- | --- |
| TEC-01 | DONE | Add technician-skill model and V3 migration | FND-08 | Skills are normalized, unique per technician, and indexed |
| TEC-02 | DONE | Implement technician entity, skill mapping, and repository | TEC-01, FND-04 | Entity mapping and persistence tests pass |
| TEC-03 | DONE | Implement technician DTOs and validation | FND-04, FND-06 | Contact and skill violations match error contract |
| TEC-04 | DONE | Implement create/get/update application service | TEC-02, TEC-03 | Duplicate normalized email and unknown skill behavior are tested |
| TEC-05 | DONE | Implement paged search by query, active state, and skill | TEC-02, FND-05 | Combined filters and paging are integration-tested |
| TEC-06 | DONE | Implement activate/deactivate behavior | TEC-04 | Inactive state persists without deleting history |
| TEC-07 | DONE | Implement technician controller and OpenAPI annotations | TEC-04, TEC-05, TEC-06 | Endpoints and status codes match API contract |
| TEC-08 | DONE | Add technician unit and HTTP integration tests | TEC-07, FND-03 | Happy, validation, duplicate, filtering, and stale-update paths pass |

## Work-order lifecycle

| ID | Status | Task | Depends on | Acceptance criteria |
| --- | --- | --- | --- | --- |
| WO-01 | DONE | Add required skills and lifecycle-supporting columns via V4 migration | TEC-01, FND-08 | Schema validates and required skills are queryable |
| WO-02 | DONE | Implement work-order entity and repository | WO-01, CUS-01, TEC-02 | Relations are lazy where appropriate and mapping tests pass |
| WO-03 | DONE | Implement explicit status transition policy | — | Every allowed and denied transition has a unit test |
| WO-04 | DONE | Implement work-order DTOs and validation | FND-04, FND-06 | Invalid IDs, text lengths, and partial schedule ranges are rejected |
| WO-05 | DONE | Implement create/get/update service | WO-02, WO-03, WO-04, CUS-03 | Inactive/missing customer and terminal update rules are enforced |
| WO-06 | DONE | Implement cancel/start/complete commands | WO-03, WO-05 | Commands enforce transition policy and completion timestamps |
| WO-07 | DONE | Implement paged/filterable work-order query | WO-02, FND-05 | All documented filters compose and date windows use intersection semantics |
| WO-08 | DONE | Implement work-order controller and OpenAPI annotations | WO-05, WO-06, WO-07 | Endpoint contract, headers, statuses, and examples are correct |
| WO-09 | DONE | Add lifecycle unit and HTTP integration tests | WO-08, FND-03 | Create, update, filters, all transitions, and optimistic conflicts pass |

## Scheduling and assignment

| ID | Status | Task | Depends on | Acceptance criteria |
| --- | --- | --- | --- | --- |
| SCH-01 | DONE | Define assignment/scheduling policy and conflict query | WO-02, TEC-02 | Query finds intersecting non-cancelled work and excludes current work order |
| SCH-02 | DONE | Add PostgreSQL range exclusion constraint via V5 migration | SCH-01 | Database rejects concurrent overlaps but permits adjacent intervals |
| SCH-03 | DONE | Implement assign/unassign application commands | SCH-01, WO-05, TEC-04 | Active state, required skills, lifecycle, and optional schedule are enforced |
| SCH-04 | DONE | Implement schedule/reschedule command | SCH-01, WO-05 | Range, assignment, status, and conflict errors are stable and transactional |
| SCH-05 | DONE | Translate database exclusion violations to API conflicts | SCH-02, FND-06 | Race-condition failures return `TECHNICIAN_SCHEDULE_CONFLICT` |
| SCH-06 | DONE | Implement technician schedule query endpoint | SCH-04, TEC-07 | Date-range schedule is ordered and access-ready for technician ownership |
| SCH-07 | DONE | Add scheduling policy unit tests | SCH-03, SCH-04 | Skills, inactive tech, adjacent/overlap, terminal states, and unassignment pass |
| SCH-08 | DONE | Add PostgreSQL concurrency integration test | SCH-02, SCH-05, FND-03 | Two simultaneous overlaps result in exactly one committed assignment |
| SCH-09 | DONE | Add assignment/schedule HTTP integration tests | SCH-03, SCH-04, SCH-06 | Documented commands, statuses, and conflict bodies pass |

## Security

| ID | Status | Task | Depends on | Acceptance criteria |
| --- | --- | --- | --- | --- |
| SEC-01 | DONE | Add app-user model and V6 migration | FND-08, TEC-02 | Email and role constraints hold; technician link is optional and unique |
| SEC-02 | DONE | Implement BCrypt credential storage and JWT service | SEC-01, FND-01, FND-02 | Passwords never leave service; token claims/expiry tests pass |
| SEC-03 | DONE | Implement login and current-user endpoints | SEC-02, FND-06 | Valid login returns token; invalid login returns generic 401 |
| SEC-04 | DONE | Configure stateless Spring Security and CORS policy | SEC-02 | Public docs/health policy is explicit; API requires bearer authentication |
| SEC-05 | DONE | Apply admin/dispatcher authorization to management endpoints | SEC-04, CUS-06, TEC-07, WO-08 | Role matrix tests prove allowed and denied calls |
| SEC-06 | DONE | Enforce technician ownership for work-order and schedule access | SEC-04, SCH-06, WO-08 | Technician sees/changes only assigned work through permitted commands |
| SEC-07 | DONE | Add development-only seeded users and documented credentials | SEC-03 | Seeds are repeatable and production profile cannot load demo passwords |
| SEC-08 | DONE | Add full authorization integration-test matrix | SEC-05, SEC-06 | Anonymous, admin, dispatcher, owner, and non-owner cases pass |
| SEC-09 | DONE | Add explicitly gated production first-admin bootstrap | SEC-01, SEC-02 | Bootstrap is production-only, idempotent, BCrypt-backed, non-overwriting, and integration-tested |

## Reporting, operations, and portfolio polish

| ID | Status | Task | Depends on | Acceptance criteria |
| --- | --- | --- | --- | --- |
| RPT-01 | DONE | Define operations-summary projection and query | WO-07, SCH-04 | Counts use one documented time window and match seeded scenarios |
| RPT-02 | DONE | Implement reporting endpoint and tests | RPT-01, SEC-05 | Authorized response and query correctness pass |
| OPS-01 | DONE | Configure Actuator liveness/readiness and info | FND-01, FND-02 | Health reflects database readiness without exposing sensitive details |
| OPS-02 | DONE | Add request correlation ID and safe structured logging | FND-06 | Trace ID appears in logs and error responses; secrets are absent |
| OPS-03 | DONE | Add application Dockerfile and non-root runtime user | FND-09 | Image builds and healthcheck passes |
| OPS-04 | DONE | Extend Compose to run API and PostgreSQL together | OPS-03 | One documented command starts a healthy local stack |
| OPS-05 | DONE | Add deterministic demo-data migration/profile | CUS-07, TEC-08, WO-09, SEC-07 | Demo reset creates known scenario without affecting production |
| OPS-06 | DEFERRED | Choose host and add deployment configuration | OPS-03, OPS-01 | Hosted API connects to managed PostgreSQL over environment config |
| OPS-07 | DEFERRED | Add smoke test for deployed health, login, and one protected endpoint | OPS-06, SEC-03 | Script exits nonzero on any failed assertion |
| DOC-01 | DONE | Generate and review OpenAPI contract with examples | All feature controllers | Swagger UI documents auth, filters, commands, errors, and examples |
| DOC-02 | DONE | Upgrade README with quickstart, feature list, architecture, and evidence | OPS-04, DOC-01 | New reviewer can run and understand project from README |
| DOC-03 | DONE | Add architecture diagram and schema diagram | WO-02, SEC-01 | Diagrams match the implemented model and module boundaries |
| DOC-04 | DONE | Complete demo script and capture screenshots/recording | OPS-05, DOC-01 | Five-minute demo is repeatable and shows conflict handling |
| DOC-05 | DONE | Add `SECURITY.md`, `CONTRIBUTING.md`, changelog, and license decision | FND-09 | Repository expectations and disclosure path are explicit |
| QA-01 | DONE | Add coverage reporting and enforce a pragmatic core-rule threshold | All tests | Lifecycle/scheduling/security gaps fail verification without gaming line count |
| QA-02 | DONE | Run dependency, secret, and container vulnerability scans in CI | FND-09, OPS-03 | High-severity findings are visible and triaged |
| QA-03 | DONE | Execute clean-clone acceptance test and portfolio review | All MVP tasks | Build, test, startup, Swagger, demo, and docs pass from scratch |

The repository is public, hosted CI passes, and the
[portfolio case study](https://jpgerton.com/projects/serviceflow) is live. `render.yaml`, production
database URL handling, and the reusable deployed smoke-test script are complete. `OPS-06` and
`OPS-07` are intentionally deferred: the owner selected a portfolio-page-first release, while the
live backend remains an optional future enhancement if its ongoing operational value justifies the
platform availability or cost.

## Recommended first parallel wave

After `FND-01` through `FND-08` are merged:

- Stream A: `CUS-01` through `CUS-07`.
- Stream B: `TEC-01` through `TEC-08`.
- Stream C: `FND-09`, `FND-10`, `OPS-01`, and `OPS-02`.

Do not start work-order persistence against guessed customer or technician interfaces. Once both slices land, `WO-*` becomes the integration spine for the next wave.
