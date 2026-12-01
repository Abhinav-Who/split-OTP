# Split OTP Authentication

This Java 17 and Spring Boot project verifies a password, then authenticates the user after they submit an eight-digit OTP split between SMS and email. The app includes sign-in, split-code verification and a protected dashboard. It uses two MySQL tables and one preconfigured demonstration user.

## Run locally in mock mode

Install Java 17, Maven 3.6.3 or newer, MySQL 8.0 or 8.4, and OpenSSL. Create a schema and a local application account in MySQL. Save the generated password securely.

```sql
CREATE DATABASE split_otp;
CREATE USER 'split_otp'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, REFERENCES
    ON split_otp.* TO 'split_otp'@'localhost';
```

Run the following from the repository in Bash. Enter a new demo password of at least 12 characters and at most 72 UTF-8 bytes. The password and destinations provision the user on the first run. Subsequent starts leave the existing account details in the database.

```bash
export DB_URL='jdbc:mysql://localhost:3306/split_otp?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
export DB_USERNAME=split_otp
read -rsp 'Database password: ' DB_PASSWORD; printf '\n'
export DB_PASSWORD
export OTP_HMAC_KEY="$(openssl rand -base64 32)"
export DEMO_USERNAME=demo_user
read -rsp 'Demo sign-in password: ' DEMO_PASSWORD; printf '\n'
export DEMO_PASSWORD
export DEMO_EMAIL=demo@example.test
export DEMO_PHONE=+15550100000

mvn clean package
java -jar target/split-otp-authentication-1.0.0.jar
```

Open [the local sign-in page](http://127.0.0.1:3000/). Sign in with the demo account and expand **Simulated delivery inbox** on the verification screen. Enter the two four-digit codes, then confirm you can reach the dashboard and sign out. Mock mode binds to loopback by default and sends no external messages.

Keep `OTP_HMAC_KEY` separate from the database and reuse it across restarts if outstanding challenges must remain verifiable. Keep DB credentials, the demo password and provider secrets out of source control.

## Configure real delivery

Use `SPRING_PROFILES_ACTIVE=real` and configure HTTPS before signing in. Direct TLS can use Spring Boot's `SERVER_SSL_ENABLED`, `SERVER_SSL_KEY_STORE` and related keystore settings. If a trusted reverse proxy terminates TLS, configure the backend to trust secure request metadata only from that proxy and restrict direct access to the backend. The real profile requires HTTPS for requests and sets Secure and HttpOnly session cookies.

| Setting | Purpose |
| --- | --- |
| `SMTP_HOST`, `SMTP_PORT` | SMTP host and port, default port 587, with authenticated STARTTLS |
| `SMTP_USERNAME`, `SMTP_PASSWORD` | SMTP credentials |
| `SMTP_FROM` | Provider-authorized email address |
| `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN` | Twilio account for the Messages REST API |
| `TWILIO_FROM` | SMS-capable Twilio number in E.164 format |

Use an account with authorized phone and email destinations. The application fails to start for missing provider settings. It activates a challenge only after both providers accept the submissions. Acceptance is separate from recipient delivery. [Twilio Messages API contract](https://github.com/twilio/twilio-oai/blob/main/spec/json/twilio_api_v2010.json)

## Tests

```bash
mvn clean verify
```

Create a separate MySQL database called `split_otp_test` and grant a test-only account access to it. Configure `MYSQL_TEST_URL`, `MYSQL_TEST_USERNAME` and `MYSQL_TEST_PASSWORD`, then run the profile below. The profile validates the schema name before connecting. Tests do not send real messages.

```bash
export MYSQL_TEST_URL='jdbc:mysql://localhost:3306/split_otp_test?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
export MYSQL_TEST_USERNAME=split_otp_test
read -rsp 'Test database password: ' MYSQL_TEST_PASSWORD; printf '\n'
export MYSQL_TEST_PASSWORD

mvn -Pmysql-it verify
```

## Project documentation

- [Architecture](docs/architecture.md), [database design](docs/database-design.md) and [API contract](docs/api-contract.md)
- [Testing report and browser smoke procedure](docs/testing-report.md)
- [Seven-wave development log](docs/development-log.md) and [resume checkpoint](RESUME.md)
- [Original implementation prompt](docs/project-prompt.md)

BCrypt, generic errors and a dummy hash for unknown users protect password storage and reduce account enumeration. OTP issuance is limited per user across sessions. The application has no separate online password-attempt throttle. A deployment outside the academic demo needs a trusted gateway with password-stage attempt limits. The existing banking application is independent and can later use the REST API with trusted identity mapping and session-cookie handling.
