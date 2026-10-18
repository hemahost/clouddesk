# ADR 005: Atomic organization ownership transfer

## Status

Accepted

## Context

CloudDesk prevents owners from deleting their accounts and protects owner
memberships from ordinary role changes or removal. An explicit transfer workflow
is required to hand responsibility to another member without leaving the
organization ownerless.

## Decision

`POST /api/organizations/{organizationId}/ownership-transfer` accepts the user ID
of an existing member. Only the current owner may call it. In one transaction,
the selected member becomes `OWNER` and the previous owner becomes `ADMIN`.

The service obtains a pessimistic write lock on the caller's membership before
checking its role. Concurrent transfer attempts therefore serialize: after the
first transaction commits, the old owner no longer passes the owner check in a
later transaction.

The successor must be a different user who already belongs to the same
organization. The general role and removal endpoints remain unable to modify an
owner.

## Consequences

The organization retains an owner throughout a successful commit, and any
failure rolls both role changes back. The former owner can subsequently leave or
delete their account. Ownership transfer requires two locked membership reads,
which is appropriate for this infrequent consistency-sensitive operation.
