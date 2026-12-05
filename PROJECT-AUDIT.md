# BharathInternships Portal — Audit and Deployment Readiness

**Audit date:** 2026-12-05
**Project:** `D:\placement project-2`
**Scope:** Existing Java 25 / Spring Boot 3.5.16 / PostgreSQL application, browser frontend, security configuration, and Render deployment readiness.
**State:** Initial findings are retained below for traceability. Remediation and validation outcomes are appended.

## Executive summary

The existing application compiles and its PostgreSQL-backed integration suite passes. Core registration, session authentication, internship CRUD, ownership enforcement, and deadline behavior already have test coverage. The main release blockers are missing Render/container configuration, local-only datasource and port defaults, and production schema auto-update. One medium cookie transport risk was confirmed by the read-only security review. No database records or schema were changed during this audit.

## Findings

| # | Severity | Area | Evidence | Finding |
|---|---|---|---|---|
| 1 | Medium | Session security | `src/main/resources/application.properties:27-28` | Session and CSRF cookies default to `Secure=false`. If the service is exposed without HTTPS or the secure-cookie setting, browsers can send the session cookie over HTTP. Security review confidence: 9/10. |
| 2 | High | Render startup configuration | `src/main/resources/application.properties:3,6-7`; `BharathInternshipsApplication.java:14-23` | The server binds to fixed port 8080, no explicit `0.0.0.0` address is set, and DB URL/username have local defaults. Startup only requires the password. Render’s injected port and all three required DB variables are not enforced. |
| 3 | High | Deployment artifacts | Repository inventory | No Dockerfile, Render Blueprint, production profile, or deployment instructions exist. A Render deployment cannot be reproduced from the repository as-is. |
| 4 | Medium | Production schema management | `src/main/resources/application.properties:12` | Hibernate uses `ddl-auto=update` for every profile, so application startup may alter a production schema without a reviewed migration. |
| 5 | Medium | Error mapping | `src/main/java/com/bharathinternships/service/AuthService.java:60` | Registration maps every `DataIntegrityViolationException` to “duplicate email,” potentially masking unrelated database integrity failures as HTTP 409. |
| 6 | Low | Dashboard consistency | `src/main/resources/static/js/app.js:281-284,335-361` | “Available internships” is set only at initial load and is not refreshed after creating, editing, or deleting a listing. |
| 7 | Validation gap | Browser / release checks | No browser test files or Render/Docker configuration found | Existing tests use MockMvc and do not verify rendered browser flows, deployment startup, or database persistence across an application restart. Docker is installed but its daemon is unavailable in this environment. |

## Existing implementation verified

- Java 25 and Spring Boot 3.5.16 compile successfully.
- PostgreSQL 18.7 is reachable using the current local environment; the database connection verifier succeeded.
- Entity mappings include a required `internships.posted_by` relationship to users, unique email/application URL constraints, and a date-only deadline column.
- Existing Spring Security retains CSRF protection, BCrypt password encoding, server-side sessions, session ID rotation, and owner checks.
- Deadline logic uses the explicit `Asia/Kolkata` calendar, returns `daysRemaining`, preserves today’s deadline as active, expires only deadlines before today, and schedules daily expiration.
- Maven dependency-tree inspection completed successfully; no version-conflict diagnostics were found.

## Baseline verification

| Check | Result | Evidence |
|---|---|---|
| `.\mvnw.cmd clean test` | PASS (exit 0) | 8 tests, 0 failures/errors; PostgreSQL 18.7 connected. |
| Maven dependency tree | PASS (exit 0) | Spring Boot-managed dependencies resolved; no conflict warnings found. |
| JDK | Available | Java 25.0.1. |
| Node.js | Available | v22.18.0. |
| Docker daemon | Unavailable | `docker info` did not succeed. |
| Browser E2E tooling | Not installed | No Playwright CLI or browser test suite found at audit time. |
| Working tree | Clean | Audit began from commit `2565c77` on `main`. |

## Deployment constraints

Render’s free web services can sleep after inactivity, and its free PostgreSQL databases expire after 30 days. Free Render Postgres is therefore suitable only for a temporary/demo deployment unless upgraded or replaced with a durable external PostgreSQL service. See [Render free instance limitations](https://render.com/docs/free).

## Remediation outcomes

| Finding | Outcome |
|---|---|
| Secure cookies | Render profile now sets Secure session and CSRF cookies by default; local development remains configurable. Auth integration test verifies the production CSRF-cookie flag. |
| Render startup configuration | Port is read from `PORT`; server binds to `0.0.0.0`; application startup requires all three DB variables and accepts Render PostgreSQL connection URLs without retaining embedded credentials in the JDBC URL. |
| Deployment artifacts | Added Java 25 multi-stage `Dockerfile`, `.dockerignore`, `render.yaml`, and deployment instructions. Blueprint provisions PostgreSQL 18 and injects DB credentials. |
| Schema management | Added Flyway migration V1 with non-destructive table creation. Existing non-empty local PostgreSQL schema was baselined at version 0, migration history initialized, and Render-profile Hibernate `validate` passed without modifying existing tables. Flyway emitted a warning that its managed version has not yet been tested with PostgreSQL 18; migration succeeded on PostgreSQL 18.7. Fresh Render database deployment is not available in this environment and remains unverified. |
| Duplicate-email error mapping | `AuthService` now translates only the named email unique constraint to the duplicate-email response; unrelated database integrity errors propagate. |
| Dashboard consistency | Available, active, closed, and submitted counts refresh in memory after creating, editing, or deleting a submission. |
| Public-page login state | Home, internship listing, and detail pages previously hard-coded Login/Register and never checked `/api/auth/me`. They now query the session-aware endpoint with same-origin credentials, show the signed-in user and dashboard link, and support logout without changing the existing layout. |
| Runtime/deployment validation | JavaScript syntax, PostgreSQL-backed Maven tests, and the earlier package build passed. The debugger-managed startup attempts failed during their Maven builds (exit 1), despite independent Maven tests passing. The focused browser session flow was verified against the already-running local app. Docker daemon is unavailable, so image build and Render deployment were not run. |

## Post-remediation validation

| Check | Result | Evidence |
|---|---|---|
| `node --check src\main\resources\static\js\app.js` | PASS (exit 0) | Frontend JavaScript parses successfully. |
| `.\mvnw.cmd clean test` | PASS (exit 0) | 18 tests, 0 failures/errors/skips; PostgreSQL 18.7; Vercel session persistence, Neon variable aliases, and Render profile schema validation passed. |
| Flyway migration | PASS with compatibility warning | Existing schema was baselined at version 0; V1 applied, with existing `users` and `internships` tables preserved; migration history now reports version 1. Flyway reports PG18 is newer than its tested support ceiling (PG17). |
| Docker daemon | UNAVAILABLE | `docker info` returned client details but exited with code `-1`, with no reachable daemon. Image build could not be verified. |
| Browser tooling | AVAILABLE | Node.js 22.18.0; Playwright 1.65.2; `npx --yes playwright install chromium` exited 0. |
| Session navigation browser flow | PASS | On the already-running local app, browser registration/login, Browse Internships navigation, refresh, home navigation, logout, and unauthenticated `/api/auth/me` were verified. The temporary browser account was removed. |
| Independent session repository | PASS | Authentication integration test retrieves the persisted `SPRING_SECURITY_CONTEXT` through a separately created JDBC session repository sharing the PostgreSQL store. |
| Debugger-managed app startup | UNVERIFIED | Two debugger launch attempts reported Maven build exit 1 without detailed output. Browser flow used the already-running app on port 8080, which was confirmed to serve the updated frontend. |
| Fresh Render database | NOT RUN | Render credentials/service provisioning are outside the current local environment. |

## Remaining release considerations

- Confirm a Flyway release officially supporting PostgreSQL 18 before production rollout; the currently Spring Boot-managed version warns that PostgreSQL 18 is newer than its tested ceiling, even though the migration completed successfully against local PostgreSQL 18.7.
- Run a Docker image build and Render Blueprint deployment when a Docker daemon and Render account are available.
- Run browser-level registration, login, internship CRUD, ownership, and logout flows against the deployed HTTPS service before public launch.
- Render free PostgreSQL expires after 30 days, and free web services sleep after inactivity. Do not use the free database for durable production data.
