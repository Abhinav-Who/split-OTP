# Testing report

Release verification in progress. See [the development log](development-log.md) for completed checks and [the resume checkpoint](../RESUME.md) for the verification step.

## Manual mock-mode browser procedure

1. Start the packaged JAR against the development schema in mock mode.
2. Visit `/dashboard.html` directly and check that the browser returns to sign-in.
3. Submit an incorrect password and check for the generic credential error. Use the configured demo credentials and check that the verification screen appears.
4. While verification is pending, request the dashboard again. Follow **Continue existing verification** to return to the challenge.
5. Expand **Simulated delivery inbox**. Observe the expiration countdown and the resend cooldown. After the cooldown, resend and confirm that the inbox shows the replacement challenge's portions.
6. Enter one incorrect portion and check for a generic code error. Enter both current portions and check that the dashboard displays the signed-in username. Repeat from a fresh challenge and let it expire to confirm that the screen requires a replacement.
7. Sign out and confirm that a direct dashboard request redirects to sign-in. The dashboard API should return 401 without authentication.
8. Repeat at a narrow viewport and confirm that labels and controls fit without horizontal scrolling.
