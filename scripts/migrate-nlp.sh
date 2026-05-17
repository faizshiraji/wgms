#!/usr/bin/env bash
# Apply Plan A NLP tables/columns (message_analysis, analysis_feedback, ticket NLP fields).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"

MYSQL_BIN="${MYSQL_BIN:-/usr/local/mysql-8.0.28-macos11-arm64/bin/mysql}"
DB_NAME="${DB_NAME:-wgms}"
DB_USER="${DB_USER:-root}"

if [[ -f "$ROOT/.env" ]]; then
  set -a
  # shellcheck source=/dev/null
  source "$ROOT/.env"
  set +a
fi

if [[ -z "${MYSQL_PASSWORD:-}" ]]; then
  echo "Set MYSQL_PASSWORD in $ROOT/.env" >&2
  exit 1
fi

if [[ ! -x "$MYSQL_BIN" ]]; then
  echo "mysql not found at $MYSQL_BIN — set MYSQL_BIN in .env" >&2
  exit 1
fi

echo "Applying NLP migration to database '$DB_NAME'..."
"$MYSQL_BIN" -u "$DB_USER" -p"$MYSQL_PASSWORD" "$DB_NAME" < "$ROOT/scripts/migrate-nlp-plan-a.sql" 2>/dev/null || {
  echo "Note: Some ALTER lines may fail if columns already exist — checking tables..."
}
"$MYSQL_BIN" -u "$DB_USER" -p"$MYSQL_PASSWORD" "$DB_NAME" -e \
  "SELECT COUNT(*) AS has_analysis_feedback FROM information_schema.tables WHERE table_schema='$DB_NAME' AND table_name='analysis_feedback';" 2>/dev/null
echo "Done."
