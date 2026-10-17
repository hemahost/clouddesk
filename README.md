# CloudDesk

CloudDesk is a learning project for building a multi-user collaboration platform with Java 21, Spring Boot, and PostgreSQL. Phase 1 follows a Users request through the backend.

## Phase 1 status

Phase 1 is complete. It provides a production-shaped vertical slice for users: REST endpoints, request and response DTOs, validation, service transactions, JPA persistence, PostgreSQL schema migrations, consistent error responses, pagination, and integration tests.

The next milestone is authentication. Before adding Spring Security, be comfortable explaining:

- why the controller handles HTTP concerns while the service owns application rules;
- why entities are persisted internally but DTOs define the public API contract;
- how `@Transactional` creates a unit of work and how Hibernate flushes entity changes;
- why Flyway changes the schema while Hibernate only validates it;
- how HTTP status codes distinguish validation, missing resources, and conflicts;
- how an integration test follows a request through the full Spring stack.

## Phase 2 status

Steps 2.1 through 2.5 are complete: CloudDesk uses a server-side session design,
Flyway V2 adds password-hash storage, registration creates accounts with one-way
password hashes, and Spring Security provides JSON login, session persistence,
current-user lookup, logout, and protection for private endpoints.
The rationale, endpoint contract, CSRF strategy, and authorization boundary are
recorded in [`docs/architecture/001-session-authentication.md`](docs/architecture/001-session-authentication.md).
The password column temporarily accepts `NULL` so existing Phase 1 users and the
current creation endpoint continue to work. Registration always provides a hash,
and a later migration will enforce `NOT NULL` after unrestricted user creation is
removed. Registration and CSRF-token retrieval are public. Other requests require
authentication and receive `401 Unauthorized` without it.

## Current request flow

`HTTP request -> Spring Security filter chain -> UserController -> UserService -> UserRepository -> JPA/Hibernate -> PostgreSQL -> JSON response`

`GET /api/users` lists users, `GET /api/users/{id}` returns one user, `POST /api/users` creates one, `PUT /api/users/{id}` updates one, and `DELETE /api/users/{id}` deletes one. Read and write responses contain `id` and `name`; email is stored in the database but is not exposed by these unauthenticated responses.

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
also require CSRF tokens.

The user list is paginated and sorted in the database:

```text
GET /api/users?page=0&size=20&sortBy=id&direction=asc
```

Page numbering starts at 0. The defaults are page 0, size 20, sorting by id ascending. Size must be between 1 and 100, `sortBy` accepts `id` or `name`, and `direction` accepts `asc` or `desc`. The response contains `content`, `page`, `size`, `totalElements`, `totalPages`, `first`, and `last`.

To create a user while the app is running:

```powershell
$body = @{ name = 'Grace Hopper'; email = 'grace@example.com' } | ConvertTo-Json
Invoke-RestMethod -Uri 'http://localhost:8080/api/users' -Method Post -ContentType 'application/json' -Body $body
```

The response is `201 Created` with the new `id` and `name`. Its `Location` header points to `/api/users/{id}`, which can be requested to retrieve that user. An unknown id receives `404 Not Found`.

Blank names, malformed emails, and values longer than 255 characters receive `400 Bad Request` with field errors. Emails are stored in lowercase; a duplicate email receives `409 Conflict`.

To update an existing user:

```powershell
$body = @{ name = 'Grace Murray Hopper'; email = 'grace.hopper@example.com' } | ConvertTo-Json
Invoke-RestMethod -Uri 'http://localhost:8080/api/users/1' -Method Put -ContentType 'application/json' -Body $body
```

The update returns `200 OK`. A missing id receives `404 Not Found`, and changing the email to one used by another user receives `409 Conflict`. The service performs the update in a transaction: JPA loads a managed entity, `User.update(...)` changes it, and Hibernate sends the SQL update when the repository is flushed.

To delete a user:

```powershell
Invoke-WebRequest -Uri 'http://localhost:8080/api/users/1' -Method Delete
```

A successful deletion returns `204 No Content` because the deleted resource has no response representation. Deleting an unknown id returns `404 Not Found`. The service loads and deletes the user in one transaction.

Run tests with `./mvnw.cmd test`. Tests use an in-memory H2 database, so PostgreSQL does not need to be running for them.

The database URL, username, and password can be overridden with `CLOUDDESK_DB_URL`, `CLOUDDESK_DB_USER`, and `CLOUDDESK_DB_PASSWORD`.

## Database migrations

Flyway owns the database schema. On startup it reads versioned scripts from `src/main/resources/db/migration`, applies migrations that have not run, and records them in `flyway_schema_history`. Hibernate then validates that the Java entities match the migrated schema.

`V1__create_users_table.sql` creates the initial users table, and `V2__add_password_hash_to_users.sql` adds transitional password storage for authentication. Never edit a migration after it has been applied to a shared database. Add a new migration for every later schema change.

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
- `CreateUserRequest` validates incoming JSON; `UserExceptionHandler` formats user-specific errors such as duplicate emails.
- `UpdateUserRequest` validates replacement values for `PUT /api/users/{id}`.
- `UserNotFoundException` represents a missing user and is translated into a `404 Not Found` response.
- `ApiExceptionHandler` provides shared `400 Bad Request` responses for validation, malformed JSON, and invalid parameter types.
- `AuthController` exposes registration, login, CSRF-token retrieval, and current-user lookup under `/api/auth`.
- `AuthService` hashes registration passwords and saves successful authentication in the HTTP session.
- `LoginRequest` validates login JSON and redacts its password from its string representation.
- `AuthenticatedUserResponse` defines the safe current-user response without password data.
- `RegisterRequest` validates registration input and redacts its password from its string representation.
- `SecurityConfiguration` defines public and protected routes, session persistence, secure logout, and CSRF protection.
- `CloudDeskUserDetailsService` loads registered accounts; legacy users without password hashes cannot authenticate.
- `CloudDeskUserPrincipal` represents the authenticated CloudDesk identity without exposing its stored hash as a data property.
- `ApiSecurityErrorHandler` returns problem-detail JSON for filter-chain `401` and `403` failures.
