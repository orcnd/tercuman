#!/usr/bin/env bash
# Makes 16 kHz mono test sentences with the macOS voices (Yelda = Turkish, Majed = Arabic, Samantha = English).
# Usage: tools/make_test_wavs.sh <out_dir>   — writes s1.wav … and index.txt (name|voice|reference text).
set -euo pipefail
OUT=${1:?out dir}; mkdir -p "$OUT"; cd "$OUT"; : > index.txt; i=0
while IFS='|' read -r v t; do
  i=$((i+1)); say -v "$v" -o "s$i.wav" --file-format=WAVE --data-format=LEI16@16000 "$t"; echo "s$i|$v|$t" >> index.txt
done <<'LIST'
Yelda|Merhaba, en yakın metro istasyonu nerede?
Yelda|Bu elbisenin fiyatı ne kadar, indirim yapar mısınız?
Yelda|Burj Khalifa'ya gitmek istiyorum, taksi ne kadar tutar?
Yelda|Teşekkür ederim, çok yardımcı oldunuz.
Majed|مرحبا، كيف حالك؟
Majed|كم سعر هذا القميص؟
Majed|المحطة قريبة، امشِ مستقيماً ثم انعطف يميناً.
Majed|شلونك؟ وين تبي تروح؟
Samantha|Excuse me, how can I get to Dubai Mall?
Samantha|The taxi costs about forty dirhams.
LIST
cat index.txt
