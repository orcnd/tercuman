#!/usr/bin/env python3
"""Evidence and checklist checks for Tercüman, ported from github.com/orcnd/software-factory (bin/factory).

  tools/factory.py exec -- <command>   run a check, print its output, keep it as evidence, print its ev- id
  tools/factory.py check               checklist rows closed without evidence, unknown ev- ids, changed definitions
  tools/factory.py hook stop           Stop hook: block the reply once while a changed tree fails the check

Evidence lives in <main checkout>/runs/evidence/ (gitignored), shared by every worktree. Standard library only.
"""
import datetime
import json
import re
import subprocess
import sys
from pathlib import Path

DONE = {"done", "ok", "pass", "passed", "released"}
EV_ID = re.compile(r"\bev-\d{8}-\d{6}(?:-\d+)?\b")


def git(root, *args):
    return subprocess.run(["git", "-C", str(root), *args], capture_output=True, text=True)


def repo_root():
    return Path(git(Path.cwd(), "rev-parse", "--show-toplevel").stdout.strip() or Path.cwd())


def runs_dir(root):
    """runs/ next to the main checkout, so evidence from any worktree lands in one place."""
    common = git(root, "rev-parse", "--path-format=absolute", "--git-common-dir").stdout.strip()
    return (Path(common).parent if common else root) / "runs"


def checklist_rows(text):
    """{(release heading, row number): (item, command, status, evidence)} for every checklist table row."""
    rows, heading = {}, ""
    for line in text.splitlines():
        if line.startswith("#"):
            heading = line.strip("# ").strip()
            continue
        cells = [c.strip() for c in line.strip().strip("|").split("|")] if line.startswith("|") else []
        if len(cells) >= 5 and cells[0].isdigit():
            rows[(heading, cells[0])] = (cells[1], cells[2], cells[3].lower(), " ".join(cells[4:]))
    return rows


def checklist_problems(root, runs):
    """Rows closed in the working tree must carry evidence, cite only real ev- ids and keep their definition."""
    path = root / "checklist.md"
    if not path.exists():
        return ["checklist.md is missing"]
    head = git(root, "show", "HEAD:checklist.md")
    old = checklist_rows(head.stdout if head.returncode == 0 else "")
    problems = []
    for key, (item, command, status, evidence) in checklist_rows(path.read_text(encoding="utf-8")).items():
        before = old.get(key)
        if status not in DONE or (before and before[2] in DONE and before[3] == evidence):
            continue
        name = f"checklist {key[0]}, row {key[1]}"
        if evidence.strip(" -") == "":
            problems.append(f"{name} closed without evidence")
        problems += [f"{name} cites {ev}, which is not in runs/evidence/" for ev in EV_ID.findall(evidence)
                     if not (runs / "evidence" / f"{ev}.txt").exists()]
        if before and (before[0], before[1]) != (item, command):
            problems.append(f"{name}: its item or command changed in the same change that closes it; show the owner")
    return problems


def run_exec(root, runs, command):
    """Run a check in the repository, print its output, keep it as evidence and pass the exit code through."""
    now = datetime.datetime.now()
    ev, n = f"ev-{now:%Y%m%d-%H%M%S}", 1
    while (runs / "evidence" / f"{ev}.txt").exists():
        n += 1
        ev = f"ev-{now:%Y%m%d-%H%M%S}-{n}"
    shell = len(command) == 1
    done = subprocess.run(command[0] if shell else command, shell=shell, cwd=root, capture_output=True, text=True)
    output = done.stdout + done.stderr
    sys.stdout.write(output)
    target = runs / "evidence" / f"{ev}.txt"
    target.parent.mkdir(parents=True, exist_ok=True)
    shown = " ".join(command)
    branch = git(root, "rev-parse", "--abbrev-ref", "HEAD").stdout.strip()
    commit = git(root, "rev-parse", "--short", "HEAD").stdout.strip()
    target.write_text(f"command: {shown}\nbranch: {branch} @ {commit}\nat: {now.isoformat(timespec='seconds')}\n"
                      f"exit: {done.returncode}\n\n{output}", encoding="utf-8")
    with (runs / "evidence.jsonl").open("a", encoding="utf-8") as f:
        f.write(json.dumps({"id": ev, "at": now.isoformat(timespec="seconds"), "branch": branch, "commit": commit,
                            "command": shown, "exit": done.returncode}, ensure_ascii=False) + "\n")
    print(f"\nevidence {ev} (exit {done.returncode})")
    return done.returncode


def stop_gate(root, runs, payload):
    if payload.get("stop_hook_active") or not git(root, "status", "--porcelain").stdout.strip():
        return None
    found = checklist_problems(root, runs)
    if not found:
        return None
    return {"decision": "block", "reason": "tools/factory.py check fails. Fix these, or tell the owner plainly that "
                                           "they are open:\n- " + "\n- ".join(found)}


def main(argv):
    root = repo_root()
    runs = runs_dir(root)
    if argv[:1] == ["exec"]:
        command = argv[2:] if argv[1:2] == ["--"] else argv[1:]
        if not command:
            sys.exit("usage: tools/factory.py exec -- <command>")
        return run_exec(root, runs, command)
    if argv[:1] == ["check"]:
        problems = checklist_problems(root, runs)
        print("\n".join(problems) if problems else "ok")
        return 1 if problems else 0
    if argv[:2] == ["hook", "stop"]:
        try:
            payload = json.load(sys.stdin)
        except ValueError:
            payload = {}
        out = stop_gate(root, runs, payload)
        if out:
            print(json.dumps(out))
        return 0
    sys.exit(__doc__)


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
