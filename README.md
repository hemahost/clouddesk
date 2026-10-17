# CloudDesk

CloudDesk is a learning project for building a multi-user collaboration platform with Java 21, Spring Boot, and PostgreSQL. Phase 1 follows a Users request through the backend.

## Current request flow

`HTTP request -> UserController -> UserService -> UserRepository -> JPA/Hibernate -> PostgreSQL -> JSON response`

`GET /api/users` lists users, `GET /api/users/{id}` returns one user, `POST /api/users` creates one, `PUT /api/users/{id}` updates one, and `DELETE /api/users/{id}` deletes one. Read and write responses contain `id` and `name`; email is stored in the database but is not exposed by these unauthenticated responses.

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

Open `http://localhost:8080/api/users`. A fresh database returns a page object with an empty `content` array. Stop the application with Ctrl+C. To stop PostgreSQL, run `pg_ctl -D .postgres-data stop`.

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

The database URL, username, and password can be overridden with `CLOUDDESK_DB_URL`, `CLOUDDESK_DB_USER`, and `CLOUDDESK_DB_PASSWORD`. `schema.sql` creates the initial table if absent, and Hibernate validates the entity mapping at startup. This bootstrap script is for Phase 1; schema changes will need versioned migrations later.

## What to inspect

- `CloudDeskApplication` starts Spring and defines the package scanning root.
- `UserController` maps the HTTP request and returns JSON.
- `UserService` calls the repository and maps entities to `UserResponse` DTOs.
- `UserRepository` supplies database operations for the `User` entity.
- `UserPageResponse` defines the stable JSON contract for paginated user lists.
- `User` maps to the `users` table; `schema.sql` defines that table.
- `CreateUserRequest` validates incoming JSON; `UserExceptionHandler` formats validation and duplicate-email errors.
- `UpdateUserRequest` validates replacement values for `PUT /api/users/{id}`.
- `UserNotFoundException` represents a missing user and is translated into a `404 Not Found` response.
