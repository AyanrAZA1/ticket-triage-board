# API contract

Base URL: `http://localhost:8085`. All bodies are JSON, except the CSV export. Times are ISO-8601 in UTC.

**Status:** `OPEN`, `IN_PROGRESS`, `RESOLVED`, `CLOSED`
**Priority:** `LOW`, `MEDIUM`, `HIGH`, `URGENT`

| Method | Path | Purpose | Success |
|---|---|---|---|
| GET | `/api/tickets` | List tickets, with optional filters, search and paging | 200 |
| POST | `/api/tickets` | Create a ticket | 201 + `Location` |
| GET | `/api/tickets/{id}` | One ticket with comments and status history | 200 |
| PATCH | `/api/tickets/{id}` | Change status, priority and/or assignee | 200 |
| POST | `/api/tickets/{id}/comments` | Add a comment | 201 |
| GET | `/api/tickets/export` | Filtered tickets as a CSV file | 200 |

## GET /api/tickets

Query parameters, all optional. **Every filter given is applied together (AND).** A blank value means "no filter".

| Name | Rule | Default |
|---|---|---|
| `status` | one status value | all |
| `priority` | one priority value | all |
| `search` | text found in title or description, any letter case; `%` and `_` are plain characters | none |
| `page` | 0 or more | 0 |
| `size` | 1 to 100 | 10 |

Order: newest first (`createdAt` descending, then `id` descending).

```json
{
  "content": [
    {
      "id": 1,
      "title": "Cannot reset password",
      "status": "OPEN",
      "priority": "HIGH",
      "assignee": "Meera",
      "createdAt": "2026-12-28T09:00:00Z",
      "updatedAt": "2026-12-28T09:00:00Z"
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1
}
```

No match is not an error: 200 with `"content": []`, `"totalElements": 0`, `"totalPages": 0`.

## POST /api/tickets

| Field | Rule |
|---|---|
| `title` | required, not blank, at most 120 characters |
| `description` | required, not blank, at most 4000 characters |
| `priority` | optional, default `MEDIUM` |
| `assignee` | optional, at most 80 characters; blank means unassigned |

A new ticket always starts as `OPEN`. Text is trimmed after its length is checked. The character with code zero is refused in every text field, because PostgreSQL cannot store it. The response is the ticket detail below.

## GET /api/tickets/{id} (ticket detail)

```json
{
  "id": 1,
  "title": "Cannot reset password",
  "description": "The reset email never arrives.",
  "status": "IN_PROGRESS",
  "priority": "HIGH",
  "assignee": "Meera",
  "createdAt": "2026-12-28T09:00:00Z",
  "updatedAt": "2026-12-28T10:00:00Z",
  "comments": [
    { "id": 1, "author": "Meera", "body": "Checking the mail logs.", "createdAt": "2026-12-28T09:30:00Z" }
  ],
  "statusHistory": [
    { "id": 1, "oldStatus": "OPEN", "newStatus": "IN_PROGRESS", "actor": "Meera", "changedAt": "2026-12-28T10:00:00Z" }
  ]
}
```

Comments and history are oldest first. `assignee` is `null` when nobody is assigned.

## PATCH /api/tickets/{id}

| Field | Rule |
|---|---|
| `status` | optional |
| `priority` | optional |
| `assignee` | optional, at most 80 characters; `""` removes the assignee |
| `actor` | optional, at most 80 characters: who made the change, default `Support agent` |

A field that is missing or `null` stays unchanged. At least one of `status`, `priority`, `assignee` is needed, otherwise 400.
A status history row is written only when the status really changes. The response is the ticket detail.

## POST /api/tickets/{id}/comments

| Field | Rule |
|---|---|
| `author` | required, not blank, at most 80 characters |
| `body` | required, not blank, at most 2000 characters |

The response is the new comment. Adding a comment also updates the ticket's `updatedAt`.

## GET /api/tickets/export

Takes the same `status`, `priority` and `search` as the list, without paging. Returns `text/csv` (UTF-8, with a byte order mark so that Excel shows accents correctly) as the attachment `tickets.csv`.
Columns: `ID,Title,Description,Status,Priority,Assignee,Created At,Updated At`. With no match, only the header row is returned.
A cell that starts with `=`, `+`, `-`, `@`, tab or carriage return gets a leading `'`, so a spreadsheet does not run it as a formula.

## Errors

Every error that reaches the application has the same shape:

```json
{
  "timestamp": "2026-12-28T10:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/tickets",
  "fieldErrors": [
    { "field": "title", "message": "Title is required" }
  ]
}
```

`fieldErrors` is always present and is `[]` when the problem is not about one field.

| Status | When |
|---|---|
| 400 | failed validation, unknown status or priority (the message lists the allowed values), malformed JSON, a non-number id, `page` or `size` out of range |
| 404 | the ticket or the URL does not exist |
| 405 / 406 / 415 | wrong HTTP method / asked for a format we do not have / body is not JSON |
| 500 | unexpected problem; the message is generic and details go only to the server log |

One exception: a URL that is not valid HTTP, such as an unencoded `[`, is refused by the web server (Tomcat) with a plain HTML 400 before our code runs.
