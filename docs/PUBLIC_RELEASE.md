# Public Release Notes — v1.0.0

Status: release candidate ready; online host not yet attached.

The first public release is a **fake-data interactive demo**, not a production marketplace for real
users. The code and test work are preserved on top of the course implementation.

## Security changes

| Issue | Change | Verification |
|---|---|---|
| Stored XSS through names, request keywords and match cards | Added `tEsc()` and escaped all user-controlled interpolation in translation templates | Static source check and browser CSP defense |
| Anonymous enumeration of want-to-buy requests | Removed public `GET /api/requests/{id}` and its unused service method | Runtime returns 405; no details returned |
| Fail-open GET authorization | Replaced blacklist with explicit public allowlist and context-path normalization | `AuthInterceptorTest`; anonymous private GET returns 401 |
| H2 console on the public port | Disabled by default | Runtime `/h2-console` returns 404 |
| Real-looking demo identities and shared password | Replaced with `Demo Seller/Buyer`, `900000…` numbers, `example.test` emails, no phone numbers | Seed source and demo login checked |
| Missing browser hardening | Added CSP, nosniff, frame deny, referrer and permissions policy; HSTS over HTTPS | `SecurityHeadersFilterTest`; runtime headers checked |
| Unvalidated external image URL | Added length and `http(s)` validation | Invalid `javascript:` URL returns 400 |
| Session cookie without `Secure` | Environment-driven; forced true in public Compose | Configuration and runtime startup checked |
| Generic error handling leaked 500 for missing routes | Added 400/404/405 handlers | `/h2-console` 404, removed detail 405 |

## Verified locally

- 54 tests, 0 failures
- Parent project packaging succeeds
- Public reads work anonymously; personal reads require a session
- Demo login works with the fictional account
- CSP and related headers are present
- Both Compose files and all workflow/YAML files parse successfully

Not verified locally:

- Docker image build and container startup: Docker is not installed on this machine
- Caddy certificate issuance: requires a real domain and a public server
- MySQL container initialization: requires Docker

## Public repository privacy

The historical course sections in `README.md`, `docs/DESIGN.md` and `docs/PROJECT_LOG.md` still
contain team member names and student numbers. They are already part of the course record. Before
making the repository broadly public, the owner should decide whether to replace those identifiers
with role labels. Course PDF/DOCX files are also still in `docs/` and may contain personal details.

The active demo login only uses fictional accounts; no real phone number is generated.

## Go-live checklist

- [ ] Choose a domain and point its `A` record to the server
- [ ] Choose a Linux VPS with at least 2 GB RAM and Docker Compose
- [ ] Copy `.env.example` to `.env`; set strong DB passwords, domain and ACME email
- [ ] Run `docker compose -f deploy/docker-compose.public.yml --env-file .env up -d --build`
- [ ] Confirm the container health check is healthy
- [ ] Open `https://DOMAIN`; verify certificate, login and API 401 behaviour
- [ ] Add the live URL and screenshot to README
- [ ] Run a backup, then test the documented reset procedure
- [ ] For a true public launch, tag `v1.0.0` after the demo has been stable for several days

## Residual risks before real users

- The demo account is intentionally shared and can edit demo data. Reset the database after abuse.
- No login rate limiter beyond the five-attempt account lockout.
- No CSRF token; `SameSite=Lax` is the current defense.
- No content moderation/reporting, email verification, privacy policy or terms page.
- MySQL schema still uses Hibernate `ddl-auto=update`; add Flyway before persistent real data.
- Demo database is disposable and does not have automated off-host backups.
