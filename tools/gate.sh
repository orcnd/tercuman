#!/usr/bin/env bash
# Hand-over gate for one GitHub issue (the factory's "UAT gate").
# Usage: tools/gate.sh <issue-number>   (run from the issue's worktree or the main checkout)
# Exit 0 only when every check passes. Prints one line per check.
set -uo pipefail
N=${1:?issue number}
REPO=${TERCUMAN_REPO:-orcnd/tercuman}
cd "$(git rev-parse --show-toplevel)"
export JAVA_HOME=${JAVA_HOME:-/opt/homebrew/opt/openjdk@17}
fail=0
row() { printf '%-6s %-28s %s\n' "$1" "$2" "$3"; [ "$1" = FAIL ] && fail=1; }

body=$(gh issue view "$N" --repo "$REPO" --json body -q .body 2>/dev/null) || { echo "cannot read issue #$N"; exit 2; }
open=$(printf '%s\n' "$body" | grep -cE '^\s*- \[ \]' || true)
done_=$(printf '%s\n' "$body" | grep -cE '^\s*- \[[xX]\]' || true)
if [ $((open + done_)) -eq 0 ]; then row FAIL checklist "no checklist in issue body"
elif [ "$open" -gt 0 ]; then row FAIL checklist "$open open, $done_ done"
else row PASS checklist "$done_ done"; fi

if [ -n "$(git status --porcelain)" ]; then row FAIL "working tree" "uncommitted changes"
else row PASS "working tree" clean; fi

branch=$(git rev-parse --abbrev-ref HEAD)
if [ "$branch" = main ]; then row FAIL branch "on main; work belongs on an issue branch"
elif ! git rev-parse '@{u}' >/dev/null 2>&1; then row FAIL pushed "no upstream for $branch"
elif [ -n "$(git log --oneline '@{u}..')" ]; then row FAIL pushed "unpushed commits"
else row PASS pushed "$branch"; fi

if git diff --name-only origin/main...HEAD 2>/dev/null | grep -q 'references/status.md'; then
  row PASS status.md updated
else row FAIL status.md "not updated on this branch"; fi

changed=$(git diff --name-only origin/main...HEAD 2>/dev/null | grep -E '\.(md|txt)$' || true)
if [ -n "$changed" ] && ! python3 .claude/slop/slop_check.py $changed >/dev/null 2>&1; then
  row FAIL slop "run: python3 .claude/slop/slop_check.py <changed docs>"
else row PASS slop clean; fi

if ./gradlew -q testDebugUnitTest assembleDebug >/tmp/tercuman-gate-$N.log 2>&1; then
  row PASS "tests + debug build" ok
else row FAIL "tests + debug build" "see /tmp/tercuman-gate-$N.log"; fi

if gh issue view "$N" --repo "$REPO" --comments --json comments -q '.comments[].body' | grep -q 'device-verifier'; then
  row PASS "phone check" "device-verifier report on issue"
else row WARN "phone check" "no device-verifier report (required if the change runs on the phone)"; fi

[ $fail -eq 0 ] && echo "GATE: PASS" || echo "GATE: FAIL"
exit $fail
