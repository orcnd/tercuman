# Checklist

One table per round or release. Close a row only with evidence: an `ev-` id from `tools/factory.py exec -- <command>`
(output kept in `runs/evidence/` of the main checkout), or a screenshot path and what was visible. `tools/factory.py
check` refuses a row closed without evidence, an `ev-` id that does not exist, and a row whose item or check changed
in the same change that closes it.

## Round 18: factory method, memory warning

| # | Item | Check | Status | Evidence |
|---|---|---|---|---|
| 1 | Evidence and checklist tool works | `python3 -m unittest tools/test_factory.py` | done | ev-20261202-083638 |
| 2 | Unit tests and debug build pass | `./gradlew testDebugUnitTest assembleDebug` | done | ev-20261202-083639 (97 tests, 0 failures) |
| 3 | Low memory shows a warning on the ready line and in the self-test report | `HealthTest`, `SelfTestTest`; phone: status line | open | |
| 4 | A clip heard much slower than its length shows the slow-phone note | `HealthTest`; phone: logcat `slow recognition` absent on a calm phone | open | |
| 5 | Debug wav hook with a missing file logs instead of crashing | phone: `--es wav /missing.wav`, no FATAL in logcat | done | ev-20261202-083654 ("debug wav unreadable", app still running) |
| 6 | Calm phone: self-test 3 of 3, five clips under 3 s to translation | phone: `tools/factory.py exec` around the adb run | open | |
