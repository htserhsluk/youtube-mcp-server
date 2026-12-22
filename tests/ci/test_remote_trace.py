"""Fixture-only checks for the separate online history audit."""
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "scripts"))
from verify_remote_trace import audit, URL


class RemoteTraceTest(unittest.TestCase):
    def setUp(self):
        self.row = dict(requirement="SB-6", issue=URL + "/issues/26", pr=URL + "/pull/20",
                        artifact="brain/log.md", test="tests/demo.py#test_case", status="mapped")
        self.issue = dict(html_url=self.row["issue"])
        self.pr = dict(html_url=self.row["pr"], base=dict(ref="main"), merged_at="date",
                       merge_commit_sha="a" * 40)
        self.files = {"a" * 40: {"brain/log.md"}}

    def check(self):
        return audit([self.row], [self.issue], [self.pr], self.files)

    def test_artifact_or_named_test(self):
        self.assertEqual(self.check(), [])
        self.files["a" * 40] = {"tests/demo.py"}
        self.assertEqual(self.check(), [])

    def test_pull_is_not_issue(self):
        self.issue["pull_request"] = {}
        self.assertIn("issue", self.check()[0])

    def test_reject_foreign_links(self):
        self.issue["html_url"] = self.row["issue"] = "https://github.com/x/y/issues/26"
        self.assertTrue(self.check())

    def test_unmerged_or_wrong_target(self):
        self.pr["base"]["ref"] = "other"
        self.assertTrue(self.check())
        self.pr["base"]["ref"] = "main"
        self.pr["merged_at"] = None
        self.assertTrue(self.check())

    def test_missing_merge_or_unrelated_diff(self):
        self.files["a" * 40] = {"README.md"}
        self.assertTrue(self.check())
        self.files.clear()
        self.assertTrue(self.check())
