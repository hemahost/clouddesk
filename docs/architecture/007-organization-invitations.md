# ADR 007: Expiring organization invitations

## Status

Accepted

## Context

Adding a registered user by email is useful for development but does not support
the common case where a company invites someone before they create an account.
Invitation links are credentials: anyone holding a valid link could attempt to
redeem it, so their storage and acceptance require deliberate security rules.

## Decision

Owners may create, list, and revoke pending invitations for their organization.
An invitation contains a normalized email, an `ADMIN` or `MEMBER` role, inviter,
creation time, and a seven-day expiration time.

CloudDesk generates 32 cryptographically random bytes and encodes them as a
URL-safe token. The creation response returns the raw token once. Only its
SHA-256 hash is stored in `organization_invitations`, so a database leak does not
directly reveal redeemable tokens. Email delivery is intentionally deferred; a
future mail adapter will consume the raw token at creation time.

Acceptance uses `POST /api/invitations/accept` with the token in the JSON body,
which avoids placing credentials in URLs and routine access logs. The caller must
be authenticated and their normalized account email must match the invitation.
The service locks the invitation row, checks expiration and membership conflicts,
then creates the membership and deletes the pending invitation in one transaction.

Revocation deletes the pending record. A database uniqueness constraint permits
only one pending invitation per organization and email. Deleting an organization
cascades to its invitations. Deleting the original inviter sets the audit user to
`NULL`, allowing organization-owned invitations to remain valid after that user
leaves.

## Consequences

Tokens are single-use, replay-resistant through row locking and deletion, and
expire after seven days. Users may register after being invited and then accept
with the matching account. Sending email, resending invitations, and configurable
expiration policies remain future delivery concerns rather than Phase 3 domain
requirements.
