# Project Log

Smart Campus Second-hand Trading Platform — Group 11 (SeekDeep), MUST Software Engineering.
Purpose: record decisions, changes and open items so every task report can be written from
this file instead of from memory.

| Item | Value |
| --- | --- |
| Course / Homework | Software Engineering, Task1 — Project Proposal |
| Group | 11 — SeekDeep |
| Team leader | Wu Yutong (1240016186) |
| Repository (personal) | https://github.com/cccc1ccc/smart-campus-secondhand |
| Repository (team, D2) | https://github.com/MUST-Workspace/D2-team11-project |
| Proposal document | `docs/Task1_Project_Proposal_Campus_Secondhand_Platform.docx` |
| Planned tech stack | Java 17 + Spring Boot, MySQL 8, Maven, JUnit 5 |

---

## 1. Timeline

| Date | Entry |
| --- | --- |
| 2026-10-06 | Topic confirmed: campus second-hand trading platform. Initial draft written with F1-F8 functional list and functional-feature-based ownership. |
| 2026-10-07 | Proposal formatted with the MUST report template; cover fields filled (leader, group no., team name). |
| 2026-10-08 | Gap review against Task1 Part C. Added: GitHub URL, pair-based ownership (Pair A / Pair B), qualitative quality properties, quantified Success Criteria, F5 matching rule, Week 1-8 plan, member names and student numbers. |
| 2026-10-08 | GitHub repository created and pushed; proposal URL corrected to point at the real repository. |
| 2026-10-08 | Course rules recorded: every report must list per-member contributions; Task2 requirement elicitation has three methods. Added Section 6 "Contributions to This Report". |
| 2026-10-08 | Member tables normalised: Member column = name, second column = student number only. |
| 2026-10-18 | Task2 URS written on Desktop (`Task2_User_Requirements_Specifications_Campus_Secondhand_Platform.docx`): F1-F8 expanded into REQ-1.1..REQ-8.1, plus PERF/SEC/AVA/CAP/DOM non-functional + domain requirements, Section 10 elicitation (Group 10 client meeting, user interviews, surrogate users), Section 11 per-member contributions. PDF export still pending (A1 rule: use Word Save As PDF). |
| 2026-11-05 | **Version 1.0 implemented.** Spring Boot 3.5 + Spring Data JPA backend (10 REST controllers, 8 services), plain JavaScript single-page frontend, file-based H2 as default profile plus a MySQL profile, seeder (16 students / 5,000 listings / 8 requests), 14 unit tests, README Section 11 and `docs/RELEASE_v1.0.md`. Git tag `v1.0`. |
| 2026-11-05 | One-click launcher added: `start.bat` (packaged jar, explicit port, browser auto-open via `open-browser.bat`), `Open Campus Loop.bat`, Chinese `启动说明.txt`; release zip now bundles the jar so it runs with only a JDK. |
| 2026-11-05 | **Bilingual interface (EN / 中文)** added: `static/js/i18n.js` holds two dictionaries and `t()`, header switch persists in `localStorage`, all pages re-render on switch, dates follow the locale, and `serverMessage()` maps backend errors to Chinese. Documented in README 11.10, RELEASE 2.1 and `启动说明.txt`. |
| 2026-11-05 | v1.0 pushed to **both repositories** (tag `v1.0`): personal `cccc1ccc/smart-campus-secondhand` and team `MUST-Workspace/D2-team11-project`. The team repository had an unrelated history containing the same proposal/URS documents, so it was synchronised with a merge commit (`-X ours`) instead of a force push: no team commit was lost and both trees are now identical. |
| 2026-11-10 | **Week 2 design delivered** (`docs/DESIGN.md`): architecture, UML class diagram (7 entities, 6 enumerations), ER diagram, use case diagram (3 actors, F1-F8), two sequence diagrams (publish + matching, status transition), matching-rule activity diagram, and the frozen interfaces between Pair A and Pair B. Diagrams are authored in Mermaid under `docs/design/*.mmd` and rendered to SVG/PNG in `docs/design/render/`. Design is written against the v1.0 code, so it can be checked file by file. Backlog items A5 and A6 are closed. |
| 2026-12-03 | **Secure public demo release prepared** (`f6d5ac7`): XSS escaping of user content, explicit public-API allowlist, H2 console disabled, security headers (CSP/HSTS/nosniff/frame/referrer/permissions), image URL restricted to http(s), anonymous private endpoints return 401, old anonymous request-detail GET removed. Added Docker + MySQL + Caddy public-deploy config (`deploy/`), `docker-compose.yml`, Maven Wrapper (`mvnw`), `LICENSE`, `SECURITY.md`, `CONTRIBUTING.md` and `docs/PUBLIC_RELEASE.md`. |
| 2026-12-03 | **Registration restricted to verified MUST student email** (`11db26b`): `POST /api/auth/verification-code` issues a 6-digit code to `@student.must.edu.mo` only; 10-minute expiry, single use, max 5 attempts, 60-second resend cooldown, 5 sends/day. `StudentVerificationService`, `EmailVerification` entity/repository, `VerificationSender` interface with `LoggingVerificationSender` (local) and `SmtpVerificationSender` (online). Bilingual register-page copy added. |
| 2026-12-03 | **Friends-beta deployment guidance** (`726d6fa`, `88af746`, `7657efb`): managed Railway path (`railway.json`, `deploy/RAILWAY.md`) alongside the VPS Docker path, plus Brevo SMTP setup notes in `deploy/README.md`. README gained a "Current status" section summarising the beta. |
| 2026-12-05 | **Notification fixes for the online beta** (`19deb35`): mark-read now returns the fresh unread count so the bell no longer shows a stale number; `/api/**` served with `Cache-Control: no-store`; notifications carry the match `score` and are ranked by score desc then time desc; a new want-to-buy request no longer evicts older notifications; "load earlier notifications" pagination added. All 69 tests still pass. |
| 2026-12-06 | **GitHub Actions workflows dropped**: cloud CI / mutation / publish-image workflows are not used; quality checks run locally (`mvnw clean verify`, PIT). Decision D17, backlog A13 cancelled. Tests 69, all pass. |
| 2026-12-06 | **Notification views merged (grouped inbox + kept fixes)**: combined the two parallel notification implementations. The inbox is now **grouped by want-to-buy request** (status updates first, then each request ordered by best match score, then ungrouped items) with a `requestLabel` group title and a listing-status badge; closing a request notifies the matched sellers and clears obsolete match notifications; a one-time startup backfill fills score/label on legacy rows. The bell-count fix (mark-read returns the fresh unread count), `no-store` on `/api/**`, and both notification test files are preserved. The `score` column name is kept (not renamed to `match_score`) to avoid a schema rewrite. Tests 69 → **72**. Verified live: grouped payload, unread 6→5→0, and a closed request turning a seller's MATCH_FOUND into a STATUS_CHANGED notice. |
| 2026-12-07 | **Beta deployed to Railway (live)**: hosted on Railway from this repository's `Dockerfile`, with a private managed MySQL service and Brevo SMTP for verification codes. Environment: `SPRING_PROFILES_ACTIVE=prod`, `DB_URL` built from `${{MySQL.*}}` references, `MAIL_*` from Brevo. The `Dockerfile` health check now reads Railway's dynamic `$PORT` (it previously hard-coded 8080, which would restart-loop). Public URL: **https://smart-campus-secondhand-production.up.railway.app** (HTTPS provided by Railway). Remote checks on the live site: home 200, `/api/meta` 200, `/api/search` 200 (empty because `prod` disables seeding), anonymous private API 401, `/h2-console` 404, non-MUST verification request 400, and CSP/HSTS/nosniff/X-Frame-DENY/no-store headers present. Decision D18, backlog A12 closed. |
| 2026-12-08 | **Verification mail moved to the Brevo HTTPS API; live registration now completes.** Railway drops every outbound SMTP port (25, 465, 587 and 2525 all time out at the TCP connect step), so each code request failed with `MailConnectException: Couldn't connect to host, port: smtp-relay.brevo.com, 587; timeout 5000` and the register page answered 503. Added `BrevoApiVerificationSender` (`POST https://api.brevo.com/v3/smtp/email` over 443), selected by `MAIL_TRANSPORT=api`; `SmtpVerificationSender` remains the default for VPS and local runs and is now gated with `@ConditionalOnProperty`. Rejections log the Brevo status and body, so `401` (wrong or truncated key) and `400` (unverified sender) are distinguishable. Added `tools/SmtpCheck.java`, a standalone SMTP probe that prints the whole server dialogue. Tests 72 → **77**. Verified: the API returns 201 with a `messageId`, and a real `@student.must.edu.mo` mailbox received a code and completed registration on the live site. Decision D19, backlog A10 closed. |
| 2026-12-08 | **Scoring internals hidden; thin descriptions get a hint.** Removed the weight formula and the 0.70 threshold from the footer, the matches subtitle and the four sub-score labels, so the interface no longer exposes how the rule engine weights category, price and condition. The match page still shows the four sub-scores as bars, which keeps the result explainable without publishing the weights. `ListingView` gained `matchCount`, filled only right after publishing: when the category does have active buyer requests but the new listing produced no open match, the seller sees "the description is a bit thin, add more detail"; when the category has no demand at all there is no hint, because an empty category says nothing about the text. Tests stay at 77, verified locally against three cases (vague description 0, clear description 1, category without demand no hint). |
| 2026-12-16 | **Photo reads separated from the upload quota.** `RateLimitFilter` put every `/api/images` call in the 20/hour `upload` bucket, so a single search page with 14 uploaded photos hit 429 for ordinary viewers. `GET`/`HEAD /api/images/*` now use their own 1200/min read bucket; only writes keep 20/hour. Tests 110 -> **111**. |
| 2026-12-16 | **Concurrency control for listing writes.** `Listing` gains `@Version` (optimistic lock, column default 0 so existing rows migrate) and `@DynamicUpdate` so an edit cannot write back a stale status; `ListingRepository.lockById` / `UserRepository.lockById` (PESSIMISTIC_WRITE) serialize edit, status change and delete per listing, and publishing / favorite-add per user so the 50-listing cap and 200-favorite cap cannot race. `GlobalExceptionHandler` maps optimistic/pessimistic conflicts and unique-constraint races to **409**. Verified locally: 8 parallel `RESERVED` transitions -> 1x200, 7x400 "already reserved", exactly one history row; 8 parallel favorite adds -> all 200 idempotent, one favorite. Tests 115 -> **119** (`ListingVersionTest`, `GlobalExceptionHandlerTest`, lock assertion). |
| 2026-12-16 | **Owner's student number removed from the login screens.** The login placeholder/hint and the registration / teacher-switch placeholder used `1240016186` as an example, which exposed the project owner's account on the public form. Replaced with neutral copy (`Student number or name@must.edu.mo`, `Your student number`) in both languages; the administrator allow-list default is unchanged server-side. |
| 2026-12-16 | **Contact the seller from a listing.** The detail page showed only the seller's name even though profiles collect a contact field. `ListingView` gains `sellerContact`, filled only in the detail response for signed-in users — owners included, so a seller sees what buyers will see (anonymous and search/read models get null, keeping the SEC-1.2 privacy rule). The detail sidebar shows the seller's contact with a Copy button, asks anonymous visitors to log in, and explains the want-to-buy route when the seller left it empty. Demo seeder sets a contact for fresh installs. Tests 111 -> **115** (`ListingServiceContactTest`). |
| 2026-12-16 | **Photo upload fixed on MySQL.** Hibernate 6 mapped `@Lob byte[]` to `tinyblob` (255 bytes) on the hosted MySQL schema, so `POST /api/images` returned 500 for every real photo (only the local H2 tests passed, where BLOB is unbounded). `ListingImage.data` now declares `LONGBLOB`, and a small `SchemaUpgradeRunner` widens the existing column once at startup on MySQL only. |
| 2026-12-14 | **Live defence hardened.** Added `RateLimitFilter` (per-IP fixed windows: login 10/min, verification code and registration 5/10 min, uploads 20/h, admin 60/min, search 180/min, writes 120/min, reads 600/min; `429` + `Retry-After`), `RequestGuardFilter` (writes must be JSON — multipart only for uploads — and `Origin`/`Referer` must be same-origin, else `415`/`403`, as defence in depth for the `SameSite=Lax` cookie), and a per-user upload quota (`app.uploads.daily-limit`, default 30, `429` when exhausted). Documented the live playbook in `docs/SECURITY_HARDENING.md` (threat model, Cloudflare WAF/rate rules, admin MFA, monitoring, backup, incident response, residual risks) and added `.github/dependabot.yml` plus `tools/security/smoke-check.sh`. Verified locally: 10 bad logins 401 then `429` with `Retry-After: 59`; form POST `415`; cross-site JSON `403`; same-origin JSON passes then `401`; normal favourite insert `200`; 3rd upload with a limit of 2 `429`; cookie `HttpOnly; SameSite=Lax` (`Secure` only on HTTPS); smoke script 10/10. Tests 97 -> **108**. Decision D26. |
| 2026-12-14 | **Quantitative targets measured and pinned by tests.** Added `SearchPerformanceTest` (5,000 seeded listings, 6 query shapes, 30 timed runs, P95 < 2 s) and `MatchingQualityTest` with `EvalDataset` (50 deterministic groups, 7 candidates each, 190 labelled relevant; recall >= 85 %, top-3 precision >= 70 %). Ranking now breaks score ties by keyword score (`MatchRecordRepository`) so precision is not decided by insertion order. Added `tools/eval/seed-5000.sh` (disposable in-memory corpus, `app.seed.force-available`) and `tools/eval/loadtest-search.mjs` (HTTP P50/P95/P99, throughput). Measured: search P95 **14 ms** in JUnit and **30.4 ms** over HTTP (240 requests, concurrency 12, 0 failures); F5 **100 %** group recall, **93.3 %** top-3 precision, 73.7 % pair recall@3. Evidence in `docs/evaluation/RESULTS.md` with console captures and screenshots. Tests 95 -> **97**. Decision D25. |
| 2026-12-14 | **Compliance and moderation loop implemented.** Registration now records explicit privacy consent (`privacyAcceptedAt`); added an append-only `moderation_actions` audit log, time-boxed bans (`bannedUntil`, auto-lapse on login and per-request), reversible hiding (`hiddenAt`, excluded from search, matching and public detail, visible to the owner), a user report queue (`listing_reports`), and direct photo upload (`listing_images`, 5 MB, 1200 px, re-encoded to strip EXIF, served from `/api/images/{id}`). Admin console gains Reports and Audit tabs plus hide/restore and ban duration. Verified locally: registering without consent 400; upload 1600x1000 (25.8 KB) stored as 1200 px JPEG (14.7 KB) and served 200; publish with `/api/images/1`; duplicate report 400; hide -> search 0 and anonymous detail 404 while owner 200; restore -> 200; dismiss -> DISMISSED; audit lists LISTING_HIDE/RESTORE/DELETE, REPORT_DISMISS, USER_BAN/UNBAN; 24 h ban 403 with reason, unban 200. Tests remain **95** (no new unit tests yet). Decision D24. |
| 2026-12-14 | **Professional, ethical and legal impact assessed.** Added `docs/ETHICS_LEGAL_IMPACT.md`: 14 decisions rated on professional (ACM/IEEE-CS code, claim accuracy, competence boundary), ethical (minimisation, matching fairness, moderation power, autonomy, honesty, inclusion) and legal axes (Macau Law 8/2005, cross-border transfer, marketplace duties, IP). Records what is implemented (hashed credentials and codes, rate limits, minimal read models, cascading erasure, moderator self-dealing guard) and what remains (privacy notice and consent record, processor agreements for Railway/Brevo, moderation audit log and appeal, retention schedule, prohibited-items policy, WCAG audit, dependency scanning). Added `NOTICE` with the dependency licence inventory and the Unsplash-licensed placeholder photos, and linked the assessment from README. Decision D23. |
| 2026-12-14 | **Release history consolidated.** Added `docs/VERSION_HISTORY.md`: one table of every release from the Task 1 proposal (2026-10-08) to the current beta, with the commit, date, what changed and the current feature/limitation list. README refreshed to the current state (95 tests, teacher registration, RMB pricing, admin console, student-number login, hosted demo account). |
| 2026-12-14 | **Login asks for the student number only.** The identifier field is now a numeric student-number input (numeric keypad, non-digits stripped on input, hint with the format) and the copy reads *Enter your student number and password*. The server still accepts an e-mail for compatibility, but the page no longer asks for one. |
| 2026-12-14 | **Demo account follows the environment.** The login page hard-coded `9000000001`, which only exists when the full 5,000-listing seed runs, so *Fill demo* failed on the hosted site (only the photo seeder's `9000000000` exists there). `/api/meta` now reports `demoAccount` / `demoPassword` from `app.demo.*` (`9000000001` by default, `9000000000` in `prod`), the hint shows the live pair and the button fills it. Verified locally: meta returned `9000000001`, login succeeded as *Demo Seller 01*, and the button filled both fields. |
| 2026-12-14 | **Admin console: delete listings and ban users.** Administrators are decided by `app.admin.student-numbers` (`ADMIN_STUDENT_NUMBERS`, comma separated) instead of a stored role, so the `role` enum never needs a new value and revoking a number applies on the next request. Added `AdminAccess`, `AdminService`, `AdminController` and an **Admin console** view (Listings / Users tabs). Deleting a listing also removes favorites, matches, status history and notifications; banning blocks login and kicks a live session on its next API call, with the reason echoed to the user. Own and administrator accounts are protected. `User.banned` is a nullable boolean so the column can be added to a populated database. Verified locally: non-admin `GET /api/admin/listings` 403, admin delete 200 then detail 404 and search 0, ban then login 403 with reason, live session 403, unban restores login. Mobile table fits 390px (`scrollWidth == clientWidth`). Tests 80 → **95**. Decision D22. |
| 2026-12-14 | **Teacher registration, RMB pricing and mobile polish.** The register page now has a Student / Teacher switch; each role derives its own campus domain (`@student.must.edu.mo` or `@teacher.must.edu.mo`) from the typed number, so a tampered form still cannot claim another mailbox. `Role` is stored on the user (old rows default to Student) and `campusEmailOf(number, role)` / `normalizeStudentEmail` accept both domains. Prices switched from MOP to RMB and render as `¥`; notification copy and the ask-price label were updated too. Mobile hardening: 16px inputs stop iOS zoom-on-focus, tables scroll horizontally with a min width, auth/hero/cards tighten under 560px, and a 380px breakpoint keeps two cards per row. Verified locally: teacher `12400099@teacher.must.edu.mo` registered end-to-end, a student form without a role still defaults to Student, price filters and cards show ¥, mobile `scrollWidth == clientWidth` (no horizontal overflow). Tests 78 → **80**. |
| 2026-12-08 | **Registration asks for the student number only.** The form no longer has an e-mail field: the student types the number and the page previews the derived campus address live (`1240016186` → `1240016186@student.must.edu.mo`). `StudentVerificationService.campusEmailOf` validates 6-20 digits and appends the domain; `AuthService.register` now derives the address from the number instead of trusting the submitted e-mail, so a tampered form cannot register another student's mailbox. Verified: posting `studentNo=9999000001` with `email=wrong@student.must.edu.mo` stored `9999000001@student.must.edu.mo`. Tests 77 → **78**. Decision D20. |
| 2026-12-12 | **Redesigned frontend merged onto the live backend.** A second working copy arrived as plain files without `.git`: it rewrote the interface (SVG icon set instead of emoji, new topbar and ambient layout, `app.js` 1341 → 1685 lines, `app.css` +1106 lines) but had been cut from the **pre-deployment** tree, so it carried none of the 2026-12-08 work. Diffing showed its Java side was identical to our 12-07 tree, so the merge kept our backend untouched and took only its four frontend files, then re-applied three behaviours on the new markup: number-only registration with a live campus-address preview, the thin-description hint after publishing, and the formula-free footer plus sub-score labels. Verified: 78 tests pass, registration still derives the address from the student number (`9999000002` + a tampered e-mail stored `9999000002@student.must.edu.mo`), publishing returned `matchCount` 0 for a vague description and 1 for a clear one, the REST contract is unchanged, and the page loads no external CDN (CSP-safe). Decision D21. |

## 2. Key Decisions

| ID | Decision | Reason |
| --- | --- | --- |
| D1 | Work is split by **functional features**, not by technical layers. | Task1 Part C gives credit for feature ownership; layer-based split (one person does "the database") is explicitly discouraged. |
| D2 | Four members form **two pairs**: Pair A = Wu Yutong & Wang Yike (F1, F2, F3, F6); Pair B = Chen Moxiong & Gao Shengzhe (F4, F5, F7, F8). | Part C asks four members to be organised into two pairs, each declaring its functional and quality contribution. |
| D3 | The core value is **automatic buyer-seller matching (F5)**, not CRUD. | Task1 requires real automatic data processing beyond listing data in a table. |
| D4 | Matching uses a **transparent weighted rule**, not AI: `score = 0.40*category + 0.35*price overlap + 0.25*condition`, shown only above 0.70. | Keeps the project feasible for a third-year team and makes the result explainable and testable. |
| D5 | Out of scope for v1: online payment, delivery logistics, external identity verification, recommendation algorithms. | Keeps Week 1-8 achievable and shows boundary awareness. |
| D6 | Examples use **RMB (¥)** prices and MUST campus scenarios. | Local context reads as real; generic examples do not. |
| D7 | Language and tooling: English report body, GitHub as the project website. | Part C explicitly allows free hosting such as GitHub as the project URL. |
| D8 | Implementation stack: **Spring Boot 3.5 + Spring Data JPA + BCrypt**, frontend in plain HTML/CSS/JS served from `static/`. | Matches the planned Java stack in D7, needs no Node/npm build, and keeps every page a thin client of the REST API, which is easy to demo and to grade. |
| D9 | Default runtime database is a **file-based H2** database with a `mysql` profile for MySQL 8. | The URS asks for MySQL 8, but the demo machine has no MySQL server; H2 keeps `mvn spring-boot:run` a one-command start while the MySQL profile still satisfies the written requirement. |
| D10 | Keyword similarity is **coverage of the buyer's keywords (0.75) plus listing-text precision (0.25)** rather than a symmetric text distance. | The URS only says "keyword similarity above a threshold"; coverage matches the question the buyer asks ("does this listing contain what I want") and stops long descriptions from diluting a good match. |
| D11 | Matching **re-runs on every create/edit/close**, with a scheduled retry limited to items created in the last 24 hours. | Satisfies REQ-5.1 without re-scoring 5,000 seeded listings every ten minutes. |
| D12 | Seeded bulk listings are assigned to the eight "other student" accounts and backdated. | Keeps demo accounts under the 50-active-listing limit and out of the scheduled retry window. |
| D13 | The interface is **bilingual (English default + 中文)** and the translation lives entirely in the browser (`i18n.js`); the API keeps returning English labels and messages. | The URS asks for English labels, while the demo audience is Chinese-speaking. Client-side translation keeps the REST contract unchanged and lets the switch work without a reload or a second deployment. |
| D14 | Registration for the online beta is limited to **verified `@student.must.edu.mo` mailboxes** via a one-time 6-digit e-mail code. | Keeps the hosted instance a real campus product, prevents open sign-ups and fake accounts, and exercises a real e-mail integration; a logging sender keeps local development possible without SMTP credentials. |
| D15 | The public demo is **security-hardened by default** (allowlisted public APIs, escaped content, disabled H2 console, security headers, no-store on `/api/**`). | The beta is reachable by strangers, so private endpoints and stored user content must not be exposed; headers and caching rules are cheap, standard defences. |
| D16 | In-system notifications **store the match score and sort by score then recency**; new matches append instead of evicting earlier ones. | A user should see the strongest matches first and keep the full history; fixing the stale unread count removes a visible beta bug. |
| D17 | Tests run **local only**; GitHub Actions workflows (CI, publish-image) are not used. | The team runs `mvnw clean verify` on the local machine, so cloud CI adds no value for this project and its workflow-scope permission requirement is unnecessary overhead. |
| D18 | The beta is hosted on **Railway** (managed PaaS) rather than a self-managed VPS, with a private managed MySQL and Brevo for mail (transport later moved to the HTTPS API, see D19). | The team has no spare server or domain; Railway supplies a free HTTPS `*.up.railway.app` domain, builds the existing Dockerfile, and keeps MySQL private. Zero server administration. The VPS Docker + Caddy route stays in `deploy/` as a documented alternative. |
| D19 | Online verification mail is sent through the **Brevo HTTPS API**, not SMTP. | Railway silently drops outbound SMTP on 25, 465, 587 and 2525, so an SMTP client there can only ever hit a connect timeout (5 s) and surface as HTTP 503. Port 443 is never blocked. SMTP stays the default transport for hosts that allow it, so the same jar works on a VPS without reconfiguration. |
| D20 | The student number is the **single source** for a student's campus address; the registration form asks for nothing else and the backend derives it. | MUST addresses are `<studentNo>@student.must.edu.mo`, so keeping both fields forced students to type the same identifier twice and let a tampered form pair one number with another student's mailbox. Deriving it server-side removes the inconsistency entirely and shortens the form from six fields to five. |
| D26 | Enforce **rate limits, JSON-only writes and an upload quota in the application**, not only at the edge. | The deployment is reachable directly on its `railway.app` host, so edge rules alone can be bypassed; in-process limits keep working and cost nothing, while the edge handles volumetric attacks. JSON-only plus an Origin check makes a forged HTML form useless even if the cookie policy were relaxed. |
| D25 | Publish **reproducible quantitative evidence** (tests + scripts + screenshots) rather than a single measured number. | A metric without a dataset and command cannot be re-checked; deterministic seeds and asserts keep the claim honest as the code changes. Tie-breaking by keyword score is part of the fix, because on this scoring shape total-score ties are common. |
| D24 | Moderate by **hiding, not deleting**, and audit every action; time-box bans. | A hard delete destroys the evidence needed to review a complaint and cannot be undone; an audit log makes a moderator's power checkable. Time-boxed bans are proportionate and avoid permanent punishment for a first mistake. |
| D23 | Ship an explicit **professional/ethical/legal impact assessment** with the product, not only in the final report. | The course requires the impact to be identified and evaluated; keeping it beside the code keeps the claims checkable against the implementation and makes residual risk visible to the next maintainer. |
| D22 | Admin rights are a **configured number list**, not a stored role; moderation is delete-any-listing plus ban/unban. | The `role` column is an enum on H2/MySQL, so adding an `ADMIN` value needs a schema change on every deployed database. A list keeps upgrades migration-free and revokes access instantly; banning is a nullable boolean for the same reason. |
| D21 | A redesigned frontend received from a parallel copy is **merged on top of the live backend**, never adopted wholesale. | The copy had the better interface (SVG icons, new layout) but was cut from the pre-deployment tree: taking it whole would have reverted the Brevo HTTPS API sender, the student-number registration and the `matchCount` hint, sending the live register flow back to HTTP 503 and putting the e-mail field back on the form. Merging only its frontend files keeps both improvements, and its Java tree was verified identical so nothing else was at risk. |

## 3. Member Ownership (fixed)

| Member | Student No. | Features | Strength focus |
| --- | --- | --- | --- |
| Wu Yutong | 1240016186 | F1, F2 | Programming and organization |
| Wang Yike | 1240012305 | F3, F6 | Programming and system design |
| Chen Moxiong | 1240008865 | F4, F5 | Programming and problem solving |
| Gao Shengzhe | 1240008949 | F7, F8 | Documentation, integration and presentation |

Pair A = Wu Yutong & Wang Yike; Pair B = Chen Moxiong & Gao Shengzhe.

## 4. Course Rules To Keep In Mind

1. **Every report must list the contributions of each member to that specific report.** Copy the
   template in Section 7 and fill it once per report.
2. **Task2 requirement elicitation** — three methods:
   - Method 1 (**mandatory**): paired groups act as each other's client. Group 11's client is
     **Group 10**; Group 11 is the client of **Group 12**.
   - Method 2 (**strongly recommended**): interview real potential users, i.e. MUST students who
     actually buy or sell second-hand items.
   - Method 3 (optional): team members act as surrogate users.

## 5. Open Items / Backlog

| # | Item | Owner | Status |
| --- | --- | --- | --- |
| A1 | Export the proposal to PDF with Word (LibreOffice is not installed on this machine) | Wu Yutong | pending |
| A2 | Check that the contribution percentages in the report match reality before each submission | whole team | pending |
| A3 | Task2: contact Group 10, arrange the elicitation meeting | Wu Yutong | not started |
| A4 | Task2: interview 3-5 real MUST buyers/sellers, keep notes | Wang Yike | not started |
| A5 | Week 2: UML use-case / class / sequence diagrams | Wang Yike | **done 2026-11-10** (`docs/DESIGN.md`, figures in `docs/design/render/`) |
| A6 | Week 2: freeze interfaces between Pair A and Pair B (search, priceStats, findMatches, notify) | Wu Yutong | **done 2026-11-10** (DESIGN Section 8; `priceStats` frozen but deferred to v1.1) |
| A7 | Seed data: 5,000 listings for the P95 < 2s search benchmark | Chen Moxiong | **done in v1.0** (seeded automatically on first start, search measured at ~18 ms) |
| A8 | v1.0: measurement log for Success Criteria 1-5 (five-minute onboarding, recall/precision on 50 labelled pairs) | whole team | pending |
| A9 | v1.0: photo upload instead of a photo URL | not assigned | backlog |
| A10 | e-mail delivery for **registration verification codes** — the online beta now uses the Brevo **HTTPS API** (`BrevoApiVerificationSender`) because Railway blocks SMTP; the SMTP transport is kept for VPS and local runs; still optional for in-system notifications | Wu Yutong | **done for verification codes 2026-12-08** |
| A11 | bilingual notification bodies (store a message key + parameters instead of a fixed English sentence) | not assigned | backlog |
| A12 | Attach a public URL / host the beta (needs hosting + SMTP credentials) | Wu Yutong | **done 2026-12-07** — live at https://smart-campus-secondhand-production.up.railway.app |
| A13 | ~~GitHub Actions workflows (CI, publish-image)~~ — **dropped**; tests run on the local machine only | Wu Yutong | **cancelled 2026-12-06** |
| A14 | Course criterion ">=50 stars" — repository currently has 0 stars; not claimed | whole team | open |
| A15 | Reach the inbox reliably: a free-mail sender cannot carry DKIM/DMARC, so codes may land in spam. Add a custom domain with SPF/DKIM/DMARC if the beta grows | not assigned | backlog |
| A16 | Rotate the Brevo API key and SMTP key once the friends beta is over | Wu Yutong | open |

## 6. Definition Of Done (Proposal Stage)

- [x] Part C items present: title + group no., GitHub URL, team profile, description + feature list, plan + product ownership
- [x] Two-pair ownership written with qualitative properties
- [x] Quantified Success Criteria
- [x] Member names and student numbers filled in every member table
- [x] Per-report contributions section added
- [x] Repository public and reachable

## 7. Contribution Template (copy once per report)

| Member | Student No. | Contribution to this report | Share |
| --- | --- | --- | --- |
| Wu Yutong | 1240016186 | | % |
| Wang Yike | 1240012305 | | % |
| Chen Moxiong | 1240008865 | | % |
| Gao Shengzhe | 1240008949 | | % |

## 8. Environment Notes

- No LibreOffice installed: convert `.docx` to PDF with **Word -> Save As -> PDF**.
- GitHub CLI (portable): `C:\Users\ROG\.workbuddy\binaries\gh\bin\gh.exe`, already authenticated
  as `cccc1ccc`, and registered as the git credential helper (`gh auth setup-git`).
- Local clone: `C:\Users\ROG\Desktop\smart-campus-secondhand`, branch `main`.
- If `git push` fails with `CONNECT tunnel failed 502`, the sandbox proxy is at fault; run
  `env -u http_proxy -u https_proxy -u HTTP_PROXY -u HTTPS_PROXY git push`.
- When the proposal document is open in the editor, edit it through the editor interface;
  its table tools use **1-based** row and column indices (row 1 is the header), and changes
  must be saved before other tools can read them.
- Build tool: Maven 3.9.9 at `D:\Dev\tools\maven\apache-maven-3.9.9\bin\mvn`; JDK 25 on
  `PATH` (the project compiles with `--release 17`).
- **The shell exports `SERVER__PORT`, which overrides `server.port`.** Start the app with
  `env -u SERVER__PORT -u SERVER_PORT mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=8080"`,
  otherwise Spring Boot binds to that port and fails with "port already in use".
- Runtime data lives in `./data/` (H2 files, git-ignored). Delete the folder to force a fresh
  seed on the next start.
- Frontend files are served with caching disabled (`spring.web.resources.cache.period=0`), so
  edits to `app.js` / `app.css` show up on reload without rebuilding.
- **Stop the running application before `mvn package`.** On Windows the running jar holds a file
  lock, the repackage step fails with `PluginExecutionException`, and `target/*.jar` is left as a
  thin ~150 KB jar instead of the ~56 MB fat jar.
- Interface strings live only in `src/main/resources/static/js/i18n.js`. Adding a string means:
  add the key to both the `en` and `zh` dictionaries, then use `t('key')` in `app.js`; static
  header/footer text uses `data-i18n="key"` in `index.html`.
