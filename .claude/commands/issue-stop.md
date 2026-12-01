---
description: Close out work on a Tercüman issue: run the gate, report state, warn about uncommitted work
argument-hint: [issue-number]
---

Reply to the owner in Turkish.

1. Issue number: the argument, else `~/.tercuman/sessions/$CLAUDE_CODE_SESSION_ID`, else the current worktree name
   (`issue-<n>`), else ask.
2. In `../tercuman-wt/issue-<n>`: `git status --porcelain` and `git log --oneline @{u}.. 2>/dev/null`.
   If there are uncommitted files, list them and ask: commit (with approval), leave as is, or cancel.
   Never stash, reset, checkout or delete files.
3. Run `tools/gate.sh <n>` and show its result table.
4. Make sure `references/status.md` in the worktree says what was done and what is next; update it if not.
5. Closing summary: branch, PR link if any (`gh pr list --head <branch>`), gate result, open checklist items, what
   the next session should do first.
6. Do not remove the worktree. It is removed only after the PR is merged: `git worktree remove ../tercuman-wt/issue-<n>`
   (ask first). Remove the session marker.
