# ADR 012: Task lifecycle, assignment, and concurrency

## Status

Accepted

## Context

Task creation and listing do not cover normal project work. Tasks need detail and
status changes, optional ownership, due dates, filtering, and protection against
two users unknowingly overwriting each other's changes.

## Decision

Every task lookup includes organization, project, and task IDs. Organization
members may read tasks. `OWNER` and `ADMIN` memberships may create, update, change
status, and delete tasks while the project is active. Archived projects are
read-only.

An assignee is optional and must have an organization membership at mutation
time. The database references the user and clears the assignment when that user
is deleted. Due dates are optional calendar dates and may be in the past so the
application can represent overdue work.

Tasks use JPA's `@Version` optimistic locking. Mutation requests include the
version last read by the client. A version mismatch returns `409 Conflict`, and a
successful update increments the version. This prevents silent lost updates
without holding long-lived database locks.

Project task lists accept optional status, priority, and assignee filters. Filters
remain project-scoped and results retain newest-first ordering.

## Consequences

Clients must retain and return task versions when changing or deleting tasks.
They should reload after a conflict. Assignment is organization-wide for now;
restricting assignment to a project's team can be introduced later if product
requirements justify that narrower rule.
