# Contributing

## Development workflow

1. Use Java 21, Maven 3.9 or newer, Docker, and PostgreSQL through Testcontainers.
2. Create a focused branch and reference relevant IDs from `docs/BACKLOG.md`.
3. Preserve module boundaries and expose DTOs rather than JPA entities.
4. Add a new forward-only Flyway migration for schema changes; never rewrite a
   migration that has been released.
5. Add tests at the lowest useful layer and use PostgreSQL integration tests for
   database-specific behavior.
6. Run `mvn verify` before opening a pull request.

## Change expectations

- Update `docs/API_CONTRACT.md` for intentional API changes.
- Keep error codes stable and avoid leaking internal exception details.
- Never commit credentials, `.env` files, tokens, production data, or generated
  build output.
- Keep commits and pull requests small enough to review for business-rule and
  authorization effects.

Security reports follow [SECURITY.md](SECURITY.md), not the public issue tracker.
