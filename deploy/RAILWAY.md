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

Set these on the application service. Replace SMTP values with your provider's values.

```text
SPRING_PROFILES_ACTIVE=prod
DB_URL=jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC&allowPublicKeyRetrieval=true&useSSL=false
DB_USER=${{MySQL.MYSQLUSER}}
DB_PASSWORD=${{MySQL.MYSQLPASSWORD}}
MAIL_HOST=smtp.example.com
MAIL_PORT=587
MAIL_USERNAME=your-smtp-username
MAIL_PASSWORD=your-smtp-password
MAIL_FROM=Campus Loop <verified-sender@example.com>
```

If Railway's variable names for the MySQL template differ, open the MySQL service's **Variables**
tab and reference the visible `MYSQLHOST`, `MYSQLPORT`, `MYSQLUSER`, `MYSQLPASSWORD` and
`MYSQLDATABASE` values. Do not expose the database publicly.

For SMTP, Brevo's free tier (300 messages/day at the time of writing) is enough for a friends beta:
use host `smtp-relay.brevo.com`, port `587`, a verified sender, and an SMTP key. Complete SPF/DKIM if
you later add a custom domain. Do not reuse an account password as `MAIL_PASSWORD`.

The `prod` profile disables seed data, forces secure session cookies, groups in the MySQL and SMTP
profiles and refuses to start when SMTP configuration is missing.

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
