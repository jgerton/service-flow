# ServiceFlow Scope of Work

## Product statement

ServiceFlow is a REST API for a small field-service company. Dispatchers create work orders, assign technicians, and schedule visits. Technicians view their assignments and advance jobs through a controlled lifecycle. Administrators manage access and reference data.

The portfolio goal is to demonstrate production-minded Java backend work: domain modeling, transactional business rules, PostgreSQL constraints, security, API design, automated tests, observability, containers, CI, and clear technical communication.

## Users and roles

| Role | Primary capabilities |
| --- | --- |
| Dispatcher | Manage customers, create and schedule work orders, assign technicians, view operational summaries |
| Technician | View assigned work, start and complete jobs |
| Administrator | All dispatcher capabilities plus technician and user administration |

## MVP functional scope

### Customers

- Create, read, update, list, and deactivate customers.
- Enforce unique normalized email addresses.
- Search by name, email, or phone with pagination.
- Preserve customers referenced by historical work orders.

### Technicians

- Create, read, update, list, activate, and deactivate technicians.
- Store a set of service skills for assignment filtering.
- Search and filter by active status and skill.
- Prevent new assignments to inactive technicians.

### Work orders

- Create a work order for an existing active customer.
- Optionally assign and schedule it at creation time.
- Assign, unassign, schedule, reschedule, and cancel a work order.
- Advance status through the permitted lifecycle.
- Reject invalid time ranges, invalid transitions, and overlapping technician assignments.
- List with filters for status, customer, technician, and date range.
- Return an operations summary for scheduled, unassigned, active, and completed work.

### Authentication and authorization

- Authenticate demo users and issue JWT access tokens.
- Enforce `ADMIN`, `DISPATCHER`, and `TECHNICIAN` permissions.
- Restrict technicians to their own assigned work orders.
- Seed documented demo accounts without committing production secrets.

### API and operations

- Publish an OpenAPI definition and Swagger UI.
- Use one consistent validation and error response format.
- Expose health information through Spring Boot Actuator.
- Run the API and PostgreSQL locally with Docker Compose.
- Build and test on every pull request with CI.

## Non-functional requirements

- Java 21 and Spring Boot 4.x.
- PostgreSQL is the source of truth; Flyway owns schema changes.
- All timestamps use UTC in storage and ISO-8601 offsets at the API boundary.
- List endpoints are paginated and have deterministic default sorting.
- Database writes that enforce business rules are transactional.
- Overlap protection remains correct under concurrent requests.
- No entity classes are serialized directly from controllers.
- Logs do not contain passwords, tokens, or full exception traces in API responses.
- Core business rules have unit tests; persistence and HTTP behavior have integration tests against PostgreSQL.

## Out of scope for the MVP

- Customer or technician web/mobile UI.
- Payments, invoicing, payroll, inventory, route optimization, maps, or GPS tracking.
- SMS/email delivery and third-party calendar integration.
- Multi-tenant data isolation.
- Recurring work orders.
- File attachments and photo uploads.
- Password reset, refresh tokens, SSO, and full identity lifecycle.
- Event-driven microservices or a message broker.

These are intentionally excluded to keep the project finishable and the backend story coherent. They may appear as documented future work, but they are not required for portfolio readiness.

## Constraints and assumptions

- One company operates in one configured business timezone, while persistence remains UTC.
- A technician can work on only one non-cancelled scheduled work order at a time.
- A work order has at most one assigned technician in the MVP.
- Deactivation is used instead of deleting referenced customers or technicians.
- The API is a modular monolith deployed as one application.

## Project deliverables

- Versioned source code and Flyway migrations.
- OpenAPI-documented REST API.
- Automated unit, repository, integration, and authorization tests.
- Docker Compose local environment and production-ready application image.
- CI workflow and a documented deployment.
- Seeded demo data and a repeatable demo script.
- Architecture, API, test, security, and decision documentation.

## Definition of done

A feature is done when:

- Its acceptance criteria and authorization rules are implemented.
- Validation and failure behavior are covered, not only the happy path.
- Unit or integration tests pass locally and in CI.
- Schema changes use a new forward-only Flyway migration.
- OpenAPI output and relevant documentation are updated.
- No secrets or environment-specific values are committed.
- `mvn verify` passes from a clean checkout.

The MVP is portfolio-ready when a reviewer can clone it, run one documented command sequence, execute the demo scenario, inspect passing CI, and understand the major design choices without private context.
