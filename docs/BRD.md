# Business Requirements (BRD)

Why the tool is needed and what the business expects from it. The features themselves are in the [PRD](PRD.md).
This is a take-home assignment about a fictional internal tool, so the needs below are assumptions, not interview results.

## Business need

A support team gets requests all day. When they sit in chats and personal notes, nobody can see what is urgent, who is working on what, or what was already tried. One shared board fixes this.

## Objectives

- **O1:** every request is recorded in one place.
- **O2:** the team can find the urgent, unowned or old requests quickly.
- **O3:** each request shows who owns it, what was discussed and how its status changed.
- **O4:** the data can be taken out of the tool for reporting.

## Scope

In scope: one team, one board, tickets typed in by staff. Not in scope: a customer portal, email intake, more than one team, and the items listed under "Out of scope" in the [PRD](PRD.md#out-of-scope).

## Requirements

Feature numbers (F1 to F8) are from the [PRD](PRD.md#features).

| No. | Requirement | Objective | Feature |
|---|---|---|---|
| BR1 | Staff can record a request with a title, description and priority | O1 | F1 |
| BR2 | Staff can narrow the list by status, priority and text, all at the same time | O2 | F2 |
| BR3 | Staff can open one ticket and see everything known about it | O3 | F3 |
| BR4 | Staff can change status and priority, and give a ticket to someone | O2, O3 | F4 |
| BR5 | Staff can leave comments for each other | O3 | F5 |
| BR6 | Every status change is kept with who made it and when | O3 | F6 |
| BR7 | The filtered list can be downloaded and opened in a spreadsheet | O4 | F7 |
| BR8 | Tickets are still there after the system restarts | O1 | all |
| BR9 | The tool can be opened like an app and tells the user when there is no connection | O2 | F8 |

## Assumptions

- Only trusted staff can reach the tool, on a local computer or a private network. It has no login.
- Names (author, actor, assignee) are typed by hand and are not checked against a staff list.
- The four statuses and four priorities are enough. Any status can change to any other.
- Sample data is fictional. No real customer data is used.

## Risks

| Risk | Effect | What is done about it |
|---|---|---|
| No login | Anyone who can reach the tool can read and change tickets, or use another person's name | Do not put it on a public address. Login and roles come first before real use |
| Two people edit one ticket at the same time | The later change to the same field wins and nobody is warned | Accepted for this version. A version number on the ticket would detect it |
| A CSV cell is run as a formula by a spreadsheet | A harmful ticket text could act on the reader's computer | Risky cells get a leading `'` (see [API](API.md#get-apiticketsexport)) |
| The database file or volume is lost | All tickets are lost | No backup is included. A real installation needs one |
