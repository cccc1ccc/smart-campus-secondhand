# Evaluation tools

Reproducible measurement of the two quantitative targets in the proposal: search latency at 5,000
listings and matching quality on 50 sample groups. Results are written up in
[`../../docs/evaluation/RESULTS.md`](../../docs/evaluation/RESULTS.md).

## Files

| File | Purpose |
| --- | --- |
| `seed-5000.sh` | Starts the app on port 8081 with a disposable in-memory H2 database seeded with 5,000 listings, all available for search (`app.seed.force-available=true`) |
| `loadtest-search.mjs` | HTTP load test over six query shapes; prints P50/P95/P99, throughput and pass/fail (Node 18+, no dependencies) |
| `../src/test/java/com/must/secondhand/eval/` | `SearchPerformanceTest` (P95 assertion) and `MatchingQualityTest` (recall/precision) |
| `../src/test/java/com/must/secondhand/eval/EvalDataset.java` | The deterministic 50-group labelled matching benchmark |

## Quick run

```bash
# terminal 1 — seed and serve the evaluation corpus
tools/eval/seed-5000.sh

# terminal 2 — after the log says "Seed finished", drive HTTP load
node tools/eval/loadtest-search.mjs
```

Tune with environment variables:

```bash
PORT=9090 LISTINGS=5000 tools/eval/seed-5000.sh
BASE_URL=http://127.0.0.1:9090 REQUESTS=600 CONCURRENCY=24 node tools/eval/loadtest-search.mjs
OUT=docs/evaluation/search-loadtest.json node tools/eval/loadtest-search.mjs
```

## JUnit only (no server needed)

```bash
./mvnw -o clean test -Dtest=SearchPerformanceTest,MatchingQualityTest
```

The tests print their metrics (`[PERF-1.2]`, `[F5]`) to stdout, so `mvn -o test | tee` is enough to
capture evidence. `SearchPerformanceTest` seeds 5,000 rows into an in-memory database and asserts the
95th percentile stays under 2,000 ms; `MatchingQualityTest` asserts ≥85 % group recall and ≥70 %
top-3 precision.

## Notes

- `app.seed.force-available` exists only for benchmarking; leave it off in normal runs so sold and
  reserved demo listings keep their status.
- The seed is deterministic (same generator as startup seeding), so repeated runs are comparable.
- Numbers on an in-memory H2 database isolate the query path; re-measure against MySQL before
  quoting them as production latency.
