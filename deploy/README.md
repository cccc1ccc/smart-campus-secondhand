# Public demo deployment

This deploys the Spring Boot application, MySQL 8.4 and Caddy with automatic HTTPS. The public
demo uses fake seed data and a disposable database. Do not put real user data in it.

## Requirements

- A Linux VPS with Docker Engine and the Compose plugin
- A domain whose DNS `A` record points to the VPS public IPv4 address
- Inbound TCP ports 80 and 443 open; no database port exposed

## First deploy

From the repository root:

```bash
cp .env.example .env
# Edit .env: set DB_PASSWORD, MYSQL_ROOT_PASSWORD, DOMAIN and ACME_EMAIL.
docker compose -f deploy/docker-compose.public.yml --env-file .env up -d --build
```

Wait for the application health check, then open `https://YOUR_DOMAIN`. Caddy requests the TLS
certificate automatically. Check status with:

```bash
docker compose -f deploy/docker-compose.public.yml --env-file .env ps
docker compose -f deploy/docker-compose.public.yml --env-file .env logs -f app
```

## Update

```bash
git pull
docker compose -f deploy/docker-compose.public.yml --env-file .env up -d --build
```

## Backup

```bash
docker compose -f deploy/docker-compose.public.yml --env-file .env \
  exec -T db sh -c 'exec mysqldump -u root -p"$MYSQL_ROOT_PASSWORD" --single-transaction secondhand' \
  > backup-$(date +%F).sql
```

The password is read from the database container's environment; do not paste it into a ticket or
commit it.

## Reset demo data

Because the demo is disposable, resetting is allowed and useful after vandalism:

```bash
docker compose -f deploy/docker-compose.public.yml --env-file .env down -v
docker compose -f deploy/docker-compose.public.yml --env-file .env up -d --build
```

This deletes the database and Caddy certificate volumes; the next start recreates fake seed data
and requests a new certificate.

## Before real users

This demo profile is not an operations-ready marketplace. Before accepting real accounts, add
Flyway database migrations, authentication rate limiting, moderation/reporting, audit logging,
backups with retention, privacy/terms pages, and a real email verification flow.
