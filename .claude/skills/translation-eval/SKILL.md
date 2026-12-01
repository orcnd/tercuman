---
name: translation-eval
description: Use when changing how Tercüman translates (ML Kit, on-device LLM such as Gemma, prompts, post-processing, number handling) or when the owner asks whether translation got better - "çeviri kalitesi", "hangisi daha iyi", "Gemma mı ML Kit mi", "çeviriyi ölç". Runs the fixed travel sentence set on the phone and has the translation-reviewer agent grade two engines side by side.
---

# Translation eval

The fixed set is `tools/eval/sentences.tsv`: 30 sentences across taxi, shop, restaurant, hotel, directions,
pharmacy and emergency, in the directions tr-ar, tr-en, ar-tr, en-tr. Changing the set changes every comparison:
add rows at the end with new ids, never edit old rows, and say so on the issue.

## Steps

1. Debug build with the engines to compare is installed on the phone (the app reads `--es engine <name>`; until an
   engine switch exists, only the current engine can be measured).
2. Run once per engine, outputs to the scratchpad, never to git:
   `tools/eval/run_eval.sh <serial> mlkit <scratch>/mlkit.tsv` and `... gemma <scratch>/gemma.tsv`.
3. Merge: `python3 -I tools/eval/merge.py <scratch>/mlkit.tsv <scratch>/gemma.tsv > <scratch>/ab.tsv`.
4. Spawn the `translation-reviewer` agent with the merged path. It returns scores per row, totals per engine and
   situation, and a verdict.
5. Post on the issue: totals, every row scored 0 or 1, median and worst latency per engine (`ms` columns), and the
   reviewer's caveat line. Tick the checklist item with that comment as evidence.

## Decision rule

Ship the new engine as default only if it scores higher in total, has no 0 in pharmacy or emergency, and its
median latency keeps end-to-end under the 4 s target. Otherwise keep it behind the setting and say why.

Arabic grading is by a model. Before claiming "natural Gulf Arabic" anywhere, a native speaker must check the
Arabic rows (open question in `status.md`).
