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
fetch "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad_v5.onnx" app/src/main/assets/silero_vad_v5.onnx
echo "dependencies ready"
