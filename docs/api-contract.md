# API contract

State-changing requests require the session cookie and the CSRF header returned by `GET /api/auth/csrf`. On successful OTP verification the session ID rotates and the client should fetch a fresh CSRF token.

| Verb | Path | Request | Success |
| --- | --- | --- | --- |
| GET | /api/auth/csrf | — | 200 with `headerName` and `token` |
| POST | /api/auth/login | `username`, `password` | 200 with `status=OTP_REQUIRED`, `challengeId`, `expiresIn` |
| POST | /api/otp/verify | `challengeId`, `mobileOtp`, `emailOtp` | 200 with `status=AUTHENTICATED` and `message` |
| POST | /api/otp/resend | — | 200 with the same fields as login |
| GET | /api/auth/status | — | 200 with `status` and pending challenge fields when applicable |
| GET | /api/dashboard | — | 200 with `username` and `message` |
| POST | /api/auth/logout | — | 204 |

Status values are `ANONYMOUS`, `OTP_REQUIRED` and `AUTHENTICATED`. During a pending session after delivery failure, the status can omit the challenge ID so the client can retry by resending. The errors use `code` and `message`. Rate-limit errors use HTTP 429 and include a `Retry-After` header. Invalid credentials and unauthorized access use 401, access and CSRF denials use 403, invalid input and invalid OTP use 400, unavailable challenges use 409, expired challenges use 410, and delivery failures use 503.

The mock profile additionally offers `GET /api/otp/mock-inbox` for the active challenge in the request's pending session. It returns the two simulated portions as `mobileOtp` and `emailOtp`. An absent active inbox returns 404. The endpoint is excluded from the real profile. Login, resend and verification responses contain no OTP portions.

A submission with the current challenge ID counts as an incorrect attempt when either code field is missing, non-text or fails the four-digit format. A malformed JSON body that cannot identify a challenge returns `INVALID_REQUEST`. If a delivery error leaves a pending session without an active challenge, the client can resend once the recorded limit allows it.
