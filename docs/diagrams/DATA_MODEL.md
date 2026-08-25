# ServiceFlow V6 Data Model

This entity-relationship diagram matches Flyway migrations V1 through V6. Join tables normalize technician and work-order skills; `app_users.technician_id` is an optional unique one-to-one link used only by technician-role users.

```mermaid
erDiagram
    CUSTOMERS ||--o{ WORK_ORDERS : requests
    TECHNICIANS o|--o{ WORK_ORDERS : assigned_to
    TECHNICIANS ||--o{ TECHNICIAN_SKILLS : possesses
    WORK_ORDERS ||--|{ WORK_ORDER_REQUIRED_SKILLS : requires
    TECHNICIANS o|--o| APP_USERS : login_identity

    CUSTOMERS {
        uuid id PK
        varchar first_name
        varchar last_name
        varchar email UK
        varchar phone
        boolean active
        timestamptz created_at
        timestamptz updated_at
        bigint version
    }

    TECHNICIANS {
        uuid id PK
        varchar first_name
        varchar last_name
        varchar email UK
        varchar phone
        boolean active
        bigint skills_revision
        timestamptz created_at
        timestamptz updated_at
        bigint version
    }

    TECHNICIAN_SKILLS {
        uuid technician_id PK,FK
        varchar skill PK
    }

    WORK_ORDERS {
        uuid id PK
        uuid customer_id FK
        uuid technician_id FK
        varchar title
        text description
        varchar service_address
        timestamptz scheduled_start
        timestamptz scheduled_end
        varchar status
        timestamptz completed_at
        bigint required_skills_revision
        timestamptz created_at
        timestamptz updated_at
        bigint version
    }

    WORK_ORDER_REQUIRED_SKILLS {
        uuid work_order_id PK,FK
        varchar skill PK
    }

    APP_USERS {
        uuid id PK
        varchar email UK
        varchar password_hash
        varchar role
        uuid technician_id FK,UK
        boolean active
        timestamptz created_at
        timestamptz updated_at
        bigint version
    }
```

## Database-enforced invariants

- All optimistic-lock and collection-revision values are nonnegative.
- Skill values are restricted to `APPLIANCE_REPAIR`, `CARPENTRY`, `ELECTRICAL`, `HVAC`, and `PLUMBING`.
- Work-order status is restricted to `NEW`, `SCHEDULED`, `IN_PROGRESS`, `COMPLETED`, and `CANCELLED`.
- Schedules are either fully absent or form an increasing half-open interval; a schedule requires a technician.
- `NEW` work is unscheduled. `SCHEDULED`, `IN_PROGRESS`, and `COMPLETED` work has an assignment and complete schedule. Only completed work has `completed_at`.
- `work_orders_technician_schedule_excl` prevents intersecting non-cancelled schedules for the same technician with a GiST exclusion constraint over `[scheduled_start, scheduled_end)`.
- App-user email is trimmed lowercase and unique; password hashes must be BCrypt; role is restricted to `ADMIN`, `DISPATCHER`, or `TECHNICIAN`.
- Technician-role users require a unique technician link. Admin and dispatcher users must not have one.
- Skill join rows cascade on aggregate deletion. Customer, technician, and app-user relationships otherwise use foreign keys without cascade deletion.
