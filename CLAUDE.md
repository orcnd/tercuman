# Tercüman (dubai-translator)

Offline Android voice translator (Turkish ⇄ Arabic, Turkish ⇄ English), open source under MIT. Demo v0.1 is done;
it is now run as a product through a small software factory (adapted from github.com/orcnd/claude-infra-guide).

**Before any work, load the project skill `tercuman`** (`.claude/skills/tercuman/SKILL.md`) and read
`references/status.md`. For process questions read `references/factory.md`.

## Product direction (decided 2026-12-01)

1. **v0.2 "Dubai"** first: everything needed for the Dubai trip (milestone due date on GitHub). Sideloaded APK.
2. **v1.0 "Product"** after the trip: open source (MIT) on **F-Droid**, still TR ⇄ AR/EN only. F-Droid needs free
   dependencies built from source: no ML Kit or other Google binaries in the `fdroid` flavour (see
   `references/distribution.md`). Prefer choices in v0.2 that already work for F-Droid (llama.cpp over LiteRT-LM).

## Factory workflow (short)

- Work lives in **GitHub Issues** on `orcnd/tercuman`, milestones `v0.2-dubai` and `v1.0-product`.
- "durum ne" / "neredeyiz" / "sırada ne var" **in this repo** means the project skill `tercuman-status`, not the
  global `durum` skill (that one is for AIM/Jira work).
- Start work with `/issue-start <n>` (git worktree `../tercuman-wt/issue-<n>`, branch `issue-<n>-<slug>`, checklist
  in the issue body). Finish with `/issue-stop`. The words "start task" belong to the AIM skill, not to this repo.
- Multi-step work: superpowers brainstorming → writing-plans → execution. Plans go to `docs/plans/` (gitignored).
- Bugs: diagnose first (superpowers:systematic-debugging), fix after the owner agrees.
- Before a PR: `tools/gate.sh <n>` must pass, and the `device-verifier` agent must have checked the build on the
  phone for any change that touches the pipeline, UI or models. Evidence goes in an issue comment.
- Commit, push, open a PR, merge, tag or publish only with the owner's approval.

## Build and test

- `tools/fetch_deps.sh`, then `JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew testDebugUnitTest assembleDebug`.
- Test on the real phone (Galaxy S20 FE) over wireless adb, not the emulator; see `references/operations.md`.
- Translation quality changes are measured with the `translation-eval` skill, never judged from one sentence.

## Hard rules

- Conversation path stays offline; every stage needs a fallback or time limit.
- Pure logic (routing, text cleanup, prompt building, numbers) goes in plain Kotlin objects with unit tests.
- Code and docs in English; UI text and replies to the owner in Turkish.
- No em or en dashes in docs, commit messages or PR text; the slop hook (`.claude/slop/`) checks prose.
- Update `references/status.md` when you finish a step, so the next session can continue.
