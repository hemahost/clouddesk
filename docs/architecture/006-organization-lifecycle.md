# ADR 006: Organization rename and deletion

## Status

Accepted

## Context

An organization needs a small lifecycle before CloudDesk can build child
resources such as teams and projects. Renaming changes organization state, while
deletion removes the tenant boundary and all memberships beneath it.

## Decision

Only the current organization owner may rename or delete an organization.

- `PATCH /api/organizations/{organizationId}` replaces the organization name.
- `DELETE /api/organizations/{organizationId}` deletes the organization and
  returns `204 No Content`.

Both operations authorize through the caller's membership before accessing the
organization. Rename modifies the managed `Organization` entity and relies on
JPA dirty checking. Delete uses an explicit bulk repository operation and clears
the persistence context afterward. The database foreign key defined by Flyway
then cascades deletion to organization memberships. This avoids leaving a managed
membership pointing at an organization Hibernate has already marked for removal.

Organization names remain non-unique and are trimmed before storage. Deleting an
organization is immediate in this phase. Soft deletion can be introduced later
if audit retention or restoration becomes a product requirement.

## Consequences

Owners can complete the organization lifecycle without leaving membership rows
behind. Non-members and callers using an unknown organization ID receive the same
forbidden response, preserving the tenant boundary.
