#!/usr/bin/env bash
# One-call factory board for the tercuman-status skill: issues, PRs, CI, worktrees, phone.
# Usage: tools/status.sh
set -uo pipefail
REPO=${TERCUMAN_REPO:-orcnd/tercuman}
ADB=${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}
cd "$(git rev-parse --show-toplevel)"

echo "## Open issues by milestone"
gh issue list --repo "$REPO" --state open --limit 100 \
  --json number,title,milestone,labels,assignees \
  -q 'sort_by(.milestone.title // "zz", .number)[] | "\(.milestone.title // "none")\t#\(.number)\t\([.labels[].name] | join(","))\t\(.title)"'

echo; echo "## Open PRs"
gh pr list --repo "$REPO" --state open --json number,title,headRefName,reviewDecision,statusCheckRollup \
  -q '.[] | "#\(.number)\t\(.headRefName)\tchecks=\([.statusCheckRollup[]?.conclusion] | unique | join("/"))\t\(.title)"'

echo; echo "## Latest CI on main"
gh run list --repo "$REPO" --branch main --limit 1 --json conclusion,displayTitle,createdAt \
  -q '.[] | "\(.conclusion // "running")\t\(.createdAt)\t\(.displayTitle)"'

echo; echo "## Worktrees (dirty = uncommitted files, ahead = unpushed commits)"
git worktree list --porcelain | awk '/^worktree /{print $2}' | while read -r wt; do
  b=$(git -C "$wt" rev-parse --abbrev-ref HEAD)
  d=$(git -C "$wt" status --porcelain | wc -l | tr -d ' ')
  a=$(git -C "$wt" log --oneline '@{u}..' 2>/dev/null | wc -l | tr -d ' ')
  echo -e "$wt\t$b\tdirty=$d\tahead=$a"
done

echo; echo "## Phone"
"$ADB" devices 2>/dev/null | sed -n '2,$p' | grep . || echo "no device connected"

echo; echo "## status.md next actions"
sed -n '/^## Next actions/,/^## /p' .claude/skills/tercuman/references/status.md | sed '$d'
