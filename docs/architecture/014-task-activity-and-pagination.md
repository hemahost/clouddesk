# ADR 014: Task activity history and pagination

## Status

Accepted

## Context

Task collaboration needs an explainable history of important changes. Task,
comment, and activity collections also grow without a natural upper bound, so
returning every row eventually creates slow queries and oversized responses.

## Decision

CloudDesk stores immutable task activity rows for task creation, detail updates,
assignee changes, status changes, comment creation, and comment deletion. The
activity service requires an existing transaction. A business change and its
activity entry therefore commit or roll back together.

Each activity belongs to one task and optionally references the actor. Actor
deletion sets that reference to `NULL` so the history remains available. Task
deletion cascades its activities because task-scoped history has no useful API
identity without the task.

Organization members may read activity history, including history for archived
projects. There are no activity mutation endpoints. Activities are returned
newest first with ID as a deterministic tie-breaker.

Task, comment, and activity collection endpoints accept zero-based `page` and
`size` parameters. The default size is 20 and the maximum is 100. Responses use a
shared page contract containing `content`, `page`, `size`, `totalElements`,
`totalPages`, `first`, and `last`. Tasks remain newest first, comments remain
oldest first, and activities remain newest first.

## Consequences

Activity records describe changes made after Flyway V12; existing tasks are not
backfilled with synthetic history. Clients must read collection items from the
`content` property and navigate using page metadata. Notifications and real-time
delivery may later consume the same business events, but they are not part of the
transactional activity table or Phase 5.
