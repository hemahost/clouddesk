# CloudDesk

Multi-tenant project management backend. Several organizations share one application, each with its own members, teams, projects and tasks, and no organization can see another's data.

Personal project built with Java 21, Spring Boot and PostgreSQL. Backend only: there is no frontend or public deployment.

## Features

- **Accounts:** registration, login and logout with server-side sessions, hashed passwords and CSRF protection
- **Organizations:** `OWNER`, `ADMIN` and `MEMBER` roles, ownership transfer and seven-day invitations
- **Teams and projects:** team rosters, project assignment, archiving and restoring
- **Tasks:** status, priority, assignee, due date, filters and comments
- **Activity history:** task and comment changes are recorded in the same transaction as the change itself

## Design highlights

- **Tenant isolation:** every request checks membership in the requested organization. Outsiders get `403 Forbidden` without learning whether the organization exists.
- **Concurrent edits:** tasks use optimistic locking, so one user cannot silently overwrite another's change.
- **Safe invitations:** tokens are random, shown only once, and stored as SHA-256 hashes.
- **Versioned schema:** Flyway manages the database, and Hibernate only validates it.
- **Consistent API:** paginated lists and structured error responses.

The reasoning behind each decision is documented in [docs/architecture](docs/architecture).

## Data model

```mermaid
flowchart TD
    Org[Organization] --> Mem[Membership and role]
    User --> Mem
    Org --> Inv[Invitation]
    Org --> Team
    Mem --> TM[Team membership]
    Team --> TM
    Org --> Project
    Team -.optional.-> Project
    Project --> Task
    Task --> Comment
    Task --> Activity
```
## Tech stack

| Part | Technology |
| --- | --- |
| Language and framework | Java 21, Spring Boot 4 |
| Security | Spring Security, BCrypt |
| Data | PostgreSQL, Spring Data JPA, Hibernate, Flyway |
| Tests | JUnit, Spring MockMvc, H2 |
| Build | Maven |

## Run it locally

You need JDK 21 and Docker, or your own PostgreSQL 17.

```bash
# Database for local development only: no password, reachable only from this computer
docker run -d --name clouddesk-db -p 127.0.0.1:5434:5432 -e POSTGRES_DB=clouddesk -e POSTGRES_HOST_AUTH_METHOD=trust postgres:17

# Application: http://localhost:8080
./mvnw spring-boot:run
```

On Windows, use `mvnw.cmd` instead of `./mvnw`. Flyway creates the tables on the first start.

To use another database, set `CLOUDDESK_DB_URL`, `CLOUDDESK_DB_USER` and `CLOUDDESK_DB_PASSWORD`.

## Tests

```bash
./mvnw test
```

Integration tests send requests through the full Spring stack, including security, and use an in-memory H2 database.

## Main endpoints

| Area | Endpoint |
| --- | --- |
| Sign up and sign in | `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/logout` |
| CSRF token and current user | `GET /api/auth/csrf`, `GET /api/auth/me` |
| Organizations | `GET`, `POST /api/organizations` |
| Members | `GET`, `POST /api/organizations/{organizationId}/members` |
| Ownership | `POST /api/organizations/{organizationId}/ownership-transfer` |
| Invitations | `POST /api/organizations/{organizationId}/invitations`, `POST /api/invitations/accept` |

Endpoints for teams, projects, tasks and comments are nested under an organization. Write requests need a CSRF token.

## Current limits

- No frontend, email delivery or real-time notifications
- Tests run on H2, not on PostgreSQL

## Author

Mahammad Handamzada: [Portfolio](https://mahammad-handamzada.vercel.app) | [LinkedIn](https://www.linkedin.com/in/mahammadhandamzada/)
