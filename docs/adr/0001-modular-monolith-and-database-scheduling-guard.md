# ADR 0001: Modular Monolith with Database-Enforced Scheduling

- Status: Accepted
- Date: 2026-08-24

## Context

ServiceFlow needs clear customer, technician, work-order, authentication, and reporting boundaries. It also needs to remain simple enough for one developer to finish, deploy, demonstrate, and explain. Its defining invariant—one active job per technician at a time—must remain correct when requests race.

## Decision

Build one Spring Boot application organized as feature modules. Use application services as transaction boundaries and PostgreSQL as the single data store.

For scheduling, perform an application-level overlap query for a useful error, then enforce the same invariant with a PostgreSQL time-range exclusion constraint for all non-cancelled scheduled work orders. Translate a database constraint violation into the documented conflict response.

## Consequences

Benefits:

- One application and database are straightforward to run and deploy.
- Feature packages make ownership and parallel development explicit.
- Local transactions avoid distributed consistency problems.
- The database closes the race left by a check-then-write sequence.
- The concurrency design provides a strong, explainable portfolio example.

Costs:

- The overlap constraint is PostgreSQL-specific.
- Integration tests require PostgreSQL rather than an in-memory substitute.
- Feature boundaries are enforced by convention and architecture tests rather than separate processes.
- Constraint violations require careful translation to a stable API error.

## Alternatives considered

- **Application check only:** rejected because simultaneous requests can both observe no conflict and commit.
- **Pessimistic locking only:** possible, but harder to cover all new-schedule races cleanly and less declarative than protecting the invariant in the database.
- **Microservices:** rejected for the MVP because deployment and distributed transactions add complexity without portfolio value proportional to the scope.
- **H2 for integration tests:** rejected because it does not faithfully exercise the PostgreSQL constraint and range-query behavior.
