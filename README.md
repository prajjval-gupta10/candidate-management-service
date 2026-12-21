# Candidate Management Service

A production-structured Java 21 / Spring Boot 3 RESTful service for creating, viewing, updating, deleting, searching, and multi-criteria filtering of recruitment candidate profiles.

## Features

- **Candidate Lifecycle (CRUD + Status Transitions)**
  - Create, retrieve by ID, full replacement update (`PUT`), pipeline status update (`PATCH /status`), and delete (`DELETE`).
  - Optimistic concurrency control via `@Version` and HTTP `ETag` headers.
  - Email normalization and uniqueness enforcement (`409 Conflict` on duplicates).
- **Keyword Search & Multi-Criteria Filtering**
  - Case-insensitive keyword search (`q`) across first name, last name, full name, email, current title, current company, location, summary, and skills (with SQL `LIKE` wildcard escaping).
  - Composable filters: `status` (multi-value), `source` (multi-value), `location`, `minExperience` / `maxExperience`, `minExpectedSalary` / `maxExpectedSalary`, `currency`, `availableFromBefore`, and `skills` with `skillMatchMode=ALL|ANY`.
  - Allowlisted multi-column sorting and bounded pagination (`size` 1–100).
- **Data Persistence & Migrations**
  - Versioned Flyway SQL migrations (`V1__create_candidates_schema.sql`).
  - Persistent file-backed H2 database (in PostgreSQL compatibility mode) by default for zero-setup execution, plus a ready-to-use `postgres` profile and `docker-compose.yml`.
- **Validation, Error Handling & Security**
  - Jakarta Bean Validation + cross-field rules (e.g., currency required when expected salary is set, valid filter bounds, allowlisted sort properties).
  - Standardized RFC 9457 `ProblemDetail` error responses with correlation `requestId`, `errorCode`, and per-field `errors`.
  - Stateless `X-API-Key` authentication (constant-time `MessageDigest.isEqual` check), security headers, CORS configuration, and PII-masked logging.
  - Interactive OpenAPI 3 / Swagger UI documentation.

## Tech Stack

- **Language & Runtime:** Java 21
- **Framework:** Spring Boot 3.4.3 (Web, Data JPA, Validation, Security, Actuator)
- **Database & Migrations:** Flyway, H2 (default persistent file DB), PostgreSQL 16 (`postgres` profile)
- **API Docs:** springdoc-openapi 2.8.5 (Swagger UI)
- **Testing & Coverage:** JUnit 5, Mockito, AssertJ, Spring MockMvc, `@DataJpaTest`, JaCoCo

## Prerequisites

- **JDK 21+** (`java -version`)
- **Apache Maven 3.9+** (`mvn -version`)
- *(Optional)* **Docker / Docker Compose** if running with PostgreSQL (`postgres` profile)

## How to Run the Application

### 1. Run with Persistent H2 Database (Zero External Setup)

From the project root (`candidate-management-service`):

```bash
# Run with clean database (data persists in ./data/candidate_db across restarts)
mvn spring-boot:run
```

To start with pre-seeded sample candidates for exploration (`dev` profile):

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

Or build and run the executable JAR:

```bash
mvn clean package
java -jar target/candidate-management-service-1.0.0.jar --spring.profiles.active=dev
```

The service listens on **`http://localhost:8080`** by default (override with `SERVER_PORT`).

### 2. Run with PostgreSQL (Optional)

```bash
docker compose up -d
mvn spring-boot:run -Dspring-boot.run.profiles=postgres,dev
```

### 3. Interactive API Docs & Health Check

- **Swagger UI:** `http://localhost:8080/swagger-ui.html` (click **Authorize** and enter `dev-candidate-api-key`)
- **OpenAPI Spec:** `http://localhost:8080/v3/api-docs`
- **Health Check:** `http://localhost:8080/actuator/health`

## Authentication

All `/api/**` endpoints require the `X-API-Key` header:

- Default local key: `dev-candidate-api-key`
- Override in any environment via the `APP_API_KEY` environment variable.

## API Endpoints & Example Requests

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `POST` | `/api/v1/candidates` | Create a new candidate (`201 Created`) |
| `GET` | `/api/v1/candidates/{id}` | Get candidate details by UUID (`200 OK`) |
| `GET` | `/api/v1/candidates` | Search, filter, sort, and paginate candidates (`200 OK`) |
| `PUT` | `/api/v1/candidates/{id}` | Full update of a candidate profile (`200 OK`) |
| `PATCH` | `/api/v1/candidates/{id}/status` | Update pipeline status (`200 OK`) |
| `DELETE` | `/api/v1/candidates/{id}` | Delete a candidate (`204 No Content`) |

### Create a Candidate

```bash
curl -X POST http://localhost:8080/api/v1/candidates \
  -H "Content-Type: application/json" \
  -H "X-API-Key: dev-candidate-api-key" \
  -d '{
    "firstName": "Aarav",
    "lastName": "Sharma",
    "email": "aarav.sharma@example.com",
    "phone": "+91-9876543210",
    "location": "Bengaluru, India",
    "currentTitle": "Senior Backend Engineer",
    "currentCompany": "FinCore Systems",
    "yearsOfExperience": 7,
    "expectedSalary": 2800000.00,
    "currency": "INR",
    "noticePeriodDays": 30,
    "availableFrom": "2026-06-01",
    "status": "INTERVIEWING",
    "source": "LINKEDIN",
    "linkedinUrl": "https://linkedin.com/in/aarav-sharma",
    "summary": "Distributed systems engineer focused on Java 21 and Kafka.",
    "skills": ["Java", "Spring Boot", "Kafka", "PostgreSQL"]
  }'
```

### Search & Multi-Criteria Filter

```bash
curl -G "http://localhost:8080/api/v1/candidates" \
  -H "X-API-Key: dev-candidate-api-key" \
  --data-urlencode "q=distributed" \
  --data-urlencode "status=INTERVIEWING,OFFERED" \
  --data-urlencode "minExperience=5" \
  --data-urlencode "maxExperience=12" \
  --data-urlencode "skills=Java,Kafka" \
  --data-urlencode "skillMatchMode=ALL" \
  --data-urlencode "page=0" \
  --data-urlencode "size=20" \
  --data-urlencode "sort=yearsOfExperience,desc"
```

### Update Pipeline Status

```bash
curl -X PATCH http://localhost:8080/api/v1/candidates/<CANDIDATE_UUID>/status \
  -H "Content-Type: application/json" \
  -H "X-API-Key: dev-candidate-api-key" \
  -d '{"status": "OFFERED", "version": 0}'
```

### Delete a Candidate

```bash
curl -X DELETE http://localhost:8080/api/v1/candidates/<CANDIDATE_UUID> \
  -H "X-API-Key: dev-candidate-api-key"
```

## Running Automated Tests & Coverage

```bash
mvn test
```

- Compiles with `-Xlint:all,-processing -Werror` (zero compiler warnings permitted).
- Runs unit tests, `@DataJpaTest` repository/specification tests with Flyway migrations, and end-to-end `@SpringBootTest` MockMvc integration tests.
- Generates a JaCoCo coverage report at `target/site/jacoco/index.html`.

## Further Documentation

- [Technical & Design Document](docs/TECHNICAL_DESIGN.md) — Architecture, data model, performance, security, and evolution plan for high scale.
- [AI Usage Document](docs/AI_USAGE.md) — Where and how AI was used, validation approach, modifications made, and rejected AI recommendations.
