# Support Ticket Triage Board

[![CI](https://github.com/AyanrAZA1/ticket-triage-board/actions/workflows/ci.yml/badge.svg)](https://github.com/AyanrAZA1/ticket-triage-board/actions/workflows/ci.yml)

A small full-stack tool for support agents: create, filter, update and comment on tickets.
It is a fictional internal tool. All names and tickets are invented.

| Part | Built with |
|---|---|
| Backend | Java 21, Spring Boot, Spring Data JPA, Bean Validation |
| Frontend | React, Vite, React Router, plain CSS |
| Database | H2 file by default, PostgreSQL by configuration |
| Tests | JUnit, Mockito, MockMvc, Vitest, Testing Library |
| App install | PWA: manifest, icons, hand-written service worker |

![Ticket list](docs/screenshots/01-ticket-list.png)

## Features

- Ticket list with **status and priority filters that work together**, search and pages
- Create a ticket, change its status, priority and assignee, add comments
- Status history: who changed the status, and when
- CSV export of the filtered tickets
- Clear loading, empty and error states, with a retry button
- Works on desktop and on a 375px wide phone, with keyboard and screen reader labels
- **Installable app (PWA)** on phone and desktop
- Data survives a restart; 12 sample tickets are added when the database is empty

## Run it

You need **Java 21** and **Node.js 24** (22.22.2 or newer in the 22 line also works). Maven and a database server are not needed.
Use two terminals, both starting in the project folder.

**1. Backend** on http://localhost:8085

Windows (PowerShell):

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

macOS / Linux:

```bash
cd backend
./mvnw spring-boot:run
```

**2. Frontend** on http://localhost:5180 (same commands on every system)

```bash
cd frontend
npm install
npm run dev
```

Open **http://localhost:5180**. The frontend sends `/api` calls to the backend, so there is nothing to configure.

## Run the tests

Backend, Windows (PowerShell):

```powershell
cd backend
.\mvnw.cmd test
```

Backend, macOS / Linux:

```bash
cd backend
./mvnw test
```

Frontend:

```bash
cd frontend
npm install
npm test
npm run build
```

The tests use their own in-memory or temporary database and never touch your data, even if the `postgres` profile is still set in the terminal.
[GitHub Actions](.github/workflows/ci.yml) runs both test suites, the production build, and a check of the API on a real PostgreSQL server.

## PWA: install it like an app

A PWA (Progressive Web App) is a website that can be installed. It gets its own icon and window, with no app store.
The service worker is only active in the production build, so start the frontend like this (the backend must be running too):

```bash
cd frontend
npm run build
npm run preview
```

Stop `npm run dev` first: both use port 5180. Then open **http://localhost:5180**:

| Device | Steps |
|---|---|
| Windows / Mac, Chrome or Edge | Click **Install app** in the page header, or the install icon in the address bar |
| Android, Chrome | Tap **Install app**, or menu ⋮ → **Add to Home screen** |
| iPhone / iPad, Safari | **Share** → **Add to Home Screen** |

| Install button | Without a connection |
|---|---|
| ![Install button](docs/screenshots/22-pwa-install.png) | ![Offline](docs/screenshots/24-pwa-offline.png) |

**On a phone** browsers allow this only over HTTPS or on `localhost`. This project is not hosted online, so for an
Android test connect the phone by USB, open `chrome://inspect` → **Port forwarding**, forward `5180` to `localhost:5180`,
and open `http://localhost:5180` on the phone. For an iPhone the built app must be on an HTTPS address.

**What works offline:** the app itself opens. Ticket data is **never** saved by the service worker, because an old
status shown as if it were current could mislead an agent. The app says that it is offline and loads the data again on retry.

The code is in [sw.js](frontend/public/sw.js) and [manifest.webmanifest](frontend/public/manifest.webmanifest).

## Database

**Default: H2 file.** No setup. The data is in `backend/data/` and stays after a restart.
To start again with the sample tickets, stop the backend and delete that folder.

**PostgreSQL.** The tables are in [database/schema.sql](database/schema.sql). Settings come from environment variables:

| Variable | Meaning | Default |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | set to `postgres` to use PostgreSQL | H2 |
| `DB_URL` | JDBC address | H2 file, or `jdbc:postgresql://localhost:5432/ticketboard` |
| `DB_USERNAME` | database user | `sa`, or `ticketboard` |
| `DB_PASSWORD` | database password | empty |
| `SERVER_PORT` | API port | `8085` |
| `DB_PORT` | only for Docker Compose: database port on your computer | `5432` |
| `SEED_ENABLED` | add sample tickets to an empty database | `true` |

*With Docker* (starts PostgreSQL and the API; the tables are created for you). In the project folder copy the example file:

```bash
cp .env.example .env
```

Set `DB_PASSWORD` in `.env`, then:

```bash
docker compose up --build
```

*With your own PostgreSQL*: create a user and a database, both named `ticketboard`, run `database/schema.sql` in that
database as that user, then start the backend. For the database from Docker Compose with another `DB_PORT`, also set `DB_URL`.

Windows (PowerShell):

```powershell
cd backend
$env:SPRING_PROFILES_ACTIVE = "postgres"
$env:DB_PASSWORD = "<your password>"
.\mvnw.cmd spring-boot:run
```

macOS / Linux:

```bash
cd backend
SPRING_PROFILES_ACTIVE=postgres DB_PASSWORD='<your password>' ./mvnw spring-boot:run
```

## API examples

The full contract is in [docs/API.md](docs/API.md). In Windows PowerShell write `curl.exe` instead of `curl`;
for the calls with a JSON body, Git Bash is the easiest.

```bash
# High priority tickets that are open: both filters apply
curl "http://localhost:8085/api/tickets?status=OPEN&priority=HIGH"

# Create a ticket
curl -X POST http://localhost:8085/api/tickets \
  -H "Content-Type: application/json" \
  -d '{"title":"Printer is offline","description":"The second floor printer does not answer.","priority":"HIGH"}'

# Change the status
curl -X PATCH http://localhost:8085/api/tickets/1 \
  -H "Content-Type: application/json" \
  -d '{"status":"IN_PROGRESS","actor":"Meera"}'

# Add a comment
curl -X POST http://localhost:8085/api/tickets/1/comments \
  -H "Content-Type: application/json" \
  -d '{"author":"Meera","body":"I am looking into it."}'

# Export the filtered tickets
curl -o tickets.csv "http://localhost:8085/api/tickets/export?status=OPEN"
```

Errors have one shape:

```json
{
  "timestamp": "2026-12-28T10:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/tickets",
  "fieldErrors": [{ "field": "title", "message": "Title is required" }]
}
```

## Screenshots

| | |
|---|---|
| Status and priority filters together ![Both filters](docs/screenshots/03-filter-status-and-priority.png) | No match for the filters ![No match](docs/screenshots/04-no-match.png) |
| Form validation ![Validation](docs/screenshots/08-create-validation.png) | Ticket after a status change ![Status changed](docs/screenshots/11-status-updated.png) |
| Backend stopped ![Error state](docs/screenshots/14-backend-stopped.png) | Empty database ![Empty database](docs/screenshots/17-empty-database.png) |

| Phone: list | Phone: filters | Phone: ticket |
|---|---|---|
| ![Phone list](docs/screenshots/18-mobile-list.png) | ![Phone filters](docs/screenshots/19-mobile-filtered.png) | ![Phone ticket](docs/screenshots/20-mobile-detail.png) |

All of them, in flow order: [docs/screenshots](docs/screenshots).

## Project layout

```
backend/     Spring Boot API and its tests
frontend/    React app, PWA files and tests
database/    PostgreSQL schema
docs/        API contract, design documents, screenshots
```

More detail: [PRD](docs/PRD.md) · [BRD](docs/BRD.md) · [Architecture](docs/ARCHITECTURE.md) · [HLD](docs/HLD.md) · [LLD](docs/LLD.md) · [API](docs/API.md)

## Known limitations

- **No login or roles.** Anyone who can reach the app can edit tickets, and the name in the history is typed by the user. Run it only on your own computer or a trusted network.
- **Last write wins.** If two people change the same field of a ticket, the later save is kept without a warning.
- **No optimistic updates.** The screen changes after the server confirms, which is slower but always true.
- **Not hosted online**, so installing on a phone needs the steps above.
- Search uses a simple `LIKE` query. It is fine for a small team, not for hundreds of thousands of tickets.

## AI tools

AI tools assisted in building, testing and documenting this project, which the assignment allows.
