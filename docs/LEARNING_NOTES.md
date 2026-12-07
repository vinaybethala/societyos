# SocietyOS - Engineering & Interview Learning Notes

---

## Phase 1: Project Setup, Database Schema, and JWT Role-Based Access Control (RBAC)

### 1. What Was Built and Key Design Decisions

#### A. Database Schema Architecture & Flyway Migrations
- **Decision:** Used **Flyway** (`V1__init_schema.sql` and `V2__seed_initial_data.sql`) with Hibernate's `ddl-auto=validate` instead of `update` or `create-drop`.
  * **Why:** In production environments, `ddl-auto=update` can corrupt production schemas, drop columns unintentionally, fail silently on complex constraints, or cause race conditions when multiple application instances start concurrently. Flyway ensures that schema evolution is version-controlled, auditable, deterministic, and repeatable across local development, CI/CD pipelines, staging, and production.
  * **Alternative considered:** Liquibase (uses XML/YAML/JSON/SQL changelogs). Flyway was chosen because raw SQL migrations are transparent, easy to inspect, and directly testable against MySQL.

- **Baseline Schema Invariants:**
  * **Idempotent Invoicing constraint:** Defined a unique composite constraint `uk_invoices_flat_billing_month UNIQUE (flat_id, billing_month)`. Even if two billing threads execute simultaneously, the database enforces that a flat cannot receive two invoices for the same month.
  * **Idempotent Payment constraint:** Defined `uk_payments_idempotency_key UNIQUE (idempotency_key)` to guarantee payments are processed at most once.
  * **Optimistic Locking:** Added `version BIGINT NOT NULL DEFAULT 0` to `invoices` and `complaints` to handle concurrent state modifications without deadlock-prone pessimistic locks.

#### B. Stateless JWT Authentication & Spring Security Architecture
- **Decision:** Stateless authentication using signed JSON Web Tokens (JJWT 0.12.x HMAC-SHA256) and `SessionCreationPolicy.STATELESS`.
  * **Why:** Traditional session-based authentication stores session state in server memory (e.g., `HttpSession`), which makes horizontal scaling difficult without sticky sessions or distributed session caches (like Redis). A signed JWT contains the user identity, roles, and expiration date self-contained within its payload, enabling completely stateless horizontal scalability.
  * **Alternative considered:** Spring Session with Redis. While excellent for distributed stateful sessions, JWT avoids external infrastructure dependencies for authentication while keeping API endpoints standard for mobile and web clients.

- **Role-Based Access Control (RBAC):**
  * Configured `@EnableMethodSecurity` and `hasRole('ADMIN')` on administrative endpoints (`/api/v1/users`).
  * Used `SecurityUtils` to guarantee that current user identity and permissions are strictly read from the verified `SecurityContext` / JWT claims, never trusted from client request parameters.

- **DTOs as Java Records:**
  * **Why:** Records provide immutable data carriers with concise syntax, automatic implementations of `equals()`, `hashCode()`, and `toString()`. Entity models are never exposed directly to prevent security leaks (e.g., password hashes, internal DB IDs, or over-fetching).

- **Centralized Error Handling (`@RestControllerAdvice`):**
  * Catches `MethodArgumentNotValidException`, `BadCredentialsException`, `AccessDeniedException`, and custom domain exceptions (`ResourceNotFoundException`, `ConflictException`, `BadRequestException`) returning a unified `ErrorResponse` record with timestamps, HTTP status, and field-level validation maps.

---

### 2. Five Likely Interview Questions with Model Answers

#### Q1: Why do we disable CSRF protection when building a stateless REST API with JWT?
> **Answer:** Cross-Site Request Forgery (CSRF) exploits how browsers automatically attach cookies to cross-origin requests. In our architecture, the client stores the JWT in client storage (e.g., memory or application storage) and explicitly transmits it via the `Authorization: Bearer <token>` HTTP header. Browsers **never** automatically attach custom `Authorization` headers to cross-origin requests. Since no ambient session cookie is used to authorize the request, CSRF attacks are fundamentally impossible, making CSRF tokens redundant and safe to disable (`csrf.disable()`).

#### Q2: What is the difference between Authentication and Authorization in Spring Security, and where in the FilterChain does each occur?
> **Answer:**
> - **Authentication** answers *"Who are you?"* (verifying credentials such as username/password or token signature).
> - **Authorization** answers *"What are you allowed to do?"* (verifying permissions or roles against the requested resource).
>
> In our filter chain:
> 1. `JwtAuthenticationFilter` intercepts the request before `UsernamePasswordAuthenticationFilter`, parses and cryptographically validates the token signature, and sets the authenticated `UserPrincipal` into `SecurityContextHolder`.
> 2. Downstream authorization checks (configured via `SecurityFilterChain.authorizeHttpRequests` and `@PreAuthorize` method security interceptors) inspect the `GrantedAuthority` collection on the principal to allow or deny access (returning `403 Forbidden` if missing required roles).

#### Q3: How does BCrypt hashing work, and why should we never use SHA-256 or MD5 for passwords?
> **Answer:** Fast hashing algorithms like MD5 or SHA-256 are designed for speed and checksumming data streams; attackers using GPUs can compute billions of SHA-256 hashes per second using precomputed rainbow tables or brute-force dictionaries.
>
> **BCrypt** is an adaptive cryptographic key derivation function based on the Blowfish cipher. It includes:
> 1. An **automatic salt** (16 bytes) embedded directly in the hash string to prevent rainbow table attacks.
> 2. A **configurable work factor (cost)**: with a cost of 10, the algorithm performs $2^{10} = 1024$ iterations, intentionally slowing down brute-force attacks while remaining negligible for a legitimate single login attempt (~50-100ms).

#### Q4: Why should we use Flyway database migrations instead of Hibernate's `spring.jpa.hibernate.ddl-auto=update` in production?
> **Answer:**
> - `ddl-auto=update` cannot handle complex schema modifications (e.g., renaming columns, data backfills, converting column types, modifying foreign keys).
> - It does not track schema version history across different environments, leading to schema drift between developer machines, staging, and production.
> - Multiple application instances restarting at once can attempt simultaneous `ALTER TABLE` statements, resulting in deadlocks or schema corruption.
>
> Flyway records every applied migration in a `flyway_schema_history` table with a checksum and execution timestamp. It executes migrations sequentially in transactional blocks, ensuring reproducible database deployments.

#### Q5: What is the N+1 problem in Spring Data JPA and how does `@EntityGraph` or `JOIN FETCH` resolve it?
> **Answer:** The N+1 problem occurs when fetching an entity with lazy relationships. For example, querying 10 users (`1` query) and subsequently iterating over their roles causes Hibernate to issue `N` additional queries (one per user) to fetch the roles from the `user_roles` table: $1 + 10 = 11$ queries.
>
> We resolve this using `@EntityGraph(attributePaths = {"roles"})` or JPQL `JOIN FETCH u.roles`, which instructs Hibernate to execute a single SQL query using an `INNER JOIN` or `LEFT OUTER JOIN`, loading the user and their associated roles in one round-trip to the database.

---

### 3. Core Concepts to Revise for Interviews
- **JWT Token Lifecycle:** Token structure (Header.Payload.Signature), signing keys (HMAC-SHA256 vs RSA), token expiration, revocation strategies (token blacklisting vs short TTL + refresh tokens).
- **Spring Security Filter Chain:** `OncePerRequestFilter`, `SecurityContextHolder`, `AuthenticationManager`, `AuthenticationProvider`, `UserDetailsService`.
- **Database Indexing:** B-Tree index structure, composite indexes (e.g. `(flat_id, billing_month)`), index cardinality, and avoiding index misses.
- **REST Best Practices:** Proper HTTP status codes (`201 Created` for resource creation, `400` for validation, `401` for unauthenticated, `403` for forbidden, `409` for duplicate unique constraints).


---

## Phase 2: Society Structure (Blocks, Flats, Residents) and Vendor Management

### 1. What Was Built and Key Design Decisions

#### A. Domain Model & Relational Hierarchy (Blocks -> Flats -> Residents)
- **Decision:** Designed unidirectional `@ManyToOne(fetch = FetchType.LAZY)` associations from `Flat -> Block` and `Resident -> User`, `Resident -> Flat`, avoiding bidirectional `@OneToMany` collections inside `Block` and `Flat`.
  * **Why:** Bidirectional `@OneToMany` collections (e.g. `block.getFlats()`) often cause accidental out-of-memory errors when loading thousands of flats, trigger cascading updates unintentionally, and lead to circular reference serialization loops in REST controllers (`StackOverflowError`). Unidirectional `@ManyToOne` maps foreign keys cleanly and queries are driven through repository methods with explicit pagination (`Pageable`).
  * **Alternative considered:** Bidirectional mappings with `@JsonManagedReference` / `@JsonBackReference`. While viable, keeping entities unidirectional and returning strict DTO records completely decouples the database structure from the API contract.

#### B. Flat Occupancy State Machine & Transactional Invariants
- **Decision:** The occupancy status of a flat (`VACANT` vs `OCCUPIED`) is automatically synchronized inside transactional boundaries during resident lifecycle events:
  * When `assignResident(...)` is invoked: Flat status is atomically updated to `OCCUPIED`.
  * When `recordMoveOut(...)` is invoked: Resident status is changed to `MOVED_OUT`. The service executes an existential check `residentRepository.existsByFlatIdAndStatus(flatId, ACTIVE)`. If no other active residents occupy the flat, flat status atomically reverts to `VACANT`.
  * **Why:** Prevents data anomalies where a flat is marked occupied without active residents, or marked vacant while residents still live there.

#### C. Vendor Management & Soft-Deletion
- **Decision:** Implemented soft-deletion for vendors by transitioning `VendorStatus` to `INACTIVE` rather than executing physical `DELETE` SQL statements.
  * **Why:** In gated-community ecosystems, vendors are assigned to historical complaints, repair tickets, and billing audits. A hard SQL `DELETE` either violates foreign key constraints (`ON DELETE RESTRICT`) or cascades and wipes out historical complaint audits. Soft-deactivation retains audit integrity while preventing future task assignments.
- **Decision:** Used `BigDecimal` for `averageRating` (`precision = 3, scale = 2`) and monetary values.
  * **Why:** Primitive `float` and `double` use binary IEEE-754 floating-point representations that suffer from rounding errors (e.g. `0.1 + 0.2 = 0.30000000000000004`). `BigDecimal` provides exact decimal representation required in financial and metric calculations.

#### D. Performance & Eliminating N+1 Queries
- **Decision:** Annotated repository query methods with `@EntityGraph(attributePaths = {"user", "flat", "flat.block"})`.
  * **Why:** When fetching a paginated list of residents, accessing `resident.getUser()` and `resident.getFlat().getBlock()` without an entity graph issues $1 + N + N = 2N + 1$ SQL queries. `@EntityGraph` triggers a single SQL `LEFT OUTER JOIN`, loading the resident, user, flat, and block in one single round trip.

---

### 2. Five Likely Interview Questions with Model Answers

#### Q1: Why should we prefer `@ManyToOne` over bidirectional `@OneToMany` collections in large enterprise domain models?
> **Answer:** In high-scale applications, a "One" side (like a `Block` or `Society`) can have thousands of child entities (flats, residents, audit logs). A bidirectional `@OneToMany List<Flat> flats` risks:
> 1. Inefficient in-memory loading: Calling `block.getFlats().add(...)` or inspecting size loads every single child flat from the database into JVM memory.
> 2. Collection performance overhead: Hibernate must manage collection dirty checking and persistent bag semantics.
> 3. Unidirectional `@ManyToOne` on the child entity, combined with Spring Data JPA repository pagination (`Page<Flat> findByBlockId(Long blockId, Pageable pageable)`), guarantees constant memory usage regardless of dataset size.

#### Q2: What happens under the hood when a method is annotated with `@Transactional` in Spring?
> **Answer:** Spring creates a dynamic CGLIB or JDK dynamic proxy around the bean.
> 1. When an external call enters the `@Transactional` method, the proxy interceptor opens a connection, binds a `TransactionStatus` to the `ThreadLocal` context, and sets `autoCommit = false` on the JDBC connection.
> 2. If the method completes without an unhandled runtime exception (`RuntimeException` or `Error`), the proxy commits the transaction via the `PlatformTransactionManager`.
> 3. If an uncaught `RuntimeException` or `Error` is thrown, the proxy rolls back all database modifications executed during that call.
>
> *(Note: Self-invocation—calling a `@Transactional` method from another method within the same class—bypasses the proxy, so transaction interceptors are not invoked!)*

#### Q3: What is the difference between Lazy and Eager fetching in JPA, and why is `FetchType.EAGER` considered an anti-pattern on collections?
> **Answer:**
> - `FetchType.EAGER` instructs Hibernate to immediately load the associated entity or collection whenever the parent entity is fetched.
> - `FetchType.LAZY` injects a bytecode proxy or persistent collection wrapper, deferring the SQL query until the relationship getter is first invoked in code.
>
> `FetchType.EAGER` on collections (`@OneToMany`, `@ManyToMany`) is considered an anti-pattern because:
> 1. It forces queries to always load child collections even when the business logic doesn't need them, wasting CPU, memory, and database bandwidth.
> 2. When executing JPQL `SELECT b FROM Block b`, Hibernate cannot easily optimize eager collections in the primary query and issues $N$ separate sub-queries, creating the N+1 problem by default.
> 3. Best practice is to keep relationships `LAZY` and selectively use `@EntityGraph` or `JOIN FETCH` only for endpoints that need the child data.

#### Q4: How do you handle Soft Deletes in Spring Boot and what are the trade-offs?
> **Answer:** Soft deletion flags records as inactive (e.g. `status = 'INACTIVE'` or a timestamp `deleted_at`) instead of issuing a SQL `DELETE`.
> - **Pros:** Preserves foreign key relationships, audit trails, and historical reporting; allows easy undelete.
> - **Cons:**
>   1. Unique constraints become tricky: e.g., if phone is unique, an inactive user prevents a new user from registering that same phone unless unique indexes include status or partial indexes are used.
>   2. Queries must filter out inactive records (using `@Where(clause = "status = 'ACTIVE'")` or explicit repository conditions), otherwise deactivated rows appear in business logic.

#### Q5: What is the difference between `findById(...)` and `getReferenceById(...)` in Spring Data JPA?
> **Answer:**
> - `findById(id)` executes an immediate SQL `SELECT` statement and returns an `Optional<T>` containing the initialized entity (or empty if not found).
> - `getReferenceById(id)` (formerly `getOne`) does **not** hit the database immediately. Instead, it delegates to Hibernate's `EntityManager.getReference()`, returning a lazy proxy with only the ID initialized. The database is only queried if a non-ID property is accessed.
> - **Use case:** `getReferenceById` is ideal when creating a foreign key reference (e.g., setting a `flat` reference on an invoice or resident) without paying the performance cost of a `SELECT` query when we know the ID exists.

---

### 3. Core Concepts to Revise for Interviews
- **JPA Entity States:** Transient (new), Managed/Persistent (attached to session), Detached (session closed), and Removed.
- **Dirty Checking:** How Hibernate compares snapshot states at flush time and automatically issues SQL `UPDATE` without calling `save()`.
- **Composite Unique Constraints:** `UNIQUE (block_id, flat_number)` preventing duplicate flats per tower at the database engine level.
- **Spring Security Method Security:** `@PreAuthorize("hasRole('ADMIN')")` vs `@PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT')")`.

---

## Phase 3: Maintenance Billing, Schedulers, Idempotent Payments & Financial Reports

### 1. What Was Built and Key Design Decisions

#### A. Idempotent Monthly Invoice Generation (Defense-in-Depth)
- **Decision:** Combined a **code-level check** (`invoiceRepository.existsByFlatIdAndBillingMonth`) with a **database unique constraint** (`uk_invoices_flat_billing_month UNIQUE (flat_id, billing_month)`).
  * **Why:** Scheduled batch jobs can run twice due to manual retries, server restarts, or clustered deployments. Checking in application code avoids unnecessary `INSERT` errors during normal re-runs, while the database unique constraint guarantees zero duplicate invoices even under concurrent race conditions across multiple app instances.
  * **Due Date Edge Case:** Clamped `dueDayOfMonth` with `Math.min(plan.getDueDayOfMonth(), billingMonth.lengthOfMonth())` and constrained `dueDayOfMonth` between `1` and `28` so February or 30-day months never throw `DateTimeException`.

#### B. Idempotent Payments & Optimistic Locking (`@Version`)
- **Decision:** Required an `Idempotency-Key` HTTP header on `POST /api/v1/invoices/{id}/pay`, backed by a unique constraint `uk_payments_idempotency_key` in `payments`, plus JPA `@Version` optimistic locking on `Invoice`.
  * **Why:** On mobile/web networks, a client might tap "Pay" twice or retry a timed-out request. With `Idempotency-Key`, the backend checks `paymentRepository.findByIdempotencyKey(...)` first. If the key matches the same invoice and user, it returns the previously created `PaymentResponse` without charging again. If the key was already used for a different invoice or user, it rejects with `409 Conflict`.
  * **Optimistic vs Pessimistic Locking:** Using `@Version` on `Invoice` avoids holding row-level database locks (`SELECT ... FOR UPDATE`) during request processing. If two concurrent payments modify the same invoice simultaneously, Hibernate checks `WHERE id = ? AND version = ?`; the second transaction detects 0 updated rows, throws `OptimisticLockingFailureException`, rolls back cleanly, and `GlobalExceptionHandler` returns `409 Conflict`.

#### C. Overdue Detection & Single-Application Late Fee
- **Decision:** Separated `late_fee` from `base_amount` and tracked `late_fee_applied` boolean flag on `Invoice`.
  * **Why:** Storing `base_amount`, `late_fee`, `total_amount`, and `late_fee_applied` makes financial audits transparent and ensures that re-running the daily `BillingScheduler` never compounds or double-applies the late fee.

#### D. `Payment` Entity Mapping Alignment
- **Decision:** `Payment` does not extend `BaseEntity` because the `payments` table is an append-only ledger (`created_at`, `paid_at`, no `updated_at` column).
  * **Why:** Financial payment ledgers should be immutable (append-only). Mapping `BaseEntity` would require an unnecessary `updated_at` column or fail Hibernate's `ddl-auto=validate` check.

#### E. Ownership Authorization & Batch Resident Lookup in Reports
- **Decision:** Residents can only view or pay invoices for flats where they have an `ACTIVE` `Resident` record (`verifyInvoiceAccess`), verified strictly against `SecurityUtils.getCurrentUserId()` from the JWT. In `getDefaultersReport()`, active residents for all overdue flats are fetched in a single batch query (`findByFlatIdInAndStatus`) and grouped in memory to prevent N+1 queries.

---

### 2. Five Likely Interview Questions with Model Answers

#### Q1: How do you design an idempotent payment API, and why is it critical in distributed systems?
> **Answer:** Network failures happen after the server processes a payment but before the client receives the HTTP `200 OK` response. If the client retries, a naive `POST /pay` endpoint would charge the user twice.
>
> To make it idempotent:
> 1. The client generates a unique UUID (`Idempotency-Key` header) per payment attempt and keeps the same key across retries.
> 2. Inside a `@Transactional` boundary, the server checks if a `Payment` record with that `idempotency_key` already exists (enforced by a `UNIQUE` index in MySQL).
> 3. If it exists for the same invoice and user, return the stored receipt immediately without mutating balances. If it was used for a different invoice/user, reject with `409 Conflict`.

#### Q2: Explain Optimistic Locking vs. Pessimistic Locking in JPA. When would you choose each?
> **Answer:**
> - **Optimistic Locking (`@Version`):** Assumes conflicts are rare. No database lock is acquired during read. On `UPDATE`, Hibernate appends `AND version = <old_version>` and increments `version = version + 1`. If another transaction modified the row in between, `0` rows match and Hibernate throws `OptimisticLockingFailureException`. Best for high-read / low-contention flows like invoice payments or ticket updates.
> - **Pessimistic Locking (`LockModeType.PESSIMISTIC_WRITE`):** Issues `SELECT ... FOR UPDATE`, locking the row in the database until the transaction commits. Best when contention on the exact same row is very high (e.g. flash-sale inventory deduction) and retry failures would be frequent, at the cost of reduced concurrency and potential deadlocks.

#### Q3: Why did you use `BigDecimal` instead of `double` or `float` for invoice amounts and late fees?
> **Answer:** `float` and `double` are binary floating-point types (IEEE 754) that cannot represent base-10 fractions like `0.10` or `0.01` exactly, leading to subtle rounding drift in financial sums (e.g., `0.1 + 0.2 = 0.30000000000000004`). `BigDecimal` stores exact base-10 digits paired with a fixed scale (`DECIMAL(10,2)` in MySQL), ensuring penny-accurate arithmetic for billing, payments, and financial reporting.

#### Q4: How do `@Scheduled` cron jobs work in Spring Boot, and what happens if you run multiple instances of the app in production?
> **Answer:** `@EnableScheduling` activates a `ScheduledAnnotationBeanPostProcessor` that runs `@Scheduled` methods on a background `TaskScheduler` thread pool (default pool size is 1 in Spring Boot).
>
> **Multi-instance caveat:** If 3 instances of SocietyOS run behind a load balancer, all 3 will fire the `@Scheduled` cron simultaneously!
> - Our database unique constraint (`uk_invoices_flat_billing_month`) prevents duplicate rows even if multiple instances race.
> - In production at scale, we also add a distributed lock library like **ShedLock** (backed by MySQL or Redis) so only one instance acquires the lock and executes the cron job per interval.

#### Q5: Why should financial calculations use `InvoiceStatus` transitions inside `@Transactional` rather than separate API calls?
> **Answer:** Recording a `Payment` row and updating `Invoice.paidAmount` / `Invoice.status` must be atomic (all-or-nothing). If saving the `Payment` succeeded and updating `Invoice` failed (or vice versa) without `@Transactional`, the database would enter an inconsistent state—a payment receipt would exist while the invoice still showed `PENDING`. `@Transactional` guarantees both statements commit together or roll back together on any runtime exception.

---

### 3. Core Concepts to Revise for Interviews
- **Idempotency Keys & Safe Retries:** Why `GET`/`PUT`/`DELETE` are naturally idempotent while `POST` requires explicit idempotency keys.
- **ACID Transactions & Propagation:** Isolation levels (`READ_COMMITTED` vs `REPEATABLE_READ` in MySQL InnoDB) and `@Transactional` rollback rules.
- **Cron Expressions in Spring:** 6-field Spring cron syntax (`second minute hour day-of-month month day-of-week`).
- **Optimistic Locking Flow:** How `@Version` detects lost updates without database deadlocks.

---

## Phase 4: Complaint Tickets with SLA, Audit History & Escalation Job

### 1. What Was Built and Key Design Decisions

#### A. Priority-Driven SLA Calculation & Escalation Scheduler
- **Decision:** Embedded SLA duration (`slaHours`) directly inside the `ComplaintPriority` enum (`EMERGENCY=2h`, `HIGH=4h`, `MEDIUM=24h`, `LOW=72h`) and persisted `sla_due_at` at ticket creation time.
  * **Why:** Storing `sla_due_at` as a concrete `TIMESTAMP` (rather than recalculating `created_at + priority.hours` on every read) allows the database to index `(sla_due_at, status)` (`idx_complaints_sla`). The escalation job runs an index-backed range query (`WHERE status IN ('OPEN','ASSIGNED','IN_PROGRESS') AND sla_breached = false AND sla_due_at < NOW()`), which remains fast even with hundreds of thousands of historical closed tickets.
  * **Alternative considered:** External SLA configuration table. Enum-backed defaults are clean and deterministic; if per-category SLAs are needed later, a lookup table can override `priority.getSlaHours()` without changing the `sla_due_at` schema.

#### B. Finite State Machine (Validated Transitions) on `ComplaintStatus`
- **Decision:** Defined `allowedTransitions()` directly on `ComplaintStatus` using `EnumSet` (`OPEN -> ASSIGNED/IN_PROGRESS/ESCALATED`, `ASSIGNED -> IN_PROGRESS/RESOLVED/ESCALATED`, `IN_PROGRESS -> RESOLVED/ESCALATED`, `ESCALATED -> ASSIGNED/IN_PROGRESS/RESOLVED`, `RESOLVED -> CLOSED`, `CLOSED -> {}`).
  * **Why:** Prevents illegal workflow jumps (e.g., jumping straight from `OPEN` to `CLOSED`, or reopening a `CLOSED` ticket). Enforcing transitions inside the domain enum guarantees consistent rules across services and tests, while role checks in `ComplaintServiceImpl` ensure only admins can resolve tickets and residents can only close/rate their own resolved tickets.

#### C. Append-Only Audit Trail (`complaint_history`)
- **Decision:** Every state change (ticket creation, vendor assignment, manual status transition, and automated SLA escalation) writes an immutable `ComplaintHistory` row capturing `fromStatus`, `toStatus`, `changedBy`, `remarks`, and `createdAt`.
  * **Why:** Residents and society management need full accountability—knowing *who* escalated, assigned, or resolved a ticket and *when*. Like `Payment`, `ComplaintHistory` does not extend `BaseEntity` because audit rows are immutable (no `updated_at` column).

#### D. Vendor Metrics Consistency (`averageRating` & `totalJobsCompleted`)
- **Decision:** Computed `vendor.averageRating` via JPQL `AVG(c.residentRating)` across all rated complaints assigned to that vendor, and synced `totalJobsCompleted` via `countByAssignedVendorIdAndStatusIn(vendorId, {RESOLVED, CLOSED})`.
  * **Why:** Incremental averaging (`(oldAvg * n + newRating) / (n + 1)`) accumulates floating-point rounding drift and can go out of sync under concurrent ratings. Querying `AVG(...)` and `COUNT(...)` inside the transaction guarantees exact, drift-free metrics.

#### E. Asynchronous Admin Alerting (`@Async`)
- **Decision:** Used Spring `@Async` on `EmailNotificationServiceImpl.sendSlaBreachAlert(...)` with `ObjectProvider<JavaMailSender>` and graceful `MailException` handling.
  * **Why:** SMTP network calls are slow (hundreds of milliseconds to seconds). Running email dispatch asynchronously on a background thread pool ensures the scheduler/API thread commits its database transaction promptly without blocking on mail server latency.

---

### 2. Five Likely Interview Questions with Model Answers

#### Q1: How did you design the SLA breach query so it scales when the `complaints` table grows to millions of rows?
> **Answer:** We created a composite B-Tree index `idx_complaints_sla ON complaints (sla_due_at, status)` and stored `sla_due_at` concretely at ticket creation. The escalation scheduler queries only active statuses (`OPEN`, `ASSIGNED`, `IN_PROGRESS`) with `sla_breached = false` and `sla_due_at < now`. Because `sla_due_at` and `status` are indexed together and `sla_breached` prevents re-scanning already-escalated tickets, MySQL avoids full table scans.

#### Q2: Why use an explicit State Machine (`canTransitionTo`) instead of `if/else` checks scattered across controllers?
> **Answer:** Scattering `if (status == ...)` checks across controllers creates duplicate logic and bugs when a new state (like `ESCALATED`) is added. Encapsulating transitions inside `ComplaintStatus.allowedTransitions()` with `EnumSet` keeps the state transition graph in one cohesive place, is trivial to unit test, and ensures every entry point (API or scheduler) obeys the exact same workflow invariants.

#### Q3: What are the pitfalls of Spring's `@Async` annotation you need to watch out for?
> **Answer:**
> 1. **Self-invocation:** Like `@Transactional`, `@Async` works via Spring AOP proxies. Calling an `@Async` method from within the same bean runs synchronously on the caller thread.
> 2. **Transaction visibility:** If a `@Transactional` service triggers an `@Async` method *before* the outer transaction commits, the async thread might query the DB before the new row is visible! (In Phase 4 we pass the `List<Complaint>` or trigger after save; in high-scale systems we use `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`).
> 3. **Unbounded queues / thread exhaustion:** By default Spring uses `SimpleAsyncTaskExecutor` or a single-threaded pool if not customized—production apps configure a bounded `ThreadPoolTaskExecutor`.

#### Q4: How do you prevent a resident from submitting multiple ratings to artificially inflate a vendor's score?
> **Answer:**
> 1. We verify ticket ownership (`verifyComplaintOwnership` using JWT `userId`).
> 2. We require `status == RESOLVED || status == CLOSED`.
> 3. We check `if (complaint.getResidentRating() != null)` and throw `409 Conflict`, backed by `@Version` optimistic locking on `Complaint` so two simultaneous `POST /rate` requests cannot both pass the null check.

#### Q5: Why does `complaint_history` store `from_status`, `to_status`, and `changed_by_user_id` instead of just updating a `last_updated_by` column on `complaints`?
> **Answer:** A `last_updated_by` column overwrites prior actors and loses the timeline of how long a ticket spent in `OPEN` vs `ASSIGNED` vs `IN_PROGRESS`. An append-only `complaint_history` table preserves the complete lifecycle audit trail for compliance, dispute resolution, and SLA turnaround analytics.

---

### 3. Core Concepts to Revise for Interviews
- **Composite Indexes & Leftmost Prefix Rule:** Why column order in `(sla_due_at, status)` vs `(status, sla_due_at)` matters for equality vs range predicates (`status IN (...)` + `sla_due_at < ?`).
- **State Machine Pattern in Java:** Using Java `enum` + `EnumSet` for clean workflow validation.
- **Spring `@Async` & AOP Proxies:** Self-invocation caveats, `Future`/`CompletableFuture` return types, and custom `AsyncUncaughtExceptionHandler`.
- **Database Aggregation vs Denormalization:** Computing `AVG` on demand vs storing materialized `average_rating` on `vendors`.

---

## Phase 5: Visitor Management (Pre-Approval Passes, Gate Verification & Walk-In Flows)

### 1. What Was Built and Key Design Decisions

#### A. Schema Evolution via Flyway (`V3__visitor_nullable_approver.sql`)
- **Decision:** Added `V3__visitor_nullable_approver.sql` (`ALTER TABLE visitors MODIFY COLUMN approved_by_user_id BIGINT NULL`) rather than editing `V1__init_schema.sql`.
  * **Why:** In Flyway, once a migration (`V1`) has been applied and checksummed in `flyway_schema_history`, modifying `V1` causes a checksum validation error on startup! Schema changes in production must always be written as new incremental versioned migrations (`V3`, `V4`, etc.). Allowing `approved_by_user_id` to be `NULL` accurately models walk-in visitors who are in `PENDING_APPROVAL` before any resident approves or rejects them.

#### B. Cryptographically Unpredictable One-Time Pass Codes
- **Decision:** Generated pass codes (`VIS-XXXXXX` / `WLK-XXXXXX`) using `java.security.SecureRandom` over a 32-character unambiguous alphabet (omitting `0/O` and `1/I` to prevent visual misreading at the gate), verified against `visitorRepository.existsByPassCode(...)`.
  * **Why:** Sequential IDs (`1, 2, 3`) or `java.util.Random` are predictable—someone could guess another flat's visitor pass code. `SecureRandom` combined with a unique database constraint (`pass_code UNIQUE`) guarantees unpredictability and uniqueness.

#### C. Defense-in-Depth Gate Verification (`verify-and-checkin`)
- **Decision:** Enforced strict gate validation rules in order:
  1. **Pass existence**: `404 Not Found` if `passCode` does not exist.
  2. **Flat verification**: Rejects if the flat ID presented at the gate does not match the pass's `flatId`.
  3. **Single-use & status validation**: Rejects `CHECKED_IN`, `CHECKED_OUT`, `REJECTED`, `PENDING_APPROVAL`, and `EXPIRED` passes.
  4. **Time-window validation**: Rejects entry before `validFrom` or after `validTo`.
  * **Why:** A gate pass is a physical security credential; checking flat binding, single-use state, and time window inside a single `@Transactional` call prevents pass sharing, replay attacks, and unauthorized entry.

#### D. Dynamic Multi-Filter Visitor Log Search
- **Decision:** Implemented `VisitorRepository.searchVisitors(...)` using optional JPQL predicates (`:param IS NULL OR ...`) paired with `@EntityGraph(attributePaths = {"flat", "flat.block", "approvedBy", "securityGuard"})` and `Pageable`.
  * **Why:** Security guards and admins need to filter gate logs by `flatId`, `status`, `visitorType`, and date range (`fromTime`, `toTime`) without writing 16 separate `findBy...` repository methods and without triggering N+1 queries.

---

### 2. Five Likely Interview Questions with Model Answers

#### Q1: Why can't you simply edit `V1__init_schema.sql` when a requirement changes after Phase 1?
> **Answer:** Flyway computes a CRC32 checksum of every applied migration script and stores it in `flyway_schema_history`. If an already-applied script is modified, Flyway throws a `FlywayValidateException` on boot and refuses to start the application. Instead, you must add a new versioned migration (`V3__...sql`) so existing environments cleanly evolve from `V2 -> V3` while fresh environments run `V1 -> V2 -> V3`.

#### Q2: Why did you use `SecureRandom` instead of `java.util.Random` or `UUID` truncation for gate pass codes?
> **Answer:** `java.util.Random` uses a linear congruential generator whose seed can be inferred after observing a few outputs, making future pass codes guessable. `SecureRandom` draws from the OS cryptographic entropy pool (`CSPRNG`), making pass codes unpredictable while keeping them short (6 random characters from a 32-char unambiguous alphabet = $32^6 \approx 1.07\text{ billion}$ combinations) and easy for security guards to read/type at the gate.

#### Q3: How do you prevent a race condition if two security guards scan the same visitor pass at two gates at the exact same millisecond?
> **Answer:** Within `@Transactional`, both transactions read `status = PRE_APPROVED`. In MySQL `REPEATABLE_READ` (or by adding `@Version` optimistic locking on `Visitor`), the second transaction either sees the conflict or we can add `@Version` / an atomic conditional update `UPDATE visitors SET status = 'CHECKED_IN' WHERE id = :id AND status = 'PRE_APPROVED'` returning `rowsAffected == 1`. If `rowsAffected == 0`, the second scan immediately rejects as already used.

#### Q4: Why do we use `EntityGraph` on `searchVisitors` when `Visitor` has 4 `@ManyToOne(fetch = LAZY)` fields (`flat`, `flat.block`, `approvedBy`, `securityGuard`)?
> **Answer:** Without `@EntityGraph`, mapping a page of 20 `Visitor` entities to `VisitorResponse` DTOs would trigger $1 + 20 \times 4 = 81$ SQL queries (`N+1` problem). `@EntityGraph` fetches all required associations in a single `LEFT OUTER JOIN` query while keeping `LAZY` as the default for all other queries that don't need them.

#### Q5: In `VisitorController`, why do we resolve `securityGuardId` and `approvedByUserId` from `SecurityUtils.getCurrentUserId()` instead of taking them in the JSON request body?
> **Answer:** Never trust client-supplied identity fields. A malicious user could spoof another resident's `userId` to approve a visitor for someone else's flat, or spoof a guard ID. Reading the user ID strictly from the cryptographically signed JWT inside `SecurityContextHolder` (and verifying flat residency against `residents`) guarantees tamper-proof audit trails and authorization.

---

### 3. Core Concepts to Revise for Interviews
- **Flyway Checksums & Incremental Migrations:** Why applied migrations are immutable.
- **Cryptographic Randomness (`SecureRandom` vs `Random`)** and human-friendly encoding (omitting ambiguous characters `0/O`, `1/I`).
- **Dynamic Queries in Spring Data JPA:** JPQL optional parameters vs JPA `Specification` / Criteria API vs QueryDSL.
- **Role-Based vs Resource-Based (Ownership) Authorization:** `@PreAuthorize("hasRole('RESIDENT')")` checks *role*, while `verifyFlatResidentOrAdmin` checks *resource ownership* (IDOR prevention).
