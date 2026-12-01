# Testing report

Release 1.0.0 was verified using OpenJDK 17.0.19, Maven 3.9.11, MySQL Community Server 8.4.13 and Chromium 156.

| Verification | Result |
| --- | --- |
| `mvn clean verify` | 38 smoke, unit and MockMvc tests passed |
| `mvn -Pmysql-it verify` | The 38 default tests and 11 integration tests against the dedicated MySQL schema passed |
| `mvn clean package` | The 38 default tests passed and Spring Boot packaged the release JAR |
| Packaged JAR, mock profile | Chromium passed the sign-in, incorrect-code, dashboard protection, mobile layout and sign-out checks. The Wave 5 Chromium run also exercised resend cooldown and replacement. |
| Packaged JAR, real profile with missing settings | Startup exited with a missing Twilio configuration error |
| Live SMS and email | Unverified. No authorized live destinations or provider credentials were supplied. |

The MySQL suite verifies schema mappings, uniqueness, foreign keys, atomic consumption, concurrent issuance, resend versus verification, expiration during delivery, late acceptance, rollback, cleanup, issuance controls across sessions and secret handling. MockMvc covers login validation, CSRF, session fixation protection, verification, protected access and logout. SMTP and HTTP provider transports are stubbed in automated tests. The default test run has no database or provider dependency.

Wave-by-wave results and resolved defects are recorded in [the development log](development-log.md).

## Manual mock-mode browser procedure

1. Start the packaged JAR against the development schema in mock mode.
2. Visit `/dashboard.html` directly and check that the browser returns to sign-in.
3. Submit an incorrect password and check for the generic credential error. Use the configured demo credentials and check that the verification screen appears.
4. While verification is pending, request the dashboard again. Follow **Continue existing verification** to return to the challenge.
5. Expand **Simulated delivery inbox**. Observe the expiration countdown and the resend cooldown. After the cooldown, resend and confirm that the inbox shows the replacement challenge's portions.
6. Enter one incorrect portion and check for a generic code error. Enter both current portions and check that the dashboard displays the signed-in username. Repeat from a fresh challenge and let it expire to confirm that the screen requires a replacement.
7. Sign out and confirm that a direct dashboard request redirects to sign-in. The dashboard API should return 401 without authentication.
8. Repeat at a narrow viewport and confirm that labels and controls fit without horizontal scrolling.
