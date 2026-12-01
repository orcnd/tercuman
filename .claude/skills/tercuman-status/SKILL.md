---
name: tercuman-status
description: Use in the dubai-translator / Tercüman repo when the owner asks where things stand or what to do next - "durum ne", "durum nedir", "neredeyiz", "sırada ne var", "ne kaldı", "Dubai'ye hazır mıyız", "what's next", "status". Produces the working list from GitHub issues, PRs, CI, worktrees, the phone and status.md. In this repo it replaces the global durum skill (which is for AIM/Jira work).
---

# Tercüman status

Run `tools/status.sh` from the repo root as one call. Do not query GitHub, git or adb separately unless the owner
asks about one item.

It prints: open issues by milestone (`v0.2-dubai`, `v1.0-product`), open PRs with check results, the latest CI run
on `main`, every worktree with dirty/ahead counts, connected phones, and the "Next actions" from `status.md`.

## Report (Turkish, at most about seven lines of action)

Order:
1. **Blocking**: red CI on `main`, a PR with failing checks, a worktree with uncommitted or unpushed work.
2. **In progress**: issues that have a worktree or an open PR; say which checklist items are open
   (`gh issue view <n>` only for these).
3. **Next up**: the lowest-numbered open `v0.2-dubai` issue labelled `priority:high`, else the next one in
   `status.md` order. Before the trip, `v1.0-product` issues are counts only.
4. **Days left**: from the `v0.2-dubai` milestone due date (`gh api repos/orcnd/tercuman/milestones`), say how many days remain and whether the open `v0.2-dubai`
   issues fit.
5. Phone: connected or not; if a next step needs it, ask for IP:port.

End with one suggested command, for example `/issue-start 3`.
