# AI-Assisted Development Process

## 1. Where AI Was Used

AI coding assistance was used across the software development lifecycle of this project:

1. **Architecture & API Design Brainstorming:** Evaluating trade-offs between a layered modular monolith vs. multi-module setup, REST endpoint structure, and RFC 9457 `ProblemDetail` error contracts.
2. **Boilerplate & Implementation Scaffolding:** Generating initial drafts for Spring Boot configuration, Flyway SQL DDL, JPA entity mappings, Bean Validation annotations on Java 21 `record` DTOs, and OpenAPI annotations.
3. **Search & Persistence Edge Cases:** Designing the JPA Criteria `Specification` predicates for multi-skill (`ALL`/`ANY`) filtering and two-step page hydration to avoid N+1 queries.
4. **Test Case Generation:** Drafting unit, `@DataJpaTest` repository, and `@SpringBootTest` MockMvc integration test scenarios, including negative and boundary cases.
5. **Documentation Structuring:** Outlining `README.md` and the scalability evolution roadmap in `docs/TECHNICAL_DESIGN.md`.

---

## 2. How AI Was Used

AI was treated as an interactive pair programmer rather than an autonomous code generator:

- **Specification-First Prompting:** Requirements from the assignment (CRUD, multi-criteria search, error handling, persistence, security, testing) were broken into concrete engineering constraints (e.g., "no N+1 on paginated results", "H2 PostgreSQL-mode parity", "RFC 9457 error responses") before generating code.
- **Iterative Critique & Hardening:** Each generated component was reviewed for concurrency hazards, SQL injection/wildcard DoS risks, unused code, and compiler warnings before moving to the next layer.

---

## 3. How AI Output Was Validated

Every piece of AI-assisted code was verified through multiple concrete checks:

1. **Strict Compiler Checks:** Configured `maven-compiler-plugin` with `-Xlint:all,-processing` and `-Werror` under Java 21, which caught constructor `this`-escape warnings in `CandidateSkill` and missing `serialVersionUID` fields in custom exceptions.
2. **Automated Test Suite (`mvn test`):**
   - Unit tests (`CandidateMapperTest`, `CandidateServiceImplTest`, `PiiMaskerTest`, `GlobalExceptionHandlerTest`) using JUnit 5, Mockito, and AssertJ.
   - Persistence slice tests (`CandidateRepositoryTest` with `@DataJpaTest` and Flyway) verifying real SQL execution, `LIKE` wildcard escaping, skill `ALL`/`ANY` subqueries, and `EntityManager.clear()` reload verification.
   - Full HTTP integration tests (`CandidateIntegrationTest` with `@SpringBootTest` + `MockMvc`) verifying authentication, CRUD lifecycle, optimistic locking conflicts, multi-criteria search, sorting allowlists, and malformed input handling.
3. **Coverage & Dead-Code Audit:** Reviewed JaCoCo CSV coverage metrics (`target/site/jacoco/jacoco.csv`) and scanned the repository for unreferenced methods/getters to ensure zero unused code.
4. **Live End-to-End Smoke Testing:** Built the executable JAR (`mvn clean package`), started the service with `--spring.profiles.active=dev`, and verified live `/actuator/health`, `/v3/api-docs`, seeded candidate search, and `POST`/`GET`/`DELETE` requests against the running server.

---

## 4. Changes Made to AI-Generated Output

Several concrete corrections and refinements were applied to initial AI-generated code:

1. **Fixed Hibernate Flush-Order Bug in Skill Updates (`Candidate.replaceSkills`):**
   - *Initial AI approach:* Clear the `skills` collection and re-add all incoming `CandidateSkill` entities.
   - *Problem caught:* Hibernate executes `INSERT`s before `DELETE`s during flush, which triggers a `uk_candidate_skill_normalized` unique-constraint violation when an existing skill is retained on update.
   - *Change made:* Rewrote `replaceSkills` to reconcile skills in place by `normalizedName` (remove deleted, update display casing in place, insert only new ones) and verified with `EntityManager.clear()` in `CandidateRepositoryTest`.
2. **Replaced Collection `JOIN FETCH` with Two-Step ID Hydration (`CandidateServiceImpl.searchCandidates`):**
   - *Initial AI approach:* Fetch `skills` directly alongside paginated `Specification` queries.
   - *Problem caught:* `JOIN FETCH` on a `@OneToMany` collection with `Pageable` forces Hibernate to paginate in memory (`HHH90003004`) and breaks total count accuracy.
   - *Change made:* Implemented database-level `Page<Candidate>` query followed by `findAllWithSkillsByIdIn(orderedIds)` with `@EntityGraph` and order preservation.
3. **Hardened `DataIntegrityViolationException` Translation (`CandidateServiceImpl`):**
   - *Initial AI approach:* Catch any `DataIntegrityViolationException` and unconditionally throw `DuplicateResourceException`.
   - *Change made:* Scoped translation to `uk_candidates_email` constraint violations so unexpected DB constraint failures are not misreported as duplicate email conflicts.
4. **Resolved Java 21 `-Xlint:all` Warnings & Removed Unused Code:**
   - Replaced an overridable setter call in `CandidateSkill`'s constructor with a private helper (`assignSkillName`) to eliminate a `this-escape` warning.
   - Added `serialVersionUID` to custom exception classes.
   - Removed unused `getId()` and `getCandidate()` getters from `CandidateSkill` after auditing method references.
5. **Added `LIKE` Wildcard Escaping & Sort Allowlist:**
   - Escaped `\`, `%`, and `_` in `CandidateSpecifications.containsPattern(...)` and added `ALLOWED_SORT_FIELDS` validation in `CandidateServiceImpl` so invalid sort parameters return a clean `400 Bad Request` instead of `500`.

---

## 5. Where AI Recommendations Were Not Followed (and Why)

1. **Rejected Lombok (`@Data`, `@Builder`, `@Slf4j`):**
   - *AI suggestion:* Use Lombok to reduce entity and DTO boilerplate.
   - *Decision & Reason:* Declined Lombok in favor of Java 21 `record`s for DTOs and explicit JPA entities. Using plain Java avoids JDK annotation-processor incompatibilities, prevents dangerous Lombok `@Data`/`@EqualsAndHashCode` interactions with lazy JPA collections, and keeps 100% of the code explicit and inspectable.
2. **Rejected MapStruct for DTO Mapping:**
   - *AI suggestion:* Introduce MapStruct for `Candidate` ↔ DTO mapping.
   - *Decision & Reason:* For a single aggregate root, an explicit `CandidateMapper` component is ~100 lines of straightforward, compile-time-checked Java with zero build-plugin magic and full control over field normalization and skill reconciliation.
3. **Rejected Immediate Elasticsearch & Microservice Split:**
   - *AI suggestion:* Introduce Elasticsearch/Dockerized multi-service setup for search.
   - *Decision & Reason:* Over-engineered for the core assignment scope and increases local setup friction. A modular monolith using JPA Criteria Specifications + Flyway-indexed relational tables satisfies all requirements cleanly today, while the Elasticsearch/Kafka/Outbox evolution path is documented in `docs/TECHNICAL_DESIGN.md`.
4. **Rejected `ddl-auto: update` and Unauthenticated Endpoints:**
   - *AI suggestion:* Let Hibernate auto-update tables and leave `/api/**` open for convenience.
   - *Decision & Reason:* Used Flyway migrations with `ddl-auto: validate` for deterministic schema control, and added stateless `X-API-Key` authentication with constant-time comparison to demonstrate production security hygiene while keeping local testing straightforward.
