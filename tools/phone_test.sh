#!/usr/bin/env bash
# Feeds the test WAVs to the debug app on a phone and prints what it heard, translated and spoke.
# Usage: tools/phone_test.sh <adb serial> <wav dir>
set -euo pipefail
ADB=${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}; P=${1:?adb serial}; W=${2:?wav dir}
D=/data/user/0/com.orcun.tercuman/files/wavs
for f in "$W"/*.wav; do
  n=$(basename "$f"); $ADB -s "$P" push "$f" /data/local/tmp/ >/dev/null
  $ADB -s "$P" shell "run-as com.orcun.tercuman sh -c 'mkdir -p files/wavs; cp /data/local/tmp/$n files/wavs/'"
done
$ADB -s "$P" logcat -c
$ADB -s "$P" shell "am start -n com.orcun.tercuman/.MainActivity" >/dev/null; sleep 3
for f in "$W"/*.wav; do
  n=$(basename "$f"); before=$($ADB -s "$P" logcat -d | grep -c 'Tercuman: translated' || true)
  $ADB -s "$P" shell "am start -n com.orcun.tercuman/.MainActivity --es wav $D/$n" >/dev/null
  for _ in $(seq 1 60); do
    now=$($ADB -s "$P" logcat -d | grep -c 'Tercuman: translated' || true); [ "$now" -gt "$before" ] && break; sleep 1
  done
  sleep 4 # let it speak
done
$ADB -s "$P" logcat -d | grep -E ' Tercuman: (heard|translated|neural|TTS)|tts failed' | cut -c32-
