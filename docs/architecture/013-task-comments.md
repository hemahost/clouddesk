# ADR 013: Task comments

## Status

Accepted

## Context

Organization members need to discuss work in the context of a task. The first
comment milestone should support collaboration and moderation without introducing
editing, mentions, reactions, notifications, or real-time delivery prematurely.

## Decision

Every comment belongs to exactly one task and records its author, body, and
creation time. Organization members may create and list comments. The comment
author or an organization `OWNER` or `ADMIN` may delete a comment. Archived
projects expose their existing discussion as read-only.

Comment lookups include organization, project, task, and comment IDs to preserve
the same tenant and nested-resource boundaries used by tasks. Lists are oldest
first, with the ID as a deterministic tie-breaker, because comments form a
conversation rather than a work queue.

Deleting a task cascades its comments. Deleting an author sets the author foreign
key to `NULL` so useful project context remains available without retaining a
reference to a deleted account.

## Consequences

Responses may contain a `null` author for historical comments. Comment editing,
mentions, reactions, activity events, and notifications remain later milestones.
If editing is added, it should record an edited timestamp and use conflict
protection rather than silently overwriting concurrent changes.
