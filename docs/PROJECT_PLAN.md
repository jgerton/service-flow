# ServiceFlow Project Plan

## Delivery strategy

Build the API in six milestone gates. Work inside a gate may run in parallel, but a gate is complete only when its shared contracts and verification checks pass. Small pull requests should reference backlog task IDs from [BACKLOG.md](BACKLOG.md).

## Delivery status

| Milestone | Status | Evidence |
| --- | --- | --- |
| M0 — Engineering foundation | Complete | Clean Maven verification, shared contracts, Testcontainers, CI workflow, and architecture rules |
| M1 — Customer and technician | Complete | CRUD, filtering, activation, validation, and PostgreSQL-backed HTTP tests |
| M2 — Work-order lifecycle | Complete | Explicit transition matrix, optimistic locking, and lifecycle integration tests |
| M3 — Scheduling and assignment | Complete | Skill policy, database exclusion constraint, stable conflicts, and concurrency proof |
| M4 — Security and reporting | Complete | JWT roles/ownership matrix, deterministic identities, and operations summary |
| M5 — Productization | Complete | Public repository, green hosted CI, published portfolio case study, Compose, non-root image, OpenAPI, diagrams, demo evidence, clean-copy acceptance, and security scans |

The public repository, hosted CI, and
[portfolio case study](https://jpgerton.com/projects/serviceflow) are complete. The owner selected a
portfolio-page-first release: a live API deployment is optional and intentionally deferred. The
checked-in Render Blueprint and smoke test preserve a ready path if an interactive backend is useful
later and platform availability or costs are acceptable.

## Milestones

### M0 — Engineering foundation

Outcome: the repository has shared conventions that prevent feature branches from inventing incompatible patterns.

Deliverables:

- Application starts against PostgreSQL and Flyway validates the schema.
- Testcontainers integration-test base is available.
- Common page and problem-detail contracts exist.
- CI runs compile, unit, and integration checks.
- Domain conventions for UUIDs, timestamps, DTO mapping, and optimistic locking are established.

Exit check: `mvn verify` passes from a clean checkout and CI uses the same command.

### M1 — Customer and technician capabilities

Outcome: dispatch reference data is usable through documented APIs.

Parallel work:

- Customer vertical slice.
- Technician and skill vertical slice.
- Shared API/error test fixtures.

Exit check: CRUD, search, activation rules, permissions, and PostgreSQL integration tests pass for both modules.

### M2 — Work-order lifecycle

Outcome: a dispatcher can create and manage work through its complete status lifecycle.

Deliverables:

- Work-order persistence and DTOs.
- Create, retrieve, update, list, cancel, start, and complete operations.
- Explicit transition policy with unit tests.
- Optimistic locking and stable conflict responses.

Exit check: each allowed and forbidden lifecycle transition is tested. Role ownership rules are completed and verified in M4 once authentication exists.

### M3 — Scheduling and assignment

Outcome: the API safely assigns qualified technicians without double-booking.

Parallel work:

- Assignment and skill validation.
- Scheduling service and conflict translation.
- PostgreSQL exclusion constraint and concurrency integration tests.
- Technician schedule query.

Exit check: simultaneous overlapping requests cannot both commit, and the API returns the documented `409` error.

### M4 — Security and operational reporting

Outcome: the demo behaves like a real multi-role service.

Parallel work:

- JWT login and role authorization.
- Technician ownership restrictions.
- Operations summary projection.
- Seed data and demo identities.

Exit check: an authorization matrix test proves each role's allowed and denied operations.

### M5 — Productization

Outcome: another developer or interviewer can run, inspect, and evaluate the project easily.

Parallel work:

- Container image and Compose full stack.
- Actuator health, logging, and request identifiers.
- OpenAPI polish and example requests.
- Deployment configuration and published portfolio case study.
- README, architecture diagram, demo script, and screenshots.

Exit check: the clean-clone setup and [DEMO_SCRIPT.md](DEMO_SCRIPT.md) work exactly as written.

## Parallel workstream rules

| Workstream | Owns | May start after | Avoids editing |
| --- | --- | --- | --- |
| Foundation | Build, shared API types, base test configuration, CI | Immediately | Feature controllers and repositories |
| Customer | `customer/**`, customer-specific migrations/tests | M0 contracts fixed | Technician and work-order packages |
| Technician | `technician/**`, skill migrations/tests | M0 contracts fixed | Customer and work-order packages |
| Work order | `workorder/**`, lifecycle tests | Customer/technician interfaces fixed | Auth implementation |
| Scheduling | Scheduling service, conflict queries/constraints/tests | Work-order aggregate fixed | General CRUD controllers |
| Security | `auth/**`, Spring Security configuration, auth matrix tests | Route/role matrix fixed | Feature business logic |
| Quality/ops | CI, containers, test support, docs, observability | M0; continuous | Domain behavior unless coordinated |

Parallel changes integrate safely when each branch:

- Owns a narrow package or infrastructure file set.
- Treats `API_CONTRACT.md` and shared DTO conventions as interfaces.
- Adds new Flyway files rather than editing an applied migration after team coding starts.
- Merges shared foundation changes before dependent feature branches are rebased.
- Runs `mvn verify` after rebasing and before merge.

## Dependency gates

```text
M0 foundation
├── M1 customer ───────┐
├── M1 technician ─────┼──> M2 work orders ──> M3 scheduling ──┐
└── test/CI support ───┘                                        ├──> M5 productization
                         M4 security foundation ────────────────┤
                         M4 reporting ──────────────────────────┘
```

Security scaffolding can start during M1, but endpoint authorization cannot be considered complete until the endpoint and ownership semantics exist. Productization runs continuously, while its final verification follows feature completion.

## Risks and controls

| Risk | Control |
| --- | --- |
| Parallel branches conflict in shared configuration | Merge M0 first; assign one owner for `pom.xml`, migrations, and security configuration per gate |
| CRUD work overwhelms the portfolio story | Prioritize lifecycle, overlap concurrency, authorization, integration tests, and operational evidence |
| Tests use H2 and miss PostgreSQL behavior | Use Testcontainers PostgreSQL for persistence and scheduling tests |
| Double-booking occurs under concurrent requests | Combine friendly pre-check with a database exclusion constraint |
| Scope expands into UI, payments, or notifications | Apply [SCOPE.md](SCOPE.md) exclusions until the MVP exit check passes |
| Demo requires tribal knowledge | Maintain seed data, API examples, and a timed demo script alongside features |

## Suggested pull-request sequence

1. `FND-*`: conventions, common API responses, Testcontainers, and CI.
2. `CUS-*` and `TEC-*` in parallel.
3. `WO-*`: work-order model and lifecycle.
4. `SCH-*` tasks, with database constraint merged before concurrency verification.
5. `SEC-*` and `RPT-*` in parallel.
6. `OPS-*`, `DOC-*`, and final quality gate.

The backlog is ordered by dependency, not merely by feature importance.
