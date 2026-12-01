#!/usr/bin/env bash
# Builds the two demo APKs and gives them stable names:
#   demo-apk/onespace-server.apk  - release, real backend (http://10.0.2.2:8080/v1/ by default)
#   demo-apk/onespace-offline.apk - release, in-process fake backend (fallback)
# Usage: scripts/build_demo_apks.sh [OUTPUT_DIR]
# Override the server URL with: ONESPACE_API_URL=http://<host>:8080/v1/ scripts/build_demo_apks.sh
# Low-RAM machine:
#   ONESPACE_GRADLE_ARGS='-Dorg.gradle.jvmargs=-Xmx1024m -Pkotlin.daemon.jvmargs=-Xmx128m -Ponespace.minify=false' \
#     scripts/build_demo_apks.sh
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
OUT="${1:-demo-apk}"
API_URL="${ONESPACE_API_URL:-}"
GRADLE_ARGS=()
if [ -n "${ONESPACE_GRADLE_ARGS:-}" ]; then
  read -r -a GRADLE_ARGS <<< "$ONESPACE_GRADLE_ARGS"
fi
rm -rf "$OUT"
mkdir -p "$OUT"

echo "Building server APK…"
if [ -n "$API_URL" ]; then
  ./gradlew :app:assembleRelease -Ponespace.apiBaseUrl="$API_URL" "${GRADLE_ARGS[@]}" --max-workers=1
else
  ./gradlew :app:assembleRelease "${GRADLE_ARGS[@]}" --max-workers=1
fi
cp app/build/outputs/apk/release/app-release.apk "$OUT/onespace-server.apk"

echo "Building offline APK…"
./gradlew :app:assembleRelease -Ponespace.offline=true "${GRADLE_ARGS[@]}" --max-workers=1
cp app/build/outputs/apk/release/app-release.apk "$OUT/onespace-offline.apk"

ls -lh "$OUT"
