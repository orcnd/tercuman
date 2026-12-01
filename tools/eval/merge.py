"""Merge two run_eval.sh outputs into one TSV for the translation-reviewer agent.

Usage: python3 -I tools/eval/merge.py a.tsv b.tsv > ab.tsv
"""
import csv
import sys


def load(path):
    with open(path, encoding="utf-8") as fh:
        rows = list(csv.reader(fh, delimiter="\t"))
    return rows[0][5], {r[0]: r for r in rows[1:]}


name_a, a = load(sys.argv[1])
name_b, b = load(sys.argv[2])
w = csv.writer(sys.stdout, delimiter="\t", lineterminator="\n")
w.writerow(["id", "situation", "direction", "source", "reference", name_a, name_b, f"ms_{name_a}", f"ms_{name_b}"])
for k, r in a.items():
    rb = b.get(k, [""] * 7)
    w.writerow(r[:5] + [r[5], rb[5], r[6], rb[6]])
