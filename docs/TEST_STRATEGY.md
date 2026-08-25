# ServiceFlow Test Strategy

## Quality goals

Tests should prove the parts an interviewer cannot infer from a successful demo: lifecycle correctness, transactional scheduling, authorization, database constraints, and repeatable deployment behavior.

## Test layers

| Layer | Tooling | Purpose | Examples |
| --- | --- | --- | --- |
| Domain unit | JUnit 5, AssertJ | Fast business-rule proof without Spring | Status transitions, time ranges, skill matching |
| Service unit | JUnit 5, Mockito only where useful | Orchestration and failure translation | Inactive technician, missing customer, clock-controlled completion |
| Repository integration | Spring Data JPA, Testcontainers PostgreSQL | Mapping and database query correctness | Composed filters, normalized uniqueness, overlap query |
| HTTP integration | Spring Boot test, MockMvc, Testcontainers | Full request/validation/security/transaction behavior | Status codes, JSON contracts, permissions, Flyway startup |
| Concurrency integration | Executor/barrier plus PostgreSQL | Race-condition safety | Two simultaneous overlapping assignments |
| Deployment smoke | Shell/HTTP client | Hosted runtime viability | Health, login, authenticated read |

H2 is not used for persistence tests because ServiceFlow relies on PostgreSQL ranges, exclusion constraints, and database-specific concurrency behavior.

## Required scenario coverage

### Customer and technician

- Normalization and duplicate email conflict.
- Field validation and missing resource behavior.
- Search/filter pagination and deterministic ordering.
- Activation and deactivation.
- Optimistic-lock conflict.

### Work-order lifecycle

- Every allowed transition.
- Every meaningful forbidden transition.
- Terminal-state immutability.
- Active-customer requirement.
- Start/complete ownership behavior.
- Filters including date-window intersection.

### Scheduling

- End must be after start.
- Technician must be active and possess required skills.
- Adjacent jobs are allowed.
- Partial and full overlaps are rejected.
- Rescheduling excludes the same work order from conflict checks.
- Cancelled jobs do not block time.
- Two concurrent conflicting transactions cannot both commit.

### Security

- Anonymous caller.
- Administrator.
- Dispatcher.
- Assigned technician.
- Different technician.
- Expired, malformed, and correctly signed JWTs.
- Login error does not reveal whether an email exists.

## Test data

- Builders create valid defaults and make the changed field obvious in each test.
- UUIDs and the clock are fixed where assertions depend on them.
- Integration tests own their data and do not rely on execution order.
- Demo seeds are separate from test fixtures.
- Database cleanup preserves Flyway metadata and resets application tables between tests when context reuse requires it.

## CI quality gate

The required command is:

```bash
mvn verify
```

CI must fail for compilation errors, test failures, package-boundary violations, or configured security/quality checks. Coverage is evidence, not the primary target; thresholds should focus on domain/application packages and must never encourage superficial tests.

## Manual acceptance

Before a portfolio release:

1. Clone into a clean directory.
2. Follow only the README prerequisites and startup commands.
3. Run `mvn verify`.
4. Start the full Compose stack.
5. Execute the demo script.
6. Open Swagger UI and verify the published contract.
7. Confirm logs and error responses contain no secrets or stack traces.
8. Repeat the smoke path against the hosted deployment.
