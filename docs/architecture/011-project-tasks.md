# ADR 011: Project task foundation

## Status

Accepted

## Context

Projects need actionable work items. The first task milestone should establish
tenant scoping and lifecycle defaults without mixing in assignment, filtering,
comments, or activity history prematurely.

## Decision

Every task belongs to exactly one project. The project's organization remains the
tenant boundary, so services authorize the caller against the organization and
then resolve the project using both organization and project IDs.

Organization `OWNER` and `ADMIN` memberships may create tasks. Every organization
member may list tasks in a project. New tasks always begin as `TODO`; priority is
`MEDIUM` when omitted and may be explicitly `LOW`, `MEDIUM`, or `HIGH`. Archived
projects remain readable but reject new tasks.

The database foreign key uses `ON DELETE CASCADE`, because a task has no useful
identity outside its project. Database checks mirror the Java status and priority
enums. Tasks are listed newest first with the ID as a deterministic tie-breaker.

## Consequences

The initial API supports creation and listing only. Task lifecycle updates,
assignees, due dates, pagination, comments, and activity history remain separate
Phase 5 milestones. Their authorization rules can build on this tenant-safe
foundation without changing task ownership.
