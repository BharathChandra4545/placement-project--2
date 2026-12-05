# Runtime Validation Report

**Generated**: 2026-12-05
**Target**: `D:\placement project-2`

## Summary

| Step | Status | Exit Code | Details |
|---|---|---:|---|
| PostgreSQL integration tests | PASS | 0 | `.\mvnw.cmd clean test`; 18 tests, 0 failures, 0 errors, 0 skipped. The Vercel-profile test uses the Neon variable aliases against local PostgreSQL. |
| Package build | NOT RUN | n/a | Not rerun for this frontend/session-navigation change. |
| Frontend syntax | PASS | 0 | `node --check src\main\resources\static\js\app.js`. |
| App startup | PARTIAL | 1 | An existing app on `http://localhost:8080` returned the homepage and served the updated frontend. Two debugger-managed launches on port 8081 reported “Maven build failed with exit code 1” without details. |
| Session browser flow | PASS | n/a | Browser registration/login → Browse Internships → refresh → home → logout; the signed-in name persisted through navigation and reload, and `/api/auth/me` returned 401 after logout. Temporary test account removed. |
| Docker image build | UNVERIFIED | -1 | `docker info` returned Docker client details only and exited `-1`; the daemon is unavailable. |

**Overall**: PASS for the session-navigation fix — PostgreSQL integration tests and the focused browser flow passed. Debugger-managed startup and Docker image validation remain unverified; this is not a deployment-readiness verdict.

## Environment

- Java: 25.0.1.
- Node.js: 22.18.0.
- Playwright: 1.65.2; `npx --yes playwright install chromium` completed successfully (exit 0).
- Database: PostgreSQL 18.7 reachable on the configured local datasource.
- Docker: CLI present; `docker info` failed to reach the daemon (exit -1).
- Render CLI: not available.

## Integration Coverage

Existing MockMvc integration tests ran against PostgreSQL 18.7. They cover public homepage/listing access, protected dashboard behavior, CSRF, registration/password hashing/duplicate email, login/session/logout, and internship CRUD/ownership/deadline cases. The Vercel-profile test resolves Neon variable names, confirms Flyway has created both Spring Session tables, and verifies a fresh JDBC session repository can read the stored security context. Render-profile authentication tests also verified Hibernate schema validation and Secure CSRF cookie configuration. URL-normalization unit tests cover JDBC and `postgres://`/`postgresql://` URLs without retaining embedded credentials, plus rejection of non-PostgreSQL URLs. Two focused service tests verify that only the named email unique constraint is converted to a duplicate-email response.

Flyway initialized version 1 against the existing non-empty database using baseline version 0. Existing `users` and `internships` relations were preserved. Flyway warned that PostgreSQL 18 is newer than its current tested ceiling (17); migration and subsequent Render-profile schema validation completed successfully against PostgreSQL 18.7.

## Unverified Journeys and Gaps

- The browser verified registration/login, navigation to Browse Internships, refresh, return to home, logout, and the post-logout `/api/auth/me` response. Other internship CRUD browser journeys were not exercised.
- The temporary browser account was removed. Persistence across a full application restart and behavior across independently deployed containers were not live-tested; JDBC session persistence was verified through a separate repository instance.
- No Neon credentials were available in the local test environment. Neon network connectivity and Vercel deployment remain unverified.
- No Docker image or Render Blueprint deployment was built or provisioned.
- Render free PostgreSQL expires after 30 days and free web services sleep after inactivity; use durable paid hosting for production data.
