# Low-Level Design (LLD)

Code-level details: classes, columns, rules, and one request step by step. For the overview see the [HLD](HLD.md).

## Backend classes

Package `com.ayan.ticketboard`.

| Class | Responsibility |
|---|---|
| `controller.TicketController` | The six endpoints. Reads parameters, starts validation, sets status codes and headers |
| `controller.GlobalExceptionHandler` | Turns each exception into an `ApiError` |
| `service.TicketService` | Defaults, trimming, PATCH rules, history rows, transactions |
| `service.CsvExporter` | CSV text: quoting and formula protection |
| `repository.TicketRepository` | `JpaRepository` plus `JpaSpecificationExecutor`, which can run a Specification |
| `repository.TicketSpecifications` | Builds the WHERE part from the filters that are set |
| `repository.CommentRepository`, `StatusChangeRepository` | Save comments; save and read history rows |
| `model.*` | Entities `Ticket`, `Comment`, `StatusChange`; enums `TicketStatus`, `Priority` |
| `dto.*` | Records for request and response JSON; `TextRules` holds a rule shared by all text fields |
| `config.WebConfig` | Reads a blank `status` or `priority` parameter as "no filter" |
| `config.DataSeeder` | Sample data at startup. Turned off with `SEED_ENABLED=false` |

## Database columns

Defined in [schema.sql](../database/schema.sql). Everything is `NOT NULL` except `tickets.assignee`. Every `id` is `bigint`, made by the database. Every time column is `timestamp with time zone`.

| Table | Text columns | Time columns |
|---|---|---|
| `tickets` | `title` 120, `description` 4000, `status` 20, `priority` 20, `assignee` 80 | `created_at`, `updated_at` |
| `comments` | `author` 80, `body` 2000 | `created_at` |
| `status_changes` | `old_status` 20, `new_status` 20, `actor` 80 | `changed_at` |

- `comments` and `status_changes` have a `ticket_id` foreign key with `ON DELETE CASCADE`. The API has no delete; this only keeps the data clean if a ticket is removed by hand in SQL.
- CHECK constraints allow only the known status and priority values.
- Indexes: newest-first order, status and priority with that order, and `ticket_id` in the two child tables.
- Enums are saved as text, not as numbers, so changing the order of the Java enum cannot change old data.

These points describe `schema.sql`, so PostgreSQL. On H2, Hibernate creates the tables from the entities: same columns, but without our extra indexes and the cascade.

## Validation

The field rules are in the [API contract](API.md). They are checked in three places:

1. **Browser:** quick feedback before sending.
2. **API:** the real check. `@NotBlank` and `@Size` on request records, `@Min` and `@Max` on `page` and `size`. Length is checked before trimming.
3. **Database:** column length, NOT NULL and CHECK as the last safety net.

The character with code zero is refused, because PostgreSQL cannot store it. After validation, `TicketService` trims the text. A blank assignee is saved as `NULL`.

## One request, step by step

`GET /api/tickets?status=OPEN&priority=HIGH&search=reset`

1. The user picks a filter. `TicketListPage` writes it to the URL. Typed text waits 300 ms first, so not every letter is a request.
2. `useEffect` sees the new values and calls `listTickets()` with an `AbortController` signal. The page number in the URL starts at 1, in the API at 0.
3. Vite passes `/api` on to port 8085.
4. `TicketController.listTickets` receives the values. Spring has already turned `OPEN` and `HIGH` into enums. An unknown value stops here with 400.
5. `TicketService.listTickets` trims the search and asks for sorting by `createdAt`, then `id`, both descending. The `id` keeps the order stable when two times are equal.
6. `TicketSpecifications.matching` builds three conditions and joins them with AND. The search part is itself "title OR description". `%`, `_` and `\` in the search are escaped, so they are plain characters.
7. The database returns one page, and the total when it is needed. In short:

   ```sql
   SELECT ... FROM tickets
   WHERE status = ? AND priority = ?
     AND (lower(title) LIKE ? ESCAPE '\' OR lower(description) LIKE ? ESCAPE '\')
   ORDER BY created_at DESC, id DESC
   LIMIT 10
   ```

8. Each `Ticket` becomes a `TicketSummary` (no description), and the page becomes a `PageResponse`.
9. React shows the list. If a newer request has started, the old answer is ignored.

## PATCH rules

In `TicketService.updateTicket`, inside one transaction:

| Sent | Result |
|---|---|
| field missing or `null` | stays unchanged |
| `status`, `priority` and `assignee` all missing | 400, even when `actor` is sent |
| `status` different from now | ticket updated and one `status_changes` row added |
| `status` same as now | nothing written |
| `assignee: ""` or only spaces | assignee removed |
| `actor` missing or blank | `Support agent` is used |

`updatedAt` moves only when something really changed. There is no `save()` call for the update: JPA sees the changed entity and writes it when the transaction ends (dirty checking). If one step fails, neither the ticket nor the history row is saved.

The update form sends only the fields that the user changed.

## Service worker

File: `frontend/public/sw.js`. It is registered only in the production build (`npm run build`, then `npm run preview`), because in development a cached file would hide new code.

| Event or request | What happens |
|---|---|
| install | Loads `/`, finds the `src` and `href` files named in it, saves them, saves the page last |
| activate | Deletes caches with an older name and takes control of open tabs |
| request that is not GET, or to another site | Not touched |
| `/api` | Not touched, never cached |
| opening a page | Network first. A good answer refreshes the saved shell. With no network: the saved page |
| `/assets/...` | Cache first. The file name has a hash, so its content never changes |
| other files, such as icons | Network first, then cache |

Saving a new shell also removes the `/assets` files of the old build. All routes use the same saved page, because React Router picks the screen in the browser.

- `InstallButton` keeps the browser's `beforeinstallprompt` event and uses it when clicked. Safari on iOS has no such event, so the button shows the steps instead.
- `OfflineBanner` listens to the browser's `online` and `offline` events, and to a `server-status` event from `api/tickets.js` that says whether the server answered.

## Test map

This says what each test file covers, not the result of a run. Results are in the CI log.

| Behaviour | Test file |
|---|---|
| Status codes, field limits, error shape | `TicketControllerTest` (MockMvc, service mocked) |
| Defaults, trimming, PATCH and history rules | `TicketServiceTest` (repositories mocked) |
| CSV quoting and formula protection | `CsvExporterTest` |
| Combined filters, search, order, paging, export | `TicketListIntegrationTest` (H2 in memory) |
| Create, update and comment through all layers | `TicketLifecycleIntegrationTest` (H2 in memory) |
| A query string that cannot be decoded gives 400 | `BrokenQueryStringIntegrationTest` |
| Data is still there after a restart | `DataSurvivesRestartTest` (H2 file in a temporary folder) |
| Seeder fills only an empty table | `DataSeederTest` |
| Tests stay in memory even with the `postgres` profile | `PostgresProfileIsSafeInTestsTest` |
| List page: states, filters, URL, paging, slow answers | `ticketList.test.jsx` |
| Create form: checks, server errors, no double send | `createTicket.test.jsx` |
| Detail page: update, comments, not found | `ticketDetail.test.jsx` |
| API client: friendly errors, export link | `api.test.js` |
| Offline banner and install button | `pwa.test.jsx` |
| Service worker: offline start, new build, old caches | `serviceWorker.test.js` |
| Real PostgreSQL with `schema.sql` | `postgres-smoke` job in CI |

Not covered by automated tests: a real browser from end to end, screen reader behaviour, and two users editing at once.
