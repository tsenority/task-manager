# Task Manager

A full-stack task management application with authenticated, per-user task tracking, a progress dashboard, and a containerized AWS production deployment.

## 1. Project overview

Task Manager lets users create an account, organize tasks by status and priority, and monitor progress from a dashboard. The application is built as a React frontend and Spring Boot REST API backed by MySQL.

**Live application:** [https://taskmanager-norbu.duckdns.org](https://taskmanager-norbu.duckdns.org)

## 2. Application features

- Register and sign in with email and password.
- Create, view, update, and delete personal tasks.
- Search and filter tasks by status and priority; sort and paginate results.
- Track due dates, overdue tasks, and high-priority items.
- View dashboard totals, completion rate, and task-status breakdown.
- Access task and dashboard APIs with a signed bearer token.

## 3. Technology stack

| Area | Technologies |
|---|---|
| Backend | Java 21, Spring Boot, Spring Security, Spring Data JPA, Maven |
| Frontend | React 19, React Router, Vite, JavaScript |
| Database | MySQL 8.4; H2 for backend tests |
| Authentication | Spring Security resource server, JWT (HS256), BCrypt password hashing |
| Runtime and hosting | Docker, Docker Compose, Amazon Linux 2023 EC2, Nginx, Let's Encrypt |
| CI/CD | GitHub Actions, Docker Hub, GitHub OIDC, AWS Systems Manager |

## 4. System architecture

```mermaid
flowchart LR
    Browser -->|HTTPS| Nginx["Host Nginx<br/>EC2"]
    Nginx -->|HTTP, 127.0.0.1:8081| Frontend["Frontend container"]
    Frontend -->|/api proxy| Backend["Spring Boot API"]
    Backend -->|JPA| MySQL["MySQL 8.4"]
    MySQL --- Volume["Persistent database volume"]
```

In production, Nginx terminates public TLS and forwards requests to the frontend container bound to the EC2 loopback interface. The frontend proxies API requests to the backend over the Compose network; the backend and database are not exposed as public host ports.

## 5. Project folder structure

```text
.
├── .github/workflows/       # CI and CD workflows
├── deployment/
│   ├── nginx/               # Reusable initial Nginx configuration
│   └── PRODUCTION.md        # EC2, HTTPS, operations, and rollback guide
├── frontend/
│   ├── src/                 # React application, API client, components, pages
│   ├── Dockerfile
│   └── package.json
├── src/
│   ├── main/java/           # Spring controllers, services, entities, security
│   ├── main/resources/      # Application configuration
│   └── test/                # Backend tests and H2 test configuration
├── compose.yaml             # Local Docker Compose stack
├── compose.prod.yaml        # Production image-based Compose stack
├── Dockerfile               # Backend image
├── AUTHENTICATION.md        # Authentication and API details
└── pom.xml                  # Maven configuration
```

## 6. Backend API endpoints

Registration and login are public. All task endpoints require `Authorization: Bearer <token>`.

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/auth/register` | Create an account |
| `POST` | `/api/auth/login` | Authenticate and receive an access token |
| `GET` | `/api/tasks` | List the signed-in user's tasks; supports `search`, `status`, `priority`, `sortBy`, `direction`, `page`, and `size` |
| `GET` | `/api/tasks/statistics` | Return task totals and progress statistics |
| `POST` | `/api/tasks` | Create a task |
| `GET` | `/api/tasks/{taskId}` | Retrieve a task owned by the signed-in user |
| `PUT` | `/api/tasks/{taskId}` | Update an owned task |
| `DELETE` | `/api/tasks/{taskId}` | Delete an owned task |

Task statuses are `TODO`, `IN_PROGRESS`, and `COMPLETED`; priorities are `LOW`, `MEDIUM`, and `HIGH`. Listing defaults to 20 results per page and supports up to 100. See [`AUTHENTICATION.md`](AUTHENTICATION.md) for request details and validation behavior.

## 7. Database entities and relationships

- **User** stores account identity and a BCrypt-hashed password.
- **Task** stores title, description, status, priority, optional due date, and creation timestamp.
- Each task belongs to one user. Task operations are scoped to the authenticated user's ID; users cannot access another user's tasks through the API.

## 8. Authentication and JWT security

Passwords are hashed with BCrypt. Successful login returns a signed HS256 JWT with issuer `task-manager`, audience `task-manager-api`, and a 15-minute lifetime. The API validates the signature, issuer, audience, required expiration, timestamp, and user ID subject. Requests are stateless and protected endpoints use bearer-token authentication.

The signing key is supplied through `JWT_SECRET`; use a unique, sufficiently strong value and never commit it. The application does not currently implement refresh tokens, password recovery, or email verification.

## 9. Local development setup

### Run the complete stack with Docker Compose

Prerequisites: Docker Engine with the Compose plugin.

1. Copy `.env.example` to `.env` and replace the placeholder values.
2. Start the stack:

   ```sh
   docker compose up --build -d
   ```

3. Open [http://localhost:8081](http://localhost:8081).
4. Stop the application with `docker compose down`. The MySQL data volume is retained; use `docker compose down -v` only when intentionally deleting local database data.

### Run the backend directly

The backend needs a reachable MySQL database and the same required secret values. Configure `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` for that database, then run:

```sh
./mvnw spring-boot:run
```

On Windows, use `mvnw.cmd spring-boot:run`. The API listens on port `8080` by default.

## 10. Required environment variables

| Variable | Required | Purpose |
|---|---|---|
| `JWT_SECRET` | Yes | JWT signing key |
| `DB_PASSWORD` | Yes for Compose/backend | MySQL application-user password |
| `MYSQL_ROOT_PASSWORD` | Yes for Compose MySQL | MySQL root password |
| `DB_URL` | No | JDBC URL; defaults to local MySQL database `task_manager` |
| `DB_USERNAME` | No | Database username; defaults to `root` |
| `CORS_ALLOWED_ORIGINS` | No locally; required by production Compose | Comma-separated exact browser origins |
| `PORT` | No | Backend HTTP port; defaults to `8080` |

The frontend's `VITE_API_BASE_URL` can be set when configuring a separate frontend/API origin; otherwise it uses the application's same-origin API routing. Production image tags are controlled by `BACKEND_IMAGE_TAG` and `FRONTEND_IMAGE_TAG` in `.env.prod`. Never put real credentials in tracked files.

## 11. Docker and Docker Compose setup

`compose.yaml` builds the frontend and backend images locally and runs MySQL 8.4 with a persistent `mysql_data` volume. The frontend is published on `127.0.0.1:8081`; backend and MySQL are reachable only within their Compose networks.

```sh
docker compose up --build -d
docker compose ps
docker compose logs -f backend
```

Production uses [`compose.prod.yaml`](compose.prod.yaml), which pulls commit-tagged images and preserves the MySQL service and volume. Detailed server setup is in [`deployment/PRODUCTION.md`](deployment/PRODUCTION.md).

## 12. Backend and frontend testing

Run backend tests and package verification with the Maven wrapper:

```sh
./mvnw --batch-mode verify
```

The test profile uses H2 and does not require production database credentials or a production JWT secret.

Run frontend tests and build:

```sh
cd frontend
npm ci
npm test
npm run build
```

## 13. AWS EC2 production architecture

The production host is an Amazon Linux 2023 EC2 instance running the frontend, Spring Boot backend, and MySQL under Docker Compose. Host Nginx proxies traffic to `127.0.0.1:8081` and Certbot-managed Let's Encrypt certificates provide HTTPS. DuckDNS maps `taskmanager-norbu.duckdns.org` to the instance's public IPv4 address. The MySQL container uses a persistent Docker volume.

See [`deployment/PRODUCTION.md`](deployment/PRODUCTION.md) for DNS, security-group, Nginx, certificate renewal, verification, troubleshooting, and rollback instructions.

## 14. GitHub Actions CI/CD workflow

CI runs the backend and frontend jobs independently for pull requests targeting `main` and pushes to `main`. CD runs only after successful CI for a push to `main`; it publishes immutable commit-SHA Docker tags and deploys through AWS OIDC and Systems Manager.

```mermaid
flowchart LR
    PR["Pull request to main"] --> CI["CI: backend tests/package<br/>frontend tests/build"]
    Push["Push to main"] --> CI
    CI -->|Successful push run| Publish["Build and publish<br/>SHA-tagged images"]
    Publish --> OIDC["GitHub OIDC<br/>temporary AWS credentials"]
    OIDC --> SSM["AWS Systems Manager<br/>deploy on EC2"]
    SSM --> Verify["Backend readiness<br/>and public HTTPS checks"]
```

Production image tags are persisted in `.env.prod` only after deployment readiness succeeds. Deployment and rollback preserve the database, production environment values, host Nginx, and HTTPS certificates. Docker Hub credentials and AWS OIDC role configuration are managed outside the repository; see the production guide before configuring a deployment.

## 15. Live application

Visit **[https://taskmanager-norbu.duckdns.org](https://taskmanager-norbu.duckdns.org)**.

## 16. AI-assisted development workflow

AI assistance was used for scoped implementation and documentation tasks. Changes were grounded in the existing code and configuration, then checked against the project using targeted tests, builds, workflow validation, and Git diff checks. AI suggestions are not treated as a substitute for reviewing changes or validating behavior.

## 17. Known limitations and future improvements

- Authentication currently uses short-lived access tokens without refresh, password recovery, or email verification.
- Accounts and tasks are single-user scoped; task sharing and collaboration are not implemented.
- Production uses a single EC2 instance and its public IPv4 address; this is not a highly available or autoscaling architecture.
- Useful future work could include token refresh and account recovery, database migrations, additional API integration tests, and a redundant production deployment.
