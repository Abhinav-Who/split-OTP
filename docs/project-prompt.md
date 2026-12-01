# PROJECT: Dual-Channel Split OTP Authentication System

## 1. Objective

Develop a complete, runnable, modular and tested Split OTP Authentication System as a B.Tech CSE final-year project. Generate a secure eight-digit OTP, divide it into two four-digit portions, deliver one portion through SMS and the other through email, and grant authentication only after successful verification of both portions.

Keep the system independent of the existing Bank Management System while supporting future integration through REST APIs. Do not modify the existing banking ZIP or extracted source files.

Act as a senior software development team consisting of exactly three agent roles working across exactly seven development waves. Prioritize correctness, security, simplicity, modularity, testability, maintainability and understandability during an academic viva. Do not overengineer the application.

## 2. Agent responsibilities

### Agent 1 — Senior Backend Developer

Own application architecture, Spring Boot configuration, domain models, entities, repositories, authentication and OTP services, cryptographic mechanisms, transaction management, REST API contracts and backend security. Coordinate shared contracts and integration.

### Agent 2 — Integration and Application Developer

Own email integration, SMS integration, mock notification providers, frontend, application configuration, exception presentation, frontend/backend integration, packaging and documentation.

### Agent 3 — QA and Security Engineer

Own independent JUnit 5 unit tests, Mockito tests, repository integration tests, MockMvc API tests, security testing, regression testing, concurrency testing, architecture reviews and wave acceptance reports.

Report production defects to the responsible developer. Do not weaken tests merely to make incorrect production code pass.

If actual subagents are unavailable, execute these three responsibilities sequentially, preserving independent development and review stages. Do not claim parallel agents were used if they were not.

## 3. Technology constraints

Use:

- Java 17.
- A stable Spring Boot version compatible with Java 17.
- Spring Web, Spring Security, Spring Data JPA, Spring Boot Mail and Jakarta Bean Validation.
- MySQL.
- Maven.
- Java SecureRandom, HmacSHA256 and Java HttpClient.
- HTML, CSS and minimal JavaScript.
- JUnit 5, Mockito and MockMvc.

Consult official documentation when selecting framework versions and implementing external provider APIs. Use Spring Boot dependency management rather than independently selecting versions for managed dependencies.

Do not use microservices, Redis, Kafka, RabbitMQ, Docker, Kubernetes, JWT, OAuth, React, Angular, Lombok, machine learning, blockchain, distributed caching, cloud deployment infrastructure or advanced design patterns without demonstrated need.

Do not implement banking operations, registration, password recovery, admin dashboards or fraud detection. Do not add unnecessary features or dependencies.

## 4. Architecture

Use a single Maven project with a modular monolithic architecture and functional packages.

```text
split-otp-authentication/
├── pom.xml
├── README.md
├── .gitignore
├── docs/
│   ├── architecture.md
│   ├── database-design.md
│   ├── api-contract.md
│   ├── testing-report.md
│   └── development-log.md
└── src/
    ├── main/
    │   ├── java/com/splitotp/
    │   │   ├── SplitOtpApplication.java
    │   │   ├── auth/
    │   │   │   ├── controller/
    │   │   │   ├── service/
    │   │   │   └── dto/
    │   │   ├── user/
    │   │   │   ├── entity/
    │   │   │   └── repository/
    │   │   ├── otp/
    │   │   │   ├── controller/
    │   │   │   ├── service/
    │   │   │   ├── entity/
    │   │   │   ├── repository/
    │   │   │   ├── dto/
    │   │   │   └── model/
    │   │   ├── notification/
    │   │   │   ├── NotificationSender.java
    │   │   │   ├── email/
    │   │   │   ├── sms/
    │   │   │   └── mock/
    │   │   ├── security/
    │   │   │   ├── SecurityConfig.java
    │   │   │   ├── OtpGenerator.java
    │   │   │   └── OtpHasher.java
    │   │   ├── config/
    │   │   └── exception/
    │   └── resources/
    │       ├── application.properties
    │       ├── application-mock.properties
    │       ├── application-real.properties
    │       ├── schema.sql
    │       └── static/
    │           ├── index.html
    │           ├── otp.html
    │           ├── dashboard.html
    │           ├── css/
    │           └── js/
    └── test/
        ├── java/com/splitotp/
        │   ├── auth/
        │   ├── otp/
        │   ├── notification/
        │   ├── security/
        │   └── integration/
        └── resources/
```

This is a target structure, not a requirement to create empty packages.

### Modularity rules

- Controllers handle HTTP communication; services handle business rules; repositories handle database operations; entities represent database state; DTOs represent API requests and responses.
- Notification adapters handle external communication. Security utilities handle cryptography. Frontend communicates through REST APIs.
- Keep OTP generation and cryptographic utilities ordinary Java classes where practical. Core OTP logic must not depend on frontend code or provider-specific APIs.
- Controllers must not directly access repositories. Never expose JPA entities directly through REST responses.
- Use constructor injection, not field injection. Create interfaces only for meaningful boundaries. Avoid circular dependencies. Keep SMS and email providers replaceable.

## 5. Functional workflow

### Stage 1 — Password authentication

1. User enters username and password.
2. Backend retrieves the user and verifies the password using Spring Security BCryptPasswordEncoder.
3. If valid, establish a pending authentication context in the HTTP session.
4. Generate and deliver a split OTP.

Password verification alone must not create a fully authenticated Spring Security session.

### Stage 2 — Split OTP authentication

1. Generate an eight-digit OTP using SecureRandom.
2. Split it into two four-digit strings.
3. Store a protected representation in MySQL.
4. Deliver the first part to the registered mobile number and the second to the registered email address.
5. Accept both portions from the frontend and verify them together.
6. Verify challenge ownership, expiration and attempt restrictions.
7. Consume the challenge on successful verification.
8. Establish the fully authenticated session only after successful OTP verification.

### Stage 3 — Protected dashboard

Allow access to a simple authentication-success dashboard only after both stages succeed. Provide logout and invalidate the session on logout.

Only one preconfigured demonstration user is required. Do not implement registration. Use trusted, preconfigured contact information; login requests must not allow callers to change OTP destinations.

## 6. Database design

Use only two application tables.

### Table: users

| Column | Suggested type | Responsibility |
|---|---|---|
| id | BIGINT | Primary key |
| username | VARCHAR(100) | Unique login identifier |
| password_hash | VARCHAR(255) | BCrypt password hash |
| email | VARCHAR(255) | Registered email |
| phone_number | VARCHAR(20) | Registered mobile number |

### Table: otp_challenges

| Column | Suggested type | Responsibility |
|---|---|---|
| id | CHAR(36) | Unique challenge identifier |
| user_id | BIGINT | Foreign key to users |
| otp_mac | BINARY(32), nullable | HMAC-SHA256 output |
| created_at | DATETIME(6) | Creation timestamp |
| expires_at | DATETIME(6) | Expiration timestamp |
| failed_attempts | INT | Incorrect submission count |
| status | VARCHAR(30) | Challenge lifecycle state |

Add only indexes required for username lookup, challenge lookup, user-specific challenge retrieval and issuance-rate queries. Use a foreign key between the tables. Store timestamps consistently in UTC.

Use explicit schema initialization and Hibernate schema validation afterward. Do not rely on Hibernate silently changing the schema. Retain terminal challenge metadata temporarily for issuance limits, but clear the OTP MAC when a challenge reaches a terminal state. Prune obsolete records after the applicable rate-limit window. No permanent audit-log system is required.

## 7. OTP security policy

| Property | Value |
|---|---|
| OTP length | 8 numerical digits |
| SMS portion | First 4 digits |
| Email portion | Last 4 digits |
| Expiration | 120 seconds |
| Maximum incorrect attempts | 3 per challenge |
| Resend cooldown | 30 seconds |
| Issuance limit | 3 requests per user per rolling 10 minutes |
| Active or pending challenges | Maximum 1 per user |
| OTP reuse | Forbidden |
| Random generation | SecureRandom |
| Stored OTP protection | HmacSHA256 |
| Password protection | BCrypt |
| Authentication state | HTTP session |

Security requirements:

- Preserve leading zeros. Represent OTPs as strings. Generate uniformly distributed OTP values. Never use Math.random() or java.util.Random for production OTP generation.
- Never store plaintext OTPs in MySQL. Use keyed HMAC rather than plain SHA-256. Bind HMAC input to user ID, challenge ID and complete OTP using unambiguous encoding.
- Load a securely generated HMAC key of at least 256 bits from environment configuration. Keep it separate from database records. Compare MAC values using MessageDigest.isEqual.
- Never log passwords, OTPs, HMAC keys or provider credentials. Never hardcode credentials or expose OTP values through production API responses.
- Verify both portions together. Never disclose which portion was incorrect. Count malformed submissions against the attempt limit when submitted for a valid pending authentication context and challenge.
- Reject expired challenges at or after their expiration timestamp. Invalidate previous challenges on every accepted resend.
- Apply cooldown and issuance restrictions per user across sessions and repeated login attempts. Count accepted issuance attempts even when delivery fails.
- Prevent concurrent requests from consuming the same challenge twice.
- Preserve CSRF protection. Apply session fixation protection when authentication succeeds. Require secure transport and Secure, HttpOnly session cookies in real deployment configuration.
- Inject java.time.Clock into time-dependent services.
- Use Spring Security's normal authentication and session mechanisms, not a custom security framework.
- Pending authentication must not be treated as authenticated authorization. Only after successful OTP consumption may the application establish and persist the authenticated SecurityContext.
- Document password brute-force protections and remaining educational-prototype limitations.

## 8. OTP challenge lifecycle

```text
PENDING_DELIVERY
       |
       +----> DELIVERY_FAILED
       |
       v
     ACTIVE
       |
       +----> VERIFIED
       |
       +----> EXPIRED
       |
       +----> ATTEMPTS_EXCEEDED
       |
       +----> INVALIDATED
```

- A challenge starts in PENDING_DELIVERY and becomes ACTIVE only after both notification adapters report successful submission. Provider acceptance does not guarantee recipient delivery.
- If either adapter fails, mark the challenge DELIVERY_FAILED. An expired or invalidated challenge must never become ACTIVE later.
- VERIFIED and other terminal challenges cannot be reused. Resending creates a new challenge and invalidates the previous one.
- OTP lifetime begins when the challenge is created. Delivery must not extend expiration.
- Use database transactions and appropriate row-level locking. For simplicity, serialize challenge mutations for the same user using a pessimistic lock on the corresponding user row.
- Do not hold a database transaction or row lock open during SMTP or SMS network calls.
- Use separate, short transactional operations: reserve and persist the pending challenge; perform delivery outside the transaction; recheck the pending challenge and activate it or mark it failed.
- Account for late provider responses and concurrent invalidation. Keep transaction boundaries explicit and understandable.

## 9. REST API contracts

| Method | Endpoint | Purpose |
|---|---|---|
| GET | /api/auth/csrf | Obtain CSRF token for frontend |
| POST | /api/auth/login | Validate password and initiate OTP |
| POST | /api/otp/verify | Verify both OTP portions |
| POST | /api/otp/resend | Replace existing challenge |
| GET | /api/auth/status | Return authentication stage |
| GET | /api/dashboard | Protected demonstration resource |
| POST | /api/auth/logout | Invalidate session |

Example login request:

```json
{"username":"demo_user","password":"example-password"}
```

Example successful password-stage response:

```json
{"status":"OTP_REQUIRED","challengeId":"generated-uuid","expiresIn":120}
```

Example verification request:

```json
{"challengeId":"generated-uuid","mobileOtp":"5832","emailOtp":"9174"}
```

Example successful verification response:

```json
{"status":"AUTHENTICATED","message":"Authentication successful"}
```

Determine the user's identity from the server-side pending authentication session, not a user ID supplied by the caller. Apply authorization checks to every protected endpoint. Use appropriate HTTP status codes and consistent error responses. Do not expose stack traces or internal exception details. Freeze API contracts in Wave 1.

## 10. Seven-wave implementation plan

### WAVE 1 — Foundation and architecture

**Agent 1:** Inspect the working directory and preserve unrelated files. Initialize the Maven Spring Boot project, configure Java 17, establish package structure, select necessary starters, define service interfaces and API contracts, and establish module dependency boundaries.

**Agent 2:** Prepare MySQL connection configuration and initial schema, application properties, mock and real profiles, required environment-variable documentation and basic frontend file structure.

**Agent 3:** Configure JUnit 5, Mockito and MockMvc; review dependencies and package responsibilities; create initial smoke tests and establish the testing strategy.

**Deliverables:** Compilable project, Maven configuration, database schema, API specification, architecture document and initial test infrastructure.

**Quality gate:** Run `mvn clean verify`. Do not proceed if the build fails.

### WAVE 2 — Database and password authentication

**Agent 1:** Implement User and OtpChallenge entities, JPA repositories, BCrypt verification, Spring Security, pending and fully authenticated session states, and demo-user provisioning from environment configuration.

**Agent 2:** Implement login DTOs, login controller, consistent errors, login page, session and CSRF handling.

**Agent 3:** Write and execute tests for valid credentials, invalid password, unknown username, missing credentials, password hash verification, duplicate username constraints, database relationship constraints, pending session creation, rejection of protected access before OTP verification and generic incorrect-credential responses. Use mocked repositories for unit tests and a dedicated MySQL test schema for repository integration tests.

**Quality gate:** Password authentication works; passwords are never stored in plaintext; password verification alone cannot grant protected access; applicable unit and repository tests pass.

### WAVE 3 — Core Split OTP mechanism

**Agent 1:** Implement OtpGenerator, OtpHasher, OtpPolicy, OtpService, challenge lifecycle, expiration, maximum attempts, resend cooldown, rolling issuance limits, replay prevention and transactional challenge consumption.

**Agent 2:** Define NotificationSender contract, implement mock SMS and email senders, prepare deterministic fake delivery for testing and connect them to the OTP service.

**Agent 3:** Write and execute unit tests for:

- Eight-digit generation, numeric-only output, leading zeros, correct splitting and reconstruction.
- HMAC correctness, incorrect HMAC rejection, challenge-specific HMAC binding.
- Correct OTP, incorrect SMS portion, incorrect email portion, swapped portions, invalid characters and invalid lengths.
- Expiration immediately before, at and after the boundary.
- Maximum attempts and successful verification on the final allowed attempt.
- Replay prevention, ownership validation, resend cooldown, rolling issuance-limit boundaries and previous challenge invalidation.
- Partial notification failure.

Use injected Clock instances rather than Thread.sleep() for expiration tests. Do not write probabilistic tests that assume random OTPs can never repeat.

**Quality gate:** Complete OTP lifecycle works offline using mock delivery. All core unit tests pass.

### WAVE 4 — Real email and SMS integration

**Agent 1:** Implement OTP controller, integrate password authentication with OTP issuance, integrate successful verification with authenticated session creation, implement resend API, review transaction boundaries and keep provider logic outside OTP service.

**Agent 2:** Implement email delivery using Spring Mail and one SMS gateway adapter using Java HttpClient. Select a provider using official API documentation. Keep the provider replaceable. Configure secure SMTP, HTTPS, network timeouts, provider rejection and missing-credential handling. Implement explicit mock and real profiles.

Mock mode must be clearly identified as simulated delivery. The real profile must fail clearly when required credentials are missing. Never silently switch from real to mock. Only mock mode may expose demo OTP portions through a clearly identified local demonstration mechanism; it must not be available in real mode.

**Agent 3:** Write and execute tests for:

- SMS receives only the first portion, email only the second, correct destinations.
- Email message construction, SMS request construction, successful and failed provider responses, network timeout and missing credentials.
- Partial delivery failure, rejection while delivery is pending, activation after both providers accept submission.
- No authenticated session before successful OTP verification and exclusion of mock OTP visibility in real profile.

Mock external communication during automated tests. Do not send real SMS or email during routine automated testing.

**Quality gate:** Both delivery adapters use the same abstraction; all unit and API tests pass. Test live delivery separately only when credentials and authorized destinations are available.

### WAVE 5 — Minimal frontend and application integration

**Agent 1:** Implement protected dashboard, complete session management, implement logout, verify authorization and authentication transitions.

**Agent 2:** Implement only three screens: login, split OTP verification and authentication-success dashboard. OTP screen must include four-digit SMS and email inputs, masked destinations if displayed, expiration countdown, verify and resend buttons, clear errors and loading indication. Use basic HTML, CSS and JavaScript; no frontend frameworks. Backend is authoritative for expiration and attempts; frontend timers are presentation only. Do not store OTPs in localStorage or sessionStorage. Include CSRF token in state-changing requests.

**Agent 3:** Test complete successful workflow, incorrect password, incorrect OTP, expired OTP, resend, logout, direct dashboard access without authentication, direct dashboard access after password verification only, missing CSRF token, session expiry and frontend handling of backend failures. Use MockMvc and a documented manual browser smoke test.

**Quality gate:** Complete browser authentication workflow works with mock delivery.

### WAVE 6 — Security, concurrency and regression testing

**Agent 1:** Correct QA defects, review transactions, ensure atomic challenge consumption, review indexes and constraints, verify rate limits persist across sessions and remove duplicated business logic.

**Agent 2:** Review provider failure handling and configuration separation, improve error messages where necessary, remove secret exposure and ensure mock/real isolation.

**Agent 3:** Independently test:

- Two simultaneous verification requests; two simultaneous issuance requests; concurrent resend and verification.
- Challenge ownership violations and verification after successful consumption.
- Rate-limit bypass through repeated login.
- Expiration during delivery; late provider response after invalidation; failure after first portion is submitted.
- Invalid or missing CSRF tokens and unauthorized endpoint access.
- Password and OTP leakage through logs and API responses.
- Session fixation protection and database transaction rollback.

Execute concurrency tests against real MySQL, not merely mocked repositories. Use deterministic synchronization such as CountDownLatch. Review public methods and critical business branches. Do not introduce a complex security subsystem.

**Quality gate:** No unresolved critical security or functional defects; all critical lifecycle tests pass; concurrent requests cannot consume a challenge twice; database transaction behavior is verified.

### WAVE 7 — Finalization, documentation and packaging

**Agent 1:** Review production code, remove unnecessary abstractions and unused dependencies, simplify logic, verify package boundaries and confirm future integration feasibility.

**Agent 2:** Produce runnable Spring Boot JAR; finalize README and document installation, MySQL, mock mode, real configuration, API usage and future banking integration.

**Agent 3:** Execute complete regression suite, final architecture review, clean build, validation of installation instructions, final test report and disclosure of unresolved issues or unverified requirements.

Run:

```bash
mvn clean verify
```

Run the explicitly configured MySQL integration-test suite. Package with:

```bash
mvn clean package
```

Run the packaged application and perform a smoke test.

**Final quality gate:** Application builds; core unit, API and required MySQL integration tests pass; mock authentication works end to end; no credentials are committed; no production OTPs are logged; documentation matches actual behavior; packaged JAR is runnable; banking application remains unchanged. Explicitly report blocked checks. Never claim an unexecuted test passed.

## 11. Mandatory testing strategy

| Test category | Approach |
|---|---|
| Unit | JUnit 5 and Mockito; OTP generation/splitting, HMAC, verification, expiration, attempts, rate limits, authentication and notification errors. No MySQL or provider credentials required. |
| Repository integration | Dedicated MySQL test schema; mappings, unique constraints, foreign keys, queries, row locking, rollback, concurrent challenge consumption. |
| API | MockMvc; validation, HTTP responses, authentication stages, authorization, CSRF, sessions, verify, resend and logout. |
| External communication | Mock SMTP transport and HTTP stubs; no live messages in routine automated tests. |
| Browser | Documented manual smoke test for three screens. |

Never run destructive tests against development or production databases. Do not silently substitute H2 when testing MySQL-specific locking behavior.

Prefer deterministic tests, descriptive names and Arrange–Act–Assert. Test behavior rather than implementation details. Avoid testing private methods directly. Cover every security-critical branch without pursuing a meaningless 100% coverage target. Never disable tests to make a build pass. Clearly report skipped and blocked tests.

## 12. Development workflow

For every wave:

1. Review requirements and assign responsibilities.
2. Agree on shared contracts.
3. Implement independent components.
4. Integrate agent changes.
5. Execute unit tests and applicable integration tests.
6. Review security and architecture.
7. Fix defects through the responsible developer.
8. Record wave results.
9. Have Agent 3 approve or reject the quality gate.
10. Proceed only after the gate is satisfied.

Agents may work concurrently on independent files; avoid simultaneous modifications to shared files. Agent 1 coordinates contracts and integration; Agent 3 independently validates completed work. Do not overwrite unrelated changes or ignore compilation or testing failures.

## 13. Wave completion report

After each wave, update `docs/development-log.md` with:

- Wave number and implemented features.
- Files created or modified and agent responsibilities completed.
- Tests added and exact commands executed.
- Tests passed, failed and skipped.
- Defects identified and resolved.
- Architectural decisions and remaining blockers.
- Quality gate status.

Use actual execution results. Do not fabricate test counts, coverage statistics or successful builds.

## 14. Future banking integration

The existing banking application is not part of this implementation. Preserve future integration feasibility through documented REST APIs, separation of OTP logic from frontend code, replaceable notification providers, authentication state independent of banking logic, no banking-specific dependencies, and documentation of required trusted identity and contact information.

A future Java Swing banking client may communicate with the backend using Java HttpClient and session-cookie handling. Do not assume the bank can be securely integrated merely by inserting an HTTP request: future integration must establish trusted shared user identities and enforce authentication before banking operations. Do not implement that integration now.

## 15. Final deliverables

1. Complete Java source code.
2. Maven configuration.
3. MySQL schema.
4. Spring Boot configuration.
5. Three-screen frontend.
6. Unit tests.
7. Repository integration tests.
8. API tests.
9. Runnable JAR.
10. README.
11. Architecture documentation.
12. Database documentation.
13. API documentation.
14. Testing report.
15. Seven-wave development log.

Documentation must be concise and understandable to a fresher.

## 16. Final execution instructions

Begin by inspecting the working directory. Execute the seven waves in sequence using exactly three specialized agent roles. Do not introduce additional features or unnecessary technologies. Do not modify the banking project. Make reasonable implementation decisions within the defined scope and document them.

If MySQL, external credentials, Maven or another prerequisite is unavailable, continue with independent work that can be completed, but report blocked checks accurately. Never describe unavailable or unexecuted tests as successful. Do not mark a blocked quality gate as passed.

The objective is a working, maintainable academic project, not an enterprise banking authentication platform.

**Start with Wave 1.**
