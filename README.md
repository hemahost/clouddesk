# CloudDesk

CloudDesk is a learning project for building a multi-user collaboration platform with Java 21, Spring Boot, and PostgreSQL. Phase 1 follows a Users request through the backend.

## Phase 1 status

Phase 1 is complete. It provides a production-shaped vertical slice for users: REST endpoints, request and response DTOs, validation, service transactions, JPA persistence, PostgreSQL schema migrations, consistent error responses, pagination, and integration tests.

Before moving beyond this vertical slice, be comfortable explaining:

- why the controller handles HTTP concerns while the service owns application rules;
- why entities are persisted internally but DTOs define the public API contract;
- how `@Transactional` creates a unit of work and how Hibernate flushes entity changes;
- why Flyway changes the schema while Hibernate only validates it;
- how HTTP status codes distinguish validation, missing resources, and conflicts;
- how an integration test follows a request through the full Spring stack.

## Phase 2 status

Phase 2 is complete. CloudDesk uses a server-side session design,
Flyway V2 adds password-hash storage, registration creates accounts with one-way
password hashes, and Spring Security provides JSON login, session persistence,
current-user lookup, logout, CSRF protection, and protection for private endpoints.
The rationale, endpoint contract, CSRF strategy, and authorization boundary are
recorded in [`docs/architecture/001-session-authentication.md`](docs/architecture/001-session-authentication.md).
Registration is now the only account-creation path. Flyway V3 preserves old Phase 1
users but disables accounts that have no password, then makes `password_hash`
mandatory. Registration, login, and CSRF-token retrieval are public. Other requests require authentication
and receive `401 Unauthorized` without it. An authenticated user may update or
delete only their own account; attempts against another account receive
`403 Forbidden`.

Phase 2 established the concepts needed for Phase 3: the difference between authentication
(establishing who the caller is) and authorization (deciding whether that caller
may act on a resource), why browser sessions require CSRF protection, how a
`SecurityContext` survives between requests, and why passwords are verified as
hashes instead of decrypted. Phase 3 now builds organization-level authorization
rules on that foundation.

## Phase 3 status

Phase 3 is complete. An authenticated user can create an
organization and list only organizations they belong to. Creation automatically
adds the creator as an `OWNER` in the same database transaction. The explicit
membership entity supports `OWNER`, `ADMIN`, and `MEMBER` roles without using a
hidden many-to-many join table.

An organization owner can now add an existing registered user as an `ADMIN` or
`MEMBER`, change a non-owner member's role, and remove a non-owner member. Every
member can view that organization's member directory. The service checks
membership for the requested organization on every operation, so a user's role
can differ across organizations and removal takes effect immediately. Outsiders
receive `403 Forbidden` without learning whether a requested organization exists.

Owners can rename or delete their organizations and atomically transfer ownership
to another member. The previous owner becomes an `ADMIN`. Owners may also create,
list, and revoke seven-day invitations for people who have not registered yet.
The matching authenticated user accepts an invitation to create their membership.

The modeling rationale and current boundaries are recorded in
[`docs/architecture/002-organization-memberships.md`](docs/architecture/002-organization-memberships.md),
and the authorization decision is recorded in
[`docs/architecture/003-membership-authorization.md`](docs/architecture/003-membership-authorization.md).
Role and removal invariants are recorded in
[`docs/architecture/004-membership-lifecycle.md`](docs/architecture/004-membership-lifecycle.md).
Atomic ownership transfer, organization lifecycle, and invitation security are
recorded in [`docs/architecture/005-ownership-transfer.md`](docs/architecture/005-ownership-transfer.md),
[`docs/architecture/006-organization-lifecycle.md`](docs/architecture/006-organization-lifecycle.md),
and [`docs/architecture/007-organization-invitations.md`](docs/architecture/007-organization-invitations.md).
Phase 4 builds teams and projects inside this established tenant boundary.

## Phase 4 status

Phase 4 is complete. Teams belong to one organization; `OWNER` and `ADMIN`
memberships can create, rename, delete, and manage their rosters, while every
organization member can list teams and view team members. Team membership depends
on organization membership, so removing an organization member automatically
removes their team memberships.

Projects belong to one organization and can optionally be assigned to a team.
Organization members can list and view projects, while `OWNER` and `ADMIN`
memberships create, update, archive, restore, and delete them. Deleting a team
keeps its projects and clears their team assignment; deleting the organization
cascades to all its teams, team memberships, and projects.

The Phase 4 decisions are recorded in
[`docs/architecture/008-organization-teams.md`](docs/architecture/008-organization-teams.md),
[`docs/architecture/009-team-lifecycle-and-membership.md`](docs/architecture/009-team-lifecycle-and-membership.md),
and [`docs/architecture/010-organization-projects.md`](docs/architecture/010-organization-projects.md).

## Phase 5 status

Phase 5 is complete. `OWNER` and `ADMIN` memberships manage tasks inside active
projects, while every organization member can view them. Tasks support statuses,
priorities, optional organization-member assignees, due dates, filters, and
version-based conflict protection. Members can discuss tasks through chronological
comments; authors and organization managers can remove comments. Task, comment,
and activity lists are paginated, and immutable activity history records task and
comment changes in the same transaction. Project deletion cascades to its tasks,
comments, and activity history. The decisions are recorded in
[`docs/architecture/011-project-tasks.md`](docs/architecture/011-project-tasks.md),
[`docs/architecture/012-task-lifecycle.md`](docs/architecture/012-task-lifecycle.md),
[`docs/architecture/013-task-comments.md`](docs/architecture/013-task-comments.md),
and [`docs/architecture/014-task-activity-and-pagination.md`](docs/architecture/014-task-activity-and-pagination.md).

## Current request flow

`HTTP request -> Spring Security filter chain -> UserController -> UserService -> UserRepository -> JPA/Hibernate -> PostgreSQL -> JSON response`

`GET /api/users` lists users, `GET /api/users/{id}` returns one user,
`PUT /api/users/{id}` updates the signed-in user's own account, and
`DELETE /api/users/{id}` deletes the signed-in user's own account. Read and write
responses contain `id` and `name`; email is returned only by `/api/auth/me`.

Registration follows a second flow:

`POST /api/auth/register -> AuthController -> AuthService -> PasswordEncoder -> UserService -> UserRepository -> PostgreSQL -> 201 Created`

```powershell
$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$csrf = Invoke-RestMethod -Uri 'http://localhost:8080/api/auth/csrf' -WebSession $session
$headers = @{}
$headers[$csrf.headerName] = $csrf.token
$body = @{
    name = 'Ada Lovelace'
    email = 'ada@example.com'
    password = 'correct-horse-battery-staple'
} | ConvertTo-Json
Invoke-RestMethod -Uri 'http://localhost:8080/api/auth/register' -Method Post `
    -WebSession $session -Headers $headers -ContentType 'application/json' -Body $body
```

Passwords must contain 12 to 72 characters. The API passes the password to a
Spring Security `PasswordEncoder` and stores only a delegating BCrypt hash. The
response contains only the new user's `id` and `name`; registration does not log
the user in. Duplicate emails receive `409 Conflict`. Spring Security checks
the CSRF token before the request reaches `AuthController`.

Login follows this flow:

`POST /api/auth/login -> AuthController -> AuthService -> AuthenticationManager -> UserDetailsService -> UserRepository -> PasswordEncoder -> HTTP session -> 200 OK`

Use one web session so PowerShell keeps the `JSESSIONID` cookie. Fetch a new CSRF
token after login because Spring Security clears the anonymous token when the
authentication state changes:

```powershell
$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$csrf = Invoke-RestMethod -Uri 'http://localhost:8080/api/auth/csrf' -WebSession $session
$headers = @{}
$headers[$csrf.headerName] = $csrf.token
$loginBody = @{
    email = 'ada@example.com'
    password = 'correct-horse-battery-staple'
} | ConvertTo-Json

Invoke-RestMethod -Uri 'http://localhost:8080/api/auth/login' -Method Post `
    -WebSession $session -Headers $headers -ContentType 'application/json' -Body $loginBody
Invoke-RestMethod -Uri 'http://localhost:8080/api/auth/me' -WebSession $session

$csrf = Invoke-RestMethod -Uri 'http://localhost:8080/api/auth/csrf' -WebSession $session
$headers = @{}
$headers[$csrf.headerName] = $csrf.token
```

Organization creation follows the first tenant-scoped flow:

`POST /api/organizations -> OrganizationController -> OrganizationService -> OrganizationRepository + OrganizationMembershipRepository -> PostgreSQL -> 201 Created`

After login and after retrieving a fresh CSRF token, create and list organizations:

```powershell
$organizationBody = @{ name = 'Analytical Engines Ltd' } | ConvertTo-Json
Invoke-RestMethod -Uri 'http://localhost:8080/api/organizations' -Method Post `
    -WebSession $session -Headers $headers -ContentType 'application/json' `
    -Body $organizationBody

Invoke-RestMethod -Uri 'http://localhost:8080/api/organizations' `
    -WebSession $session
```

Creation returns `201 Created` with `id`, `name`, `role`, and `createdAt`. The
creator's role is `OWNER`. `GET /api/organizations` returns only memberships for
the signed-in user, ordered by organization name. Organization names are required
but are not globally unique.

An owner can add an existing registered user after replacing `{organizationId}`:

```powershell
$memberBody = @{
    email = 'grace@example.com'
    role = 'MEMBER'
} | ConvertTo-Json
Invoke-RestMethod `
    -Uri 'http://localhost:8080/api/organizations/{organizationId}/members' `
    -Method Post -WebSession $session -Headers $headers `
    -ContentType 'application/json' -Body $memberBody

Invoke-RestMethod `
    -Uri 'http://localhost:8080/api/organizations/{organizationId}/members' `
    -WebSession $session
```

The add operation returns `201 Created`. Only `ADMIN` and `MEMBER` can be assigned
here. Listing returns each
member's user ID, name, email, organization role, and join time, ordered by name.

An owner can change a non-owner member's role or remove that member using the
`userId` returned by the directory:

```powershell
$roleBody = @{ role = 'ADMIN' } | ConvertTo-Json
Invoke-RestMethod `
    -Uri 'http://localhost:8080/api/organizations/{organizationId}/members/{userId}' `
    -Method Patch -WebSession $session -Headers $headers `
    -ContentType 'application/json' -Body $roleBody

Invoke-WebRequest `
    -Uri 'http://localhost:8080/api/organizations/{organizationId}/members/{userId}' `
    -Method Delete -WebSession $session -Headers $headers
```

Role changes return the updated directory entry. Removal returns `204 No Content`.
These endpoints reject attempts to alter the owner.

Ownership transfer promotes an existing member and demotes the caller to `ADMIN`
in one transaction:

```powershell
$transferBody = @{ newOwnerUserId = 2 } | ConvertTo-Json
Invoke-RestMethod `
    -Uri 'http://localhost:8080/api/organizations/{organizationId}/ownership-transfer' `
    -Method Post -WebSession $session -Headers $headers `
    -ContentType 'application/json' -Body $transferBody
```

Owners rename with `PATCH /api/organizations/{organizationId}` and delete with
`DELETE /api/organizations/{organizationId}`. Deletion returns `204 No Content`
and database cascades remove memberships and pending invitations.

Create and list pending invitations under an organization:

```powershell
$invitationBody = @{
    email = 'new.member@example.com'
    role = 'MEMBER'
} | ConvertTo-Json
$createdInvitation = Invoke-RestMethod `
    -Uri 'http://localhost:8080/api/organizations/{organizationId}/invitations' `
    -Method Post -WebSession $session -Headers $headers `
    -ContentType 'application/json' -Body $invitationBody

Invoke-RestMethod `
    -Uri 'http://localhost:8080/api/organizations/{organizationId}/invitations' `
    -WebSession $session
```

The raw token is returned only in `$createdInvitation.token`; PostgreSQL stores
only its SHA-256 hash. After registering and logging in with the invited email,
the invitee accepts it with their own session and CSRF token:

```powershell
$acceptBody = @{ token = $createdInvitation.token } | ConvertTo-Json
Invoke-RestMethod -Uri 'http://localhost:8080/api/invitations/accept' `
    -Method Post -WebSession $inviteeSession -Headers $inviteeHeaders `
    -ContentType 'application/json' -Body $acceptBody
```

When finished, use the current session and CSRF token to log out:

```powershell
Invoke-WebRequest -Uri 'http://localhost:8080/api/auth/logout' -Method Post `
    -WebSession $session -Headers $headers
```

A successful login returns the current user's `id`, `name`, and `email` and
stores the security context in the server-side session. Invalid credentials
receive the same generic `401 Unauthorized` response whether the email or
password was wrong. Logout returns `204 No Content` and invalidates the session.

## Run locally

Install PostgreSQL 17 and make `initdb`, `pg_ctl`, and `createdb` available on your `PATH`. For a first-time setup, run these commands from this directory in PowerShell:

```powershell
initdb -D .postgres-data -A trust -U postgres
pg_ctl -D .postgres-data -l .postgres.log -o '-h 127.0.0.1 -p 5434' start
createdb -h 127.0.0.1 -p 5434 -U postgres -E UTF8 -T template0 clouddesk
```

The development cluster lives in `.postgres-data` (ignored by Git), listens only on `127.0.0.1:5434`, and uses local trust authentication. Keep it local; use proper credentials for any shared or deployed database. On later sessions, start the existing cluster and the app:

```powershell
pg_ctl -D .postgres-data -l .postgres.log -o '-h 127.0.0.1 -p 5434' start
./mvnw.cmd spring-boot:run
```

Open `http://localhost:8080/api/auth/csrf` to inspect the public CSRF-token response.
`http://localhost:8080/api/users` returns `401 Unauthorized` until you log in and
send its session cookie. Stop the application with Ctrl+C. To stop PostgreSQL,
run `pg_ctl -D .postgres-data stop`.

The user endpoints described below require authentication, and write requests
also require CSRF tokens. Continue using the `$session` and refreshed `$headers`
from the login example when calling them.

The user list is paginated and sorted in the database:

```text
GET /api/users?page=0&size=20&sortBy=id&direction=asc
```

Page numbering starts at 0. The defaults are page 0, size 20, sorting by id ascending. Size must be between 1 and 100, `sortBy` accepts `id` or `name`, and `direction` accepts `asc` or `desc`. The response contains `content`, `page`, `size`, `totalElements`, `totalPages`, `first`, and `last`.

Accounts are created only through `POST /api/auth/register`. Blank names,
malformed emails, short passwords, and values longer than their limits receive
`400 Bad Request` with field errors. Emails are stored in lowercase; a duplicate
email receives `409 Conflict`.

To update an existing user:

```powershell
$body = @{ name = 'Grace Murray Hopper'; email = 'grace.hopper@example.com' } | ConvertTo-Json
Invoke-RestMethod -Uri 'http://localhost:8080/api/users/1' -Method Put `
    -WebSession $session -Headers $headers -ContentType 'application/json' -Body $body
```

The update returns `200 OK`, refreshes the principal stored in the session, and makes `/me`
immediately return the new name and email. Changing the email to one used by
another user receives `409 Conflict`. The service performs the update in a
transaction: JPA loads a managed entity, `User.update(...)` changes it, and
Hibernate sends the SQL update when the repository is flushed.

To delete a user:

```powershell
Invoke-WebRequest -Uri 'http://localhost:8080/api/users/1' -Method Delete `
    -WebSession $session -Headers $headers
```

A successful deletion returns `204 No Content`, deletes the account, and
invalidates its HTTP session. The service loads and deletes the user in one
transaction.

Run tests with `./mvnw.cmd test`. Tests use an in-memory H2 database, so PostgreSQL does not need to be running for them.

The database URL, username, and password can be overridden with `CLOUDDESK_DB_URL`, `CLOUDDESK_DB_USER`, and `CLOUDDESK_DB_PASSWORD`.

## Database migrations

Flyway owns the database schema. On startup it reads versioned scripts from `src/main/resources/db/migration`, applies migrations that have not run, and records them in `flyway_schema_history`. Hibernate then validates that the Java entities match the migrated schema.

`V1__create_users_table.sql` creates the initial users table. V2 adds transitional
password storage. V3 preserves legacy rows whose password is `NULL`, marks those
accounts disabled with a non-authenticating password marker, and then makes
`password_hash` mandatory. Registered accounts already contain hashes and remain
enabled. Never edit a migration after it has been applied to a shared database;
add a new migration for every later schema change.

V4 creates `organizations` and `organization_memberships`. Foreign keys protect
references to users and organizations, a unique constraint prevents duplicate
memberships, and a check constraint limits stored roles to `OWNER`, `ADMIN`, or
`MEMBER`.

V5 creates `organization_invitations`. Unique constraints prevent duplicate
pending invitations and token hashes, role checks permit only `ADMIN` or `MEMBER`,
and foreign keys define organization deletion and inviter-deletion behavior.

V6 creates `teams`. Every team references one organization, a normalized name key
prevents case-insensitive duplicates within that organization, and organization
deletion cascades to its teams.

V7 creates `team_memberships`. Each row references an existing team and
organization membership; either parent deletion cascades to the team membership.

V8 creates `projects`. Projects belong to organizations, optionally reference a
team, support `ACTIVE` and `ARCHIVED` states, and use a normalized key for unique
names per organization. Organization deletion cascades, while team deletion sets
the optional assignment to `NULL`.

V9 creates `tasks`. Tasks reference one project with cascading deletion, database
checks constrain statuses and priorities, and an index supports newest-first
project task lists.

V10 adds optional assignees and due dates to tasks. Assignees reference users and
are set to `NULL` if the user is deleted. A version column supports optimistic
locking, and indexes support task status and assignee filters.

V11 creates `task_comments`. Comments cascade with their task, preserve their
content when an author account is deleted, and are indexed in chronological order.

V12 creates immutable `task_activities`. Activities cascade with their task,
preserve history when an actor account is deleted, and are indexed newest first.

A fresh database needs no special command; start the application and Flyway applies V1. If a database was created by the earlier `schema.sql` version and already has `users` but no `flyway_schema_history`, adopt it once with:

```powershell
./mvnw.cmd spring-boot:run '-Dspring-boot.run.arguments=--spring.flyway.baseline-on-migrate=true --spring.flyway.baseline-version=0'
```

Stop that run after startup, then use the normal `./mvnw.cmd spring-boot:run` command. Baseline mode is intentionally not enabled in committed configuration because explicit adoption protects against accidentally accepting the wrong nonempty database.

## What to inspect

- `CloudDeskApplication` starts Spring and defines the package scanning root.
- `UserController` maps the HTTP request and returns JSON.
- `UserService` calls the repository and maps entities to `UserResponse` DTOs.
- `UserRepository` supplies database operations for the `User` entity.
- `UserPageResponse` defines the stable JSON contract for paginated user lists.
- `User` maps to the `users` table; Flyway migration V1 defines that table.
- `UserExceptionHandler` formats user-specific errors such as duplicate emails.
- `UpdateUserRequest` validates replacement values for `PUT /api/users/{id}`.
- `UserNotFoundException` represents a missing user and is translated into a `404 Not Found` response.
- `ApiExceptionHandler` provides shared `400 Bad Request` responses for validation, malformed JSON, and invalid parameter types.
- `AuthController` exposes registration, login, CSRF-token retrieval, and current-user lookup under `/api/auth`.
- `AuthService` hashes registration passwords, saves successful authentication,
  refreshes the session after profile changes, and clears it after account deletion.
- `LoginRequest` validates login JSON and redacts its password from its string representation.
- `AuthenticatedUserResponse` defines the safe current-user response without password data.
- `RegisterRequest` validates registration input and redacts its password from its string representation.
- `SecurityConfiguration` defines public and protected routes, method-level ownership checks, session persistence, secure logout, and CSRF protection.
- `CloudDeskUserDetailsService` loads registered accounts by normalized email.
- `CloudDeskUserPrincipal` represents the authenticated CloudDesk identity without exposing its stored hash as a data property.
- `ApiSecurityErrorHandler` returns problem-detail JSON for filter-chain `401` and `403` failures.
- `OrganizationController` exposes organization, membership, ownership, and invitation administration.
- `OrganizationService` owns organization and membership transaction rules.
- `OrganizationAccessService` centralizes organization-scoped member and owner checks.
- `AddOrganizationMemberRequest` validates the target email and requested role.
- `OrganizationMemberResponse` defines the organization directory entry returned by the API.
- `OrganizationMembership` is an explicit relationship entity carrying role and join time.
- `OrganizationMembershipRepository` scopes organization and member queries by organization and user IDs.
- `UpdateOrganizationMemberRoleRequest` validates role-change requests.
- `OrganizationInvitationService` creates hashed invitation credentials and accepts them transactionally.
- `InvitationTokenService` generates cryptographically random tokens and hashes them with SHA-256.
- `OrganizationInvitation` maps pending invitations created by Flyway V5.
- `TeamController` exposes organization-scoped team lifecycle and roster endpoints.
- `TeamService` applies organization membership and manager authorization rules for team lifecycle operations.
- `Team` maps organization-owned teams created by Flyway V6.
- `TeamMembershipService` manages team rosters backed by organization memberships.
- `ProjectController` exposes organization-scoped project lifecycle endpoints.
- `ProjectService` enforces project authorization, team assignment, and status transitions.
- `Project` maps organization-owned work containers created by Flyway V8.
- `TaskController` exposes project-scoped task lifecycle and filter endpoints.
- `TaskService` enforces authorization, assignment, version, and archived-project rules.
- `TaskAccessService` performs tenant-safe organization/project/task lookups.
- `Task` maps project-owned work items created by Flyway V9 and extended by V10.
- `TaskCommentController` exposes task-scoped comment creation, listing, and deletion.
- `TaskCommentService` enforces member, author, manager, and archived-project rules.
- `TaskComment` maps task discussion entries created by Flyway V11.
- `TaskActivityController` exposes paginated task history to organization members.
- `TaskActivityService` records activity inside the task or comment transaction.
- `TaskActivity` maps immutable history entries created by Flyway V12.
- `PageResponse` defines shared metadata for task, comment, and activity pages.
