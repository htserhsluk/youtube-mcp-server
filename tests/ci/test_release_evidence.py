"""Offline regressions for the two-runner fixture release check."""
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "scripts"))
import check_release
import quality_pipeline
import release_gate


class ReleaseEvidenceTest(unittest.TestCase):
    def test_platform_specific_maven_launch(self):
        linux = quality_pipeline.maven("clean", "verify", platform="linux")
        self.assertEqual(linux, ["bash", "mvnw", "--batch-mode", "clean", "verify"])
        windows = quality_pipeline.maven("verify", platform="win32")
        self.assertEqual(windows[0], "powershell.exe")
        self.assertIn("build.ps1", windows[-1])

    def test_archive_digest_is_checked_before_extraction(self):
        import hashlib
        with tempfile.TemporaryDirectory() as temp:
            archive = Path(temp) / "candidate.zip"
            archive.write_bytes(b"approved artifact")
            expected = hashlib.sha256(archive.read_bytes()).hexdigest()
            self.assertEqual(check_release.archive_digest(archive, expected.upper()), expected)
            archive.write_bytes(b"different artifact")
            with self.assertRaisesRegex(ValueError, "digest"):
                check_release.archive_digest(archive, expected)
            with self.assertRaises(ValueError):
                check_release.archive_digest(archive, "")

    def test_missing_phase_invalidates_green_summary(self):
        from package_release import fingerprint
        report = dict(overall="PASS", mode="fixture", candidateSha256=fingerprint({}))
        self.assertTrue(release_gate.local_evidence_error(None, "LOCAL_QUALITY", report, {}, {}))
        report.update({key: "PASS" for key, _ in quality_pipeline.steps})
        self.assertIsNone(release_gate.local_evidence_error(None, "LOCAL_QUALITY", report, {}, {}))
        report["secretScan"] = "NOT_RUN"
        self.assertTrue(release_gate.local_evidence_error(None, "LOCAL_QUALITY", report, {}, {}))

    def test_schema_requires_all_gates_once(self):
        import json
        manifest = json.loads((release_gate.ROOT / "docs/acceptance-evidence.json").read_text())
        self.assertEqual(release_gate.manifest_errors(manifest), [])
        gates = manifest["gates"]
        self.assertTrue(release_gate.manifest_errors(dict(manifest, gates=gates[:-1])))
        self.assertTrue(release_gate.manifest_errors(dict(manifest, gates=gates + [gates[0]])))
        gates[0]["kind"] = "external"
        self.assertTrue(release_gate.manifest_errors(manifest))
