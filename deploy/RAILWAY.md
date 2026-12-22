# Railway deployment

Railway is the lowest-maintenance option: it builds the repository's `Dockerfile`, supplies a public
HTTPS domain, and offers a MySQL service in the same private project. It requires a Railway account
and a small monthly usage budget (Hobby plan).

## 1. Create the project

1. Sign in at <https://railway.com> with GitHub.
2. Create a project from the `cccc1ccc/smart-campus-secondhand` repository.
3. Add a **MySQL** service in the same project. Keep it private; do not add a public TCP proxy.
4. On the app service, add a public domain under **Settings → Networking → Generate Domain**.

`railway.json` makes Railway build the existing Dockerfile and check `/api/meta`.

## 2. App service variables

Set these on the application service.

```text
SPRING_PROFILES_ACTIVE=prod
DB_URL=jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC&allowPublicKeyRetrieval=true&useSSL=false
DB_USER=${{MySQL.MYSQLUSER}}
DB_PASSWORD=${{MySQL.MYSQLPASSWORD}}
# Comma-separated student numbers allowed into /#/admin. Defaults to empty when unset.
ADMIN_STUDENT_NUMBERS=<your-student-no>
# Security switches (defaults shown; see docs/SECURITY_HARDENING.md)
RATE_LIMIT_ENABLED=true
RATE_LIMIT_LOGIN_MULTIPLIER=1
CSRF_GUARD_ENABLED=true
TRUST_PROXY=true
UPLOAD_DAILY_LIMIT=30
MAIL_TRANSPORT=api
BREVO_API_KEY=xkeysib-your-api-key
MAIL_FROM=Campus Loop <verified-sender@example.com>
# Required only when MAIL_TRANSPORT=smtp (optional for MAIL_TRANSPORT=api):
# MAIL_HOST=smtp-relay.brevo.com
# MAIL_USERNAME=your-smtp-login
# MAIL_PASSWORD=your-smtp-key
```

If Railway's variable names for the MySQL template differ, open the MySQL service's **Variables**
tab and reference the visible `MYSQLHOST`, `MYSQLPORT`, `MYSQLUSER`, `MYSQLPASSWORD` and
`MYSQLDATABASE` values. Do not expose the database publicly.

### Why mail goes over HTTPS, not SMTP

**Railway drops outbound SMTP.** Ports 25, 465, 587 and even 2525 all fail at the TCP connect step:
the application sees `MailConnectException: Couldn't connect to host, port: smtp-relay.brevo.com, 587;
timeout 5000` and returns HTTP 503 to the register page. The connection is silently dropped rather
than refused, so it always looks like a timeout and never like an authentication error.

The application therefore ships two transports behind `VerificationSender`:

| `MAIL_TRANSPORT` | Implementation | Port | Where it works |
|---|---|---|---|
| `smtp` (default) | `SmtpVerificationSender` (JavaMail) | 587 / 2525 | VPS, Docker, local `demo` profile |
| `api` | `BrevoApiVerificationSender` (`POST /v3/smtp/email`) | 443 | Railway and any host that blocks SMTP |

`api` does **not** remove `MAIL_FROM` (it is still the sender address), while `MAIL_HOST`,
`MAIL_USERNAME` and `MAIL_PASSWORD` are now optional when `MAIL_TRANSPORT=api` and validated at
startup only when `MAIL_TRANSPORT=smtp`.

Create the API key in Brevo under **Settings → SMTP & API → API Keys**. Grant
`Transactional email → Write` only; a key without that permission returns 401, and a key that is
pasted with a missing tail also returns 401. API keys start with `xkeysib-`, SMTP keys with
`xsmtpsib-`; they are not interchangeable.

`app.mail.brevo.api-key` is read from `BREVO_API_KEY`; when `MAIL_TRANSPORT=api` and the key is
missing, the application refuses to start rather than silently accepting registrations it cannot
deliver.

### Sender requirements

Brevo's free tier (300 messages/day at the time of writing) is enough for a friends beta. Verify the
sender address under **Senders, Domains & Dedicated IPs**; `MAIL_FROM` must use that exact address,
otherwise the API returns `400 Sender not valid`. A free-mail sender (`@gmail.com`) cannot have
domain-level DKIM or DMARC, so Brevo flags it as `Freemail domain is not recommended`: codes are
delivered but may land in the recipient's spam folder. Add SPF/DKIM/DMARC for a real domain only if
the beta grows.

The `prod` profile disables seed data, forces secure session cookies, and groups in the MySQL and
mail profiles.

## 3. Deploy and test

1. Deploy the app service.
2. Wait for the health check to pass.
3. Open the generated `*.up.railway.app` domain.
4. Request a code with an `@student.must.edu.mo` address and complete registration.
5. Restart/redeploy the app and confirm the account still exists.

## 4. Operations

- Enable MySQL volume backups and test a restore.
- Set a Railway usage alert and spending limit.
- Keep the MySQL service private; only the app needs private-network access.
- Use a custom domain later by adding Railway's CNAME and TXT records.
- Before sharing widely, add IP-based rate limiting, moderation and a privacy notice.

For the self-hosted Caddy/VPS equivalent, see [README.md](README.md) in this directory.
