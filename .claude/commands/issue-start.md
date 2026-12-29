---
description: Open an isolated worktree for a Tercüman GitHub issue, load it and build its checklist
argument-hint: <issue-number>
---

Reply to the owner in Turkish. Issue: #$1 on `orcnd/tercuman`.

1. Load the `tercuman` skill and read `references/status.md` if this session has not yet.
2. `gh issue view $1 --repo orcnd/tercuman --comments`. If it is closed, say so and stop.
3. Workspace. Slug = 3-4 words of the title, kebab-case, ASCII.
   - If `git worktree list` already shows `../tercuman-wt/issue-$1`, reuse it.
   - Otherwise: `git fetch origin && git worktree add ../tercuman-wt/issue-$1 -b issue-$1-<slug> origin/main`.
   - In the new worktree run `tools/fetch_deps.sh` (the AAR is not in git; it is cached in `~/.cache/tercuman`)
     and copy `local.properties` from the main checkout.
   - Write the session marker: `mkdir -p ~/.tercuman/sessions && echo $1 > ~/.tercuman/sessions/$CLAUDE_CODE_SESSION_ID`.
4. From now on every edit and build happens under `../tercuman-wt/issue-$1`. The main checkout stays on `main`.
5. Print a short summary: issue title, milestone, branch, worktree path, whether the phone is reachable
   (`~/Library/Android/sdk/platform-tools/adb devices`).
6. Ask the owner for anything the issue leaves open (and for the phone's IP:port if the change needs the phone).
   **STOP and wait.**
7. After the answer, write the checklist into the issue body as a GitHub task list under `## Checklist`
   (one `- [ ]` per requirement, each one testable, last items always "Unit tests pass" and "Checked on the S20 FE"
   for code that runs on the phone). Use `gh issue edit $1 --body-file <tmp>`, keeping the existing body above it.
8. Summarise the plan in 3-6 lines. For multi-step work use superpowers:brainstorming / writing-plans first; plans
   go to `docs/plans/issue-$1.md` (gitignored). **STOP and wait for confirmation before writing code.**

Close a checklist item only with evidence: tick it in the body and add an issue comment
`Evidence for "<item>": <command output, log lines, numbers or screenshot path>`.
