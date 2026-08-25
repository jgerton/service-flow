# Changelog

All notable changes to ServiceFlow are documented here. The project follows
semantic versioning once its first release is tagged.

## [Unreleased]

### Added

- Customer and technician management with validation, search, activation, and
  optimistic locking.
- Work-order lifecycle, assignment, qualification checks, and transactional
  scheduling.
- PostgreSQL exclusion constraint and simultaneous-overlap integration proof.
- JWT authentication, role authorization, technician ownership, and local demo
  identities.
- Operations summary reporting, OpenAPI documentation, Actuator health, request
  correlation, container support, and CI verification.
- Spring Boot 4.1 and springdoc-openapi 3.1 upgrade after container vulnerability
  scanning identified the original framework baseline as stale.
- PostgreSQL JDBC 42.7.13 pin to include the SCRAM downgrade security fix.
- Explicitly gated, non-overwriting production first-administrator bootstrap for empty deployments.
- Public ServiceFlow case study with architecture, concurrency, security, and delivery evidence.

### Security

- BCrypt credential storage and persisted-user token revalidation.
- Generic authentication failures and stable authorization problem responses.
- Production secrets have no application defaults.
