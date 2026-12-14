# Daret Backend (`daretbe`)

Spring Boot 4.1.x backend for **Daret**, a Moroccan rotating-savings (tontine) application.
Contributions and payouts are tracked manually—no real payment processing is performed.

## Prerequisites

- Java 25
- Maven 3.9+
- PostgreSQL 15+ (local installation or Docker via `docker-compose.yml`)
- Docker (required for running Testcontainers integration tests)

## Database Setup

### Option 1: Local PostgreSQL

Create the database and user matching the local defaults (or override via environment variables):

```sql
CREATE USER daret WITH PASSWORD 'daret';
CREATE DATABASE daret_db OWNER daret;
```

### Option 2: Docker Compose (Optional)

```bash
docker compose up -d
```

Flyway owns the schema (`spring.jpa.hibernate.ddl-auto=validate`) and automatically applies `src/main/resources/db/migration/V1__init_schema.sql` on startup.

## Environment Variables

| Variable | Default | Description |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | `dev` | Active Spring profile (`dev` or `prod`) |
| `DB_HOST` | `localhost` | PostgreSQL host |
| `DB_PORT` | `5432` | PostgreSQL port |
| `DB_NAME` | `daret_db` | Database name |
| `DB_USER` | `daret` | Database username |
| `DB_PASSWORD` | `daret` | Database password |
| `JWT_SECRET` | *(dev fallback)* | Base64-encoded 256-bit HMAC secret (required in `prod`) |
| `JWT_EXPIRATION_MS` | `86400000` | Access token TTL in milliseconds |
| `CORS_ALLOWED_ORIGIN` | `http://localhost:4200` | Allowed frontend origin |

## Running the Application

```bash
mvn spring-boot:run
```

For production:

```bash
SPRING_PROFILES_ACTIVE=prod JWT_SECRET=<base64-256bit-key> mvn spring-boot:run
```

## API & Health Endpoints

- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs
- Actuator Health: http://localhost:8080/actuator/health

### Implemented Endpoints

- `POST /api/v1/auth/register` — Register a new user and receive a JWT
- `POST /api/v1/auth/login` — Authenticate and receive a JWT
- `POST /api/v1/groups` — Create a new Daret group (authenticated)
- `GET /api/v1/groups` — List groups owned by or including the current user (paginated)
- `GET /api/v1/groups/{id}` — Get a specific group (owner or member)

## Running Tests

```bash
mvn test
```

> Note: `GroupControllerIntegrationTest` uses Testcontainers and requires a running Docker daemon.
