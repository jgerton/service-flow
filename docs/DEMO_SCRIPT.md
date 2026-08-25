# ServiceFlow Portfolio Demo

Target length: five to seven minutes. The `local` profile seeds the identifiers and fixed September
2026 schedule below without changing existing rows on subsequent starts.

## Story

A dispatcher receives an urgent water-heater job, selects a qualified technician, prevents a double-booking, and follows the job through completion. Then the operations summary reflects the completed work.

## Setup

```bash
docker compose up --build -d --wait
mvn verify
```

Open Swagger UI at `http://localhost:8080/swagger-ui/index.html` and authenticate as the seeded
dispatcher. Run `./scripts/smoke-test.sh` first if you want a quick pre-presentation check.

Use `2026-09-02T08:00:00-08:00` through `2026-09-02T18:00:00-08:00` for schedule and report windows.

## Deterministic local data

| Resource | ID | Demo purpose |
| --- | --- | --- |
| Aurora Property Management | `30000000-0000-4000-8000-000000000001` | Customer for every seeded job |
| Taylor Technician | `20000000-0000-4000-8000-000000000001` | Logged-in technician; all skills |
| Morgan Plumber | `20000000-0000-4000-8000-000000000002` | Plumbing and carpentry |
| Casey HVAC | `20000000-0000-4000-8000-000000000003` | HVAC, electrical, appliance repair |
| Unassigned emergency | `40000000-0000-4000-8000-000000000001` | Unassigned `NEW` count |
| Overlap candidate | `40000000-0000-4000-8000-000000000002` | Safe `NEW` job used for the 409 request |
| Water-heater visit | `40000000-0000-4000-8000-000000000003` | Taylor, 09:00–11:00, `SCHEDULED` |
| Adjacent inspection | `40000000-0000-4000-8000-000000000004` | Taylor, 11:00–13:00, `SCHEDULED` |
| Leaking supply line | `40000000-0000-4000-8000-000000000005` | Morgan, `IN_PROGRESS` |
| Rooftop heating | `40000000-0000-4000-8000-000000000006` | Casey, `COMPLETED` at 11:00 |
| Cancelled appliance visit | `40000000-0000-4000-8000-000000000007` | Taylor, `CANCELLED` |

The two Taylor schedules touch at 11:00 without overlapping. Assigning the overlap candidate to
Taylor from `2026-09-02T10:00:00-08:00` through `2026-09-02T12:00:00-08:00` deterministically
returns `409 TECHNICIAN_SCHEDULE_CONFLICT`. A later 15:00–17:00 assignment is available for the
lifecycle portion of the demo.

## Demo sequence

1. **Show the engineering baseline.** Briefly point to passing CI, PostgreSQL/Flyway, the modular package layout, and OpenAPI—not every file.
2. **Find a customer and qualified technician.** Filter active technicians by the `PLUMBING` skill and inspect Taylor's adjacent seeded schedule.
3. **Show the intake queue.** Fetch the deterministic overlap candidate and point out its `NEW`, unassigned state.
4. **Demonstrate the key rule.** Attempt the documented 10:00–12:00 Taylor assignment. Show `409 TECHNICIAN_SCHEDULE_CONFLICT`, then explain that PostgreSQL also enforces this under concurrent requests.
5. **Assign an available interval.** Assign that same candidate to Taylor from 15:00–17:00. Show its transition to `SCHEDULED`.
6. **Demonstrate authorization.** As Taylor, attempt to access or advance Morgan's work and show `403`, then start Taylor's assigned candidate successfully.
7. **Complete the work.** Advance Taylor's job from `IN_PROGRESS` to `COMPLETED` and show the server-controlled completion timestamp.
8. **Show operational value.** Request the operations summary and show the completed count and technician workload.
9. **Close with evidence.** Point to lifecycle tests, the simultaneous-overlap integration test, architecture decision record, and hosted health endpoint.

## Recoverable reset

The seed is idempotent and insert-only: restarting restores missing deterministic rows but does not
overwrite lifecycle changes made during a demo. Before rehearsing, take a database-scoped snapshot:

```bash
docker compose exec -T postgres pg_dump -U serviceflow -d serviceflow --format=custom > serviceflow-demo-before.dump
```

To return to that exact state, stop the API, restore the named database, and restart the API:

```bash
docker compose stop api
docker compose exec -T postgres pg_restore --clean --if-exists --no-owner -U serviceflow -d serviceflow < serviceflow-demo-before.dump
docker compose start api
```

This reset is intentionally scoped to the `serviceflow` database and is recoverable from the saved
dump; it does not remove Docker volumes or unrelated databases.

## Talking points

- “The API pre-check gives a useful conflict response; the database constraint handles the concurrency race the pre-check alone cannot prevent.”
- “Testcontainers runs the real PostgreSQL behavior in integration tests.”
- “DTOs keep the API contract independent from JPA entities.”
- “The modular monolith keeps deployment simple while preserving domain boundaries.”
- “Scope exclusions are intentional: this project is a deep backend example, not an unfinished everything-app.”

## Repository evidence

- [Swagger UI screenshot](evidence/swagger-ui.png).
- [Conflict-response screenshot](evidence/conflict-response.png) and
  [source JSON](evidence/conflict-response.json).
- Small architecture and schema diagrams.
- Add a passing CI badge and hosted health/API-documentation links after publishing and deployment.
- Optional short screen recording using this exact sequence.
