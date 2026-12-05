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

`DB_PASSWORD` is required. `DB_URL` and `DB_USERNAME` default to the local PostgreSQL settings shown above. If `DB_URL` is set to a non-PostgreSQL JDBC URL, startup stops with a clear configuration error. If PostgreSQL cannot be reached, startup fails with a connection error rather than silently using an in-memory database.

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
