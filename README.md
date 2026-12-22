# Smart Campus Second-hand Trading Platform

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

Course: Software Engineering (MUST) &nbsp;|&nbsp; Final Submission — Campus Loop
Group Number: 11 &nbsp;|&nbsp; Group Name: SeekDeep
Team Leader: Wu Yutong (1240016186)

A campus marketplace for Macau University of Science and Technology students to publish
second-hand items, search and filter listings, post want-to-buy requests, and receive
automatic buyer-seller matches.

## Current status

Campus Loop is a **live online beta** for MUST students, deployed on Railway with a managed MySQL
database. Verification codes are delivered through the **Brevo HTTPS API**: Railway drops all
outbound SMTP ports (25, 465, 587 and 2525 all fail with a connect timeout), so the app talks to
Brevo over port 443 instead. A real `@student.must.edu.mo` mailbox has completed registration
end to end.

| Area | Current state |
|---|---|
| Access | Students and teachers register with a verified campus mailbox (`@student.must.edu.mo` / `@must.edu.mo`); students enter their student number, while teachers enter their `@must.edu.mo` prefix or full address |
| Registration | Six-digit e-mail code; 10-minute expiry, single use, 5 attempts, 60-second resend cooldown |
| Core flows | Browse/search, publish, edit/delete, favorites, want-to-buy requests, automatic matching, notifications, profile |
| Security | Escaped user content, explicit public API allowlist, disabled H2 console, CSP/HSTS, secure session cookie in online profiles |
| Persistence | MySQL online; H2 file database for local development |
| Payments | Intentionally out of scope; the project does not process money |
| Quality | 121 tests passing |
| Deployment | Railway (Dockerfile build + managed MySQL + Brevo HTTPS API mail); VPS Docker + Caddy config kept as an alternative |
| Live URL | **https://smart-campus-secondhand-production.up.railway.app** |

### Implemented behaviour

- Students and teachers publish listings with category, condition, price in **RMB (¥)**, description
  and an optional photo; each account derives its campus address from the chosen role.
- Search supports keyword, category, condition, budget range, sorting and pagination.
- Buyers can post requests; the rule engine matches category, budget, condition and keywords, then
  sends in-system notifications to both sides.
- Listing state moves through Available, Reserved and Sold with a status history.
- Sellers upload a photo directly (JPEG/PNG/WebP, 5 MB); the server downscales, re-encodes to JPEG
  and strips EXIF (including GPS) before storing it, and serves it from `/api/images/{id}`.
- Any signed-in user can report a listing; moderators get a queue and can hide (reversible),
  restore, or delete, with every decision written to an append-only audit log.
- Registration requires an explicit privacy consent whose timestamp is stored; bans can be
  time-boxed and lapse automatically.
- Login accepts the **student number** (students) or the **`@must.edu.mo` address** (teachers); accounts are protected by BCrypt hashes and a
  five-attempt, ten-minute lockout.
- The interface switches between English and Simplified Chinese and works from 380px phones to
  desktop, with horizontally scrollable tables and no zoom-on-focus on iOS.

The full release history, from the first proposal to the current online beta, is summarised in
[`docs/VERSION_HISTORY.md`](docs/VERSION_HISTORY.md).

### Administration

Moderators are **not** a stored role: a comma-separated allow-list of student numbers in
`app.admin.student-numbers` (environment variable `ADMIN_STUDENT_NUMBERS`) decides who is an
administrator, so access is granted or revoked without touching the database and takes effect on the
next request. The default list is **empty** so no personal identifier is hardcoded in the
repository; set `ADMIN_STUDENT_NUMBERS` in the environment to enable moderation.

A configured account sees **Admin console** in the account menu with four tabs:

- **Listings** — hide (reversible), restore, or delete any listing (favorites, matches, status
  history and notifications are removed with it). Owners keep their own delete on *My listings*.
- **Reports** — review user complaints and dismiss or remove the reported listing.
- **Users** — ban or unban an account with an optional reason and length. A banned account cannot
  log in, and an existing session is rejected on its next API call. Administrator and own accounts
  are protected.
- **Audit log** — append-only record of who did what, when and why.

Endpoints: `GET /api/admin/listings`, `POST /api/admin/listings/{id}/hide`,
`POST /api/admin/listings/{id}/restore`, `DELETE /api/admin/listings/{id}`,
`GET /api/admin/reports`, `POST /api/admin/reports/{id}/dismiss`, `GET /api/admin/users`,
`POST /api/admin/users/{id}/ban`, `GET /api/admin/audit`. All return 403 for a caller whose number
is not on the list.

### Professional, ethical and legal impact

A dedicated assessment ([`docs/ETHICS_LEGAL_IMPACT.md`](docs/ETHICS_LEGAL_IMPACT.md)) inventories the
decisions that create external impact and rates each on three axes:

| Axis | What is assessed | Example finding |
|---|---|---|
| Professional | ACM/IEEE-CS code of ethics, claim accuracy, competence boundaries, disclosure | 121 tests and published performance figures back every quality claim; legal limits are stated rather than implied |
| Ethical | Data minimisation, fairness of matching, moderation power, autonomy, honesty, inclusion | Matching is deterministic with published weights; bans carry a reason, can be time-boxed and every moderation action is audited. An appeal channel is still missing |
| Legal | Macau PDPA (Law 8/2005), cross-border transfer, consumer/marketplace rules, IP and licences | Consent is recorded and erasure cascades; processor agreements, a retention schedule and counsel review of the notice are still open |

Concretely implemented: read models never expose student numbers or e-mail addresses, credentials and
verification codes are stored hashed, codes are rate-limited and single-use, account deletion
cascades, uploaded images are re-encoded to strip EXIF, consent is recorded with a timestamp,
moderators cannot act on their own or other administrator accounts, and every moderation action is
written to an audit log. Open items with the highest exposure are the **cross-border transfer basis**
for Railway/Brevo and **counsel review of the privacy notice**; both are flagged for review before
the beta is used beyond the course.

Third-party obligations are recorded in [`NOTICE`](NOTICE): Apache-2.0, LGPL-2.1, MPL-2.0/EPL-1.0,
GPL-2.0-with-FOSS-exception (MySQL Connector/J) and EPL-2.0 dependencies, plus the Unsplash-licensed
placeholder photographs used by the six demo listings.

### Live security posture

The public deployment is defended in layers; the runbook with console steps, monitoring and an
incident-response sequence is [`docs/SECURITY_HARDENING.md`](docs/SECURITY_HARDENING.md).

| Layer | Implemented now | Still an operator task |
| --- | --- | --- |
| Edge | Railway TLS, HSTS, strict CSP, no CDN | Cloudflare proxy + WAF + rate rules, hide the origin |
| Application | Deny-by-default API, JSON-only writes with Origin check, per-IP limits, upload quota, escaped output | Gateway-level limits when scaling past one instance |
| Accounts | BCrypt, 5-failure lockout, fresh session on login, admin allow-list, timed bans, audit log | MFA for the admin account |
| Detection | 429/403/401 signals in logs, moderation audit, `/api/meta` health probe | Uptime + error-rate alerts, Dependabot review |

```bash
BASE_URL=https://smart-campus-secondhand-production.up.railway.app tools/security/smoke-check.sh
```

The check covers headers, anonymous admin access, CSRF rejection (`415`/`403`), rate limiting (`429`
with `Retry-After`) and — when `DEMO_ACCOUNT`/`DEMO_PASSWORD` are set — the session cookie flags.

### Quantitative evaluation

The proposal's numeric targets are measured, not asserted. Both are checked on every build by
JUnit and can be reproduced over HTTP with the scripts in `tools/eval/`:

| Metric | Target | Measured | Evidence |
| --- | --- | --- | --- |
| Filtered search P95 at 5,000 listings | < 2,000 ms | **14 ms** service-level (30 queries) · **30.4 ms** over HTTP (240 requests, concurrency 12) | `SearchPerformanceTest`, `tools/eval/loadtest-search.mjs` |
| F5 matching recall, 50 sample groups | ≥ 85 % | **100 %** group recall (73.7 % pair recall@3) | `MatchingQualityTest` + `EvalDataset` |
| F5 top-3 precision | ≥ 70 % | **93.3 %** | `MatchingQualityTest` |

Method, datasets, raw console output and screenshots are in
[`docs/evaluation/RESULTS.md`](docs/evaluation/RESULTS.md); the workload details and limitations
(H2 in-memory, warm data, synthetic labels) are stated there so the numbers are not over-read.

```bash
./mvnw -o clean test -Dtest=SearchPerformanceTest,MatchingQualityTest   # both targets
tools/eval/seed-5000.sh                                                  # 5,000-listing corpus
node tools/eval/loadtest-search.mjs                                      # HTTP P95
```

### Quality snapshot

| Check | Result |
|---|---:|
| JUnit 5 suite | 121 passed, 0 failed |
| Packaging | `mvnw.cmd clean verify` succeeds |

Tests cover the core service and registration paths. Controller, repository and browser-level
integration coverage are still future work.

## Online friends beta

The first online release is packaged for Docker with MySQL and automatic HTTPS. Registration is
restricted to verified **`@student.must.edu.mo`** addresses: the server sends a six-digit, single-use
code that expires in ten minutes. See [deploy/README.md](deploy/README.md) for the VPS, DNS, SMTP and
TLS checklist, or [deploy/RAILWAY.md](deploy/RAILWAY.md) for the lower-maintenance managed route.

Two delivery transports are implemented behind the `VerificationSender` interface. `MAIL_TRANSPORT=smtp`
(the default) sends over JavaMail and suits a normal VPS; `MAIL_TRANSPORT=api` posts to the Brevo
`/v3/smtp/email` endpoint over HTTPS and is required on Railway. See
[deploy/RAILWAY.md](deploy/RAILWAY.md) for the exact variables.

```bash
cp .env.example .env
docker compose up -d --build       # requires SMTP settings in .env
```

The online database starts empty; the fictional demo accounts exist only in the local default
profile. This is a friends-only beta, not a real trading or payment service. Security reports
should follow [SECURITY.md](SECURITY.md).

### Local quick start

```bash
mvnw.cmd spring-boot:run
```

Open <http://localhost:8080>. Local development seeds fictional accounts; the primary demo login is
student number `9000000001` / `DemoOnly123!`. In local development, verification codes are printed in
the server console instead of being e-mailed.

---

## 1. Team Profile

| Member | Student No. | Main Functional Ownership | Initial Strength Focus |
| --- | --- | --- | --- |
| Wu Yutong | 1240016186 | User account and product listing management | Programming and organization |
| Wang Yike | 1240012305 | Product search, filtering, sorting and favorites | Programming and system design |
| Chen Moxiong | 1240008865 | Want-to-buy requests and buyer-seller matching | Programming and problem solving |
| Gao Shengzhe | 1240008949 | Transaction status and notifications | Documentation, integration and presentation |

All members participate in requirements analysis, design, implementation, testing,
documentation and presentation. Work is divided by **functional features**, not by
technical layers.

---

## 2. Problem Diagnosis

University students often own used textbooks, electronic devices and household items that
are still usable but no longer needed, while other students want to buy them below the new
price. Today this information is scattered across chat groups, social-media posts and
personal contacts, which leads to:

- fragmented information,
- inefficient searching,
- repeated manual communication,
- difficulty connecting a suitable buyer with a suitable seller.

## 3. Proposed Treatment

A single campus-focused platform that provides ordinary marketplace functions **and**
automatic data processing: the system continuously compares active product listings with
want-to-buy requests and reports potential matches by category, keywords and price range.
The project uses straightforward **rule-based** processing rather than complex AI.

### 3.1 Typical Use Scenario

Student A lists a used monitor at **¥800** under Electronics. Student B has posted a
want-to-buy request for a monitor with a budget of **¥600-900**. The system compares the
two records, marks them as a potential match, and notifies Student B. If both agree to
trade, the item status moves from Available → Reserved → Sold.

---

## 4. Functional Features

| ID | Feature | Description |
| --- | --- | --- |
| **F1** | User Registration and Login | Students create an account, log in and maintain basic profile information. |
| **F2** | Product Listing Management | Sellers publish a product with title, category, description, condition and price, and can edit or mark it as sold. |
| **F3** | Product Search, Filter and Sort | Buyers search by keyword and filter or sort results by category, price and condition. |
| **F4** | Want-to-buy Requests | Buyers publish a request containing desired item, category, budget and basic requirements. |
| **F5** | Automatic Buyer-Seller Matching | The system compares active listings with want-to-buy requests and reports potential matches. |
| **F6** | Favorites | Users save products they may want to purchase later. |
| **F7** | Transaction Status Management | Users track item status: Available / Reserved / Sold. |
| **F8** | Notifications | Users receive in-system notifications when a potential match is found or a relevant item status changes. |

### 4.1 Matching Rule (F5)

A pair is reported as a match when:

1. the categories are the same,
2. the keyword similarity is above a set threshold,
3. the asking price falls inside the buyer's stated budget range.

Candidates are ranked by a weighted score:

```
score = 0.40 * category + 0.35 * price overlap + 0.25 * condition
```

Only pairs scoring above **0.70** are shown to the user.

---

## 5. Plan of Work

| Week | Main Work | Expected Result |
| --- | --- | --- |
| Week 1 | Confirm project scope, user requirements, use cases and GitHub repository. | Approved proposal and requirement list |
| Week 2 | Design the main system structure, database entities and required UML diagrams. | Initial software design |
| Weeks 3-4 | Implement user accounts, product listings, search/filter and want-to-buy requests. | Basic marketplace functions |
| Weeks 5-6 | Implement automatic matching, favorites, transaction status and notifications. | Complete core functions |
| Week 7 | Integrate all functions and perform functional testing and bug fixing. | Stable integrated system |
| Week 8 | Prepare final documentation, demonstration data and presentation. | Final report and project demonstration |

## 6. Product Ownership

| Member | Owned Functional Features | Main Responsibility |
| --- | --- | --- |
| Wu Yutong | F1, F2 | Complete the user account and product publishing/management workflow. |
| Wang Yike | F3, F6 | Complete product search, filtering, sorting and the favorites function. |
| Chen Moxiong | F4, F5 | Complete want-to-buy requests and the rule-based buyer-seller matching function. |
| Gao Shengzhe | F7, F8 | Complete transaction status and in-system notification functions. |

The four members work in **two pairs**:

- **Pair A — Wu Yutong & Wang Yike** owns F1, F2, F3 and F6.
  Quality commitment: search and filtering results returned within **2 seconds** on a
  seeded database of 5,000 listings; publishing a listing reduced to at most five form
  fields and three clicks.
- **Pair B — Chen Moxiong & Gao Shengzhe** owns F4, F5, F7 and F8.
  Quality commitment: **top-3 precision ≥ 70%** on a labelled test set; a notification
  delivered within **60 seconds** of a qualifying match.

---

## 7. Success Criteria

The project is considered successful when:

1. a new user can register, publish a listing and publish a want-to-buy request within **five minutes**;
2. search and filtering return results that satisfy every selected condition in all prepared test cases;
3. on a hand-labelled test set of 50 request-listing pairs, matching reaches **recall ≥ 85%** and **top-3 precision ≥ 70%**;
4. a qualifying match produces a notification to both users within **60 seconds**;
5. search and filtering respond within **2 seconds** on 5,000 seeded listings.

## 8. Scope

**Included:** publishing and discovering items, want-to-buy requests, automatic matching,
favorites, transaction status and in-system notifications.

**Out of scope for the initial version:** online payment, delivery logistics, external
identity verification, and complex recommendation algorithms.

## 9. Technology (planned)

Java 17 + Spring Boot, MySQL 8, Maven, JUnit 5.

---

## 10. Contributions to This Report

This report was produced jointly by the four members of Group 11. Each member contributed
approximately **25%** of the total work.

| Member | Student No. | Contribution to This Report | Share |
| --- | --- | --- | --- |
| Wu Yutong | 1240016186 | Led the team; organised meetings and the task breakdown; wrote Section 1 (Team Profile) and Section 3 (Plan of Work and Product Ownership); compiled and finalised the complete report. | 25% |
| Wang Yike | 1240012305 | Wrote Section 2.1 (Problem Diagnosis) and Section 2.2 (Proposed Treatment); defined the F1-F8 functional feature list and the typical use scenario in Section 2.3; sketched the initial system structure. | 25% |
| Chen Moxiong | 1240008865 | Designed the rule-based matching method and the weighted scoring formula for F5; wrote Section 4 (Success Criteria) and the measurable quality commitments of Pair A and Pair B. | 25% |
| Gao Shengzhe | 1240008949 | Applied the MUST report template and formatting; created the GitHub repository and the project README; wrote Section 5 (Expected Result) and the project scope; proofread the final document. | 25% |

---

## 11. Version 1.0 — Implementation

**Stack:** Java 17 (compiled with `--release 17`), Spring Boot 3.5, Spring MVC + Spring Data JPA,
BCrypt password hashing, Thymeleaf-free static frontend (plain HTML/CSS/JS single-page app).
**Database:** MySQL 8 in deployment; a file-based H2 database is the default profile so the
project runs on any machine without installing a database server.

### 11.1 Requirement coverage

Every label required by the URS is present in English (the default), and the same screen can be
switched to Chinese at runtime — see [11.10](#1110-interface-language-english--中文).

| Req. | Status | Where |
| --- | --- | --- |
| REQ-1.1 Registration | Done | `AuthController#register`, `AuthService`, form validation in `RegisterForm` |
| REQ-1.2 Login, profile, account deletion, lockout | Done | `AuthService` (5 failures → 10 min lock), `UserService#changePassword/deleteAccount`, 2 h session timeout |
| REQ-2.1 Publish listing | Done | `ListingService#create`, 50 active listings per user, immediate matching trigger |
| REQ-2.2 Manage / delete listing | Done | `ListingService#update/delete`, edits only while Available, cascading cleanup |
| REQ-3.1 Search, filter, sort | Done | `SearchService` (JPA Specification, 20 per page, newest/price asc/price desc) |
| REQ-4.1 Want-to-buy requests | Done | `BuyRequestService`, 20 active requests per user, edit and close |
| REQ-5.1 Automatic matching | Done | `MatchingService` + `TextSimilarity` |
| REQ-6.1 Favorites | Done | `FavoriteService`, 200 per user, price/status change notifications |
| REQ-7.1 Transaction status | Done | `ListingService#changeStatus` + `listing_status_history` timeline |
| REQ-8.1 Notifications | Done | `NotificationService`, live bell counter, mark one / mark all, notifications grouped by want-to-buy request with match-score ranking, seller notice when a request closes, 90-day purge job |

### 11.2 How to run

**Fastest way (Windows):** double-click **`Open Campus Loop.bat`** (or `start.bat`). It starts
the packaged jar on port 8080 and opens the browser automatically; closing the console window
stops the server. The Chinese walkthrough is in `启动说明.txt`.

```bash
# 1. build and run with the embedded H2 database (default, no installation needed)
mvn spring-boot:run

# 2. open the application
#    http://localhost:8080

# 3. run the unit tests
mvn test

# 4. deploy against MySQL 8 (URS section 7.1)
mysql -u root -p -e "CREATE DATABASE secondhand CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
mvn spring-boot:run -Dspring-boot.run.profiles=mysql   # DB_USER / DB_PASSWORD env vars
```

On the first start the seeder creates **16 fictional demo users**, **5,000 listings** and
**8 active want-to-buy requests**, and runs the matcher so the Matches page is populated
immediately. Set `--app.seed.enabled=false` to start with an empty database.

### 11.3 Demo accounts (local default profile only)

These accounts use reserved `example.test` addresses and intentionally fake identities. They are
for local development and course demonstrations. The online profile disables the full seed, so these
16 accounts do not exist there; the hosted demo sign-in uses **`9000000000`** (*Campus Loop Demo*,
password `DemoOnly123!`), the owner of the six photo demo listings. `/api/meta` reports the correct
pair per environment and the login page's *Fill demo* button uses it.

| Student number | Name | Useful for |
| --- | --- | --- |
| `9000000001` | Demo Seller 01 | Seller: monitor, mouse, CLRS textbook, desk, charger, headphones |
| `9000000003` | Demo Buyer 01 | Buyer with an active `monitor 24 inch hdmi ips` request |
| `9000000004` | Demo Buyer 02 | Buyer with `algorithm textbook clrs` and `calculator ti-84` requests |
| `9000000002` | Demo Seller 02 | Buyer with an active `mouse wireless logitech` request |

### 11.4 Code layout

```
src/main/java/com/must/secondhand
├── common/      ApiResponse, PageResult, BizException, GlobalExceptionHandler, session helpers
├── config/      AuthInterceptor, PhotoListingSeeder, RateLimitFilter, RequestGuardFilter,
│                ScheduledJobs, SchemaUpgradeRunner, SecurityHeadersFilter, SeedDataRunner, WebConfig
├── controller/  Admin, Auth, BuyRequest, Favorite, Image, Listing, Match, Meta, My,
│                Notification, Report, Search, User
├── dto/         request forms (validation) and read models returned to the browser
├── model/       entities (User, Listing, ListingImage, ListingReport, BuyRequest, Favorite,
│                MatchRecord, ModerationAction, Notification, ListingStatusHistory,
│                EmailVerification) and enums
├── repository/  Spring Data JPA repositories
└── service/     AdminAccess, Admin, Auth, BuyRequest, Favorite, Image, Listing, Matching,
                 Notification, Report, Search, StudentVerification, TextSimilarity, User,
                 VerificationSender (Logging / Smtp / BrevoApi)
src/main/resources/static   index.html + css/app.css + js/app.js + js/i18n.js (single-page frontend)
src/test/java               20 test files (121 JUnit 5 tests)
```

### 11.5 REST API (session cookie authentication)

| Method & path | Purpose |
| --- | --- |
| `POST /api/auth/verification-code`, `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/auth/me` | Verification code & account session |
| `PUT /api/me`, `PUT /api/me/password`, `DELETE /api/me` | Profile, password, account deletion |
| `GET /api/search?keyword=&category=&minPrice=&maxPrice=&condition=&sort=&page=` | Search, filter, sort |
| `GET /api/listings/{id}` | Listing detail with viewer flags, seller contact (signed-in only) and status history |
| `POST /api/listings`, `PUT /api/listings/{id}`, `DELETE /api/listings/{id}` | Publish / edit / delete |
| `PUT /api/listings/{id}/status` | Available → Reserved → Sold |
| `POST /api/images`, `GET /api/images/{id}` | Direct photo upload (JPEG/PNG/WebP, 5 MB, EXIF stripped) & serving |
| `POST /api/reports` | Report a listing for moderator review |
| `GET /api/my/listings`, `GET /api/my/requests` | Owner pages |
| `POST /api/requests`, `PUT /api/requests/{id}`, `POST /api/requests/{id}/close` | Want-to-buy requests |
| `GET /api/matches` | Open matches with sub-scores |
| `GET /api/favorites`, `POST /api/favorites/{id}`, `DELETE /api/favorites/{id}` | Favorites |
| `GET /api/notifications`, `GET /api/notifications/summary`, `POST /api/notifications/{id}/read`, `POST /api/notifications/read-all` | Notifications |
| `GET/POST/DELETE /api/admin/**` | Moderation console (listings hide/restore/delete, reports, users ban/unban, audit log) |
| `GET /api/meta` | Fixed option lists + environment demo account |

All responses use the envelope `{ "success": boolean, "message": string, "data": ... }`;
errors carry an HTTP status and a user-readable English message.

### 11.6 Matching rule as implemented

A pair becomes a **candidate** when all four gates hold:

1. same category,
2. keyword similarity ≥ **0.30**,
3. asking price inside the buyer's budget interval,
4. listing condition at least as good as the buyer accepts.

Keyword similarity is computed on lower-cased, punctuation-free tokens (stop words removed):

```
matched      = Σ per buyer keyword (1.0 exact, 0.5 substring, else 0)
coverage     = matched / number of buyer keywords
precision    = matched / number of listing tokens
similarity   = 0.75 * coverage + 0.25 * precision      (capped at 1.0)
```

Candidates are ranked with the documented weighted score, and only pairs **above 0.70** are
stored and shown:

```
score = 0.40 * category + 0.35 * price overlap + 0.25 * condition
```

`condition` is graded (exact accepted condition 1.0, one grade better 0.75, two 0.5, three
0.25); `price overlap` is 1.0 because an out-of-budget price is already rejected by the gate;
`category` is 1.0 because only same-category pairs are candidates. The Matches page prints
every sub-score so the result stays explainable.

### 11.7 Non-functional requirements

| Req. | Implementation | Measured on this machine |
| --- | --- | --- |
| PERF-1.2 search P95 < 2 s on 5,000 listings | Indexed specification query + pagination | **~18 ms** per filtered search request (5 runs) |
| SEC-1.1 salted password hash | BCrypt via `spring-security-crypto` | password never returned by any endpoint |
| SEC-1.2 personal data privacy | read models expose only display name | student number / e-mail only on `/api/me` |
| SEC-1.3 own data only | ownership checks in services + `AuthInterceptor` | 403 on foreign listing edits |
| SEC-1.4 lockout after 5 failures | `AuthService#login` | 10-minute lock, message with remaining minutes |
| CAP-3.1 limits | 50 listings, 20 requests, 200 favorites, 90-day notifications | enforced with explicit messages |

### 11.8 Tests

`mvnw.cmd clean test` runs 121 JUnit 5 tests: text tokenisation and weighting, matching gates and
boundaries, registration/login lockout, student and teacher e-mail verification, match creation/reopen/close,
seller notices when a request closes, scheduled matching, API authorization, browser security headers,
rate limiting, exception conflict mapping, seller-contact visibility, optimistic/pessimistic listing locks,
notification read counts, request grouping and score ordering. All pass.

Public-release security changes and residual risks are recorded in
[`docs/PUBLIC_RELEASE.md`](docs/PUBLIC_RELEASE.md).

### 11.9 Known limitations in version 1

- No online payment, delivery or identity verification (as scoped in Section 8).
- One photo per listing (direct upload up to 5 MB, re-encoded to JPEG with EXIF stripped; multi-photo galleries are on the v2 list).
- Notifications are in-system only; e-mail is not enabled.
- Listing edit history is not kept (only status history).
- The scheduled matching retry only re-checks items created in the last 24 hours, which keeps
  the 5,000 seeded listings out of every retry loop.
- Notification **text** is generated by the server in English; when the interface is switched to
  Chinese, the surrounding UI, dates and all other messages are translated but the notification
  body keeps the language it was created in. (Bilingual notification bodies are on the v2 list.)

### 11.10 Interface language (English / 中文)

The header carries an **EN / 中文** switch. The choice is stored in `localStorage`, applies to
every page, survives reloads, and a URL is never language-specific — one deployment serves both.

| Piece | Implementation |
| --- | --- |
| Strings | `static/js/i18n.js`: two dictionaries (`en`, `zh`) with ~170 flat keys, `t(key, params)` |
| Static shell | `data-i18n` / `data-i18n-title` attributes in `index.html`, filled by `applyStaticTranslations()` |
| Dynamic pages | every view in `app.js` renders through `t()`, so switching re-renders the current page immediately |
| Enum labels | `cat.*`, `cond.*`, `state.*`, `reqState.*` — the browser translates the enum value, not the server label |
| Dates | `toLocaleString('en-GB')` vs `toLocaleString('zh-CN')` |
| Server errors | `serverMessage()` maps the backend's English messages to Chinese (exact map plus regex rules for dynamic texts such as the lockout timer), falling back to the original text |
| Default | first visit follows `navigator.language` (`zh*` → Chinese), then the stored preference wins |

Backend contract is unchanged: the API still returns English labels and English error messages,
so the REST interface stays language-neutral and the translation lives entirely in the client.

## 12. Week 2 — Software Design

[`docs/DESIGN.md`](docs/DESIGN.md) holds the Week 2 design: system structure, database entities,
the UML models and the interfaces frozen between the two pairs. The Mermaid sources are in
`docs/design/*.mmd`, and the rendered figures for the report are in `docs/design/render/`.

| Figure | Model | Answers |
| --- | --- | --- |
| 2-1 | Architecture | Which layer owns which rule, and what runs where |
| 3-1 | UML class diagram | Seven entities, six enumerations, and their multiplicities |
| 4-1 | ER diagram | Tables, keys, unique constraints and indexes |
| 5-1 | Activity diagram | The five gates and the weighted score of the matching rule |
| 6-1 | Sequence diagram | Publishing a listing and running matching in one transaction |
| 6-2 | Sequence diagram | Status transition with matched-buyer and favoriter notifications |
| 7-1 | Use case diagram | Three actors, F1-F8, and the include / extend relations |

Interface freeze (backlog item A6): `search` (Pair A), `findMatches` and `notify` (Pair B), and
the reserved `priceStats` contract, each with its exact signature, error behaviour and the rule
for who calls it when. Section 8 of the design document is the reference for both pairs.

---

The full proposal document is available at
[`docs/Task1_Project_Proposal_Campus_Secondhand_Platform.docx`](docs/Task1_Project_Proposal_Campus_Secondhand_Platform.docx).

Decisions, changes and open items are tracked in
[`docs/PROJECT_LOG.md`](docs/PROJECT_LOG.md).
