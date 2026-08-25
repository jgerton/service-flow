# Deployment

ServiceFlow includes a Render Blueprint in [`render.yaml`](../render.yaml). It declares a Docker web
service and a same-region managed PostgreSQL database, connects them with environment references,
generates the JWT signing secret, and checks the public readiness endpoint.

## Deploy

1. Push this repository to GitHub or GitLab.
2. In Render, create a new Blueprint and select the repository.
3. Render prompts for three unsynchronized bootstrap values. Enter `true` for
   `BOOTSTRAP_ADMIN_ENABLED`, an administrator email for `BOOTSTRAP_ADMIN_EMAIL`, and a unique
   password of 12–72 UTF-8 bytes for `BOOTSTRAP_ADMIN_PASSWORD`.
4. Review the proposed `serviceflow-api` and `serviceflow-postgres` resources before applying them.
   The checked-in plans are `free`; verify current platform limits and pricing before creation.
5. Wait for the database and web service to become healthy. The bootstrap creates an active admin
   only if the normalized email is absent; it never replaces or reactivates an account.
6. Run the smoke test against the displayed service URL using the bootstrap credentials:

   ```bash
   SERVICEFLOW_BASE_URL=https://serviceflow-api.example.com \
   SERVICEFLOW_EMAIL=admin@example.com \
   SERVICEFLOW_PASSWORD='replace-me' \
   ./scripts/smoke-test.sh
   ```

7. After the smoke test, set `BOOTSTRAP_ADMIN_ENABLED=false` in Render and remove the two bootstrap
   credential variables. The persisted BCrypt-backed administrator remains active. Re-enable the
   bootstrap only for a new empty database, using the same credentials if the account already
   exists.

Production never creates local demo users or business data. The bootstrap is a narrowly scoped
first-administrator process, not a general identity-management API.

## Runtime configuration

| Variable | Purpose |
| --- | --- |
| `DATABASE_URL` | Managed PostgreSQL URI; both `postgresql://` and JDBC forms are accepted |
| `DATABASE_USERNAME` | PostgreSQL user, injected from the managed database |
| `DATABASE_PASSWORD` | PostgreSQL password, injected from the managed database |
| `JWT_SIGNING_SECRET` | Random production signing key with no source-controlled default |
| `BOOTSTRAP_ADMIN_ENABLED` | Explicitly enables one-time first-administrator provisioning |
| `BOOTSTRAP_ADMIN_EMAIL` | Normalized email for the first administrator |
| `BOOTSTRAP_ADMIN_PASSWORD` | 12–72 UTF-8 byte initial password, BCrypt-hashed before persistence |
| `PORT` | HTTP port supplied by the hosting platform; defaults to `8080` |

Flyway applies the schema on application startup and Hibernate validates it. The database has no
public IP allow-list entries in the Blueprint, so the API uses Render's private network connection.
The deployment file is reproducible, but creating the live resources requires the repository owner's
Render account and may have cost or availability implications.
