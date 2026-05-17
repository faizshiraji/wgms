#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TAG="${1:-wgms:latest}"
FRONT_TAG="${2:-wgms-frontend:latest}"

echo "Building backend+bridge: $TAG"
docker build -f "$ROOT/docker/Dockerfile" -t "$TAG" "$ROOT"

echo "Building frontend: $FRONT_TAG"
docker build -t "$FRONT_TAG" "$ROOT/frontend"

echo "Done. Start with: cd $ROOT && docker compose up -d"
