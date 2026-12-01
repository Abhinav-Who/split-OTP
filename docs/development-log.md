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

- Backend connected login, verify and resend to the OTP lifecycle and Spring Security context. Successful verification rotates the session ID and CSRF token. Auth mutations serialize within each session.
- Integration added SMTP STARTTLS and Twilio Messages adapters, and restricted the simulated inbox to mock mode. Provider calls stay outside database transactions. The request follows the [Twilio official OpenAPI contract](https://github.com/twilio/twilio-oai/blob/main/spec/json/twilio_api_v2010.json).
- QA ran `mvn -Pmysql-it clean verify`. All 35 smoke/API/unit tests and all 3 MySQL integration tests passed. Provider transport was stubbed. Live delivery remains unverified because no authorized destinations or provider credentials were supplied.
- Quality gate passed for automated integration.

## Wave 5 · Browser workflow

- Backend implemented the protected dashboard and POST logout, with session invalidation and a sign-in redirect for unauthenticated dashboard page access.
- Integration built the three responsive screens using plain HTML, CSS and JavaScript. OTP timers are presentation only, and the demo inbox is indicated explicitly.
- QA ran `mvn -Pmysql-it clean verify`. All 37 smoke/API/unit tests and all 3 MySQL integration tests passed. The first build found a package-visibility issue in the dashboard controller test, corrected before rerun.
- QA ran the packaged JAR in mock mode in headless Chromium. Incorrect password, pending dashboard denial, resend cooldown, successful replacement, incorrect OTP, successful verification, mobile layout and logout passed.
- Quality gate passed.

## Wave 6 · Security and concurrency

- Backend added scheduled expiration and pruning under the existing per-user lock. Spring Boot was updated to 3.5.16, with cookie-only session tracking and a same-origin content security policy.
- Integration reviewed real/mock configuration, checked missing provider credentials and kept provider errors generic.
- QA ran `mvn -Pmysql-it clean verify`. All 38 smoke/API/unit tests and all 11 MySQL integration tests passed. A test helper originally shadowed Mockito's `verify`; renaming the helper fixed compilation.
- MySQL checks exercised concurrent consumption, concurrent issuance, resend versus verify, expiry and late delivery, rollback, retention and account-wide limits across sessions. Logs and normal API responses did not expose fixture secrets.
- Quality gate passed.

## Wave 7 · Finalization and packaging

- Backend reviewed module boundaries and produced release version 1.0.0. The application has no dependencies on the banking project.
- Integration finalized setup, MySQL, mock and real mode, test and API documentation. The Spring Boot JAR was packaged and started on Java 17.
- QA ran `mvn clean verify`, `mvn -Pmysql-it verify` and `mvn clean package`. All 38 smoke, unit and API tests and 11 MySQL integration tests passed. Headless Chromium passed the packaged mock sign-in and logout, and the real profile rejected startup with missing Twilio configuration.
- Live SMTP and SMS delivery remains unverified. No provider credentials or authorized live destinations were supplied.
- Final quality gate passed for build, testing and mock-mode execution.
