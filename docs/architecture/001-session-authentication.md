# ADR 001: Session-Based Authentication

- Status: Accepted
- Date: 2026-10-17

## Context

CloudDesk needs browser authentication before it can safely add organizations,
projects, and permissions. The planned client is a React application, and the
current backend is a single Spring Boot application.

The main choices are server-side sessions and bearer tokens such as JWTs. JWTs
are useful when independently deployed services must validate credentials
without consulting a shared session store. CloudDesk does not have that
requirement yet. Tokens would introduce refresh, revocation, and browser storage
decisions before they provide a practical benefit.

## Decision

CloudDesk will initially use Spring Security's server-side HTTP session support.
Spring Security will store the authenticated `SecurityContext` in the session,
and the browser will identify that session with an `HttpOnly` cookie.

Authentication will use JSON API endpoints:

| Method | Endpoint | Access | Purpose |
| --- | --- | --- | --- |
| `POST` | `/api/auth/register` | Public | Create an account; does not log in automatically |
| `POST` | `/api/auth/login` | Public | Verify credentials and create an authenticated session |
| `GET` | `/api/auth/me` | Authenticated | Return the current authenticated user |
| `POST` | `/api/auth/logout` | Authenticated | Invalidate the session |
| `GET` | `/api/auth/csrf` | Public | Give the browser a CSRF token for unsafe requests |

Passwords will be processed by Spring Security's `PasswordEncoder` and stored
only as adaptive one-way hashes. Plain-text passwords must never be logged,
persisted, or returned by the API.

CSRF protection will remain enabled because browsers automatically attach
session cookies. The React client must send the CSRF token on unsafe methods
such as `POST`, `PUT`, and `DELETE`.

Production will serve the frontend and API from the same site. During local
development, CORS may allow the exact frontend origin with credentials; wildcard
origins will not be combined with credentialed requests.

## Request Flow

Login:

```text
JSON email and password
-> AuthController
-> AuthenticationManager
-> UserDetailsService
-> UserRepository
-> PasswordEncoder verifies the hash
-> SecurityContext is saved in the HTTP session
-> Session cookie and user response
```

Later authenticated requests:

```text
Request with session cookie
-> Spring Security filter chain
-> SecurityContext loaded from the session
-> authorization rules
-> Controller -> Service -> Repository
```

## Authorization Boundary

Authentication answers "who is making this request?" Authorization answers
"may this user perform this action?" Phase 2 establishes identity but does not
invent the future organization permission model.

During Phase 2:

- user reads require authentication;
- a user may update or delete only their own account;
- registration replaces unrestricted user creation;
- organization roles and project permissions remain Phase 3 work;
- unauthenticated requests receive `401 Unauthorized`;
- authenticated users without permission receive `403 Forbidden`.

## Consequences

- Session invalidation makes logout immediate.
- The session cookie is not readable by JavaScript.
- CSRF tokens are required for state-changing browser requests.
- In-memory sessions are sufficient while one application instance is running.
- If CloudDesk later runs multiple instances, Redis-backed Spring Session can be
  introduced based on an actual scaling requirement.
- JWT can be reconsidered if external clients or independent services create a
  concrete need for bearer tokens.

## References

- [Spring Security authentication persistence](https://docs.spring.io/spring-security/reference/servlet/authentication/session-management.html)
- [Spring Security CSRF protection](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html)
- [Spring Security password storage](https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html)
