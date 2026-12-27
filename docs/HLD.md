# High-Level Design (HLD)

The parts, how they work together, and where they run. The reasons are in [ARCHITECTURE](ARCHITECTURE.md), class and field details in the [LLD](LLD.md), the endpoints in the [API contract](API.md).

## Components

| Part | What it does |
|---|---|
| List page `/` | Filters, search, pages of tickets, CSV link |
| Create page `/tickets/new` | Form for a new ticket |
| Detail page `/tickets/:id` | One ticket, comments, status history, update form |
| `api/tickets.js` | The only file that calls the API. Turns failures into one error type |
| Service worker `sw.js` | Keeps the app shell for offline use |
| `TicketController`, `GlobalExceptionHandler` | HTTP in and out, one error shape |
| `TicketService`, `CsvExporter` | Rules, transactions, CSV text |
| Repositories, `TicketSpecifications` | Database access and filters |
| `DataSeeder` | Adds fictional tickets, only when it is enabled and the table is empty |

## Main flows

### Filter the list

```mermaid
sequenceDiagram
    actor A as Agent
    participant P as List page
    participant V as Vite proxy
    participant B as Backend
    participant D as Database
    A->>P: Choose status and priority, type a search
    P->>P: Write filters to the URL
    P->>V: GET /api/tickets with all filters
    V->>B: Same request on port 8085
    B->>D: Count and one page, conditions joined with AND
    D-->>B: Rows and total
    B-->>P: 200 with the page of tickets
    P-->>A: List, or "no tickets match"
```

If the filters change before the answer arrives, the page cancels the old request. The CSV link sends the same filters to `/api/tickets/export`, without paging.

### Change a status

```mermaid
sequenceDiagram
    actor A as Agent
    participant P as Detail page
    participant B as Backend
    participant D as Database
    A->>P: Pick a new status and save
    P->>B: PATCH /api/tickets/1 with changed fields only
    B->>D: Read the ticket
    alt Status is really different
        B->>D: Add status_changes row and update ticket (one transaction)
    else Same status
        B->>B: No history row
    end
    B-->>P: 200 with the full ticket
    P-->>A: Show the saved ticket
```

The screen changes only after the server has answered. If saving fails, the agent's choice stays in the form next to the error.

### Open the app offline

```mermaid
sequenceDiagram
    participant W as Browser
    participant S as Service worker
    participant N as Network
    W->>S: Open a page
    S->>N: Try the network first
    N--xS: No connection
    S-->>W: Saved app shell
    W->>N: GET /api/tickets (service worker does not touch it)
    N--xW: Fails
    W->>W: Show the offline banner and an error with Retry
```

## Data model

```mermaid
erDiagram
    tickets ||--o{ comments : has
    tickets ||--o{ status_changes : has
    tickets {
        bigint id PK
        varchar title
        varchar description
        varchar status
        varchar priority
        varchar assignee "null means unassigned"
        timestamptz created_at
        timestamptz updated_at
    }
    comments {
        bigint id PK
        bigint ticket_id FK
        varchar author
        varchar body
        timestamptz created_at
    }
    status_changes {
        bigint id PK
        bigint ticket_id FK
        varchar old_status
        varchar new_status
        varchar actor
        timestamptz changed_at
    }
```

## Error handling

- Every API error has the same JSON shape, built in one place (`GlobalExceptionHandler`). The shape and the status codes are in [API.md](API.md#errors).
- The frontend shows field errors next to the field, and other errors as a message. Failed page loads have a Retry button.
- If the proxy answers with a 5xx that is not JSON, the API itself is down. The user sees "cannot be reached" instead of a technical error.
- Unexpected errors are logged with details on the server; the client gets a generic message.

## Where it runs

There is no hosted deployment. There are two ways to run it locally:

```mermaid
flowchart TB
    subgraph one["Default: nothing to install except Java and Node"]
        v1["Vite, port 5180"] --> a1["API, port 8085"] --> h[("H2 file in backend/data")]
    end
    subgraph two["PostgreSQL with Docker Compose"]
        v2["Vite, port 5180"] --> a2["api container, port 8085"] --> p[("db container, PostgreSQL 17")]
        p --- vol["volume db-data"]
    end
```

With Compose, the `api` container waits until the database is healthy. PostgreSQL runs `schema.sql` only on the first start, when its volume is empty.

CI ([ci.yml](../.github/workflows/ci.yml)) has three jobs: backend tests, frontend tests and build, and a check of the running API on PostgreSQL that includes a restart.
