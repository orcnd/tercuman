# Software factory

How Tercüman work is planned, built, checked and shipped. Adapted from github.com/orcnd/claude-infra-guide: that
guide is for a team web product (Jira, `ws` workspaces, page checks, UAT tester). Here there is one owner, one
Android app and one phone, so each part is mapped as below.

| Guide | Tercüman |
|---|---|
| Jira ticket | GitHub issue on `orcnd/tercuman`, milestones `v0.2-dubai`, `v1.0-product` |
| `ws create` / `ws up` task workspace | `/issue-start <n>`: git worktree `../tercuman-wt/issue-<n>` on branch `issue-<n>-<slug>` |
| `ws checklist` with evidence | `## Checklist` task list in the issue body; evidence as issue comments |
| `page-logic-verifier` agent | `device-verifier` agent: install on the S20 FE, drive debug hooks, read logcat |
| (none) | `translation-reviewer` agent + `translation-eval` skill: graded 30-sentence set |
| `ws uat` gate | `tools/gate.sh <n>`: checklist, clean, pushed, status.md, prose, tests + build, phone report |
| UAT tester returns ticket | The owner tests on the phone; a problem reopens the issue with a new checklist round |
| `status` skill / `ws board` | `tercuman-status` skill / `tools/status.sh` |
| `stop-task` | `/issue-stop` |
| Slop hook | `.claude/slop/` (same checker, Kotlin comments added) on edits and commit messages |
| Path rules | `.claude/rules/android.md` (app/**), `.claude/rules/models.md` (tools/**, model classes) |
| Bitbucket deploy | `release` skill: tag, GitHub release with APK; F-Droid (fdroiddata merge request) for v1.0 |
| (no CI in the guide) | `.github/workflows/ci.yml`: unit tests + debug APK on every PR and on main |

## Lifecycle

```
Backlog issue ─▶ /issue-start (worktree, checklist, owner confirms)
   ─▶ plan (superpowers, docs/plans/, gitignored) ─▶ TDD for pure logic, code
   ─▶ device-verifier on the phone (+ translation-eval if translation changed)
   ─▶ tools/gate.sh PASS ─▶ owner approves commit, push, PR ─▶ CI green ─▶ owner merges
   ─▶ owner uses it (Dubai) ─▶ problem? reopen issue, new checklist round
   ─▶ release skill at milestone end
```

## Roles

- **Owner:** decides scope and priority, approves commit/push/PR/merge/release, tests on the phone, supplies the
  adb IP:port.
- **Main Claude session:** runs one issue at a time in its worktree, writes code and tests, keeps `status.md`.
- **device-verifier (sonnet):** read-only phone check with a fixed report format; the gate looks for its report.
- **translation-reviewer (opus):** read-only grading of two engines.
- **Built-in reviews:** `/code-review` before opening a PR on non-trivial changes; `/security-review` before v1.0.

## Labels

`type:feature`, `type:bug`, `type:chore`, `type:research`; `area:asr`, `area:translation`, `area:tts`, `area:ui`,
`area:setup`, `area:release`; `priority:high` (needed before the trip). Milestone carries the version.

## Rules carried over from the guide

- STOP points: after loading an issue (ask for context), after the checklist (confirm before code), before commit,
  before push, before release.
- A checklist item closes only with evidence. Skipped requirements were the guide's top return reason.
- Coverage is reported: "3 of 5 checks ran" must never read like "5 checks, 0 problems".
- Never stash, reset or discard work to make a gate pass.
