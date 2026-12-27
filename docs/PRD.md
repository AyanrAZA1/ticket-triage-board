# Product Requirements (PRD)

What the Support Ticket Triage Board does and how to tell that each feature works. The reasons behind it are in the [BRD](BRD.md), exact field rules in the [API contract](API.md).

## Problem

Support requests are spread over chats and notes. An agent cannot quickly answer: what is urgent, what is still open, who has it, and what happened so far?

## Users

- **Support agent:** records tickets, works on them, comments.
- **Team lead:** looks for urgent or unassigned tickets, assigns them, exports the list.

Both use the same screens. There are no roles in this version.

## Goals

1. Find the right tickets fast by combining filters.
2. See the full story of a ticket on one page.
3. Keep every change after a restart.

## Features

**F1. Create a ticket**
- Title and description are required; priority is `MEDIUM` unless chosen; assignee is optional.
- A wrong field shows a message for that field and nothing is saved.
- A new ticket starts as `OPEN`.

**F2. List, filter and search**
- Tickets are shown newest first, in pages.
- Status, priority and search text work together: a ticket must match all of them.
- Search looks in title and description and ignores letter case.
- Filters are in the page address, so reload, the back button and a shared link keep them.
- Loading, "no tickets found" and error are three different messages.

**F3. Ticket detail**
- One page shows all fields, the comments and the status history.
- An id that does not exist shows a "not found" message, not a broken page.

**F4. Triage a ticket**
- Status, priority and assignee can each be changed without touching the others.
- The assignee can be removed.

**F5. Comments**
- Author and text are required. Comments are shown oldest first.

**F6. Status history**
- Each real status change adds one row: old status, new status, who, when.
- Saving the same status again adds no row.

**F7. CSV export**
- The file has every ticket that matches the current filters, not only the current page.

**F8. Installable app (PWA)**
- A browser that supports it can install the board as an app.
- Without a connection the app frame still opens and a banner says the user is offline. Tickets are not available offline.

## Out of scope

Left out on purpose, to keep the first version small and explainable:

- login and roles
- a warning when two agents edit the same ticket (the last write wins)
- showing a change on screen before the server confirms it (optimistic updates)
- attachments and notifications
- deleting tickets, and editing the title or description after creation
- a hosted deployment
