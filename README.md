# BharathInternships Portal

BharathInternships Portal is a single Spring Boot application backed by PostgreSQL. Stage 1 configures the Maven project and database connection. Stage 2 adds account registration and session-based login. Stage 3 adds shared internship submissions, discovery, and owner-checked editing and deletion.

## Requirements

- JDK 25
- PostgreSQL 18

## Create the database

Start your PostgreSQL server and create a database named `bharath_internships_db` using pgAdmin or your preferred PostgreSQL tool.

## Configure the database connection

The project and VS Code are configured to use the existing JDK 25 at `C:\Program Files\Java\jdk-25`. The Windows user environment is configured with `JAVA_HOME` and `%JAVA_HOME%\bin` on `PATH`. VS Code must be restarted after these settings change.

Set these Windows **user** environment variables so both Maven and the VS Code Java debugger can read them:

- `DB_URL`: `jdbc:postgresql://localhost:5433/bharath_internships_db`
- `DB_USERNAME`: `postgres`
- `DB_PASSWORD`: your existing PostgreSQL password

To set `DB_PASSWORD` without putting it in the project: open **Edit environment variables for your account** from Windows Start, add it under **User variables**, then close and reopen VS Code. Do not add the password to `launch.json`, source files, or Git.

`DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` are all required. `DB_URL` may be a PostgreSQL JDBC URL or a PostgreSQL connection URL such as the one provided by Render. If it is invalid, startup stops with a clear configuration error; credentials embedded in a connection URL are not retained in the JDBC URL. If PostgreSQL cannot be reached, startup fails rather than silently using an in-memory database.

## Run from Visual Studio Code

1. Install the Extension Pack for Java and the Spring Boot Extension Pack.
2. Restart VS Code after setting the Windows user environment variables. Workspace settings select JavaSE-25 for the language server, project, debugger, and Maven extension.
3. Configure the database variables as Windows user environment variables before starting the application.
4. Run the application:

   ```powershell
   .\mvnw.cmd clean
   .\mvnw.cmd spring-boot:run
   ```

On successful startup, the terminal logs `PostgreSQL connection verified` and the connected database name. The Spring Boot server listens on `http://localhost:8080`.

Open `http://localhost:8080/` for the responsive homepage, or `/register.html` to create an account and `/login.html` to sign in. Accounts are stored in PostgreSQL with BCrypt password hashes; registration is immediately available without an admin or approval step.

Browse and filter live opportunities at `/internships.html`; open a listing at `/internship.html?id={id}`. Signing in opens `/dashboard.html`, where members can review their profile, post internships, edit or delete their own submissions, and log out. The Apply Now button uses the saved application URL for that listing.

Authentication endpoints:

- `POST /api/auth/register` — create an account.
- `POST /api/auth/login` — authenticate and create a server-side session.
- `GET /api/auth/me` — get the signed-in user's public profile.
- `POST /api/auth/logout` — invalidate the current session.

Browser POST requests use a CSRF cookie and the `X-XSRF-TOKEN` header; the login and registration pages handle this automatically. Session cookies are HttpOnly and SameSite=Lax. Set `SESSION_COOKIE_SECURE=true` when serving the application over HTTPS.

Internship browsing is public. Login is required to submit internships, manage your own submissions, or view your private submission list:

- `POST /api/internships` — submit an internship.
- `GET /api/internships` — list all internships, newest first.
- `GET /api/internships/{id}` — view one internship.
- `PUT /api/internships/{id}` — update your own submission.
- `DELETE /api/internships/{id}` — delete your own submission.
- `GET /api/internships/my-submissions` — list your submissions.

The application URL must use HTTP or HTTPS and is unique across submissions. Deadlines before today are marked `EXPIRED`; owners may close an open opportunity by setting its status to `CLOSED`. All test data is rolled back from the configured PostgreSQL database after each integration test.

Internship deadlines are inclusive through the date in `app.deadline-zone` (default `Asia/Kolkata`). API responses include `daysRemaining`, calculated by the server in that zone; expired statuses are refreshed during internship reads and by the daily expiration task.

Run the PostgreSQL-backed integration suite with:

```powershell
.\mvnw.cmd test
```

The configured datasource password has no source-code default. Set `DB_PASSWORD` in your Windows user environment before running tests, packaging, or starting the application.

To package the application instead:

```powershell
.\mvnw.cmd clean package
```

The database password is read from `DB_PASSWORD`; credentials are not stored in source code. Hibernate is configured to update the PostgreSQL schema from the application entities.

## Deploy to Render

The repository includes a Render Blueprint (`render.yaml`) and a multi-stage Java 25 Dockerfile. To deploy:

1. Push the repository to GitHub.
2. In Render, choose **New → Blueprint**, connect this repository, and review the web service and PostgreSQL resources defined in `render.yaml`.
3. Apply the Blueprint. Render supplies `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` from the PostgreSQL resource; do not add database credentials to the repository.
4. Wait for the Docker build and health check at `/` to pass. The generated `https://<service-name>.onrender.com` address is the public application URL.

The Render service activates the `render` Spring profile: cookies are Secure by default and Hibernate validates rather than automatically updates the schema. Flyway initializes a new PostgreSQL database from `src/main/resources/db/migration`; for an existing non-empty database it baselines at version 0 and the initial migration uses `CREATE TABLE IF NOT EXISTS`, without dropping tables or deleting records. Review and test future schema changes as additional versioned migrations.

The Blueprint currently uses Render's free plans for demonstration. Free web services can sleep when idle, and free PostgreSQL databases expire after 30 days; use a paid database or a durable external PostgreSQL service for production data, and configure backups before relying on hosted records.

## Deploy to Vercel

Vercel's Container Runtime is currently in beta. The repository's `Dockerfile.vercel` selects that runtime; it runs the existing Spring Boot HTTP server as an autoscaled container function. Instances may scale down after inactivity, so Vercel uses PostgreSQL-backed Spring Session rather than instance-local sessions. Vercel containers do not provide durable local file storage; this application stores user and internship data in PostgreSQL and does not upload files.

### Required Vercel environment variables

Configure these for the **Production** environment before deploying:

| Variable | Required value |
|---|---|
| `DB_POSTGRES_URL` | Neon connection URL (`postgres://...` or `postgresql://...`), preferably the pooled URL for the application datasource. The Vercel profile converts it to JDBC format, requires `sslmode=require`, and rejects localhost/loopback hosts. |
| `DB_POSTGRES_USER` | Neon PostgreSQL username. |
| `DB_POSTGRES_PASSWORD` | Neon PostgreSQL password, entered as a secret. Do not commit it or bake it into the image. |
| `CRON_SECRET` | Random secret of at least 16 characters. Vercel sends it as `Authorization: Bearer ...` for the protected deadline-expiry cron request. |

`DB_POSTGRES_URL_NON_POOLING` is optional; when present, Flyway uses this direct URL for migrations while the application datasource continues using `DB_POSTGRES_URL`. The startup check verifies that the pooled and direct URLs identify the same Neon database (allowing Neon’s `-pooler` hostname suffix), and logs only their safe host/database identifiers. It also requires `sslmode=require`. `DB_POSTGRES_HOST` is informational because the host is already included in the connection URL. The Vercel profile still accepts the legacy `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` variables as fallbacks.

`SPRING_PROFILES_ACTIVE=vercel` is set by the Docker image. Vercel supplies `PORT` (default 80); the Vercel profile binds to `0.0.0.0`. `SESSION_COOKIE_SECURE` defaults to `true`; do not turn it off on the public HTTPS deployment. `DB_POOL_MAX_SIZE` is optional and defaults to `2` per container. Increase it only after checking the database/provider connection limit and expected Vercel concurrency.

### Deploy

1. Create a Vercel project connected to this repository. Ensure the project uses the **Container** framework preset; `Dockerfile.vercel` selects it when Vercel detects the file.
2. Add the environment variables above in **Project Settings → Environment Variables**. Use a managed PostgreSQL database reachable from Vercel; never use localhost. Apply migration `V2__create_spring_session_tables.sql` through Flyway on startup. It creates only the Spring Session tables and does not drop existing tables or records.
3. Deploy from the project root:

   ```powershell
   npx vercel@latest login
   npx vercel@latest link
   npx vercel@latest deploy --prod
   ```

   Or push the connected branch to trigger a deployment:

   ```powershell
   git add Dockerfile.vercel vercel.json pom.xml README.md src
   git commit -m "Add Vercel container deployment"
   git push origin main
   ```

4. Verify the deployment URL returns the homepage (`/`) and call the public internship listing endpoint (`/api/internships`). Confirm login remains authenticated after a subsequent request and that the Vercel Cron request receives a successful response.

`vercel.json` runs the deadline-expiry endpoint daily at 18:30 UTC (00:00 Asia/Kolkata). The endpoint fails closed unless the `CRON_SECRET` bearer token is supplied. Vercel's HTTP Container Runtime uses the configured listening port for readiness; custom liveness probes are documented for Vercel Daemons, not HTTP container functions. Use `/` for deployment smoke checks.

The small per-container Hikari pool, short idle timeout, graceful shutdown, and JDBC session storage limit connection churn and ensure connections are returned/closed when Vercel sends `SIGTERM`. Prefer a PostgreSQL provider's pooled endpoint because every scaled container has its own pool. Verify the database's connection limits before increasing `DB_POOL_MAX_SIZE`.
