# ADR 002: Organizations and Explicit Memberships

- Status: Accepted
- Date: 2026-10-18

## Context

CloudDesk needs a tenant boundary before it can add teams, projects, tasks, or
organization permissions. A user may belong to multiple organizations, and an
organization may contain multiple users.

JPA can map this as a direct `@ManyToMany`, but CloudDesk also needs information
about the relationship itself. A membership has a role now and will later gain
invitation and lifecycle data.

## Decision

CloudDesk models `OrganizationMembership` as an explicit entity between `User`
and `Organization`. Each membership stores:

- the organization;
- the user;
- one role: `OWNER`, `ADMIN`, or `MEMBER`;
- when the membership began.

The database enforces one membership per user and organization. Roles are stored
as strings so database values remain understandable and enum reordering cannot
change their meaning.

Organization names are not globally unique. Independent companies may use the
same name; a unique URL slug can be introduced later when the product needs one.

Creating an organization and its initial `OWNER` membership happens in one
transaction. Either both rows commit or neither does. Organization listing
starts from the authenticated user's memberships, so it cannot return an
organization the user does not belong to.

An owner cannot delete their account while they own an organization. Ownership
transfer and organization deletion will be added before that restriction can be
resolved through the API.

## Request Flow

```text
POST /api/organizations
-> Spring Security loads the session
-> OrganizationController reads the principal ID
-> OrganizationService starts a transaction
-> UserService loads the owner
-> OrganizationRepository inserts the organization
-> OrganizationMembershipRepository inserts the OWNER membership
-> transaction commits
-> 201 Created
```

```text
GET /api/organizations
-> principal ID
-> membership query filtered by user ID
-> joined organizations ordered by name
-> JSON response
```

## Consequences

- Membership roles have a clear place to live.
- Future invitation state does not require replacing a hidden join table.
- Queries must always start from the authenticated user's membership when
  returning tenant-scoped data.
- Organization creation performs two inserts and therefore requires a
  transaction.
- Invitations, member management, organization updates, ownership transfer, and
  organization deletion are intentionally outside this milestone.
