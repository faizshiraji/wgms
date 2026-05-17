#!/usr/bin/env bash
# Deprecated: the backend auto-starts the bridge (wgms.bridge.auto-start).
# Use: ./scripts/run-backend.sh   or   POST /api/bridge/restart (manager)
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
echo "The WhatsApp bridge is managed by the Spring Boot backend."
echo ""
echo "  Start:   ./scripts/run-backend.sh"
echo "  Stop:    ./scripts/run-backend.sh stop"
echo "  Restart: curl -X POST http://localhost:8080/api/bridge/restart -H \"Authorization: Bearer <token>\""
echo ""
if lsof -ti :8080 >/dev/null 2>&1; then
  echo "Backend is already running on :8080"
  BRIDGE_PORT="${BRIDGE_PORT:-3001}"
  if lsof -ti :"$BRIDGE_PORT" >/dev/null 2>&1; then
    echo "Bridge is up on :$BRIDGE_PORT"
  else
    echo "Bridge not on :$BRIDGE_PORT — restart backend or POST /api/bridge/restart"
  fi
  exit 0
fi
echo "Backend is not running. Starting it now…"
exec "$ROOT/scripts/run-backend.sh" start
