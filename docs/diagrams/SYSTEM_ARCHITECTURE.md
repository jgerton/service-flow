# ServiceFlow System and Module Flow

This diagram describes the implemented modular-monolith request path. Feature packages expose API DTOs and application services; JPA aggregates remain behind those boundaries.

```mermaid
flowchart LR
    Client[API client / Swagger UI]
    Router[HTTPS platform / router]
    Security[Spring Security\nJWT bearer filter]

    subgraph App[ServiceFlow Spring Boot modular monolith]
        Auth[Auth\nlogin, JWT, roles]
        Customer[Customer\ncontacts and active state]
        Technician[Technician\nskills and availability]
        WorkOrder[Work order\nlifecycle and scheduling]
        Reporting[Reporting\nread projections]
        Common[Common\nproblems, paging, clock, OpenAPI]
    end

    Database[(PostgreSQL\nFlyway V1-V6)]
    Observability[Actuator health\nand structured logs]

    Client --> Router --> Security
    Security --> Auth
    Security --> Customer
    Security --> Technician
    Security --> WorkOrder
    Security --> Reporting

    Auth --> Database
    Customer --> Database
    Technician --> Database
    WorkOrder --> Database
    Reporting --> Database

    Common -. shared infrastructure .-> Auth
    Common -. shared infrastructure .-> Customer
    Common -. shared infrastructure .-> Technician
    Common -. shared infrastructure .-> WorkOrder
    Common -. shared infrastructure .-> Reporting
    App --> Observability
```

The detailed authenticated request sequence is:

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant F as JWT filter
    participant A as ActiveUserService
    participant X as Controller / authorization
    participant S as Application service
    participant P as PostgreSQL

    C->>F: HTTP request + Bearer JWT
    F->>F: Verify HS256 signature and expiry
    F->>A: Revalidate current active user and claims
    A->>P: Load app_users identity
    P-->>A: Current role / technician link
    A-->>F: ServiceFlowPrincipal
    F->>X: Authenticated request
    X->>X: Role and ownership policy
    X->>S: Validated DTO / command or query
    S->>P: Transactional persistence or projection query
    P-->>S: Domain state / projection
    S-->>X: Immutable response DTO
    X-->>C: JSON or stable RFC 9457-style problem
```

Scheduling conflicts are checked by the application for a useful conflict identifier and independently guarded by PostgreSQL's exclusion constraint to close concurrent races.
