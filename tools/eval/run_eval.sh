#!/usr/bin/env bash
# Runs tools/eval/sentences.tsv through the debug app on the phone and writes one TSV column for one engine.
# Usage: tools/eval/run_eval.sh <adb serial> <engine-name> [out.tsv]
#   engine-name is passed to the app as `--es engine <name>`; builds without engine switching ignore it.
# Merge two runs for the translation-reviewer agent: tools/eval/merge.py a.tsv b.tsv > ab.tsv
set -euo pipefail
ADB=${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}
S=${1:?adb serial}; E=${2:?engine name}; OUT=${3:-eval-$E-$(date +%Y%m%d-%H%M).tsv}
DIR=$(cd "$(dirname "$0")" && pwd)
printf 'id\tsituation\tdirection\tsource\treference\t%s\tms\n' "$E" > "$OUT"
$ADB -s "$S" shell "am start -n com.orcun.tercuman/.MainActivity" >/dev/null; sleep 3
grep -v '^#' "$DIR/sentences.tsv" | while IFS=$'\t' read -r id sit dir src ref; do
  from=${dir%-*}
  $ADB -s "$S" logcat -c
  q=$(printf '%s' "$src" | sed "s/'/'\\\\''/g")   # quote for the device shell
  t0=$(python3 -c 'import time;print(int(time.time()*1000))')
  $ADB -s "$S" shell "am start -n com.orcun.tercuman/.MainActivity --es lang $from --es engine $E --es text '$q'" >/dev/null
  out=""
  for _ in $(seq 1 40); do
    out=$($ADB -s "$S" logcat -d | grep ' Tercuman: translated' | tail -1 | sed 's/.*translated [A-Z]*->[A-Z]*: //')
    [ -n "$out" ] && break; sleep 0.5
  done
  ms=$(( $(python3 -c 'import time;print(int(time.time()*1000))') - t0 ))
  printf '%s\t%s\t%s\t%s\t%s\t%s\t%s\n' "$id" "$sit" "$dir" "$src" "$ref" "${out:-<timeout>}" "$ms" >> "$OUT"
  echo "$id $dir -> ${out:-<timeout>}"
  sleep 3   # let it speak, so the next request does not queue behind TTS
done
echo "wrote $OUT"
