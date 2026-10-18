# ADR 010: Organization projects and lifecycle

## Status

Accepted

## Context

CloudDesk needs projects as the container that the next phase will use for tasks.
Projects need a stable organization boundary, an optional team assignment, and an
archive state that does not destroy historical work.

## Decision

Every project belongs to exactly one organization and may be assigned to one team
from that same organization. All organization members can list and view projects;
`OWNER` and `ADMIN` memberships can create, update, archive, restore, and delete.
Services authorize the organization before resolving project or team identifiers.

Project names are case-insensitively unique within an organization. The database
stores both the display name and normalized name key. Projects begin as `ACTIVE`;
a dedicated status endpoint changes between `ACTIVE` and `ARCHIVED`, keeping the
lifecycle intention separate from detail updates.

Deleting a team sets a project's `team_id` to `NULL` instead of deleting the
project. Deleting the organization cascades to its projects. This treats the
organization as the ownership boundary and the team as an optional assignment.

## Consequences

Tasks can later reference a stable project even when teams are reorganized.
Archived projects keep their identity and data but remain distinguishable from
active work. Project names cannot be reused while an archived project still
exists; that rule can be revisited if product requirements demand reuse.
