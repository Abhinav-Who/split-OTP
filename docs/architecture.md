# Architecture

The application is a Java 17 Spring Boot monolith. Spring MVC serves the three screens and the JSON API. Controllers validate or normalize incoming DTOs. Auth services validate BCrypt credentials and keep pending identity in the HTTP session. The dashboard requires the fully authenticated Spring Security context.

## OTP lifecycle

1. The password service checks the registered username and password. Pending identity remains separate from the SecurityContext.
2. The OTP service generates eight digits with SecureRandom and reserves a challenge in MySQL. The reservation locks the corresponding user row, enforces cooldown and issuance limits, and clears any superseded challenge.
3. The SMS and email adapters each receive only their own portion. The service calls them outside the database transaction.
4. A separate transaction locks the user again and activates the challenge only if both providers accepted it and it is still pending and unexpired.
5. Verification binds a submission to the pending session's challenge and user, applies the expiry and attempt limits, and verifies a fixed-width HMAC over the user ID, challenge UUID and all eight digits. The transaction consumes the challenge and clears its MAC before the HTTP session rotates and gains authenticated access.

The per-session auth filter serializes login, verification, resend and logout for the same session. MySQL's per-user write lock protects the lifecycle across separate sessions. The scheduled cleanup clears expired MACs and prunes rows beyond the issuance window under that same lock.

## Future bank integration

A separate Java Swing client could call the JSON API through Java HttpClient with a cookie handler and pass the CSRF token on POST requests. A future integration must define trusted user and contact mapping, how sessions are trusted between applications, and how the bank enforces authorization before operations. This project has no banking dependencies.
