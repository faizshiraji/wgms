#!/usr/bin/env bash
# Stop the WhatsApp bridge if it is listening on port 3001 (or BRIDGE_PORT).
set -euo pipefail
PORT="${BRIDGE_PORT:-3001}"
PIDS=$(lsof -ti :"$PORT" 2>/dev/null || true)
if [[ -z "$PIDS" ]]; then
  echo "No process on port $PORT."
  exit 0
fi
echo "Stopping process(es) on port $PORT: $PIDS"
kill $PIDS 2>/dev/null || true
sleep 1
if lsof -ti :"$PORT" >/dev/null 2>&1; then
  echo "Force stopping..."
  kill -9 $(lsof -ti :"$PORT") 2>/dev/null || true
fi
echo "Port $PORT is free."
