#!/usr/bin/env bash
# Needs: app running (./gradlew bootRun in backend/) and Docker Postgres up. Run from the repo root.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
set -a; source "$ROOT/backend/.env"; set +a
BASE="${BASE_URL:-http://localhost:8080}"
fail() { echo "FAIL: $1"; exit 1; }
code() { curl -s -o /dev/null -w '%{http_code}' "$@"; }
psqlq() { (cd "$ROOT/backend" && docker compose exec -T db psql -q -U recoveriq -d recoveriq -tAc "$1" | head -n1); }

[ "$(code $BASE/actuator/health)" = "200" ] || fail "health"
[ "$(code $BASE/v1/me)" = "401" ] || fail "/v1/me without token should be 401"

TOKEN=$(curl -s -X POST $BASE/v1/auth/login -H 'Content-Type: application/json' \
  -d '{"phone":"9000000001","password":"demo1234"}' | grep -o '"token":"[^"]*"' | cut -d'"' -f4)
[ -n "$TOKEN" ] || fail "login"
[ "$(code $BASE/v1/me -H "Authorization: Bearer $TOKEN")" = "200" ] || fail "/v1/me with token should be 200"
[ "$(code $BASE/v1/me -H "Authorization: Bearer ${TOKEN}x")" = "401" ] || fail "tampered token should be 401"

PID=$(psqlq "INSERT INTO payment_attempt (amount_paise) VALUES (50000) RETURNING id")
EVT="evt_$(date +%s%N)"
BODY="{\"eventId\":\"$EVT\",\"type\":\"payment.captured\",\"paymentAttemptId\":$PID,\"amountPaise\":50000}"
SIG=$(printf '%s' "$BODY" | openssl dgst -sha256 -hmac "$GATEWAY_WEBHOOK_SECRET" -hex | sed 's/^.* //')
post() { curl -s -X POST $BASE/v1/payments/webhook -H 'Content-Type: application/json' -H "X-Gateway-Signature: $1" -d "$BODY"; echo; }

echo "first call:  $(post "$SIG")"
echo "replay call: $(post "$SIG")"
echo "bad signature status: $(code -X POST $BASE/v1/payments/webhook -H 'Content-Type: application/json' -H 'X-Gateway-Signature: deadbeef' -d "$BODY")"
POSTINGS=$(psqlq "SELECT count(*) FROM posting WHERE payment_attempt_id = $PID")
[ "$POSTINGS" = "1" ] || fail "expected 1 posting, got $POSTINGS"
echo "ALL OK"
