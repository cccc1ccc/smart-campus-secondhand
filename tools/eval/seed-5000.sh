#!/usr/bin/env bash
#
# Seeds a disposable 5,000-listing database and serves it for evaluation.
#
#   tools/eval/seed-5000.sh            # port 8081, in-memory H2
#   PORT=9090 tools/eval/seed-5000.sh  # custom port
#
# Run it in one terminal, then run the load test in another:
#   node tools/eval/loadtest-search.mjs
#
# The seed is the same deterministic generator the application uses at startup
# (`app.seed.listings`), so numbers are comparable between runs. Stop with Ctrl+C.

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$ROOT"

PORT="${PORT:-8081}"
LISTINGS="${LISTINGS:-5000}"

# A fresh in-memory database keeps the evaluation independent of local data.
export SPRING_DATASOURCE_URL="${SPRING_DATASOURCE_URL:-jdbc:h2:mem:eval;MODE=MySQL;DB_CLOSE_DELAY=-1}"
export SPRING_JPA_HIBERNATE_DDL_AUTO="${SPRING_JPA_HIBERNATE_DDL_AUTO:-create-drop}"

echo "Seeding ${LISTINGS} listings on port ${PORT} (in-memory H2)..."
echo "Database: ${SPRING_DATASOURCE_URL}"

exec ./mvnw -q -o spring-boot:run \
  -Dspring-boot.run.arguments="--server.port=${PORT} --app.seed.enabled=true --app.seed.listings=${LISTINGS} --app.seed.photos=false --app.seed.force-available=true"
