# Authentication API

## Configuration

The application requires a securely generated, standard Base64-encoded `JWT_SECRET` containing at least 32 random bytes. There is no application fallback: startup fails if the variable is missing, malformed, or too short. Generate and set one per environment; do not commit it or print it to logs.

In PowerShell, generate a fresh secret for the current terminal session:

```powershell
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
$rng.Dispose()
```

Non-secret token settings in `application.properties` use issuer `task-manager`, audience `task-manager-api`, a 15-minute expiration, and zero seconds of clock skew. The token subject is the positive database user ID. Only HS256 is accepted. Tests use a separate test-only signing key and never require a developer's production key.

The existing database settings remain available as `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`; `PORT` optionally changes the default server port.

## Endpoints and token use

- `POST /api/auth/register` is public. It accepts `username`, `email`, and `password`, and returns `201 Created` with only the new user's id, username, and email.
- `POST /api/auth/login` is public. It accepts `username` and `password`, and returns `200 OK` with the existing safe profile fields plus `accessToken`, `tokenType: "Bearer"`, and `expiresIn` seconds. Invalid credentials return a generic `401 Unauthorized`.
- All task operations require the bearer token: `GET /api/tasks`, `POST /api/tasks`, `GET /api/tasks/{taskId}`, `PUT /api/tasks/{taskId}`, and `DELETE /api/tasks/{taskId}`.
- `GET /api/tasks` supports optional `search`, `status`, `priority`, `sortBy`, `direction`, `page`, and `size` query parameters. Search is a case-insensitive substring match against title or description (maximum 100 characters); blank search is ignored. Status and priority values are case-insensitive enum names. `sortBy` accepts `title`, `createdAt`, or `dueDate`; `direction` accepts `asc` or `desc`. Defaults are page `0`, size `20` (maximum `100`), `createdAt desc`, with ID as a deterministic tie-breaker. Due dates with no value sort last in either direction. Invalid query parameters return ProblemDetail `400 Bad Request`.
- Task list responses now use a page object with `content`, `page`, `size`, `totalElements`, `totalPages`, `numberOfElements`, `first`, and `last`. This replaces the previous bare array response.
- `GET /api/tasks/statistics` returns the authenticated user's task counts across all their tasks (independent of list pagination): `totalTasks`, `completedTasks`, `pendingTasks` (`TODO`), `inProgressTasks`, `overdueTasks`, `highPriorityTasks`, and `completionRate`. Overdue means a due date strictly before the current UTC date and a status other than `COMPLETED`; tasks without due dates are not overdue. High priority counts all `HIGH` tasks. Completion rate is the percentage of completed tasks out of total tasks, rounded to two decimal places using `HALF_UP`; users with no tasks receive zero counts and `0.00`.
- Send the access token in `Authorization: Bearer <accessToken>`. Missing, malformed, tampered, expired, wrong-issuer, wrong-audience, or invalid-subject tokens return `401 Unauthorized`. Security errors use ProblemDetail with an empty `fieldErrors` array and include the appropriate `WWW-Authenticate` header.
- The previous `/api/users/{userId}/tasks` routes have been removed. Task ownership is always derived from the validated token subject; no client-supplied user ID is accepted. A task owned by another user is reported as `404 Not Found`.

## React frontend sessions

The React frontend sends registration and login requests through its Fetch API client using `VITE_API_BASE_URL`. After login, it keeps the access token and user state in memory only; reloading the page ends the client session and requires logging in again. The session expires using the login response's `expiresIn` value, and protected API requests made through the authenticated client attach the bearer token only to the configured backend API. Registration creates the account but does not sign the user in.

Passwords must be at least 8 Unicode characters and no more than 72 UTF-8 bytes during registration. They are never trimmed or normalized; BCrypt hashes are stored and never returned. Usernames are trimmed but not case-normalized. Emails are trimmed and lowercased with `Locale.ROOT`.

CORS allows the React development origin `http://localhost:5173` to make task API requests with `Authorization` and `Content-Type` headers. Preflight OPTIONS requests are supported. Cookie credentials are not used.

## Starting and manually testing

Set `JWT_SECRET` in the same terminal, configure `DB_URL`/`DB_USERNAME`/`DB_PASSWORD` for a reachable MySQL database if the local defaults do not apply, then run:

```powershell
.\mvnw.cmd spring-boot:run
```

Register and log in:

```powershell
curl.exe -i -H "Content-Type: application/json" -d "{\"username\":\"alice\",\"email\":\"alice@example.com\",\"password\":\"correct horse battery\"}" http://localhost:8080/api/auth/register
curl.exe -i -H "Content-Type: application/json" -d "{\"username\":\"alice\",\"password\":\"correct horse battery\"}" http://localhost:8080/api/auth/login
```

Copy `accessToken` from the login response and use it for task requests:

```powershell
curl.exe -i -H "Authorization: Bearer <accessToken>" http://localhost:8080/api/tasks
curl.exe -i -H "Authorization: Bearer <accessToken>" -H "Content-Type: application/json" -d "{\"title\":\"Review sprint backlog\"}" http://localhost:8080/api/tasks
```

Tokens expire after 15 minutes and must be replaced by logging in again. Refresh tokens, roles, password recovery, and account-level token revocation are not part of this API.

## Swagger UI

OpenAPI JSON and Swagger UI are disabled unless the `dev` Spring profile is active. In IntelliJ, open **Run > Edit Configurations**, select the Task Manager application configuration, and set **Active profiles** to `dev`. Alternatively, add `-Dspring.profiles.active=dev` to the run configuration's VM options. Start the application with the same required `JWT_SECRET` and database settings, then visit `http://localhost:8080/swagger-ui/index.html`; the JSON specification is at `http://localhost:8080/v3/api-docs`.

Use the public registration and login operations in the Authentication group. Copy the `accessToken` value returned by login, choose **Authorize**, and paste the token without the `Bearer` prefix to try JWT-protected task operations. Swagger UI does not persist authorization between page loads. Do not use shared or production credentials in the UI. The `prod` profile disables both Swagger UI and OpenAPI JSON.
