# Online friends beta deployment

This deploys the Spring Boot application, MySQL 8.4 and Caddy with automatic HTTPS. It is intended
for a small group of MUST students, not anonymous public registration.

## Requirements

- A Linux VPS with Docker Engine and the Compose plugin
- A domain whose DNS `A` record points to the VPS public IPv4 address
- Inbound TCP ports 80 and 443 open; no database port exposed
- An SMTP account with a verified sender address and its submission host/port/username/password

The online profile requires SMTP at startup. Without it the app refuses to start instead of exposing
a registration flow that cannot deliver verification codes.

## Configure

```bash
cp .env.example .env
```

Set at least:

- `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`: long random database passwords
- `DOMAIN`, `ACME_EMAIL`: public hostname and certificate contact
- `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`
- `SESSION_COOKIE_SECURE=true`

Use port `587` with STARTTLS unless the provider specifies another submission port. Verify the
sender/domain in the mail provider before launching. Never commit `.env`.

For a small friends beta, Brevo's free SMTP plans (300 messages/day at the time of writing) are
sufficient. Its standard settings are `smtp-relay.brevo.com`, port `587`, a verified sender and a
dedicated SMTP key. Check the provider's current limits and complete SPF/DKIM if you use a custom
domain. Other SMTP providers work as long as they allow STARTTLS on port 587.

```text
MAIL_HOST=smtp-relay.brevo.com
MAIL_PORT=587
MAIL_USERNAME=your-brevo-login-or-smtp-user
MAIL_PASSWORD=your-brevo-smtp-key
MAIL_FROM=Campus Loop <your-verified-sender@example.com>
```

`MAIL_TRANSPORT` defaults to `smtp`, which is what this VPS path uses. If the host blocks outbound
SMTP the way Railway does, set `MAIL_TRANSPORT=api`, add `BREVO_API_KEY`, keep `MAIL_FROM` pointing
at the verified sender, and the app posts to Brevo over port 443 instead. See
[RAILWAY.md](RAILWAY.md) for the details.

## First deploy

From the repository root:

```bash
docker compose -f deploy/docker-compose.public.yml --env-file .env up -d --build
```

Wait for the application health check, then open `https://YOUR_DOMAIN`. Caddy requests the TLS
certificate automatically. The database starts empty; the online profile does not load demo data.

Check status and logs:

```bash
docker compose -f deploy/docker-compose.public.yml --env-file .env ps
docker compose -f deploy/docker-compose.public.yml --env-file .env logs -f app
```

## Verify registration

1. Open `/` and choose **Create an account**.
2. A non-MUST address must be rejected.
3. A real `@student.must.edu.mo` address must receive a six-digit message.
4. The same code must not work twice; a second request within 60 seconds must be rejected.
5. After registration, the account should survive an application restart.

## Update

```bash
git pull
docker compose -f deploy/docker-compose.public.yml --env-file .env up -d --build
```

## Backup

The friends beta contains real account and listing data. Back it up before upgrades and on a schedule:

```bash
docker compose -f deploy/docker-compose.public.yml --env-file .env \
  exec -T db sh -c 'exec mysqldump -u root -p"$MYSQL_ROOT_PASSWORD" --single-transaction secondhand' \
  > backup-$(date +%F).sql
```

Store backups off the server and restrict access. Do not run `down -v` after friends start using
the site unless you intentionally want to erase all accounts and listings.

## Before opening beyond friends

- Add Flyway migrations instead of relying on Hibernate schema updates.
- Add IP-based request limits for login and verification e-mail.
- Add moderation/reporting, audit logging and account recovery.
- Publish privacy and terms pages and define a data-retention policy.
- Configure off-host backups with retention and test a restore.
- Use an institutional or transactional mail sender with SPF/DKIM configured.
