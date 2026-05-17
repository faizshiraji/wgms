#!/usr/bin/env bash
# Manage Spring Boot backend as a background process (or run in foreground for debugging).
# The WhatsApp bridge starts automatically inside the backend (wgms.bridge.auto-start).
#
# Usage:
#   ./scripts/run-backend.sh          # start in background (default)
#   ./scripts/run-backend.sh start
#   ./scripts/run-backend.sh stop
#   ./scripts/run-backend.sh restart
#   ./scripts/run-backend.sh status
#   ./scripts/run-backend.sh logs     # tail -f
#   ./scripts/run-backend.sh fg       # foreground (blocks terminal, mvn output live)
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RUN_DIR="$ROOT/.run"
PID_FILE="$RUN_DIR/backend.pid"
LOG_FILE="$RUN_DIR/backend.log"
PORT="${BACKEND_PORT:-8080}"

if [[ -f "$ROOT/.env" ]]; then
  set -a
  # shellcheck source=/dev/null
  source "$ROOT/.env"
  set +a
fi

export SPRING_PROFILES_ACTIVE=local

port_pids() {
  lsof -ti :"$PORT" 2>/dev/null || true
}

is_running() {
  [[ -n "$(port_pids)" ]]
}

run_migrations() {
  if [[ -x "$ROOT/scripts/migrate-nlp.sh" ]]; then
    "$ROOT/scripts/migrate-nlp.sh" || true
  fi
  if [[ -x "$ROOT/scripts/migrate-group-watch.sh" ]]; then
    "$ROOT/scripts/migrate-group-watch.sh" || true
  fi
  if [[ -x "$ROOT/scripts/migrate-phonebook.sh" ]]; then
    "$ROOT/scripts/migrate-phonebook.sh" || true
  fi
  if [[ -x "$ROOT/scripts/migrate-message-media.sh" ]]; then
    "$ROOT/scripts/migrate-message-media.sh" || true
  fi
  if [[ -x "$ROOT/scripts/migrate-message-reactions.sh" ]]; then
    "$ROOT/scripts/migrate-message-reactions.sh" || true
  fi
}

wait_for_ready() {
  local i
  echo -n "Waiting for backend on port $PORT"
  for i in $(seq 1 90); do
    if curl -sf "http://localhost:$PORT/api-docs" >/dev/null 2>&1; then
      echo " — ready."
      return 0
    fi
    echo -n "."
    sleep 2
  done
  echo ""
  echo "Backend process started but not responding yet. Check: ./scripts/run-backend.sh logs"
  return 1
}

cmd_start() {
  if is_running; then
    echo "Backend already running on port $PORT (PID(s): $(port_pids | tr '\n' ' '))"
    echo "  API:  http://localhost:$PORT"
    BRIDGE_PORT="${BRIDGE_PORT:-3001}"
    if lsof -tiTCP:"$BRIDGE_PORT" -sTCP:LISTEN >/dev/null 2>&1; then
      echo "  Bridge: running on port $BRIDGE_PORT (embedded)"
    else
      echo "  Bridge: not listening on $BRIDGE_PORT — try: ./scripts/run-backend.sh restart"
    fi
    echo "  Stop:    ./scripts/run-backend.sh stop"
    echo "  Restart: ./scripts/run-backend.sh restart"
    exit 0
  fi

  mkdir -p "$RUN_DIR"
  run_migrations

  echo "Starting backend (logs: $LOG_FILE)..."
  cd "$ROOT/backend"
  nohup mvn -q spring-boot:run >>"$LOG_FILE" 2>&1 &
  echo $! >"$PID_FILE"

  wait_for_ready || true
  echo "Backend running — http://localhost:$PORT"
  echo "  Logs:   ./scripts/run-backend.sh logs"
  echo "  Stop:   ./scripts/run-backend.sh stop"
}

cmd_stop() {
  local pids
  pids=$(port_pids)
  if [[ -z "$pids" ]]; then
    rm -f "$PID_FILE"
    echo "Backend is not running on port $PORT."
    exit 0
  fi
  echo "Stopping backend on port $PORT (PID(s): $pids)"
  kill $pids 2>/dev/null || true
  sleep 2
  if is_running; then
    echo "Force stopping..."
    kill -9 $(port_pids) 2>/dev/null || true
  fi
  rm -f "$PID_FILE"
  echo "Backend stopped."
}

cmd_status() {
  if is_running; then
    echo "Backend: running on port $PORT (PID(s): $(port_pids | tr '\n' ' '))"
    echo "  URL: http://localhost:$PORT"
    if [[ -f "$LOG_FILE" ]]; then
      echo "  Log: $LOG_FILE"
    fi
  else
    echo "Backend: not running (port $PORT free)"
    exit 1
  fi
}

cmd_logs() {
  mkdir -p "$RUN_DIR"
  touch "$LOG_FILE"
  tail -f "$LOG_FILE"
}

cmd_fg() {
  if is_running; then
    echo "Stop the background instance first: ./scripts/run-backend.sh stop"
    exit 1
  fi
  run_migrations
  cd "$ROOT/backend"
  exec mvn spring-boot:run
}

ACTION="${1:-start}"
case "$ACTION" in
  start) cmd_start ;;
  stop) cmd_stop ;;
  restart) cmd_stop; sleep 1; cmd_start ;;
  status) cmd_status ;;
  logs|log) cmd_logs ;;
  fg|foreground|run) cmd_fg ;;
  -h|--help|help)
    sed -n '2,12p' "$0"
    ;;
  *)
    echo "Unknown command: $ACTION (try: start | stop | restart | status | logs | fg)"
    exit 1
    ;;
esac
