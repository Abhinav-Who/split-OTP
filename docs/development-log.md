# Development log

## Wave 1 · Foundation and architecture

- Backend established the Maven and Spring Boot entry point and froze the REST API contract.
- Integration created the MySQL schema, profiles and database and architecture documents.
- QA ran `mvn clean verify` using Maven 3.9.11 and OpenJDK 17.0.19. The foundation smoke test passed and the Boot JAR was packaged. MySQL checks are scheduled for Wave 2. Build recovery required configuring Maven to use the workspace HTTP proxy and using a full Java 17 distribution.
- Quality gate passed.

## Wave 2 · Database and password authentication

- Backend implemented JPA mappings and repositories, BCrypt verification and separate pending/authenticated session state.
- Integration added credential validation, generic errors, CSRF and login/status API endpoints. The login UI and OTP issuance are integrated in later waves.
- QA ran `mvn clean verify` and `mvn -Pmysql-it verify`. All 5 smoke/API/unit tests and all 3 repository tests passed on MySQL 8.4.13. The first MySQL run found ambiguous derived JPA paths. Explicit `User_Id` traversal resolved the errors on rerun.
- Quality gate passed.

## Wave 3 · Core Split OTP mechanism

- Backend implemented uniform code generation, challenge-bound HMAC, per-user issuance limits, expiration, attempt limits, invalidation and single-use consumption.
- Integration added separate mock SMS and email senders and an expiring in-memory demo inbox. The providers receive only their own portion.
- QA ran `mvn -Pmysql-it clean verify`. All 27 smoke/API/unit tests and all 3 repository integration tests passed. Deterministic tests covered exact expiration and rate-limit boundaries, incorrect pairs, last-attempt success, replay and partial failure.
- Quality gate passed.

## Wave 4 · Real delivery and authentication completion

In progress.
