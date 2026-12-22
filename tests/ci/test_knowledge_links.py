"""Keep the reverse route from a research note to the implementation verifiable."""
import csv
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class KnowledgeLinksTest(unittest.TestCase):
    def test_each_requirement_has_its_own_issue_and_pr_in_the_note(self):
        with (ROOT / "docs/traceability.csv").open(encoding="utf8", newline="") as f:
            for row in csv.DictReader(f):
                note = ROOT / "brain/resources" / (row["brain_note"] + ".md")
                lines = note.read_text(encoding="utf8").splitlines()
                with self.subTest(requirement=row["requirement"]):
                    self.assertTrue(any(
                        line.startswith("- ") and
                        row["requirement"] in line[2:].partition(" -> ")[0].split(", ") and
                        f"({row['issue']})" in line and f"({row['pr']})" in line
                        for line in lines
                    ))
