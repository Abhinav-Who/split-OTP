# Architecture

The application is a Java 17 Spring Boot monolith. Spring MVC serves the three screens and the JSON API. The auth service validates BCrypt credentials and keeps pending identity in the HTTP session. The OTP service coordinates notification adapters, with short transaction methods that lock the relevant MySQL user row for challenge mutation. Provider calls happen after the reservation transaction commits. Successful consumption precedes Spring Security session authentication.

Controllers call services and use DTOs for API data. JPA repositories are called from services. Notifications depend on a common sending interface, with separate profile-specific implementations. Cryptographic utilities work independently of HTTP and provider code. The dashboard requires the fully authenticated session. The existing banking application stays independent and can integrate later through a trusted identity mapping and session-aware REST client.
