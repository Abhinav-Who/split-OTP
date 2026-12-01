# Database design

MySQL 8 uses the two tables declared in `src/main/resources/schema.sql`. Spring runs that idempotent bootstrap and validates JPA mappings at startup. Use a dedicated schema for integration testing.

- `users` holds a unique username, BCrypt password hash and trusted notification destinations.
- `otp_challenges` references its user, stores UTC creation and expiration, and tracks attempts and state. The composite index supports per-user issuance queries. The 32-byte HMAC is cleared when the challenge reaches a terminal state.

The user row is the per-user serialization point. A challenge reservation commits before delivery, followed by a separate transaction to activate or finalize it. Retain terminal metadata for rolling rate limits and prune it once it falls outside the issuance window.
