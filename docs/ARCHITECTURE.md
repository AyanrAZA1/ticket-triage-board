# Architecture

The big picture and the main decisions. Flows and diagrams of each part are in the [HLD](HLD.md), code details in the [LLD](LLD.md).

## Big picture

```mermaid
flowchart LR
    user["Agent's browser"]
    subgraph web["Frontend: React 19 + Vite, port 5180"]
        ui["Pages and components"]
        sw["Service worker (app shell only)"]
    end
    subgraph api["Backend: Spring Boot, port 8085"]
        c["Controller"] --> s["Service"] --> r["Repository"]
    end
    db[("H2 file or PostgreSQL")]
    user --> ui
    user -.-> sw
    ui -->|"/api, passed on by the Vite proxy"| c
    r --> db
```

## Backend layers

Each layer talks only to the one below it.

| Layer | Job | Does not do |
|---|---|---|
| Controller | HTTP: paths, parameters, status codes, starts validation | business rules |
| Service | Rules and transactions, turns entities into DTOs | HTTP |
| Repository | Queries | rules |
| Database | Stores data | |

## Decisions

### H2 file by default, PostgreSQL by profile
- **Why:** a reviewer can start the API with no database to install, and data still survives a restart. PostgreSQL is the choice for real shared use.
- **Trade-off:** two databases can behave differently, and the backend tests alone would not show it. A CI job therefore runs the API against a real PostgreSQL.

### Tables: `ddl-auto: update` on H2, `validate` on PostgreSQL
- **Why:** on H2, Hibernate creates the tables, so setup is zero steps. On PostgreSQL the tables come from [schema.sql](../database/schema.sql), and Hibernate only checks at startup that they match. An app should not silently change a real database.
- **Trade-off:** a new column must be added in the entity and in `schema.sql`. For repeated changes to a live database, a migration tool such as Flyway would be the next step.

### JPA Specifications for the filters
- **Why:** status, priority and search are all optional, which gives 8 combinations. Each filter is one small condition, and only the ones in use are joined with AND. The list and the CSV export share the same conditions.
- **Trade-off:** harder to read at first than a method name like `findByStatus`.
- **Limit:** search uses `LIKE '%text%'`, which cannot use a normal index. That is fine for a small tool; a large one would need full-text search.

### DTO records separate from entities
- **Why:** the JSON stays the same when a table changes, a client can only send the fields we allow (never `id` or `createdAt`), and lazy relations are not serialised by accident.
- **Trade-off:** some mapping code.

### Vite proxy, no CORS settings
- **Why:** the browser sees one address (5180) for the page and the API, so CORS is not needed and there is no list of allowed origins to get wrong.
- **Trade-off:** it works only where something passes `/api` on. A real deployment needs a reverse proxy, such as Nginx, to do the same.

### Filters in the URL
- **Why:** reload, the back button and shared links keep the filters, and there is one source of truth for them.
- **Trade-off:** anyone can edit the address, so the page ignores values it does not know, and the API checks them again.

### Plain `useState` and `useEffect`
- **Why:** a few screens do not need a state or data library. `AbortController` cancels an old request, so a slow old answer cannot replace a newer one.
- **Trade-off:** no shared cache; each page loads its own data.

### Hand-written service worker
- **Why:** the rules are few: keep the app shell, never touch `/api`. A short file can be read and explained in full, and showing old tickets as if they were current would be worse than an offline message.
- **Trade-off:** no offline tickets, and cache clean-up is our own job. A library such as Workbox would help if the rules grew.

### Last write wins
- **Why:** PATCH changes only the fields that were sent, and `@DynamicUpdate` makes Hibernate write only the changed columns. So two people changing different fields do not disturb each other.
- **Trade-off:** if both change the same field, the later one wins without a warning. A `@Version` column with a 409 answer is the usual fix.

## Security notes

There is no login, so the API must not be on a public address; Docker Compose opens its ports on `127.0.0.1` only. The database password comes from an environment variable and has no default in Compose. Queries use bound parameters, not joined text. Unexpected errors return a generic message.
