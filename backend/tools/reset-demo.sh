#!/usr/bin/env bash
# Resets the demo database so the next server start runs Flyway and seeds the catalogue again.
# Usage: backend/tools/reset-demo.sh [--h2-only]
#   default     remove the H2 file and (if Docker is running) the PostgreSQL volume
#   --h2-only   leave the Docker database untouched
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

if [ -d data ]; then
  rm -f data/onespace.mv.db data/onespace.trace.db data/onespace.lock.db
  echo "Removed the H2 database under backend/data"
fi

if [ "${1:-}" != "--h2-only" ]; then
  if command -v docker >/dev/null 2>&1 && docker info >/dev/null 2>&1; then
    docker compose down -v >/dev/null 2>&1 && echo "Removed the PostgreSQL volume"
  else
    echo "Docker is not running; left PostgreSQL untouched"
  fi
fi
