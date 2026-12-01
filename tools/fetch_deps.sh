#!/usr/bin/env bash
# Downloads the build dependencies that are not in git: the sherpa-onnx Android AAR (and the Silero VAD model if
# missing). Downloads are cached in ~/.cache/tercuman so new worktrees do not fetch them again.
set -euo pipefail
cd "$(dirname "$0")/.."
V=2.0.3
CACHE=${TERCUMAN_CACHE:-$HOME/.cache/tercuman}
mkdir -p "$CACHE" app/libs app/src/main/assets

fetch() { # <url> <destination>
  local cached="$CACHE/$(basename "$2")"
  [ -f "$2" ] && return 0
  if [ ! -f "$cached" ]; then
    curl -fL --retry 3 -o "$cached.part" "$1"
    mv "$cached.part" "$cached"
  fi
  cp "$cached" "$2"
}

fetch "https://github.com/k2-fsa/sherpa-onnx/releases/download/v$V/sherpa-onnx-$V.aar" "app/libs/sherpa-onnx-$V.aar"
# Silero VAD v6.3 (MIT). It is also committed under app/src/main/assets; this restores it if missing.
fetch "https://github.com/snakers4/silero-vad/raw/v6.3/src/silero_vad/data/silero_vad.onnx" app/src/main/assets/silero_vad_v6.onnx
echo "f6f4407b41e05e277e7f5cfd9b9ae957b1dfe763c6076a934734c0b448e09b31  app/src/main/assets/silero_vad_v6.onnx" | shasum -a 256 -c --quiet
echo "dependencies ready"
