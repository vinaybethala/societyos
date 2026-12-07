# SocietyOS

**SocietyOS** is a production-style apartment and gated-community management backend built with **Java 21**, **Spring Boot 3**, **Spring Security (JWT + RBAC)**, **Spring Data JPA**, **MySQL 8**, **Flyway**, **Spring Mail**, **Scheduled Jobs**, **Testcontainers**, and **Docker**.

---

## System Architecture

```mermaid
flowchart LR
    Client["Web / Mobile / Swagger UI"] -->|HTTP + JWT Bearer| Security["Spring Security Filter Chain\n(JwtAuthenticationFilter + RBAC)"]
    Security --> Controllers["REST Controllers\n(Auth, Society, Billing, Complaints, Visitors, Dashboard)"]
    Controllers --> Services["Transactional Service Layer\n(Idempotency, State Machines, @Version Locking)"]
    Schedulers["@Scheduled Jobs\n(Monthly Billing, Overdue Check, SLA Escalation)"] --> Services
    Services --> Repos["Spring Data JPA Repositories\n(@EntityGraph N+1 Prevention)"]
    Repos --> MySQL[("MySQL 8\n(Flyway V1-V3)")]
    Services -->|@Async ThreadPool| MailService["EmailNotificationService"]
    MailService -->|SMTP| MailHog["MailHog / SMTP Server"]
```

---

## Database Schema & ER Diagram

All tables are versioned via Flyway migrations (`src/main/resources/db/migration/V1__init_schema.sql` through `V3__visitor_nullable_approver.sql`) with Hibernate set to `ddl-auto: validate`.

- Full Mermaid ER Diagram & Constraint Details: [docs/ERD.md](docs/ERD.md)
- Phase-by-Phase Design Decisions & Interview Notes: [docs/LEARNING_NOTES.md](docs/LEARNING_NOTES.md)

---

## Core Modules & Engineering Highlights

| Module | Key Capabilities & Engineering Safeguards |
|---|---|
| **Auth & RBAC** | Stateless JWT (`JJWT 0.12.x`), BCrypt password hashing, `ROLE_ADMIN`, `ROLE_RESIDENT`, `ROLE_SECURITY`, configurable `AdminUserSeeder`. |
| **Society & Vendors** | Blocks, Flats, Owner/Tenant occupancy (`VACANT`/`OCCUPIED` state sync), Vendor CRUD with soft-deletion and computed ratings. |
| **Maintenance Billing** | Plan tariffs per flat type; **idempotent** monthly billing (`@Scheduled` + DB unique constraint `(flat_id, billing_month)` + code check); mock payments with `Idempotency-Key` header & `@Version` optimistic locking; single-application overdue late fees; collection & defaulter reports. |
| **Complaints & SLA** | Priority-driven SLA deadlines (`EMERGENCY 2h`, `HIGH 4h`, `MEDIUM 24h`, `LOW 72h`); validated `EnumSet` state machine (`OPEN -> ASSIGNED -> IN_PROGRESS -> RESOLVED -> CLOSED`); append-only `complaint_history` audit table; `@Scheduled` SLA breach escalation + admin email alert; 1–5 resolution rating. |
| **Visitor Management** | `SecureRandom` one-time pass codes (`VIS-XXXXXX`); gate verification rejecting wrong-flat, expired, unapproved, or already-used passes; walk-in approval workflow (`PENDING_APPROVAL -> PRE_APPROVED/REJECTED`); multi-filter paginated logs. |
| **Async Notifications & Dashboards** | Bounded `ThreadPoolTaskExecutor` (`@Async`) dispatching emails on invoice generation, payment receipt, complaint updates, SLA breach, and visitor arrival; Admin & Resident read dashboards using SQL aggregates. |

---

## Tech Stack

- **Language & Framework:** Java 21, Spring Boot 3.3.5, Maven
- **Data & Migrations:** Spring Data JPA (Hibernate 6), MySQL 8, Flyway
- **Security & Validation:** Spring Security 6, JJWT 0.12.6, Jakarta Bean Validation, `@RestControllerAdvice`
- **Docs & Testing:** springdoc-openapi (Swagger UI), JUnit 5, Mockito, MockMvc, Testcontainers (MySQL 8), JaCoCo
- **Infra & CI:** Multi-stage Dockerfile, Docker Compose (App + MySQL 8 + MailHog), GitHub Actions

---

## Getting Started

### Option 1: Run Everything with Docker Compose (Recommended)

```bash
# 1. Start MySQL 8, MailHog, and SocietyOS App (with demo data seeded)
docker compose up --build
```

Once started:
- **API Base URL:** `http://localhost:8080/api/v1`
- **Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **MailHog Web UI (inspect async emails):** `http://localhost:8025`

### Option 2: Run Locally with Maven

1. Ensure MySQL 8 is running on `localhost:3306` (default DB: `societyos`, user/pass: `root`/`root`, overridable via `.env` / environment variables; see `.env.example`).
2. Start MailHog locally (optional, or set `MAIL_ENABLED=false`):
   ```bash
   docker run -d --name mailhog -p 1025:1025 -p 8025:8025 mailhog/mailhog:v1.0.1
   ```
3. Run with demo data enabled:
   ```bash
   SEED_DEMO_ENABLED=true mvn spring-boot:run
   ```
   *(On Windows PowerShell: `$env:SEED_DEMO_ENABLED="true"; mvn spring-boot:run`)*

---

## Default Seeded Demo Accounts

When `SEED_ADMIN_ENABLED=true` and `SEED_DEMO_ENABLED=true` (enabled automatically in `docker-compose.yml`):

| Role | Email / Username | Password | Notes |
|---|---|---|---|
| **ADMIN** | `admin@societyos.com` / `admin` | `Admin@123` | Full society administration |
| **RESIDENT** | `resident@societyos.com` / `resident` | `Resident@123` | Owner of `Tower A`, Flat `A-101` |
| **SECURITY** | `security@societyos.com` / `security` | `Security@123` | Gate 1 Security Guard |

---

## Running Tests & Coverage

All unit and integration tests run out-of-the-box with zero external setup:
```bash
mvn test
```
- **Testcontainers MySQL 8 Test:** `MySqlFlywayIntegrationTest` runs automatically whenever Docker is available (including in GitHub Actions CI) and skips gracefully when Docker is stopped.
- **JaCoCo Coverage Report:** Generated at `target/site/jacoco/index.html` after `mvn test`.

---

## API Overview & Interactive HTTP Collection

Import or run requests directly from [docs/societyos.http](docs/societyos.http) (VS Code REST Client / IntelliJ HTTP Client) or use Swagger UI at `/swagger-ui.html`.

| Module | Endpoints | Roles |
|---|---|---|
| **Auth & Users** | `POST /auth/register`, `POST /auth/login`, `GET /auth/me`, `GET /users` | Public / Auth / `ADMIN` |
| **Blocks & Flats** | `CRUD /blocks`, `CRUD /flats`, `GET /flats/block/{blockId}` | `ADMIN` (write) / All (read) |
| **Residents & Vendors** | `POST /residents/assign`, `PATCH /residents/{id}/move-out`, `GET /residents/my-flats`, `CRUD /vendors` | `ADMIN` / `RESIDENT` |
| **Billing & Reports** | `POST /billing-plans`, `POST /invoices/generate-monthly`, `GET /invoices/my-invoices`, `POST /invoices/{id}/pay`, `GET /reports/collections`, `GET /reports/defaulters` | `ADMIN` / `RESIDENT` |
| **Complaints & SLA** | `POST /complaints`, `PATCH /complaints/{id}/assign`, `PATCH /complaints/{id}/status`, `POST /complaints/{id}/rate`, `GET /complaints/{id}/history`, `POST /complaints/escalate-breached` | `ADMIN` / `RESIDENT` |
| **Visitors** | `POST /visitors/pre-approve`, `POST /visitors/verify-and-checkin`, `PATCH /visitors/{id}/check-out`, `POST /visitors/walk-in`, `PATCH /visitors/{id}/decision`, `GET /visitors` | `RESIDENT` / `SECURITY` / `ADMIN` |
| **Dashboards** | `GET /dashboard/admin`, `GET /dashboard/resident` | `ADMIN` / `RESIDENT` |

---

## Screenshots (Placeholders)

> Add captured screenshots in `docs/screenshots/` after running `docker compose up`:

- **Swagger UI (`http://localhost:8080/swagger-ui.html`)**: `![Swagger UI](docs/screenshots/swagger-ui.png)`
- **MailHog Captured Async Emails (`http://localhost:8025`)**: `![MailHog Emails](docs/screenshots/mailhog-emails.png)`
- **Admin Dashboard JSON Response**: `![Admin Dashboard](docs/screenshots/admin-dashboard.png)`
