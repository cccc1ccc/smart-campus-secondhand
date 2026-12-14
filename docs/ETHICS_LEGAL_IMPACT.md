# Professional, Ethical and Legal Impact Assessment

Second pass (2026-12-14): the privacy notice/consent, moderation audit log, reversible hiding,
time-boxed bans and the report queue were implemented after the first assessment, and the ratings
below reflect that.

Assessment of the decisions taken while building **Campus Loop**, a second-hand marketplace for
Macau University of Science and Technology (MUST) students and teachers. It identifies the
professional, ethical and legal consequences of the main engineering decisions and records which
mitigations are already in the product and which remain open.

> This is an engineering self-assessment, not legal advice. Points marked **(legal review)** should
> be confirmed with MUST's data protection officer or counsel before the platform is opened beyond a
> course beta.

- Product: Campus Loop (Spring Boot 3 / MySQL or H2, hosted on Railway, mail via Brevo)
- Live beta: https://smart-campus-secondhand-production.up.railway.app
- Related documents: [`PUBLIC_RELEASE.md`](PUBLIC_RELEASE.md) (residual security risks),
  [`DESIGN.md`](DESIGN.md) (architecture), [`PROJECT_LOG.md`](PROJECT_LOG.md) (design decisions D1–D23 in the project log, impact decisions I1–I14 below)

## 1. Method

1. Inventory the decisions that create external impact (identity, data, algorithms, moderation,
   suppliers, third-party assets).
2. For each decision, ask three questions: whose interests are affected (professional), what is
   right or fair (ethical), what is required or exposed (legal).
3. Rate likelihood × impact, then record the mitigation that is **implemented**, and the residual
   risk that is **accepted or planned**.

## 2. Decision inventory and impact

| # | Decision | Professional | Ethical | Legal | Risk | Implemented mitigation | Residual / planned |
| --- | --- | --- | --- | --- | --- | --- | --- |
| I1 | Verify identity through a MUST campus mailbox | Competent handling of institutional trust | Excludes non-MUST users by design | Processing of a student number and institutional e-mail | Med | Six-digit single-use code, 10-min TTL, 5 attempts, 60-s cooldown, daily cap; code stored hashed | Mail is a processor dependency (Brevo); no fallback channel |
| I2 | Collect name, student number, e-mail, optional contact | Data minimisation is a professional duty | Users may not expect a visible display name | Personal data under Macau PDPA (Law 8/2005) | Med | Public read models expose display name only; number/e-mail only on `/api/me`; a privacy summary and an explicit consent checkbox gate registration, with `privacyAcceptedAt` stored server-side | No retention schedule yet; notice not reviewed by counsel |
| I3 | Store passwords as BCrypt hashes | Standard practice; avoids plaintext | Protects users from credential theft | Security obligation under PDPA | Low | `spring-security-crypto`, hash never returned; 5-failure/10-minute lockout | No password reset or MFA |
| I4 | Users may attach a photo URL | Duty to prevent harmful content | Third parties in photos may not consent | Image copyright, personality rights | Med–High | URL restricted to `http(s)`, escaped output, CSP `img-src 'self' data: https:` | No upload moderation, no takedown flow |
| I5 | Rule-based matching with published weights | Explainable, testable engineering | Fair and non-discriminatory when rules are objective | Score-based decisions could affect users | Low–Med | Deterministic rules (category 0.40 / price 0.35 / condition 0.25), thresholds published in `/api/meta` and docs | Keyword proxies (language, spelling) can bias reach |
| I6 | In-system notifications | Honest communication of system action | Avoids spam; no dark patterns | Contains listing titles (personal data of sellers) | Low | In-app only, 90-day retention, grouped inbox, no e-mail marketing | No per-user opt-out beyond closing requests |
| I7 | Admin can delete listings and ban users | Power must be accountable | Ban lacks due process and appeal | Contractual fairness; possible defamation if reason is disclosed | High | Hide before delete (reversible), append-only audit log of every action, time-boxed bans with reason, own/admin accounts protected, deny-by-default 403, user report queue | No appeal workflow; hard delete (spam only) is still irreversible |
| I7a | Any user can report a listing | Gives users a voice instead of silent abuse | Reporting can be weaponised against a seller | Defamation risk if reasons are published unredacted | Med | One open report per user per listing, reporter name visible only to moderators, reports resolved by dismiss or removal, decision recorded in the audit log | No SLA and no notification to the reporter when resolved |
| I8 | Admin rights as a configured number list, not a role | Keeps schema simple and revocable | Concentrates power in one account | Access-control obligation | Med | List in `app.admin.student-numbers`, re-checked every request, env-var override | Single owner account; add a second moderator before scale |
| I9 | Third-party processors (Railway, MySQL, Brevo) | Vendor due diligence | Users are not told where data is stored | Cross-border transfer rules; processor contracts | Med–High | TLS in transit, secrets via env vars, private database (no public TCP proxy) | Railway/Brevo regions may be outside Macau **(legal review)**; no DPA on record |
| I10 | Demo accounts and demo photos | Clearly-labelled test data is professional | Must not impersonate real people | Reserved domains (`example.test`), image licensing | Low | Demo identities use RFC 2606 domains; demo image provenance recorded below | Demo photos are stock placeholders; replace before real listings |
| I11 | Open-source dependencies | Licence compliance is professional hygiene | — | Licence obligations on distribution | Low–Med | MIT project licence; dependency licences inventoried (§5.3) | `NOTICE` added with this change; a distributed container image still bundles LGPL/GPL parts |
| I12 | Retention of notifications and moderation records | Operable service needs history | Proportionality of stored data | Storage-limitation principle | Med | Notifications pruned after 90 days; account deletion cascades | Listing/status history kept indefinitely; define a retention policy |
| I13 | Responsive, low-friction interface | Usability is part of quality | Inclusion of phone-only users | Accessibility expectations (public-sector practice) | Low–Med | 380px layout, 16px inputs (no iOS zoom), scrollable tables, labelled fields | No WCAG 2.1 AA audit; no screen-reader testing |
| I14 | Beta opened to real MUST users | Honest about beta status | Consent to participate must be informed | Use of real personal data in a course project | Med | Beta presented as such; accounts deletable by the owner | No written notice/consent; retention after the course undefined **(legal review)** |

## 3. Professional impact

### 3.1 Software engineering code of ethics (ACM/IEEE-CS)

| Principle | How it applies here | Evidence |
| --- | --- | --- |
| Public interest | A campus marketplace should not become a channel for fraud or harassment | Institutional e-mail gate, moderation console, safe output encoding |
| Client and employer | The "client" is the course team and, ultimately, MUST students | Requirements traced to the URS (F1–F8); scope exclusions documented |
| Product quality | Claims must match measured behaviour | 95 automated tests; performance measured at ~18 ms P95 for filtered search |
| Judgement | Limits of competence must be stated | Security and legal limits are listed in `PUBLIC_RELEASE.md`; this document flags items needing legal review |
| Management | Honest planning and reporting | Version history and project log record decisions and reversals (D17 removal, D21 merge) |
| Profession | Do not damage the reputation of the discipline | No scraping, no dark patterns, no hidden data sales |
| Colleagues | Reviewable, documented code | Layered architecture, DTO boundaries, decision log |
| Self | Continuous learning | Post-merge regression testing; documented migration pitfalls (enum role, `NOT NULL` column) |

### 3.2 Responsible disclosure and supply chain

- `SECURITY.md` states how to report a vulnerability; secrets are environment variables, never committed.
- Dependencies are managed through Maven with a wrapper; builds are reproducible.
- **Gap:** no automated dependency-vulnerability scan in CI (workflows were removed); recommend
  Dependabot or `mvn dependency-check` before wider use.

### 3.3 Competence boundary

The team can reason about software security but is not qualified to certify legal compliance. This
document therefore separates *what the code does* from *what the institution must decide*.

## 4. Ethical impact

### 4.1 Privacy and data minimisation

Collected: name, student number, institutional e-mail, optional contact, password hash, listings
(text, price, optional photo URL), favourites, want-to-buy requests, match records, notifications,
moderation flags. **Not** collected: location, device identifiers, analytics, advertising IDs,
payment data.

- Purpose limitation: data is used only to operate the marketplace and its matching feature.
- Minimal exposure: other users see a display name, never the student number or e-mail.
- **Open:** a plain-language privacy notice at registration is missing; users currently consent by
  action only.

### 4.2 Fairness and transparency of matching

Matching is deterministic and rule-based: category, budget range, acceptable condition and keyword
overlap. Because the weights and thresholds are published (`/api/meta`, `DESIGN.md`), a user can
understand why a listing was or was not matched — this is the ethical counterweight to hiding the
score breakdown in the interface.

- Risk: keyword matching can favour fluent English or correctly spelled listings, disadvantaging
  some users. Mitigation: category + budget + condition carry 75 % of the score; keywords are a gate,
  not the sole driver.
- **Planned:** allow a request to be edited after publication so users can correct wording without
  reposting.

### 4.3 Moderation power

Deleting listings and banning accounts are the strongest powers in the product.

- Ethical safeguards implemented: a ban must carry a reason that the banned user sees; an admin
  cannot ban themselves or another configured admin; banned sessions are terminated on the next
  request rather than lingering.
- Ethical safeguards added after the first assessment: an append-only `moderation_action` log records
  actor, target, action, reason and timestamp; **hide** (reversible) is the default moderation step and
  a hard delete is reserved for spam/illegal content; bans can be time-boxed; and any user can report
  a listing into a queue that a moderator must resolve.
- Ethical gaps remaining: no formal appeal channel and no automatic notification to the reporter when
  a report is resolved.

### 4.4 Autonomy and exit

Users can edit their profile, change the password and delete the account; deletion cascades to
listings, requests, favourites, matches, history and notifications. Data portability (export) is not
implemented — acceptable for a course beta, but should be stated in the notice.

### 4.5 Honesty and non-deception

- No fake urgency, no hidden fees, no paid ranking.
- Demo content is clearly separated: demo accounts use reserved `example.test` addresses and the
  hosted demo seller is labelled *Campus Loop Demo*.
- Images used for demo listings are stock placeholders, not photographs of real items; they must be
  replaced when real listings are published so buyers are not misled.

### 4.6 Inclusion

Phone-first students are the primary audience: the layout works from 380px, tables scroll, inputs do
not trigger iOS zoom, and the interface is bilingual. Remaining gap: no screen-reader or WCAG audit.

## 5. Legal impact

### 5.1 Personal data protection (Macau — Law 8/2005)

| Obligation | Status in Campus Loop |
| --- | --- |
| Lawful basis and purpose specification | Implicit (campus service); **needs** an explicit notice and, ideally, recorded consent |
| Data subject rights (access, rectification, erasure, objection) | Rectification via profile; erasure via account deletion; access/export missing |
| Security of processing | BCrypt, TLS, private database, deny-by-default API, CSP/HSTS, rate-limited codes |
| Breach handling | Not implemented; **needs** a documented procedure and notification path to the GPDP |
| Retention limitation | Notifications 90 days; other records unlimited — **needs** a retention schedule |
| Transfers outside Macau | Railway and Brevo may process outside Macau — **needs** assessment and, where required, authorisation/notification **(legal review)** |

The platform is not a data broker and does not profile users for marketing.

### 5.2 Consumer and marketplace obligations

- No payments are processed, so e-money, escrow and consumer-credit rules do not apply.
- The platform does not guarantee the condition of goods; the terms should say so explicitly and
  make clear that transactions are between users.
- **Gap:** no prohibited-items policy (weapons, drugs, counterfeit goods, exam answers, personal
  data). A short policy plus a report button is the minimum for a public launch.
- Second-hand sales of copyrighted material (e.g. textbooks) are generally permitted, but resale of
  pirated copies is not — the terms should prohibit it.

### 5.3 Intellectual property and licences

**Project licence:** MIT (`LICENSE`). Permissive, compatible with the dependencies below.

| Component | Licence | Obligation / note |
| --- | --- | --- |
| Spring Boot, Spring Framework, Spring Security Crypto, Jackson, Tomcat | Apache-2.0 | Retain notices; patent grant included |
| Hibernate ORM | LGPL-2.1 | Dynamic linking via Maven; ship licence text |
| H2 Database | MPL-2.0 / EPL-1.0 | File-level copyleft only; ship licence text |
| MySQL Connector/J | GPL-2.0 with FOSS exception | FOSS exception covers this MIT project; a closed-source redistribution would need a commercial licence |
| Jakarta Mail / Activation | EPL-2.0 (or GPL-2.0 + CPE) | Ship licence text if redistributed |
| Inline SVG icons | Authored in this repository | Covered by the project MIT licence; no icon CDN is loaded (also a CSP benefit) |

**Demo images:** the six placeholder photos under `src/main/resources/static/img/` were downloaded
from Lorem Picsum, which serves Unsplash photographs. The **Unsplash License** allows free use,
including commercial, without attribution, but forbids selling unmodified copies or compiling the
photos to build a competing image service, and does not grant rights to depict people or brands
endorsing this product. They are placeholders only; real listings must use seller-owned photos. No
trademark licence is granted by naming brands (MacBook, Logitech, Canon, IKEA, …); those names appear
descriptively in demo data only and do not imply affiliation.

**Course material:** the URS, proposal and design documents are the team's own work; the repository
should not embed third-party lecture slides or paid textbook content.

### 5.4 Platform and computer-misuse considerations

- No scraping incentives: search is paginated and rate limits are planned.
- Admin actions are authenticated; banned users are rejected at the interceptor.
- The security headers (CSP, HSTS, frame denial) reduce the risk of the site being used to attack
  visitors.

### 5.5 Academic use

Real student mailboxes were used to validate registration. That is acceptable only with the
participants' knowledge and the ability to have their data removed — the account-deletion flow
provides the latter. Before the course ends, the team should either delete the beta data or obtain
explicit permission to keep it.

## 6. Implemented vs. recommended

| Area | Implemented now | Recommended before public launch |
| --- | --- | --- |
| Privacy notice | Registration summary + explicit checkbox, `privacyAcceptedAt` recorded | Legal review of the notice; retention period stated |
| Consent | Explicit checkbox with timestamp | Versioned consent text and re-consent on change |
| Moderation accountability | Audit log, time-boxed bans, hide/restore, protected accounts, report queue | Appeal workflow and reporter notification |
| Data subject access | Profile edit, erasure | JSON export of own data |
| Retention | 90-day notifications | Written schedule for listings, matches and moderation records |
| Breach response | None | Documented runbook and GPDP notification path |
| Processor governance | Secrets isolated | DPAs with Railway/Brevo; region and transfer assessment |
| Content policy | None | Prohibited-items list, report button, takedown SLA |
| Accessibility | Responsive, bilingual | WCAG 2.1 AA pass and screen-reader test |
| Supply chain | Pinned Maven build | Automated dependency and container scanning |
| Assets | MIT code, demo images | Replace placeholders; add `NOTICE` with third-party licences |

## 7. Risk summary

| Rank | Risk | Likelihood | Impact | Direction |
| --- | --- | --- | --- | --- |
| 1 | Cross-border transfer of student data without documented basis | Med | High | Legal review + processor terms |
| 2 | No appeal channel for moderation decisions | Med | Med | Appeal + reporter notification |
| 3 | Privacy notice not reviewed by counsel; retention schedule absent | Med | Med | Legal review + retention policy |
| 4 | Uploaded photo misuse (copyright, third-party likeness) | Med | Med | Report flow, takedown; no automated image check |
| 5 | Prohibited or fraudulent listings | Med | Med | Policy + reporting + keyword watch |
| 6 | Stock demo photos mistaken for real goods | Low | Low | Replace before real listings |
| 7 | Accessibility gaps exclude some users | Med | Low–Med | WCAG audit |
| 8 | Dependency vulnerability without scanning | Low–Med | Med | Automated scanning |

## 8. Conclusion

The project already behaves responsibly in the areas software can control: data minimisation in read
models, hashed credentials and codes, rate limits, safe output encoding, explainable matching,
protection against moderator self-dealing, and a documented list of residual security risks. The
remaining exposure is now mostly **governance rather than code**: counsel review of the privacy
notice, processor agreements for Railway and Brevo (including cross-border transfer), a retention
schedule, a content policy with a takedown SLA, and a reporter notification. The moderation audit
trail, time-boxed bans, reversible hiding, the report queue and the consent record are implemented;
replacing the placeholder demo photos remains a content task before real listings are published.

## 9. References

- ACM/IEEE-CS, *Software Engineering Code of Ethics and Professional Practice*.
- Macau, **Law no. 8/2005** (Personal Data Protection Act) and GPDP guidance.
- Unsplash, *Unsplash License* (terms governing the placeholder photographs).
- Apache License 2.0; GNU LGPL 2.1; MPL 2.0; EPL 2.0; GPL 2.0 with FOSS exception (dependency terms).
- OWASP ASVS 4.0 and OWASP Top 10 (security baseline).
- GDPR (Regulation (EU) 2016/679) — used only as a comparison for data-subject rights.
