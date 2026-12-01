# Development log

## Wave 1 · Foundation and architecture

- Backend established the Maven and Spring Boot entry point and froze the REST API contract.
- Integration created the MySQL schema, profiles and database and architecture documents.
- QA ran `mvn clean verify` using Maven 3.9.11 and OpenJDK 17.0.19. The foundation smoke test passed and the Boot JAR was packaged. MySQL checks are scheduled for Wave 2. Build recovery required configuring Maven to use the workspace HTTP proxy and using a full Java 17 distribution.
- Quality gate passed.

## Wave 2 · Database and password authentication

In progress.
