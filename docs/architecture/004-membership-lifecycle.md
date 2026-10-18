# ADR 004: Membership role and removal rules

## Status

Accepted

## Context

Organization owners need to administer existing memberships after adding users.
Changing roles and removing members affect authorization immediately and must not
allow an organization to lose its owner accidentally.

## Decision

CloudDesk exposes two owner-only operations:

- `PATCH /api/organizations/{organizationId}/members/{userId}` changes a
  non-owner membership to `ADMIN` or `MEMBER`.
- `DELETE /api/organizations/{organizationId}/members/{userId}` removes a
  non-owner membership.

The service verifies the caller's `OWNER` membership before looking up the target.
This keeps tenant information hidden from callers who do not belong to the
organization. A missing target membership returns `404 Not Found` only to a
verified owner.

Neither operation may modify or remove an `OWNER`, and the role endpoint cannot
assign `OWNER`. Ownership transfer remains a dedicated future transaction that
must promote the successor and demote the current owner atomically.

Role changes use JPA dirty checking. The service loads a managed membership,
calls its `updateRole` behavior, and Hibernate issues the update when the
transaction commits. Removal deletes the membership in the same transactional
authorization boundary.

## Consequences

Membership changes take effect on the next request because permissions are read
from the database rather than stored in the login session. The current owner is
protected, while a future ownership-transfer operation can define its own stronger
invariants without weakening these general administration endpoints.
