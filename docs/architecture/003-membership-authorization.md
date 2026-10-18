# ADR 003: Organization membership authorization

## Status

Accepted

## Context

CloudDesk must authorize actions inside one organization. A user may be an owner
in one organization, an ordinary member in another, and an outsider to a third.
These roles therefore cannot be modeled as global Spring Security authorities.

The first member-management use case needs to let an owner add an existing,
registered user and let members view their organization's directory. Invitations,
removal, role changes, and ownership transfer remain separate workflows.

## Decision

Organization authorization is performed in `OrganizationService` using the
authenticated user's ID and the requested organization ID. The service loads the
matching `OrganizationMembership` before reading or changing organization data.

- An `OWNER` may add an existing user as `ADMIN` or `MEMBER`.
- Any member of an organization may view that organization's member directory.
- A user without a membership receives `403 Forbidden`, even when the organization
  ID does not exist. This avoids revealing tenant existence to outsiders.
- The add-member endpoint cannot assign `OWNER`. Ownership transfer will require
  a dedicated operation that guarantees an organization keeps a valid owner.
- The database unique constraint remains the final defense against duplicate
  memberships; the service also performs an early check to provide a clear error.

The controller handles HTTP mapping and response status codes. It passes the
principal ID to the service and does not contain authorization rules.

## Consequences

Authorization follows the resource and stays correct when one user has different
roles in different organizations. Each protected operation must deliberately
load and check a membership, which adds a database query but makes the tenant
boundary explicit and testable.

Adding by email is suitable only for already registered users. A later invitation
workflow will need expiring tokens and pending invitations rather than creating a
membership immediately.
