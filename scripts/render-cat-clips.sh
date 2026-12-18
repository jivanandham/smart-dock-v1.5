#!/usr/bin/env bash
# Renders the companion's activities to MP4 clips for review.
# Usage: scripts/render-cat-clips.sh [ROAMING,SLEEPING,...]
set -euo pipefail
cd "$(dirname "$0")/.."
ARGS=(-PcatClips=true)
[ $# -gt 0 ] && ARGS+=(-PcatClipActivities="$1")
./gradlew -q :app:testDebugUnitTest --tests 'com.example.visual.CompanionRenderHarnessTest' "${ARGS[@]}" --rerun
OUT=app/build/screenshots/cat
for dir in "$OUT"/clip_*/; do
  name=$(basename "$dir")
  ffmpeg -loglevel error -y -framerate 30 -i "$dir/f%03d.png" -vf "format=yuv420p" "$OUT/$name.mp4"
  echo "wrote $OUT/$name.mp4"
done
