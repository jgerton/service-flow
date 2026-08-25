# ServiceFlow API

ServiceFlow is a production-minded Spring Boot REST API for field-service dispatch. Dispatchers can
manage customers and technicians, qualify and assign work, prevent double-bookings, advance jobs
through a controlled lifecycle, and inspect an operations summary. The project is deliberately a
focused backend portfolio piece: its value is in business-rule correctness, concurrency, security,
and repeatable delivery rather than UI breadth.

[Read the ServiceFlow case study](https://jpgerton.com/projects/serviceflow) ·
[Inspect hosted CI](https://github.com/jgerton/service-flow/actions)

## What it demonstrates

- Java 21 and Spring Boot 4.1 modular-monolith design with ArchUnit boundary checks.
- PostgreSQL 16, six forward-only Flyway migrations, optimistic locking, and real integration tests.
- A database range-exclusion constraint that remains correct when two scheduling requests race.
- Customer, technician, skill, work-order, scheduling, lifecycle, and operations-report APIs.
- Stateless JWT authentication, BCrypt passwords, role authorization, and technician ownership.
- RFC-style problem responses, validation, deterministic paging, correlation IDs, and health probes.
- Reviewed OpenAPI documentation with bearer authentication, role notes, filters, and examples.
- Multi-stage non-root container, one-command Compose environment, Render deployment Blueprint,
  smoke test, coverage gate, and CI security scans.

## Architecture

```text
HTTP / JWT -> API controllers -> transactional application services -> repositories -> PostgreSQL
                                   |                                  |
                                   + domain policies                  + durable constraints
```

ServiceFlow keeps one deployable application while giving `auth`, `customer`, `technician`,
`workorder`, and `reporting` clear package ownership. Controllers exchange DTOs, application
services own use cases and transactions, and PostgreSQL is the final authority for simultaneous
schedule conflicts.

- [Architecture and tradeoffs](docs/ARCHITECTURE.md)
- [System/module and request-flow diagram](docs/diagrams/SYSTEM_ARCHITECTURE.md)
- [V6 entity-relationship diagram](docs/diagrams/DATA_MODEL.md)
- [Architecture decision record](docs/adr/0001-modular-monolith-and-database-scheduling-guard.md)

## Quickstart

Prerequisite: Docker with the Compose plugin.

```bash
docker compose up --build -d --wait
./scripts/smoke-test.sh
```

The API is available at `http://localhost:8080`, Swagger UI at
`http://localhost:8080/swagger-ui/index.html`, OpenAPI JSON at `http://localhost:8080/api-docs`, and
readiness at `http://localhost:8080/actuator/health/readiness`.

Compose builds the Java 21 image, starts PostgreSQL, applies Flyway migrations, waits for database
readiness, and seeds a deterministic local-only scenario. Override the host port with
`SERVICEFLOW_PORT`. `POSTGRES_PASSWORD`, `JWT_SIGNING_SECRET`, and `DEMO_PASSWORD` can replace the
intentionally local defaults.

Stop while retaining data with `docker compose down`. Only use `docker compose down --volumes` when
you intentionally want to remove the project database volume.

## Authenticate

The `local` profile idempotently creates these identities. Each uses `serviceflow-demo` unless
`DEMO_PASSWORD` is set.

| Role | Email | Intended access |
| --- | --- | --- |
| Admin | `admin@serviceflow.local` | All management and reporting operations |
| Dispatcher | `dispatcher@serviceflow.local` | Dispatch and operational workflows |
| Technician | `technician@serviceflow.local` | Assigned work and owned schedule only |

```bash
TOKEN="$(curl --fail --silent \
  --request POST http://localhost:8080/api/v1/auth/login \
  --header 'Content-Type: application/json' \
  --data '{"email":"dispatcher@serviceflow.local","password":"serviceflow-demo"}' \
  | jq --raw-output '.accessToken')"

curl --fail --header "Authorization: Bearer ${TOKEN}" \
  http://localhost:8080/api/v1/auth/me
```

Demo identities and business data require both the `local` profile and an enablement property. They
cannot load in `test` or `production`, and production has no credential or signing-secret default.

## Develop and verify

For host-based development, install Java 21 and Maven 3.9+, then run PostgreSQL and the application:

```bash
docker compose up -d postgres
mvn spring-boot:run
```

The complete acceptance gate uses Testcontainers and requires Docker:

```bash
mvn clean verify
```

The latest local clean run passed 140 unit/architecture tests and 88 PostgreSQL integration tests.
JaCoCo measured 95.8% instruction, 81.0% branch, and 95.5% line coverage; Maven enforces a pragmatic
60% project instruction floor. The HTML report is generated at `target/site/jacoco/index.html`.

CI independently runs Maven verification, pull-request dependency review, Gitleaks secret scanning,
and a HIGH/CRITICAL Trivy scan of the built image. See [the test strategy](docs/TEST_STRATEGY.md) for
the test-layer rationale.

The final local release image had zero fixed HIGH/CRITICAL findings under Trivy 0.73.0, and the
source tree had no findings under Gitleaks 8.30.1.

## Run the portfolio demo

The local seed includes every lifecycle state, adjacent valid appointments, an overlap candidate
that deterministically returns `409 TECHNICIAN_SCHEDULE_CONFLICT`, and fixed reporting windows.
Follow the [five-to-seven-minute demo script](docs/DEMO_SCRIPT.md) for exact resource IDs, requests,
authorization examples, and a recoverable reset procedure.

### Captured evidence

![ServiceFlow Swagger UI showing bearer-secured API groups](docs/evidence/swagger-ui.png)

![Scheduling conflict response with stable 409 code](docs/evidence/conflict-response.png)

Both images were captured from the local Compose environment. The underlying response and reproduction
notes are kept in [`docs/evidence`](docs/evidence/README.md).

## Deployment

[`render.yaml`](render.yaml) defines a Docker web service and private-network managed PostgreSQL
database. It injects database credentials by reference, generates the production JWT secret, and
prompts for one-time first-administrator bootstrap credentials, and checks readiness. Creating live resources is intentionally left to the repository owner because it
requires a hosting account and may have pricing implications. See [deployment instructions](docs/DEPLOYMENT.md)
and use `scripts/smoke-test.sh` against the resulting URL.

## Project records

- [Scope of work](docs/SCOPE.md)
- [Dependency-aware project plan](docs/PROJECT_PLAN.md)
- [Coding backlog and acceptance criteria](docs/BACKLOG.md)
- [API contract](docs/API_CONTRACT.md)
- [Changelog](CHANGELOG.md)
- [Contributing guide](CONTRIBUTING.md)
- [Security policy](SECURITY.md)
- [MIT license](LICENSE)
