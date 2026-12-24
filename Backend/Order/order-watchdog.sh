#!/usr/bin/env bash
# =============================================================================
# AutoHub Order Microservice - Self-Healing Watchdog (Linux / macOS)
# Monitors Order MS for crashes OR hangs (failed liveness probe) and
# automatically restarts/respawns a healthy replacement on the same port.
#
# Usage:
#   ./order-watchdog.sh --mode docker                 # Monitor & auto-heal Docker container
#   ./order-watchdog.sh --mode local --port 8086      # Monitor & respawn local JAR process
# =============================================================================
set -euo pipefail

MODE="docker"
CONTAINER_NAME="autohub-order"
PORT="8086"
CHECK_INTERVAL=3
FAILURE_THRESHOLD=3
STARTUP_GRACE=30
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
JAR_PATH="${SCRIPT_DIR}/target/Order-0.0.1-SNAPSHOT.jar"
LOG_DIR="${SCRIPT_DIR}/logs"
CHILD_PID=""

while [[ $# -gt 0 ]]; do
  case "$1" in
    --mode) MODE="$2"; shift 2 ;;
    --container) CONTAINER_NAME="$2"; shift 2 ;;
    --port) PORT="$2"; shift 2 ;;
    --interval) CHECK_INTERVAL="$2"; shift 2 ;;
    --threshold) FAILURE_THRESHOLD="$2"; shift 2 ;;
    *) echo "Unknown option: $1" >&2; exit 1 ;;
  esac
done

cleanup() {
  echo "[WATCHDOG] Received shutdown signal. Stopping watchdog..."
  if [[ -n "${CHILD_PID}" ]] && kill -0 "${CHILD_PID}" 2>/dev/null; then
    echo "[WATCHDOG] Sending SIGTERM to local ORDER process (PID ${CHILD_PID})..."
    kill -TERM "${CHILD_PID}" 2>/dev/null || true
    wait "${CHILD_PID}" 2>/dev/null || true
  fi
  exit 0
}
trap cleanup SIGINT SIGTERM

check_health() {
  curl -fsS --max-time 2 "http://localhost:${PORT}/actuator/health/liveness" 2>/dev/null | grep -q '"status":"UP"'
}

wait_until_healthy() {
  local waited=0
  while (( waited < STARTUP_GRACE )); do
    if check_health; then
      echo "[WATCHDOG] ORDER on port ${PORT} is UP and healthy (${waited}s)."
      return 0
    fi
    sleep 1
    ((waited++))
  done
  echo "[WATCHDOG] WARNING: ORDER on port ${PORT} did not report UP within ${STARTUP_GRACE}s."
  return 1
}

if [[ "${MODE}" == "docker" ]]; then
  echo "[WATCHDOG] Monitoring Docker container '${CONTAINER_NAME}' on port ${PORT} (interval=${CHECK_INTERVAL}s, threshold=${FAILURE_THRESHOLD})..."
  failures=0
  while true; do
    running=$(docker inspect -f '{{.State.Running}}' "${CONTAINER_NAME}" 2>/dev/null || echo "false")
    if [[ "${running}" != "true" ]]; then
      echo "[WATCHDOG] ALERT: Container '${CONTAINER_NAME}' is DOWN. Starting replacement..."
      docker start "${CONTAINER_NAME}" >/dev/null 2>&1 || docker compose up -d order-service
      wait_until_healthy || true
      failures=0
    elif check_health; then
      failures=0
    else
      ((failures++))
      echo "[WATCHDOG] WARNING: Liveness probe failed on port ${PORT} (${failures}/${FAILURE_THRESHOLD})"
      if (( failures >= FAILURE_THRESHOLD )); then
        echo "[WATCHDOG] ALERT: Container '${CONTAINER_NAME}' appears HUNG. Restarting container..."
        docker restart "${CONTAINER_NAME}" >/dev/null
        wait_until_healthy || true
        failures=0
      fi
    fi
    sleep "${CHECK_INTERVAL}"
  done
else
  mkdir -p "${LOG_DIR}"
  if [[ ! -f "${JAR_PATH}" ]]; then
    echo "[WATCHDOG] Building Order JAR first..."
    (cd "${SCRIPT_DIR}" && ./mvnw -B -DskipTests package)
  fi

  spawn_local() {
    local out_log="${LOG_DIR}/order-${PORT}.out.log"
    echo "[WATCHDOG] Launching local ORDER instance on port ${PORT} (logs: ${out_log})..."
    java -jar "${JAR_PATH}" --server.port="${PORT}" >>"${out_log}" 2>&1 &
    CHILD_PID=$!
    echo "[WATCHDOG] Started PID ${CHILD_PID}. Waiting for liveness UP..."
    wait_until_healthy || true
  }

  spawn_local
  failures=0
  while true; do
    if ! kill -0 "${CHILD_PID}" 2>/dev/null; then
      echo "[WATCHDOG] ALERT: Local ORDER (PID ${CHILD_PID}) CRASHED! Respawning on port ${PORT}..."
      spawn_local
      failures=0
    elif check_health; then
      failures=0
    else
      ((failures++))
      echo "[WATCHDOG] WARNING: Health probe failed (${failures}/${FAILURE_THRESHOLD})"
      if (( failures >= FAILURE_THRESHOLD )); then
        echo "[WATCHDOG] ALERT: Local ORDER (PID ${CHILD_PID}) HUNG! Terminating and respawning on port ${PORT}..."
        kill -TERM "${CHILD_PID}" 2>/dev/null || true
        sleep 2
        kill -KILL "${CHILD_PID}" 2>/dev/null || true
        spawn_local
        failures=0
      fi
    fi
    sleep "${CHECK_INTERVAL}"
  done
fi
