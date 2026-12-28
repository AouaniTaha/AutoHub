#!/usr/bin/env bash
# Garage watchdog: watches containers + Garage health; asks Hermes to diagnose on state change.
# Run from the repo root:  bash ai-agent/watchdog.sh
set -u
cd "$(dirname "$0")/.."

COMPOSE="docker compose -f Backend/docker-compose.yml"
SERVICES="${SERVICES:-garage-db rabbitmq keycloak eureka-server garage}"
HERMES_BIN="${HERMES_BIN:-$HOME/.local/bin/hermes}"
HEALTH_URL="${HEALTH_URL:-http://localhost:8085/actuator/health}"
INTERVAL="${INTERVAL:-30}"
mkdir -p reports

last="OK"
while true; do
  problems=""
  if ! running=$($COMPOSE ps --services --status running 2>/dev/null); then
    problems+="docker compose cannot be queried. "
  else
    for s in $SERVICES; do
      grep -qx "$s" <<<"$running" || problems+="$s is not running. "
    done
  fi
  curl -fsS --max-time 5 "$HEALTH_URL" 2>/dev/null | grep -q '"status":"UP"' \
    || problems+="Garage health check failed ($HEALTH_URL). "

  now="${problems:-OK}"
  if [ "$now" != "$last" ]; then
    echo "$(date '+%H:%M:%S') $now"
    if [ "$now" != "OK" ] && [ -x "$HERMES_BIN" ]; then
      report="reports/$(date +%Y%m%d-%H%M%S).md"
      "$HERMES_BIN" chat -Q -s garage-doctor -q \
        "Watchdog alert: $problems Diagnose it. Read only, do not change or restart anything." \
        </dev/null | tee "$report"
    elif [ "$now" != "OK" ]; then
      echo "hermes not found at $HERMES_BIN — set HERMES_BIN to enable diagnosis" >&2
    fi
    last="$now"
  fi
  sleep "$INTERVAL"
done
