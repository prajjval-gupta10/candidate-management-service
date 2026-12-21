# Technical & Design Document

## 1. Architecture Overview

The application is structured as a modular, layered Spring Boot 3 service using Java 21:

```
HTTP Client
   │
   ▼
RequestCorrelationFilter (MDC requestId + latency logging)
   │
   ▼
SecurityConfig + ApiKeyAuthFilter (Stateless X-API-Key, headers, CORS)
   │
   ▼
CandidateController (REST endpoints, Bean Validation, OpenAPI)
   │
   ▼
CandidateServiceImpl (Transactions, filter/sort validation, optimistic lock checks)
   │
   ├──► CandidateMapper (DTO <-> Entity mapping, normalization)
   └──► CandidateRepository + CandidateSpecifications (JPA Criteria API)
           │
           ▼
        PostgreSQL / H2 (Flyway-managed relational schema)
```

### Key Architectural Choices

1. **Modular Monolith over Microservices:** For a candidate management domain at initial scale, a clean layered monolith minimizes operational complexity, network hops, and distributed transaction failure modes while maintaining clear package boundaries (`controller`, `service`, `repository`, `domain`, `dto`, `mapper`, `exception`, `config`).
2. **Java 21 Records for DTOs & Pure Java Mappers:** Request/response DTOs are immutable Java `record`s. Mapping is explicit in `CandidateMapper` rather than annotation-generated or reflection-based, eliminating JDK annotation-processor friction and keeping every transformation transparent and easily debuggable.
3. **Strict Compiler Hygiene:** Maven compiles with `-Xlint:all,-processing -Werror` to catch issues such as constructor `this`-escape warnings and missing `serialVersionUID` declarations at build time.

---

## 2. Data Model & Persistence Design

### Schema (`V1__create_candidates_schema.sql`)

- **`candidates`**
  - Surrogate `UUID` primary key (`id`) to avoid enumerable sequential IDs in external APIs.
  - Normalized lowercase unique `email` (`uk_candidates_email`).
  - Domain attributes: identity/contact (`first_name`, `last_name`, `email`, `phone`, `location`), role & experience (`current_title`, `current_company`, `years_of_experience`), compensation & availability (`expected_salary`, `currency`, `notice_period_days`, `available_from`), workflow & provenance (`status`, `source`), profile links (`linkedin_url`, `resume_url`, `summary`), auditing (`created_at`, `updated_at`), and optimistic locking (`version`).
  - Database-level `CHECK` constraints enforce invariants even outside the application layer (`years_of_experience` 0–70, non-negative `expected_salary`, `notice_period_days` 0–365).
- **`candidate_skills`**
  - Normalized one-to-many table (`candidate_id` FK with `ON DELETE CASCADE`) storing both display `skill_name` and lowercase `normalized_name`, with a composite unique constraint `(candidate_id, normalized_name)`.
  - Secondary indexes on `status`, `source`, `years_of_experience`, `location`, `created_at DESC`, `(last_name, first_name)`, and `candidate_skills(normalized_name)` support common filter and sort paths.

### Persistent Storage Strategy

- **Default Profile:** File-backed H2 in PostgreSQL compatibility mode (`jdbc:h2:file:./data/candidate_db`) with `spring.jpa.hibernate.ddl-auto=validate` and Flyway migrations, ensuring zero-setup execution while persisting state across restarts.
- **Test Profile:** Isolated in-memory H2 (`jdbc:h2:mem:candidate_test_db`).
- **PostgreSQL Profile:** Production-ready `postgres` profile backed by `docker-compose.yml`.

---

## 3. Search, Filtering & Performance Decisions

### Multi-Criteria Filtering (`CandidateSpecifications`)

- Uses JPA Criteria `Specification<Candidate>` with bound parameters (preventing SQL injection) and explicit `LIKE` wildcard escaping (`\`, `%`, `_`) so literal `%` or `_` characters in user queries cannot degrade into wildcard scans.
- **Skill Filtering (`ALL` vs `ANY`):** Implemented via correlated `EXISTS` subqueries against `candidate_skills(normalized_name)` rather than top-level `JOIN`s. This prevents duplicate parent rows in paginated results and supports exact relational division (`ALL`) cleanly.
- **Sort Allowlist & Page Caps:** `CandidateServiceImpl` restricts `size` to `1..100` and validates every `Sort.Order` property against an explicit allowlist (`ALLOWED_SORT_FIELDS`), preventing invalid property exceptions (`500`) or unindexed arbitrary column sorts.

### Avoiding N+1 Queries & In-Memory Pagination

- `spring.jpa.open-in-view` is explicitly `false` to prevent lazy loading during JSON serialization.
- Detail reads (`findWithSkillsById`) use `@EntityGraph(attributePaths = "skills")` to load candidate + skills in one query.
- Paginated searches use a **two-step fetch**:
  1. Execute `findAll(specification, pageable)` at the database level (`LIMIT`/`OFFSET` + `COUNT`).
  2. Batch-hydrate `skills` for only the returned page IDs via `findAllWithSkillsByIdIn(orderedIds)` with `@EntityGraph`, then restore the original page order in memory. This avoids both N+1 queries and Hibernate's `HHH90003004` in-memory pagination pitfall.

### In-Place Skill Reconciliation

- `Candidate.replaceSkills(...)` reconciles incoming skills against the existing `Set<CandidateSkill>` by `normalizedName` (removing dropped skills, updating display casing in place, inserting only new skills). This prevents Hibernate's flush-order `INSERT`-before-`DELETE` unique-constraint failures on `(candidate_id, normalized_name)`.

---

## 4. API Design, Error Handling & Security

- **REST Conventions:** Resource-oriented `/api/v1/candidates`, `201 Created` with `Location` header, `204 No Content` on delete, `ETag` headers tied to entity `version`, and a stable `PagedResponse<T>` envelope.
- **Error Handling (`GlobalExceptionHandler`):** Uses RFC 9457 `ProblemDetail` (`application/problem+json`) with consistent `errorCode`, `timestamp`, `requestId`, `instance`, and structured `errors` maps for validation failures. `jackson.deserialization.fail-on-unknown-properties=true` rejects unrecognized JSON fields cleanly with `400 Bad Request`. Internal exceptions never leak stack traces or SQL messages.
- **Security:**
  - Stateless `SecurityFilterChain` with constant-time (`MessageDigest.isEqual`) `X-API-Key` authentication on `/api/**`.
  - Defensive HTTP headers (`X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, `Content-Security-Policy`) and explicit CORS origin allowlisting.
  - Sensitive PII (emails) is masked in application logs via `PiiMasker`.
- **Observability:** `RequestCorrelationFilter` assigns/propagates `X-Request-Id` into SLF4J MDC and logs request method, URI, status, and duration in milliseconds.

---

## 5. Evolution Plan for High Scale (Additional Requirement)

If the application grows to serve **substantially higher concurrent users (e.g., 10,000+ RPS)** and **millions of candidate records**, I would evolve the system incrementally along these stages:

### Stage 1: Database & Query Scaling (100K – 5M Records)
1. **PostgreSQL Primary + Read Replicas:** Move from H2 to managed PostgreSQL (e.g., AWS RDS / Aurora). Route `GET /api/v1/candidates` search/read transactions (`@Transactional(readOnly = true)`) to read replicas while keeping writes on the primary.
2. **PostgreSQL Full-Text & Trigram Indexing:** Replace leading-wildcard `LIKE '%term%'` (which cannot use standard B-tree indexes) with PostgreSQL `pg_trgm` GIN indexes for substring matching and `tsvector` GIN indexes for ranked full-text search across names, titles, companies, and summaries.
3. **Keyset (Cursor) Pagination:** For deep pagination (`page=500`), `OFFSET` becomes `O(N)`. Introduce cursor-based pagination (`?after=<createdAt,id>`) alongside offset pagination for deep scrolling and batch exports.

### Stage 2: Dedicated Search Engine & Caching (5M – 100M+ Records)
1. **Elasticsearch / OpenSearch for Search & Faceting:**
   - Offload `GET /api/v1/candidates` multi-criteria search, fuzzy matching, synonym expansion (e.g., `K8s` ↔ `Kubernetes`), relevance scoring, and facet aggregations (counts per status/location/skill) to OpenSearch/Elasticsearch.
   - Keep PostgreSQL as the system of record (source of truth for ACID writes and optimistic locking).
2. **Transactional Outbox + Kafka Sync:** Write domain change events (`CandidateCreated`, `CandidateUpdated`, `CandidateDeleted`) to an `outbox_events` table in the same DB transaction as the candidate mutation; stream via Debezium/CDC or an outbox relay into Kafka to index asynchronously into OpenSearch without dual-write inconsistency.
3. **Distributed Caching (Redis):** Cache hot candidate detail lookups (`GET /api/v1/candidates/{id}`) and frequent search queries with short TTLs + event-driven invalidation, plus Redis-backed distributed rate limiting per tenant/API client.

### Stage 3: Multi-Tenancy, Security & Domain Expansion
1. **OAuth2 / OIDC (JWT) + RBAC:** Upgrade from single static `X-API-Key` to JWT-based authentication (e.g., Keycloak/Auth0/Cognito) with fine-grained roles (`RECRUITER`, `HIRING_MANAGER`, `ADMIN`) and row-level tenant isolation (`tenant_id` partitioning or PostgreSQL Row-Level Security).
2. **Object Storage & Async Document Processing:** Store resumes in S3/GCS via pre-signed URLs rather than URL strings alone, with async worker pipelines (SQS/Kafka) for virus scanning, text extraction, and skill parsing.
3. **Horizontal Scaling & Observability:** Package as stateless containers on Kubernetes behind an API gateway, expose Prometheus metrics (`/actuator/prometheus`), OpenTelemetry distributed tracing, and automated Flyway migration gates in CI/CD.
