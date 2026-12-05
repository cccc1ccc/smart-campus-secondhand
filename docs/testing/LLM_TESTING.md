# LLM-Assisted Testing and Mutation Report

Course assignment: **LLM-Assisted Testing of Open-Source Software**

Repository: `cccc1ccc/smart-campus-secondhand`

Base commit: `96e18c352839c6f27e74233b488c0ff4309cd2a1`

Last local verification: 2026-12-03

## 1. Results

| Metric | Original baseline | After this change |
|---|---:|---:|
| Unit tests | 14 | 62 |
| Passing tests | 14 | 62 |
| Failing tests | 0 | 0 |
| Line coverage, whole project | not measured | 42.28% |
| Branch coverage, whole project | not measured | 42.22% |
| Mutation score, 3 core classes | not measured | **89.40%** |

Mutation result: **160 mutants, 135 detected, 16 survived, 9 with no coverage, 0 invalid**.
The quality gate in `tools/MutationReport.java` passes for at least 50 mutants, 3 classes and 4 operators.

The repository now has 69 tests: 48 service tests used by mutation testing, seven public-release
authorization/header tests, eight MUST student-verification tests, five notification tests and one
repository ordering test. The PIT result above remains based on the three unchanged core classes.

Core-class coverage:

| Class | Line coverage | Branch coverage | Mutation score |
|---|---:|---:|---:|
| `TextSimilarity` | 100.00% | 100.00% | 96.67% |
| `AuthService` | 100.00% | 100.00% | 96.43% |
| `MatchingService` | 92.57% | 88.71% | 84.95% |

The low project-wide coverage is expected: this change targets the three core business classes rather
than every controller, DTO, entity and configuration class. It should not be reported as full-project
test coverage.

## 2. Mutation targets

| Class | Methods | Why selected |
|---|---|---|
| `service/TextSimilarity.java` | `tokenize`, `similarity` | Pure text logic behind keyword matching; boundaries and weights are easy to corrupt. |
| `service/MatchingService.java` | `score`, `conditionScore`, `upsert`, `runForListing`, `runForRequest`, `runAll`, close methods | Central business rule: category, status, budget, condition and keyword gates. |
| `service/AuthService.java` | `register`, `login` | Security-sensitive validation, normalisation and five-attempt lockout. |

## 3. Environment and reproduction

Recorded environment:

- OS: Windows 11, amd64
- JDK: Oracle JDK 25.0.3 at test time; source and bytecode target is Java 17 (`--release 17`)
- Maven: 3.9.9 through the committed Maven Wrapper
- Spring Boot: 3.5.16
- Test stack: JUnit 5, AssertJ and Mockito from `spring-boot-starter-test`
- Database: not required by these unit tests; default runtime uses H2 in MySQL mode

Commands from the repository root:

```bat
mvnw.cmd clean test
mvnw.cmd org.pitest:pitest-maven:mutationCoverage
java tools/MutationReport.java --pit target/pit-reports/mutations.xml --out target/mutation-report
```

Open `target/site/jacoco/index.html` for line and branch coverage and
`target/pit-reports/index.html` for the PIT HTML report. The normalized result files are copied to
`docs/testing/results/` for submission. `mutationCoverage` needs a fresh `test-compile`; it does not
need a running application or database.

## 4. LLM usage log

Model: **DeepSeek-V4.1-Flash through WorkBuddy**. The model was used for repository review, target
selection, test design, test implementation, survivor triage and this documentation. No LLM is called
during a Maven build, so the result is reproducible offline.

### Prompt 1: target selection

```text
Analyse this Java/Spring Boot repository for mutation testing. Identify at least three core,
unit-testable classes, the exact methods and branches worth mutating, existing test gaps, and
database or framework dependencies that should be avoided. Do not modify files.
```

### Prompt 2: test generation

```text
Add JUnit 5 tests for TextSimilarity, MatchingService and AuthService using the existing AssertJ and
Mockito stack. Do not start Spring or use a database. Cover null and blank inputs, category/status
gates, inclusive budget endpoints and values 0.01 outside them, all legal condition pairs, keyword
threshold boundaries, registration normalisation and duplicate checks, email/student-number login,
attempts 1/4/5, an active lock, an expired lock, and state reset after success.
Use exact assertions for scores and state. Do not modify production code.
```

### Prompt 3: survivor refinement

```text
Review these surviving PIT mutants. Add only tests that assert observable behaviour. Cover missing
entities, unavailable listing and closed request transitions, silent close/runAll paths, exact
notification score formatting, category rejection when text matches, and lock-message minute
rounding. Classify unreachable or equivalent mutants instead of forcing a test.
```

The generated tests were manually reviewed and executed. Eight test files now contain 69 tests:
48 target the three core service classes, four guard the API authorization allowlist, three guard
browser hardening headers, eight guard MUST student e-mail verification, five guard notification
read counts and score ordering, and one verifies repository pagination order. No production Java file
was changed for the assignment test expansion. The service suite was iterated twice: 40 passing tests
in the first pass, then eight focused tests for surviving branches. All tests pass and no assertion
is disabled or ignored.

## 5. Mutation design

PIT 1.30.2 with the JUnit 5 plugin and the `STRONGER` group is used. It covers arithmetic replacement,
relational and conditional boundary changes, condition removal, boolean and null returns, empty
returns, primitive returns, increments and void-call deletion. Mutants are generated and run
deterministically by PIT from the compiled Java 17 bytecode. The full distribution is in
`docs/testing/results/report.md`; the per-mutant list is in `mutations.csv` and `mutations.json`.

Scoring rule used by the custom reporter:

```text
Mutation Score = (KILLED + TIMED_OUT) / (KILLED + TIMED_OUT + SURVIVED)
```

`NO_COVERAGE` and invalid mutants are excluded from the score, but reported separately. A compile
failure cannot be hidden inside the score: `compile-failures.csv` is present, and `NON_VIABLE` or
`RUN_ERROR` entries go to `invalid-mutants.csv` instead of being counted as killed.

## 6. Surviving mutant analysis

The remaining 16 survivors are concentrated in three groups:

1. **Provably equivalent under the current design**
   - `M050`/`M066`: changing the `total <= 0.70` boundary cannot change behaviour for an accepted
     pair. The minimum accepted total is `0.40 + 0.35 + 0.25 * 0.25 = 0.8125`.
   - `M051`/`M052`: `categoryScore` and `priceScore` are fixed to `1.0`, so multiplication by `1.0`
     and division by `1.0` produce the same result.
   - `M098`: `MatchRecord.status` is initialised to `OPEN`; removing the duplicate `setStatus(OPEN)`
     leaves the value unchanged.
   - `M159`: `User.createdAt` is initialised to `Instant.now()`; removing the second assignment does
     not change observable state.
   - `M022`/`M023`: for a `null` requirement, `null` and `""` both tokenise to the same empty text.

2. **Defensive branches with no useful user-visible difference**
   - Some `upsert` guard and duplicate-assignment mutants change implementation details but not the
     persisted result. They should be documented, not killed with artificial reflection tests.

3. **Uncovered scheduled-run counting branches**
   - `M027`, `M029`, `M033` and `M034` affect only the count and logging path of `runAll`, not the
     match record itself. The current tests assert that a new match counts once and an existing match
     counts zero; deeper loop-boundary tests would add little business value.

`M073`, `M080`, `M081` and `M128` require a reviewer to inspect the exact PIT bytecode location before
calling them equivalent. They are intentionally left visible rather than suppressed.

## 7. Assignment compliance and limitations

This is an honest snapshot, not a claim that every rubric item is complete.

Met:

- Runnable Java project with an existing JUnit 5 suite and a reproducible baseline
- At least three core classes and more than 50 valid, non-compiling-error mutants
- Multiple mutation-operator families, batch execution, machine-readable and Markdown results
- Mutation score, survivors, invalid list and comparison against the original suite
- LLM prompt log, manual-review record and reproducible commands

Not fully met:

- The project has **0 GitHub stars**, so it does not satisfy the assignment's ">= 50 stars" selection
  rule. It is the user's own course project, not an external project chosen under that rule.
- Mutants are generated by PIT after the LLM selected targets and operators; the LLM did not author
  each replacement as a separate source snippet. The assignment's literal "LLM generates each
  mutant" wording is therefore only partially satisfied.
- PIT records a bytecode description, file, method and line, but not a unique LLM prompt or an exact
  before/after source pair for every mutant. If the rubric requires those fields per row, this
  implementation needs a separate source-level mutant manifest.
- `compile-failures.csv` is empty because PIT mutates bytecode; it does not compile 160 separate Java
  source copies. This is a methodological difference that must be disclosed in the course report.
- Tests cover the three core service classes, not controllers, repositories or browser flows.
