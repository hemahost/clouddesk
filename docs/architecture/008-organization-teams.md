# ADR 008: Organization-scoped teams

## Status

Accepted

## Context

CloudDesk needs teams as the first collaboration resource inside an organization.
Teams must not leak across organization boundaries, and names that differ only by
letter case should not create confusing duplicates.

## Decision

Each `Team` belongs to exactly one `Organization`. The first milestone exposes:

- `POST /api/organizations/{organizationId}/teams` for `OWNER` and `ADMIN`
  memberships.
- `GET /api/organizations/{organizationId}/teams` for every organization member.

The controller takes the authenticated user ID from Spring Security. The service
uses `OrganizationAccessService` to authorize that user against the organization
ID in the path before accessing team data.

The table stores the display name and a lowercase `name_key`. A unique constraint
on `(organization_id, name_key)` makes team names case-insensitively unique within
one organization while allowing different organizations to use the same name.
The service checks for a duplicate to provide a clear response, while the database
constraint protects concurrent requests. Organization deletion cascades to teams.

## Consequences

Team data has an explicit tenant boundary from its first migration. `ADMIN` now
has a narrowly defined management permission without receiving owner-only powers.
Team membership, update, deletion, and projects remain separate milestones so
their authorization rules can be introduced intentionally.
