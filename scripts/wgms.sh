#!/usr/bin/env bash
# Start/stop WGMS dev services. WhatsApp bridge is embedded in the backend (no separate bridge script).
#
# Usage:
#   ./scripts/wgms.sh start              # backend (includes WhatsApp bridge)
#   ./scripts/wgms.sh start --frontend   # + Vite dev server
#   ./scripts/wgms.sh stop
#   ./scripts/wgms.sh restart
#   ./scripts/wgms.sh status
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RUN_DIR="$ROOT/.run"
WITH_FRONTEND=false

for arg in "$@"; do
  case "$arg" in
    --frontend|-f) WITH_FRONTEND=true ;;
  esac
done

BRIDGE_PORT="${BRIDGE_PORT:-3001}"

start_frontend() {
  if lsof -ti :5173 >/dev/null 2>&1; then
    echo "Frontend: already on http://localhost:5173"
    return 0
  fi
  mkdir -p "$RUN_DIR"
  echo "Starting frontend (log: $RUN_DIR/frontend.log)..."
  nohup "$ROOT/scripts/run-frontend.sh" >>"$RUN_DIR/frontend.log" 2>&1 &
  echo $! >"$RUN_DIR/frontend.pid"
  echo "Frontend — http://localhost:5173"
}

cmd_start() {
  echo "=== WGMS dev services ==="
  "$ROOT/scripts/run-backend.sh" start
  if $WITH_FRONTEND; then
    echo ""
    start_frontend
  fi
  echo ""
  cmd_status || true
}

cmd_stop() {
  echo "=== Stopping WGMS services ==="
  if [[ -f "$RUN_DIR/frontend.pid" ]]; then
    kill "$(cat "$RUN_DIR/frontend.pid")" 2>/dev/null || true
    rm -f "$RUN_DIR/frontend.pid"
  fi
  lsof -ti :5173 2>/dev/null | xargs kill 2>/dev/null || true
  "$ROOT/scripts/run-backend.sh" stop 2>/dev/null || true
  echo "Done."
}

cmd_status() {
  echo "=== WGMS status ==="
  "$ROOT/scripts/run-backend.sh" status 2>/dev/null || echo "Backend: down"
  echo ""
  if lsof -ti :"$BRIDGE_PORT" >/dev/null 2>&1; then
    echo "WhatsApp bridge: running on port $BRIDGE_PORT (managed by backend)"
  else
    echo "WhatsApp bridge: not running"
  fi
  if lsof -ti :5173 >/dev/null 2>&1; then
    echo "Frontend: running on http://localhost:5173"
  else
    echo "Frontend: not running (./scripts/wgms.sh start --frontend)"
  fi
}

ACTION="${1:-status}"
case "$ACTION" in
  start) cmd_start ;;
  stop) cmd_stop ;;
  restart) cmd_stop; sleep 1; cmd_start ;;
  status) cmd_status ;;
  -h|--help|help) sed -n '2,10p' "$0" ;;
  *)
    echo "Usage: ./scripts/wgms.sh {start|stop|restart|status} [--frontend]"
    exit 1
    ;;
esac
