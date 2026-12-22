# Version History — Campus Loop

A single record of every release of the smart campus second-hand platform, from the course
proposal to the current online beta. The detailed engineering narrative stays in
[`PROJECT_LOG.md`](PROJECT_LOG.md); this page is the reader-friendly summary.

- **Repositories** — personal `cccc1ccc/smart-campus-secondhand`, team
  `MUST-Workspace/D2-team11-project` (both at the same commit)
- **Live beta** — https://smart-campus-secondhand-production.up.railway.app
- **Release line** — v0.1 (2026-10-08) to v1.12 (2026-12-22), 14 milestones
- **Tests** — 121 passing

## Version overview

| Version | Date | Milestone | Representative commit |
| --- | --- | --- | --- |
| v0.1 | 2026-10-08 | Task 1 project proposal for a campus second-hand platform | `789ceca` |
| v0.2 | 2026-10-19 | Task 2 User Requirements Specification (F1–F8, actors, matching rule) | `09bd3a4` |
| v1.0 | 2026-11-05 | Working implementation of F1–F8 on Spring Boot + H2, one-click launcher, EN/中文 UI | `c5447c0`, `a86f9d9`, `cb4d9ab` |
| v1.1 | 2026-12-03 | Secure public demo release, MUST student e-mail verification, VPS + Railway guides | `f6d5ac7`, `11db26b`, `726d6fa` |
| v1.2 | 2026-12-05 → 12-06 | Notification ranking/count fixes, grouped inbox merged, CI workflows dropped | `19deb35`, `5ab9855`, `8ce0ae9` |
| v1.3 | 2026-12-07 | Deployed live on Railway (Docker build, managed MySQL) | `314fcb9` |
| v1.4 | 2026-12-08 | Verification codes over the Brevo HTTPS API; scoring internals hidden; thin-description hint; student-number-only registration | `2875305`, `8a93280`, `f1edbdd` |
| v1.5 | 2026-12-12 | Redesigned frontend merged onto the live backend, all prior fixes reapplied | `04e1d3a`, `04ad010` |
| v1.6 | 2026-12-13 | Unrelated LLM testing artifacts removed; six photo demo listings and local images | `127b303`, `8abf072`, `a82a865` |
| v1.7 | 2026-12-14 | Teacher registration, RMB pricing, mobile hardening | `59a3606` |
| v1.8 | 2026-12-14 | Admin console: delete any listing, ban/unban users; owner as default admin | `0a38352`, `e9c4d1d` |
| v1.9 | 2026-12-14 | Demo account follows the environment; login by student number only | `b1b709b`, `64ddd5e` |
| v1.10 | 2026-12-14 | Compliance loop (consent, audit log, time-boxed bans, reversible hiding) and product loop (photo upload, reporting) | `c47f692` |
| v1.11 | 2026-12-14 | Live defence: per-IP rate limits, JSON-only writes with Origin check, upload quota, security playbook and smoke check | `c0f1a6c` |
| v1.12 | 2026-12-16 → 12-22 | `@must.edu.mo` teacher auth, MySQL `LONGBLOB` photo fix, image-read quota split, seller contact, neutral login copy, concurrency locks, and final submission polish | `9c4e5e5`, `1483d61`, `940c671`, `362cf07`, `b6a32f9`, `efba353`, `ce5432a` |

## What each release added

### v0.1 — Proposal (2026-10-08)
Problem diagnosis for campus trading, proposed treatment, functional scope, team profile and plan of
work. Establishes the group identity (Group 11 · SeekDeep) and the GitHub repository.

### v0.2 — Requirements (2026-10-19)
Task 2 URS with a context diagram, use cases and the rule-based matching contract (F1–F8). Later
reduced in scope for v1 while keeping matching, which the URS records explicitly.

### v1.0 — First working build (2026-11-05)
- Java 21 + Spring Boot 3, JPA, H2 file database, server-rendered SPA.
- Publish/edit/delete listings (title, category, description, condition, price, photo URL).
- Search with keyword, category, condition, budget and sorting; favorites; want-to-buy requests.
- Rule-based matching with in-system notifications and a status history (Available → Reserved → Sold).
- BCrypt passwords, five-attempt/ten-minute lockout, CSP and security headers.
- One-click Windows launcher and an English / 中文 switch.

### v1.1 — Secure demo and registration gate (2026-12-03)
- Registration limited to verified MUST mailboxes: six-digit code, 10-minute expiry, single use,
  five attempts, 60-second resend cooldown, daily limit.
- Public-release hardening: escaped output, explicit public API allowlist, disabled H2 console,
  secure session cookies in online profiles.
- Deployment documentation for both a VPS (Docker + Caddy) and Railway.

### v1.2 — Notification polish (2026-12-05 → 12-06)
- Unread count refresh and match-score ordering fixed.
- Grouped notification inbox merged with the earlier fixes kept.
- GitHub Actions workflows dropped; the suite runs locally.

### v1.3 — Live online beta (2026-12-07)
Railway hosts the app from the repository Dockerfile with a managed MySQL instance. The live URL is
recorded and the health check respects Railway's dynamic `PORT`.

### v1.4 — Deliverable mail and honest UI (2026-12-08)
- Railway drops outbound SMTP (25/465/587/2525), so codes move to the Brevo HTTPS API on port 443;
  both transports stay behind one `VerificationSender` interface.
- Scoring internals hidden from the UI; sellers with a thin description get a publishing hint.
- Registration asks for the student number only; the campus address is derived server-side.

### v1.5 — Frontend redesign merge (2026-12-12)
A parallel frontend rewrite (SVG icon set, new topbar and ambient layout) merged onto the live
backend without losing the v1.4 behaviour; backend contract unchanged.

### v1.6 — Cleanup and photo demo data (2026-12-13)
- Unrelated LLM-assisted mutation-testing artifacts removed from the project.
- Six curated listings with local product photos, seeded once on an empty hosted database by an
  idempotent runner.

### v1.7 — Teacher registration, RMB and mobile (2026-12-14)
- Register page offers **Student / Teacher**; each derives its own campus domain
  (`@student.must.edu.mo` / `@teacher.must.edu.mo`) from the typed number.
- Prices switch from MOP to **RMB**, rendered as `¥` in cards, detail, my-listings, budgets and
  notifications.
- Mobile hardening: 16px inputs (no iOS zoom), horizontally scrollable tables, tighter auth/hero
  layouts and a 380px breakpoint keeping two cards per row.

### v1.8 — Administration (2026-12-14)
- Admin console at `#/admin` with **Listings** and **Users** tables.
- Delete any listing, together with its favorites, matches, status history and notifications.
- Ban or unban an account with a reason; a banned account cannot log in and an existing session is
  rejected on its next API call. Own and administrator accounts are protected.
- Admin rights come from a configured number list (`ADMIN_STUDENT_NUMBERS`, default `1240016186`),
  not a stored role, so no schema migration is needed and revocation is immediate.

### v1.9 — Login and demo polish (2026-12-14)
- The login field asks for the **student number only** (numeric input, non-digits stripped).
- The demo account is read from `/api/meta` per environment: `9000000001` locally,
  `9000000000` (*Campus Loop Demo*) online, so *Fill demo* always works.

### v1.10 — Compliance and moderation loop (2026-12-14)
- Registration requires an explicit privacy consent; `privacyAcceptedAt` is stored server-side.
- New append-only audit log (`moderation_actions`) for hide/restore/delete/ban/unban/report decisions.
- Moderators hide a listing before deleting it; hidden listings leave search and public detail, while
  the owner still sees their own listing.
- Bans can be time-boxed and lapse automatically; the console shows the expiry.
- Users can report a listing; moderators resolve the queue by dismissing or removing it.
- Sellers upload photos directly; the server validates type/size, downscales to 1200 px, re-encodes
  to JPEG (stripping EXIF/GPS) and serves them from `/api/images/{id}`.

### v1.11 — Live defence (2026-12-14)
- Per-IP rate limits per route (login, codes, registration, uploads, admin, search, writes, reads)
  with `429` and `Retry-After`.
- Writes must be JSON and same-origin (`415`/`403`), multipart only for image upload.
- Daily upload quota per user (default 30) to stop database filling.
- `docs/SECURITY_HARDENING.md`: edge (Cloudflare WAF), account (MFA), monitoring, backup and an
  incident-response sequence; `tools/security/smoke-check.sh` re-checks the live deployment.
- Dependabot for Maven and Docker.

### v1.12 — Final submission hardening and polish (2026-12-16 → 12-22)
- Teacher registration and login support `@must.edu.mo` prefixes and full addresses (`9c4e5e5`).
- Uploaded photos are stored as `LONGBLOB` on MySQL (`1483d61`), with `GET`/`HEAD` image reads
  separated from the 20/hour upload rate limit (`940c671`).
- Listing detail pages show the seller's contact to signed-in users including the owner
  (`362cf07`, `b6a32f9`); login and registration placeholders no longer show the owner's student
  number (`efba353`).
- Explicit optimistic (`@Version` + `@DynamicUpdate`) and pessimistic (`PESSIMISTIC_WRITE`) locks
  protect listing writes, publishing caps and favorites, mapping lock conflicts to HTTP 409
  (`ce5432a`).
- Final submission polish: empty default `ADMIN_STUDENT_NUMBERS`, login-only rate-limit multiplier,
  409 vs 400 split for `DataIntegrityViolationException`, API mail transport decoupled from SMTP
  env vars, and docs synchronized to 121 passing tests.

## Current feature set

| Area | State |
| --- | --- |
| Accounts | Student / teacher registration with verified campus mailbox and recorded privacy consent, login by student number, profile editing, password change, account deletion |
| Listings | Publish, edit, delete, direct photo upload (EXIF stripped), status history (Available / Reserved / Sold), 50 active-listing cap |
| Discovery | Keyword search, category, condition, budget range, sorting, pagination |
| Matching | Category, budget, condition and keyword rules; notifications to both sides; reopen/close |
| Requests | Post, list and close want-to-buy requests |
| Moderation | Admin console: hide/restore/delete any listing, report queue, ban/unban with a reason and optional duration, audit log of every action |
| Interface | English / 中文, responsive from 380px to desktop |
| Security | BCrypt, lockout, deny-by-default API allowlist, CSP/HSTS, per-IP rate limits, JSON-only writes, upload quota, audit log |
| Quality | 121 JUnit 5 tests, packaging via `mvnw clean verify` |

## Known limitations / next steps

- Controller- and browser-level integration tests are still future work; the suite is service-level.
- No appeal channel or reporter notification after a moderation decision.
- Bans can be time-boxed, but there is no automatic notice to the banned user beyond the login message.
- Hiding is reversible; a hard delete (spam/illegal content) is still permanent.
- Payments and delivery are intentionally out of scope.

## Running it

```bash
mvnw clean test                 # 121 tests
mvnw spring-boot:run            # http://localhost:8080 (H2, seeded)
mvnw spring-boot:run -Dspring-boot.run.profiles=prod   # MySQL + Brevo HTTPS API
```

Demo accounts: local `9000000001` / `DemoOnly123!`; online `9000000000` / `DemoOnly123!`.
Administration: log in with an account listed in `ADMIN_STUDENT_NUMBERS` and open
**Admin console** from the account menu.
