#!/usr/bin/env node
/**
 * Search load test for the PERF-1.2 target: filtered search under 2 s at 5,000 listings.
 *
 *   node tools/eval/loadtest-search.mjs
 *   BASE_URL=http://127.0.0.1:8081 REQUESTS=300 CONCURRENCY=20 node tools/eval/loadtest-search.mjs
 *
 * Requires a running server (see tools/eval/seed-5000.sh). Measures wall-clock latency of the
 * /api/search endpoint for six representative query shapes and reports P50/P95/P99 plus
 * throughput, so the result can be attached to the acceptance report.
 */

const BASE_URL = process.env.BASE_URL || 'http://127.0.0.1:8081';
const REQUESTS = Number(process.env.REQUESTS || 240);
const CONCURRENCY = Number(process.env.CONCURRENCY || 12);
const OUT = process.env.OUT || '';

const QUERIES = [
  '/api/search?keyword=usb&size=20',
  '/api/search?category=ELECTRONICS&minPrice=50&maxPrice=500&conditions=GOOD&sort=price_asc&size=20',
  '/api/search?keyword=textbook&category=BOOKS&sort=price_desc&size=20',
  '/api/search?minPrice=100&maxPrice=1000&page=2&size=20',
  '/api/search?keyword=monitor&category=ELECTRONICS&conditions=LIKE_NEW&sort=price_asc&size=20',
  '/api/search?keyword=desk&category=FURNITURE&size=20'
];

function percentile(sorted, p) {
  if (sorted.length === 0) return 0;
  const index = Math.min(sorted.length - 1, Math.ceil((p / 100) * sorted.length) - 1);
  return sorted[Math.max(0, index)];
}

async function timedFetch(path) {
  const started = performance.now();
  const response = await fetch(BASE_URL + path, { headers: { accept: 'application/json' } });
  if (!response.ok) {
    throw new Error(`${path} -> HTTP ${response.status}`);
  }
  const payload = await response.json();
  if (!payload || payload.success === false) {
    throw new Error(`${path} -> ${payload && payload.message}`);
  }
  return performance.now() - started;
}

async function main() {
  console.log(`Target   : ${BASE_URL}`);
  console.log(`Requests : ${REQUESTS} (concurrency ${CONCURRENCY})`);

  const meta = await (await fetch(BASE_URL + '/api/meta')).json();
  const probe = await (await fetch(BASE_URL + '/api/search?size=1')).json();
  const total = probe?.data?.total ?? 0;
  console.log(`Listings : ${total} (meta ok: ${meta?.success === true})`);

  // Warm-up keeps the first request from dominating the tail.
  for (const path of QUERIES) {
    await timedFetch(path);
  }

  const durations = [];
  const failures = [];
  const startedAt = performance.now();
  let next = 0;

  async function worker() {
    while (next < REQUESTS) {
      const index = next++;
      const path = QUERIES[index % QUERIES.length];
      try {
        durations.push(await timedFetch(path));
      } catch (error) {
        failures.push(String(error.message));
      }
    }
  }

  await Promise.all(Array.from({ length: CONCURRENCY }, worker));
  const elapsedSeconds = (performance.now() - startedAt) / 1000;

  durations.sort((a, b) => a - b);
  const p50 = percentile(durations, 50);
  const p95 = percentile(durations, 95);
  const p99 = percentile(durations, 99);
  const max = durations[durations.length - 1] || 0;
  const throughput = durations.length / elapsedSeconds;

  console.log('');
  console.log(`Completed : ${durations.length}/${REQUESTS} (failures: ${failures.length})`);
  console.log(`P50       : ${p50.toFixed(1)} ms`);
  console.log(`P95       : ${p95.toFixed(1)} ms`);
  console.log(`P99       : ${p99.toFixed(1)} ms`);
  console.log(`Max       : ${max.toFixed(1)} ms`);
  console.log(`Throughput: ${throughput.toFixed(1)} req/s over ${elapsedSeconds.toFixed(2)} s`);
  console.log(`Target    : P95 < 2000 ms -> ${p95 < 2000 ? 'PASS' : 'FAIL'}`);

  if (failures.length > 0) {
    console.log(`First failure: ${failures[0]}`);
  }

  if (OUT) {
    const { writeFileSync } = await import('node:fs');
    writeFileSync(OUT, JSON.stringify({
      baseUrl: BASE_URL,
      requests: REQUESTS,
      concurrency: CONCURRENCY,
      listings: total,
      completed: durations.length,
      failures: failures.length,
      p50Ms: Number(p50.toFixed(2)),
      p95Ms: Number(p95.toFixed(2)),
      p99Ms: Number(p99.toFixed(2)),
      maxMs: Number(max.toFixed(2)),
      throughputPerSecond: Number(throughput.toFixed(2)),
      elapsedSeconds: Number(elapsedSeconds.toFixed(2)),
      pass: p95 < 2000
    }, null, 2) + '\n');
    console.log(`Written   : ${OUT}`);
  }

  if (p95 >= 2000 || failures.length > 0) {
    process.exitCode = 1;
  }
}

main().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
