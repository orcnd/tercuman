"""Tests for tools/factory.py. Run: python3 -m unittest tools/test_factory.py"""
import importlib.util
import io
import shutil
import subprocess
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

spec = importlib.util.spec_from_file_location("factory", Path(__file__).resolve().parent / "factory.py")
factory = importlib.util.module_from_spec(spec)
spec.loader.exec_module(factory)

HEADER = "# v0.2-dubai\n\n| # | Item | Check | Status | Evidence |\n|---|---|---|---|---|\n"


class FactoryTest(unittest.TestCase):
    def setUp(self):
        self.root = Path(tempfile.mkdtemp())
        self.runs = self.root / "runs"
        self.git("init", "-q", "-b", "main")
        self.write("| 1 | Unit tests | `./gradlew test` | open | |\n| 2 | Phone | device-verifier | open | |\n")
        self.git("add", "-A")
        self.git("-c", "user.name=t", "-c", "user.email=t@t", "commit", "-qm", "init")

    def tearDown(self):
        shutil.rmtree(self.root)

    def git(self, *args):
        subprocess.run(["git", "-C", str(self.root), *args], check=True, capture_output=True)

    def write(self, rows):
        (self.root / "checklist.md").write_text(HEADER + rows)

    def problems(self):
        return factory.checklist_problems(self.root, self.runs)

    def evidence(self, command="echo hi"):
        with redirect_stdout(io.StringIO()) as out:
            factory.run_exec(self.root, self.runs, [command])
        return factory.EV_ID.search(out.getvalue()).group(0)

    def test_open_rows_are_fine(self):
        self.assertEqual(self.problems(), [])

    def test_closed_without_evidence_is_refused(self):
        self.write("| 1 | Unit tests | `./gradlew test` | done | |\n| 2 | Phone | device-verifier | open | |\n")
        self.assertEqual(self.problems(), ["checklist v0.2-dubai, row 1 closed without evidence"])

    def test_unknown_evidence_is_refused(self):
        self.write("| 1 | Unit tests | `./gradlew test` | done | ev-20261202-000000 |\n")
        self.assertIn("ev-20261202-000000, which is not in runs/evidence/", self.problems()[0])

    def test_real_evidence_closes_a_row(self):
        ev = self.evidence()
        self.write(f"| 1 | Unit tests | `./gradlew test` | done | {ev} |\n| 2 | Phone | device-verifier | open | |\n")
        self.assertEqual(self.problems(), [])
        self.assertIn("exit: 0", (self.runs / "evidence" / f"{ev}.txt").read_text())

    def test_changing_the_item_while_closing_it_is_refused(self):
        ev = self.evidence()
        self.write(f"| 1 | Some tests | `true` | done | {ev} |\n")
        self.assertIn("changed in the same change", self.problems()[0])

    def test_failing_command_keeps_its_exit_code(self):
        with redirect_stdout(io.StringIO()):
            self.assertEqual(factory.run_exec(self.root, self.runs, ["exit 3"]), 3)

    def test_stop_gate_blocks_once(self):
        self.write("| 1 | Unit tests | `./gradlew test` | done | |\n")
        self.assertEqual(factory.stop_gate(self.root, self.runs, {})["decision"], "block")
        self.assertIsNone(factory.stop_gate(self.root, self.runs, {"stop_hook_active": True}))


if __name__ == "__main__":
    unittest.main()
