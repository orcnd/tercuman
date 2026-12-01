#!/usr/bin/env bash
# Downloads the build dependency that is not in git: the sherpa-onnx Android AAR.
set -euo pipefail
cd "$(dirname "$0")/.."
V=2.0.3
mkdir -p app/libs
if [ ! -f "app/libs/sherpa-onnx-$V.aar" ]; then
  curl -fL -o "app/libs/sherpa-onnx-$V.aar" "https://github.com/k2-fsa/sherpa-onnx/releases/download/v$V/sherpa-onnx-$V.aar"
fi
if [ ! -f app/src/main/assets/silero_vad_v5.onnx ]; then
  curl -fL -o app/src/main/assets/silero_vad_v5.onnx https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad_v5.onnx
fi
echo "dependencies ready"
