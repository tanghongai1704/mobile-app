#!/usr/bin/env bash
# Generates small local media so the server streams it from /media (the CDN stand-in).
# Run from backend/. Usage: tools/make-sample-media.sh [MEDIA_DIR] [COUNT|all]
# COUNT defaults to 5 (enough for the demo script); "all" covers the whole catalogue.
# Needs ffmpeg and python3. Without local ffmpeg use tools/make-sample-media-docker.sh.
set -euo pipefail
OUT="${1:-media}"
COUNT="${2:-5}"
command -v ffmpeg >/dev/null 2>&1 || { echo "ffmpeg not found. Install it or run tools/make-sample-media-docker.sh" >&2; exit 1; }
command -v python3 >/dev/null 2>&1 || { echo "python3 not found" >&2; exit 1; }
mkdir -p "$OUT/video" "$OUT/audio"
IDS=$(python3 -c '
import json, sys
raw = sys.argv[1]
limit = None if raw.lower() == "all" else int(raw)
for kind, f in (("video", "videos.json"), ("audio", "tracks.json")):
    items = json.load(open("src/main/resources/seed/" + f))
    if limit is not None:
        items = items[:limit]
    for item in items:
        print(kind, item["id"])
' "$COUNT" | tr -d '\r')
i=0
while read -r kind id; do
  i=$((i + 1))
  if [ "$kind" = video ]; then
    ffmpeg -nostdin -loglevel error -y -f lavfi -i "testsrc2=size=640x360:rate=25:duration=12" \
      -f lavfi -i "sine=frequency=$((300 + i * 40)):duration=12" -shortest \
      -c:v libx264 -pix_fmt yuv420p -preset veryfast -c:a aac -b:a 96k -movflags +faststart "$OUT/video/$id.mp4"
  else
    ffmpeg -nostdin -loglevel error -y -f lavfi -i "sine=frequency=$((220 + i * 30)):duration=30" \
      -af "volume=0.4" -c:a libmp3lame -b:a 96k "$OUT/audio/$id.mp3"
  fi
  echo "$OUT/$kind/$id"
done <<< "$IDS"
