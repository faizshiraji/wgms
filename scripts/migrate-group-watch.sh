#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MYSQL_BIN="${MYSQL_BIN:-/usr/local/mysql-8.0.28-macos11-arm64/bin/mysql}"
DB_NAME="${DB_NAME:-wgms}"
if [[ -f "$ROOT/.env" ]]; then set -a; source "$ROOT/.env"; set +a; fi
[[ -n "${MYSQL_PASSWORD:-}" ]] && [[ -x "$MYSQL_BIN" ]] || exit 0
"$MYSQL_BIN" -u root -p"$MYSQL_PASSWORD" "$DB_NAME" < "$ROOT/scripts/migrate-group-watch-numbers.sql" 2>/dev/null || true
