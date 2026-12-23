"""Synthetic run metadata and logs only. No network or YouTube credentials."""
import json
from pathlib import Path
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "scripts"))
import verify_scheduled_read as check


class ScheduledEvidenceTest(unittest.TestCase):
    def setUp(self):
        self.run = dict(id=123, event="schedule", path=check.WORKFLOW, head_branch="main",
                        head_sha="a"*40, run_attempt=1, status="completed", conclusion="success",
                        html_url=check.PREFIX + "123")
        self.job = dict(name="read-only", conclusion="success",
                        steps=[dict(name=check.STEP, conclusion="success")])
        self.line = "read-only\t" + check.STEP + "\t2026-12-23T05:32:00.000Z "
        self.usage = dict(status="PASS", generalLimit=1, generalAttempts=1, searchLimit=0)

    def test_accepts_only_reviewed_first_attempt(self):
        check.validate_run(self.run, 123)
        for key, value in dict(event="workflow_dispatch", path="other.yml", head_branch="test",
                               run_attempt=2, status="queued", conclusion="skipped",
                               head_sha="abc", html_url=check.PREFIX + "12", id=124).items():
            with self.subTest(key=key), self.assertRaises(ValueError):
                check.validate_run(dict(self.run, **{key: value}), 123)

    def test_skipped_probe_fails_even_if_workflow_succeeded(self):
        check.validate_jobs([self.job])
        for jobs in ([], [self.job, self.job], [dict(self.job, conclusion="skipped")],
                     [dict(self.job, steps=[])],
                     [dict(self.job, steps=[dict(name=check.STEP, conclusion="skipped")])]):
            with self.assertRaises(ValueError):
                check.validate_jobs(jobs)

    def test_requires_one_exact_read_and_no_other_attempts(self):
        line = self.line + json.dumps(self.usage)
        check.validate_output("unrelated step\n" + line)
        for log in ("", line + "\n" + line, line.replace("read-only", "other"),
                    line + "\n" + self.line + '{"status":"FAIL"}',
                    self.line + "{not-json",
                    *(self.line + json.dumps(dict(self.usage, **change)) for change in
                      [dict(generalLimit=2), dict(generalAttempts=0), dict(generalAttempts=True),
                       dict(generalAttempts=2), dict(searchLimit=1), dict(unexpected="private")])):
            with self.assertRaises(ValueError) as failure:
                check.validate_output(log)
            self.assertNotIn("private", str(failure.exception))

    def test_changed_probe_cannot_supply_evidence(self):
        with patch.object(check, "read", return_value="f"*40):
            with self.assertRaises(ValueError):
                check.validate_revision(self.run["head_sha"])

    def test_manual_run_stops_before_logs(self):
        with patch.object(check, "read", return_value=json.dumps(
                dict(self.run, event="workflow_dispatch"))) as read:
            with self.assertRaises(ValueError):
                check.verify(123)
            self.assertEqual(read.call_count, 1)

    def test_successful_evidence_contains_no_raw_log_text(self):
        job_response = dict(total_count=1, jobs=[self.job])
        def fake_read(*args):
            if args[0] == "git":
                return check.BLOBS[args[-1].split(":", 1)[1]]
            if args[1] == "api":
                return json.dumps(job_response if args[-1].endswith("/jobs") else self.run)
            self.assertIn("--log", args)
            return "private diagnostic\n" + self.line + json.dumps(self.usage)
        with patch.object(check, "read", side_effect=fake_read):
            report = check.verify(123)
        self.assertEqual(report["url"], self.run["html_url"])
        self.assertEqual(report["generalAttempts"], 1)
        self.assertEqual(report["searchLimit"], 0)
        self.assertFalse(report["writeCapability"])
        self.assertNotIn("private", json.dumps(report))
