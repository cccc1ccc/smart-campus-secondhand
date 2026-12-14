#!/usr/bin/env bash
#
# Live defence check: response headers, rate limiting, CSRF guard and admin authorisation.
#
#   BASE_URL=https://your-app.up.railway.app tools/security/smoke-check.sh
#   BASE_URL=http://127.0.0.1:8080 tools/security/smoke-check.sh            # local run
#
# Exit code 0 when every check passes. Uses a non-existent account for the rate-limit probe so no
# real user gets locked. If DEMO_ACCOUNT/DEMO_PASSWORD are set, the session cookie flags are checked
# too (that login also counts toward the login rate limit).

set -u

BASE_URL="${BASE_URL:-https://smart-campus-secondhand-production.up.railway.app}"
PASS=0
FAIL=0

ok() { PASS=$((PASS + 1)); printf '  \033[32mPASS\033[0m  %s\n' "$1"; }
bad() { FAIL=$((FAIL + 1)); printf '  \033[31mFAIL\033[0m  %s\n' "$1"; }

# request <method> <path> [content-type] [origin] [body]
request() {
  local method="$1" path="$2" ctype="${3:-}" origin="${4:-}" body="${5:-}"
  local args=(-s -o /dev/null -w '%{http_code}' -X "$method" "$BASE_URL$path")
  [ -n "$ctype" ] && args+=(-H "Content-Type: $ctype")
  [ -n "$origin" ] && args+=(-H "Origin: $origin")
  [ -n "$body" ] && args+=(--data "$body")
  curl "${args[@]}"
}

expect() {
  local name="$1" expected="$2"
  shift 2
  local code
  code=$(request "$@")
  if [ "$code" = "$expected" ]; then
    ok "$name ($code)"
  else
    bad "$name (expected $expected, got $code)"
  fi
}

echo "Target: $BASE_URL"
echo
echo "[1] Security headers"
headers=$(curl -sI "$BASE_URL/" | tr -d '\r')
required="content-security-policy x-frame-options x-content-type-options referrer-policy permissions-policy"
case "$BASE_URL" in
  https://*) required="$required strict-transport-security" ;;
  *) echo "  SKIP  strict-transport-security (HTTPS only, target is plain HTTP)" ;;
esac
for header in $required; do
  if echo "$headers" | grep -qi "^$header:"; then
    ok "header $header"
  else
    bad "header $header missing"
  fi
done

echo
echo "[2] Authorisation"
expect "anonymous admin API is refused" 401 GET "/api/admin/audit"
expect "image endpoint is public (404 = route reachable)" 404 GET "/api/images/999999999"

echo
echo "[3] CSRF guard"
expect "form-encoded write is rejected" 415 POST "/api/favorites/1" \
  "application/x-www-form-urlencoded" "" "a=b"
expect "cross-site JSON write is rejected" 403 POST "/api/favorites/1" \
  "application/json" "https://evil.example" "{}"

echo
echo "[4] Session cookie flags"
if [ -n "${DEMO_ACCOUNT:-}" ] && [ -n "${DEMO_PASSWORD:-}" ]; then
  response=$(curl -s -D - -o /dev/null -w '\n%{http_code}' -X POST "$BASE_URL/api/auth/login" \
    -H 'Content-Type: application/json' \
    --data "{\"identifier\":\"$DEMO_ACCOUNT\",\"password\":\"$DEMO_PASSWORD\"}" | tr -d '\r')
  status=$(echo "$response" | tail -n1)
  cookie=$(echo "$response" | grep -i '^set-cookie:' || true)
  if [ "$status" = "429" ]; then
    echo "  SKIP  login is rate-limited right now; rerun in a minute for the cookie check"
  else
    flags="HttpOnly SameSite=Lax"
    case "$BASE_URL" in
      https://*) flags="$flags Secure" ;;
    esac
    for flag in $flags; do
      if echo "$cookie" | grep -qi "$flag"; then
        ok "cookie flag $flag"
      else
        bad "cookie flag $flag missing"
      fi
    done
  fi
else
  echo "  SKIP  set DEMO_ACCOUNT and DEMO_PASSWORD to check cookie flags"
fi

echo
echo "[5] Rate limiting (20 bad logins from this address)"
codes=""
for _ in $(seq 1 20); do
  code=$(request POST "/api/auth/login" "application/json" "" \
    '{"identifier":"9999999999","password":"not-a-real-password"}')
  codes="$codes $code"
done
if echo "$codes" | grep -q '429'; then
  ok "rate limit triggered:$(echo "$codes" | tr -s ' ' | cut -c1-64)"
else
  bad "no 429 in 20 login attempts:$codes"
fi

echo
echo "Result: $PASS passed, $FAIL failed"
[ "$FAIL" -eq 0 ]
