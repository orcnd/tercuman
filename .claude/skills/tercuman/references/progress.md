# Progress

Append only, newest last. One block per session, written before it ends, so the next session (or one started after a
summary) knows what happened without the conversation. Each block: a `## <date> <one line>` heading, then what
changed, what was verified with its evidence, what is open, and the next step. Never rewrite an older block.

## 2026-12-02 Rounds 1 to 17 overnight, first phone check

- Changed: 17 stacked rounds on local branches `round-1-*` to `round-17-review-rate-age` (see status.md bullets and
  `docs/rounds/index.html`). Nothing pushed, `main` untouched.
- Verified: every round branch builds and passes its unit tests from a clean checkout (28 to 91 tests).
- Phone (S20 FE, round 17): in the device-verifier run recognition of a 3 s clip took 14 to 17 s and the first
  audio 9 to 14 s (25 to 34 s end to end), and the self-test failed its Arabic case on the 30 s limit. A run with
  the screen on: models load in 4 s, clips reach translation in 1.9 to 2.6 s, first audio after 0.8 to 1.9 s,
  self-test 3 of 3. The slow runs were first blamed on low memory; round 18 found the real cause (below).
- Open: Arabic clips made with macOS `say` are garbled by recognition; ML Kit mistranslates "indirim yapar mısınız".
- Next: round 18.

## 2026-12-02 Round 18: software-factory method, memory warning

- Changed: `tools/factory.py` (evidence `exec`, checklist `check`, `hook stop`) ported from
  github.com/orcnd/software-factory with its tests; `checklist.md`; this file; `references/report.md`.
  App: `Health.kt` warns on low memory (ready line, self-test report) and when recognition is much slower than the
  clip; the debug wav hook no longer crashes on a missing file.
- Verified: factory tool tests ev-20261202-083638; 97 unit tests and debug build ev-20261202-083639; phone run
  ev-20261202-083654 (missing debug wav logs a warning, app keeps running).
- Found: the slow phone runs are the screen being off, not memory. With 3 GB free and the app's swap at 7 KB,
  a 3.2 s clip still took 16 s; the app was in cpuset `/background` (little cores) with the phone dozing. A screen-on
  run of the same build had been fast. The new slow note fired correctly in those runs.
- Open: a screen-on phone run of round 18 for checklist rows 3, 4 and 6; an "Application Error" window for
  com.orcun.tercuman was the focused window while the phone was locked, cause not read yet.
- Not done: the Stop hook in `.claude/settings.json` (settings changes wait for the owner).

## 2026-12-29 v0.2.0-beta.1 pre-release

- Owner asked for a GitHub release, commit and push. Version 0.2.0-beta.1 (code 2), CHANGELOG section.
- Verified: 97 unit tests and release APK build ev-20261229-142022. The release build was not run on the phone.
- Released from branch `round-18-factory-method` as a pre-release; `main` is still at v0.1 and rounds are unmerged.
- Next: screen-on phone check of checklist rows 3, 4 and 6; owner decides how the rounds reach `main`.
