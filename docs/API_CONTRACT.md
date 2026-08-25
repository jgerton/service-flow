# ServiceFlow API Contract

This document fixes the MVP contract so customer, technician, work-order, security, and test work can proceed independently. The generated OpenAPI document becomes the executable source once implementation begins; intentional contract changes must update both.

## Common conventions

Base URL: `/api/v1`

Page response:

```json
{
  "items": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0
}
```

Error response:

```json
{
  "type": "https://serviceflow.example/problems/scheduling-conflict",
  "title": "Scheduling conflict",
  "status": 409,
  "detail": "The technician is already assigned during the requested time.",
  "instance": "/api/v1/work-orders/9b32.../schedule",
  "code": "TECHNICIAN_SCHEDULE_CONFLICT",
  "conflictingWorkOrderId": "7a51...",
  "traceId": "01J...",
  "violations": []
}
```

## Authentication

| Method | Path | Access | Purpose |
| --- | --- | --- | --- |
| `POST` | `/auth/login` | Public | Exchange email/password for an access token |
| `GET` | `/auth/me` | Authenticated | Return current user, role, and technician link |

Login request:

```json
{"email":"dispatcher@serviceflow.demo","password":"demo-password"}
```

Login response:

```json
{"accessToken":"...","tokenType":"Bearer","expiresIn":3600}
```

When running with the `local` profile, demo identities are available at
`admin@serviceflow.local`, `dispatcher@serviceflow.local`, and
`technician@serviceflow.local`. Their local-only default password is `serviceflow-demo`; set
`DEMO_PASSWORD` to override it or `DEMO_IDENTITIES_ENABLED=false` to disable the seed. These
credentials are never configured for the `test` or `production` profiles.

## Customers

| Method | Path | Access | Behavior |
| --- | --- | --- | --- |
| `POST` | `/customers` | Admin, Dispatcher | Create customer |
| `GET` | `/customers/{id}` | Admin, Dispatcher | Get customer |
| `GET` | `/customers` | Admin, Dispatcher | Page and search customers |
| `PUT` | `/customers/{id}` | Admin, Dispatcher | Update editable fields |
| `POST` | `/customers/{id}/deactivate` | Admin, Dispatcher | Prevent new work orders |
| `POST` | `/customers/{id}/activate` | Admin, Dispatcher | Restore active state |

Create fields: `firstName`, `lastName`, `email`, and `phone`. Update fields contain the same editable values plus the nonnegative `version` returned by the latest representation. A stale version returns `409 CONCURRENT_MODIFICATION`. List query parameters: `q`, `active`, `page`, `size`, and repeatable `sort` expressions.

## Technicians

| Method | Path | Access | Behavior |
| --- | --- | --- | --- |
| `POST` | `/technicians` | Admin | Create technician |
| `GET` | `/technicians/{id}` | Admin, Dispatcher | Get technician |
| `GET` | `/technicians` | Admin, Dispatcher | Page/filter technicians |
| `PUT` | `/technicians/{id}` | Admin | Update editable fields and skills |
| `POST` | `/technicians/{id}/deactivate` | Admin | Prevent new assignments |
| `POST` | `/technicians/{id}/activate` | Admin | Restore active state |
| `GET` | `/technicians/{id}/schedule` | Admin, Dispatcher, owner | Return assignments in a date range |

Create fields: `firstName`, `lastName`, `email`, `phone`, and `skills`. Update fields contain the same editable values plus the nonnegative `version` returned by the latest representation. A stale version returns `409 CONCURRENT_MODIFICATION`. List query parameters: `q`, `active`, `skill`, `page`, `size`, and repeatable `sort` expressions.

## Work orders

| Method | Path | Access | Behavior |
| --- | --- | --- | --- |
| `POST` | `/work-orders` | Admin, Dispatcher | Create work order |
| `GET` | `/work-orders/{id}` | Admin, Dispatcher, assigned owner | Get work order |
| `GET` | `/work-orders` | Admin, Dispatcher, scoped technician | Page/filter work orders |
| `PUT` | `/work-orders/{id}` | Admin, Dispatcher | Update details before completion |
| `POST` | `/work-orders/{id}/assign` | Admin, Dispatcher | Assign technician, optionally schedule |
| `POST` | `/work-orders/{id}/unassign` | Admin, Dispatcher | Remove technician before work starts |
| `POST` | `/work-orders/{id}/schedule` | Admin, Dispatcher | Schedule or reschedule assigned technician |
| `POST` | `/work-orders/{id}/start` | Admin, Dispatcher, assigned owner | Move scheduled work to in progress |
| `POST` | `/work-orders/{id}/complete` | Admin, Dispatcher, assigned owner | Complete in-progress work |
| `POST` | `/work-orders/{id}/cancel` | Admin, Dispatcher | Cancel non-terminal work |

Create request:

```json
{
  "customerId": "7bcd3de4-7942-48aa-ac63-a1d2f380589b",
  "title": "Replace failed water heater",
  "description": "Customer reports no hot water.",
  "serviceAddress": "123 Example Ave, Anchorage, AK 99501",
  "requiredSkills": ["PLUMBING"]
}
```

Creation may also include `technicianId`, `scheduledStart`, and `scheduledEnd`. The schedule timestamps must either both be absent or both be present; assigning at creation without a schedule is allowed. General updates contain `customerId`, the editable descriptive fields, `requiredSkills`, and the latest nonnegative `version`. Assignment and schedule changes remain action-owned and are not accepted by the general update endpoint.

Assign request:

```json
{
  "technicianId": "d274b3cb-c665-4508-b236-626ce99cdf22",
  "scheduledStart": "2026-09-02T09:00:00-08:00",
  "scheduledEnd": "2026-09-02T11:00:00-08:00"
}
```

For assignment without immediate scheduling, omit both schedule timestamps. A partial pair is invalid. The schedule action always requires both timestamps.

List filters: `status`, `customerId`, `technicianId`, `from`, `to`, `unassigned`, `page`, `size`, and `sort`. Date-window filters select work orders whose schedules intersect the requested window.

## Reporting

| Method | Path | Access | Behavior |
| --- | --- | --- | --- |
| `GET` | `/reports/operations-summary` | Admin, Dispatcher | Counts and completion metrics for a date range |

The endpoint requires `from` and `to` ISO offset timestamps with `from < to`.
The response includes the normalized window, `scheduled`, `unassigned`,
`inProgress`, `completed`, `cancelled`, and deterministically ordered
per-technician workload counts. Scheduled, in-progress, and cancelled counts use
schedule intersection with the half-open window. Completed uses `completedAt` in
the window. Unassigned is the current `NEW`/unassigned snapshot created before
the window end. It is a read model, not a separate domain aggregate.

## Stable error codes

| Code | Status | Meaning |
| --- | --- | --- |
| `VALIDATION_FAILED` | 400 | Request fields are malformed or invalid |
| `AUTHENTICATION_FAILED` | 401 | Credentials or token are invalid |
| `ACCESS_DENIED` | 403 | Authenticated caller lacks permission |
| `RESOURCE_NOT_FOUND` | 404 | Requested identifier does not exist |
| `EMAIL_ALREADY_EXISTS` | 409 | Normalized email is already used |
| `INVALID_STATUS_TRANSITION` | 409 | Requested lifecycle action is not allowed |
| `TECHNICIAN_INACTIVE` | 409 | Inactive technician cannot be assigned |
| `CUSTOMER_INACTIVE` | 409 | Inactive customer cannot receive new work |
| `TECHNICIAN_SKILL_MISMATCH` | 409 | Technician lacks a required skill |
| `TECHNICIAN_SCHEDULE_CONFLICT` | 409 | Assignment overlaps another active job |
| `CONCURRENT_MODIFICATION` | 409 | Resource was changed by another request |
| `INTERNAL_ERROR` | 500 | Unexpected server failure with no leaked details |

Scheduling conflicts found by the application precheck include
`conflictingWorkOrderId`. The field is optional because a conflict detected only
by the database concurrency backstop may not have an safely observable competing
identifier in the failed transaction.
