# Daret

**Daret** is a web application that digitalizes the Moroccan *daret* (also known as *tontine*): a group of people each contribute a fixed amount every month, and each month the full pot goes to one member, until everyone has received it once.

This project is built to practice and showcase full-stack skills with **Java 25 / Spring Boot** and **Angular 21**.

> Daret does not handle real payments. Contributions are declared by members and confirmed manually by the group organizer, just like in a real daret.

<!-- Add a screenshot of the dashboard here -->
<!-- ![Dashboard](docs/screenshots/dashboard.png) -->

---

## Features

- **Authentication**: register and login with JWT
- **Groups**: create a daret (name, monthly amount, number of members, start date)
- **Invitations**: join a group with an invite code, leave or remove members before the start
- **Rounds**: start a group with a random or manual payout order; one round is generated per month
- **Contributions**: members declare a payment, the organizer confirms or rejects it; late payments are detected automatically
- **Round closing**: the organizer closes a round once every contribution is confirmed; the next round starts, and the group completes after the last one
- **Dashboard**: total saved, monthly progress, next payment or payout, groups overview, recent transactions
- **Notifications**: in-app notifications driven by domain events, plus scheduled payment reminders

---

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 25, Spring Boot, Spring Web, Spring Data JPA, Spring Security (JWT), Validation, Flyway, MapStruct, Lombok, springdoc-openapi |
| Database | PostgreSQL |
| Frontend | Angular 21 (standalone components, signals), TypeScript, SCSS |
| Testing | JUnit 5, Mockito, Testcontainers, Angular unit tests |
| DevOps | Docker, Docker Compose, GitHub Actions, Mailpit (local SMTP) |

---

## Architecture

### Backend (`Daret-BE`): layered architecture

```
org.exemple.daretbe
 ├── config        security, CORS, OpenAPI, JWT properties
 ├── controller    REST controllers (/api/v1)
 ├── service       business logic (interfaces + implementations)
 ├── repository    Spring Data JPA repositories
 ├── entity        JPA entities
 ├── dto           request/response records
 ├── mapper        MapStruct mappers
 ├── exception     custom exceptions + global handler (RFC 7807 ProblemDetail)
 └── security      JWT filter, user details
```

Key choices:

- The database schema is owned by **Flyway** migrations (`ddl-auto=validate`).
- Side effects such as notifications are decoupled through **domain events** (`ApplicationEventPublisher`, `@TransactionalEventListener` after commit).
- Money is always `BigDecimal` / `NUMERIC(12,2)`; time-dependent logic uses an injected `Clock`.
- Authorization (organizer vs member) is enforced in the service layer.

### Frontend (`Daret-FE`): Domain-Driven Design

```
src/app
 ├── core        app shell, interceptors, guards, config
 ├── shared      reusable UI components, pipes (no business rules)
 └── features/<bounded-context>/
      ├── domain          entities, value objects (e.g. Money), ports
      ├── application     use cases, facades with signals
      ├── infrastructure  HTTP adapters implementing the ports
      └── presentation    pages and components
```

Dependency rules (dependencies point inward only):

- `domain` imports nothing from Angular or from other layers
- `application` depends only on `domain`
- `infrastructure` implements `domain` ports
- `presentation` talks only to `application`

Bounded contexts: `identity`, `groups`, `rounds`, `contributions`, `notifications`, `dashboard`.

---

## Getting started

### Prerequisites

- Java 25 and Maven 3.9+
- Node.js (LTS) and npm
- PostgreSQL (or Docker)
- Docker (optional, required for Testcontainers and the one-command setup)

### Option 1: run everything with Docker

```bash
cp .env.example .env      # then edit the values (DB password, JWT secret)
docker compose up --build
```

| Service | URL |
|---|---|
| Frontend | http://localhost:8081 |
| Backend API | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Mailpit (emails) | http://localhost:8025 |

### Option 2: run locally without Docker

**1. Database**

```sql
CREATE DATABASE daret_db;
```

**2. Backend**

```bash
cd Daret-BE
# configure DB credentials via environment variables or application-dev.yml
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

The API starts on http://localhost:8080 and Flyway creates the schema automatically.

**3. Frontend**

```bash
cd Daret-FE
npm ci
npm start
```

The app is served on http://localhost:4200 and talks to the backend at `http://localhost:8080/api/v1`.

---

## Configuration

Main environment variables (see `.env.example`):

| Variable | Description |
|---|---|
| `DB_URL` | JDBC URL of the PostgreSQL database |
| `DB_USER` / `DB_PASSWORD` | Database credentials |
| `JWT_SECRET` | Secret used to sign JWT tokens (use a long random value) |
| `CORS_ALLOWED_ORIGIN` | Frontend origin allowed by the API |

Never commit real secrets.

---

## Running the tests

```bash
# Backend (unit + integration tests, Docker required for Testcontainers)
cd Daret-BE
mvn verify

# Frontend
cd Daret-FE
npm test
npm run lint
npm run build
```

---

## API documentation

Interactive documentation is available through Swagger UI at `/swagger-ui.html` and the OpenAPI spec at `/api-docs` when the backend is running.

Main endpoint groups (all under `/api/v1`):

| Area | Examples |
|---|---|
| Auth | `POST /auth/register`, `POST /auth/login` |
| Groups | `POST /groups`, `GET /groups/mine`, `POST /groups/join`, `POST /groups/{id}/start` |
| Rounds | `GET /groups/{id}/rounds`, `GET /groups/{id}/rounds/current`, `POST /rounds/{id}/close` |
| Contributions | `POST /contributions/{id}/declare`, `/confirm`, `/reject` |
| Dashboard | `GET /me/dashboard` |
| Notifications | `GET /notifications`, `GET /notifications/unread-count`, `POST /notifications/read-all` |

---

## Project structure

```
.
├── Daret-BE/               Spring Boot backend
├── Daret-FE/               Angular frontend
├── docs/                   design references and screenshots
├── docker-compose.yml
├── .env.example
└── .github/workflows/      CI pipelines
```

---

## Roadmap

- [x] Groups, invitations and membership
- [x] Rounds generation and payout order
- [x] Contributions workflow and round closing
- [x] Dashboard API
- [x] In-app notifications and reminders
- [ ] Docker setup and CI pipelines
- [ ] End-to-end tests (Playwright)
- [ ] Refresh tokens and secure logout
- [ ] Email notifications
- [ ] Real-time updates (Server-Sent Events)
- [ ] Arabic translation and RTL support

---

## Author

**<Your name>**: [GitHub](https://github.com/<your-user>) · [LinkedIn](<your-linkedin-url>)

## License

This project is for learning and portfolio purposes. Add a license of your choice (for example MIT) if you plan to share the code.
