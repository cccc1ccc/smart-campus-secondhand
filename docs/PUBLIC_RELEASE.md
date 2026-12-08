# Friends Beta Release Notes — v1.0.0

Status: **deployed and live** on Railway with managed MySQL and the Brevo HTTPS API for mail.

Live URL: https://smart-campus-secondhand-production.up.railway.app

The self-hosted VPS route (Docker + Caddy) remains available as an alternative; see
[../deploy/README.md](../deploy/README.md). The managed Railway route is documented in
[../deploy/RAILWAY.md](../deploy/RAILWAY.md).

This release is an online marketplace for a small group of MUST students. Registration requires a
working `@student.must.edu.mo` mailbox. It is not a public anonymous marketplace and does not handle
payments.

## MUST student verification

- The registration form asks for a student number only; the campus address is built from it
  (`1240016186` becomes `1240016186@student.must.edu.mo`) and shown live under the field.
- That address must end exactly with `@student.must.edu.mo`.
- A six-digit code is sent to that address and stored only as a BCrypt hash.
- Codes expire after 10 minutes, allow five attempts and are consumed after one successful use.
- A second request within 60 seconds returns 429; each address is limited to five requests per day.
- Requesting a new code invalidates the previous unconsumed code.
- Local development prints codes to the console; online profiles require mail configuration and fail
  at startup when it is missing.
- Online delivery uses the Brevo HTTPS API (`MAIL_TRANSPORT=api`), because Railway drops outbound
  SMTP on every port. A normal host can keep the default SMTP transport.

## Security changes

| Issue | Change | Verification |
|---|---|---|
| Stored XSS through names, request keywords and match cards | Added `tEsc()` and escaped all user-controlled interpolation in translation templates | Static source check and CSP defense |
| Anonymous enumeration of want-to-buy requests | Removed public `GET /api/requests/{id}` and its unused service method | Runtime returns 405; no details returned |
| Fail-open GET authorization | Replaced blacklist with explicit public allowlist and context-path normalization | `AuthInterceptorTest`; anonymous private GET returns 401 |
| H2 console on the public port | Disabled by default | Runtime `/h2-console` returns 404 |
| Outside e-mail could register | MUST mailbox code verification | Runtime non-MUST e-mail returns 400; valid code completes registration |
| Missing browser hardening | Added CSP, nosniff, frame deny, referrer and permissions policy; HSTS over HTTPS | `SecurityHeadersFilterTest`; runtime headers checked |
| Unvalidated external image URL | Added length and `http(s)` validation | Invalid `javascript:` URL returns 400 |
| Session cookie without `Secure` | Environment-driven; forced true in public Compose | Configuration check |
| Generic error handling leaked 500 for missing routes | Added 400/404/405 handlers | `/h2-console` 404, removed detail 405 |

## Verified locally

- 78 tests, 0 failures
- Parent project packaging succeeds
- Public reads work anonymously; personal reads require a session
- Non-MUST verification request returns 400
- A local logging-delivery code completed registration
- A reused student number was rejected
- A second code request during cooldown returned 429
- CSP and related headers are present
- Both Compose files parse successfully
- Brevo API accepts the sender and returns 201 with a `messageId`
- Registering with `studentNo=9999000001` and a wrong e-mail stored `9999000001@student.must.edu.mo`
- Publishing with a vague description returned `matchCount: 0` (hint shown), a clear one returned `1`,
  and a category without buyer requests returned `null` (no hint)

## Verified on the live deployment

- A real `@student.must.edu.mo` mailbox received the code and completed registration
- Home 200, `/api/meta` 200, `/api/search` 200, anonymous private API 401
- `/h2-console` 404, non-MUST e-mail 400
- CSP/HSTS/nosniff/X-Frame-DENY and `Cache-Control: no-store` present

Not verified locally:

- Docker image build and container startup: Docker is not installed on this machine
- Caddy certificate issuance: requires a real domain and public server
- MySQL container initialization: requires Docker

## Repository privacy

Historical course sections in `README.md`, `docs/DESIGN.md` and `docs/PROJECT_LOG.md` still contain
team member names and student numbers. The owner should decide whether to replace those identifiers
with role labels before broad distribution. Course PDF/DOCX files are also still in `docs/` and may
contain personal details.

The online database starts empty and contains no seeded demo accounts.

## Go-live checklist

- [ ] Choose a domain and point its `A` record to the server
- [ ] Choose a Linux VPS with at least 2 GB RAM and Docker Compose
- [ ] Create an SMTP account and verify the sender address
- [ ] Copy `.env.example` to `.env`; set DB passwords, domain, ACME and SMTP values
- [ ] Run `docker compose -f deploy/docker-compose.public.yml --env-file .env up -d --build`
- [ ] Confirm the app container is healthy and Caddy obtained a certificate
- [ ] Register with a real MUST mailbox and verify the received code
- [ ] Restart the stack and confirm the account still exists
- [ ] Take and restore-test an off-host database backup
- [ ] Add the live URL to README and share it only with the intended friends
- [ ] Tag `v1.0.0` after the beta has been stable for several days

## Residual risks

- No IP-based rate limiting for login or verification requests.
- No CAPTCHA; e-mail daily limits reduce but do not eliminate abuse.
- No password reset or e-mail change flow.
- No CSRF token; `SameSite=Lax` is the current defense.
- No moderation/reporting, audit log, privacy policy or terms page.
- MySQL schema still uses Hibernate `ddl-auto=update`; add Flyway before larger use.
- No automated off-host backups until the operator configures them.
