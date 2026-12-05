# Runtime Validation Report

**Generated**: 2026-12-05
**Target**: `D:\placement project-2`

## Summary

| Step | Status | Exit Code | Details |
|---|---|---:|---|
| PostgreSQL integration tests | PASS | 0 | `.\mvnw.cmd clean test`; 13 tests, 0 failures, 0 errors, 0 skipped. |
| Package build | PASS | 0 | `.\mvnw.cmd clean package`; 13 tests, 0 failures, 0 errors, 0 skipped; Spring Boot executable JAR produced. |
| Frontend syntax | PASS | 0 | `node --check src\main\resources\static\js\app.js`. |
| App startup | FAIL | 1 | `debugJavaApplication` for the main class with Render profile and port 8081 reported “Maven build failed with exit code 1.” A separate Maven clean package immediately before this returned 0; the debugger did not provide its Maven failure detail. Per launch guidance, no second launch was attempted. |
| Browser E2E | UNVERIFIED | n/a | Playwright 1.65.2 and Chromium installed successfully, but startup failed, so no browser journey was run. |
| Docker image build | UNVERIFIED | -1 | `docker info` returned Docker client details only and exited `-1`; the daemon is unavailable. |

**Overall**: FAIL — backend integration tests and packaging pass, but runtime startup through the Java debugger did not complete and browser E2E / Docker image validation remain unverified.

## Environment

- Java: 25.0.1.
- Node.js: 22.18.0.
- Playwright: 1.65.2; `npx --yes playwright install chromium` completed successfully (exit 0).
- Database: PostgreSQL 18.7 reachable on the configured local datasource.
- Docker: CLI present; `docker info` failed to reach the daemon (exit -1).
- Render CLI: not available.

## Integration Coverage

Existing MockMvc integration tests ran against PostgreSQL 18.7. They cover public homepage/listing access, protected dashboard behavior, CSRF, registration/password hashing/duplicate email, login/session/logout, and internship CRUD/ownership/deadline cases. The Render-profile authentication tests also verified Hibernate schema validation and Secure CSRF cookie configuration. Three URL-normalization unit tests cover JDBC URL passthrough, Render URL conversion without retaining embedded credentials, and rejection of non-PostgreSQL URLs. Two focused service tests verify that only the named email unique constraint is converted to a duplicate-email response.

Flyway initialized version 1 against the existing non-empty database using baseline version 0. Existing `users` and `internships` relations were preserved. Flyway warned that PostgreSQL 18 is newer than its current tested ceiling (17); migration and subsequent Render-profile schema validation completed successfully against PostgreSQL 18.7.

## Unverified Journeys and Gaps

- The app was not served over HTTP in this validation, so browser rendering and live registration/login/listing/detail/post/edit/delete/logout journeys were not exercised.
- No test data was inserted outside the existing transactional test suite; database persistence across a full application restart was not verified.
- No Docker image or Render Blueprint deployment was built or provisioned.
- Render free PostgreSQL expires after 30 days and free web services sleep after inactivity; use durable paid hosting for production data.
