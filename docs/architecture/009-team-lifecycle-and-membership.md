# ADR 009: Team lifecycle and membership

## Status

Accepted

## Context

Teams need lifecycle operations and their own member directory without creating
an identity or authorization model separate from organization membership.

## Decision

Organization `OWNER` and `ADMIN` memberships may rename and delete teams and add
or remove team members. Every organization member may view a team's directory.
Authorization is checked before the team lookup so outsiders cannot discover
team IDs through different error responses.

`TeamMembership` references `OrganizationMembership`, not `User`. This guarantees
that every team member first has an organization membership and lets the database
delete team memberships automatically when either the team or organization
membership is removed. Team membership carries no additional role in this phase;
organization roles remain the source of management authority.

Team names remain case-insensitively unique within an organization. The service
performs a friendly duplicate check, and the existing database constraint handles
concurrent create or rename requests.

## Consequences

Removing a user from an organization immediately removes all of that user's team
memberships through `ON DELETE CASCADE`. Team membership does not grant access to
the organization and cannot outlive organization membership. Project assignment
can now refer to a team without redefining who manages that team.
