#!/usr/bin/env bash
# Same as make-sample-media.sh, but runs inside a Linux container so the host does not need
# ffmpeg/python3 installed (Docker Desktop must be running).
# Usage: tools/make-sample-media-docker.sh [MEDIA_DIR] [COUNT|all]
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
OUT="${1:-media}"
COUNT="${2:-5}"
# Git Bash needs the Windows path for the volume; other shells use the plain path.
HOST_DIR="$(pwd -W 2>/dev/null || pwd)"
docker run --rm -v "$HOST_DIR:/work" -w /work alpine:3.20 sh -c "
  apk add --no-cache bash ffmpeg python3 >/dev/null &&
  bash tools/make-sample-media.sh '$OUT' '$COUNT'
"
