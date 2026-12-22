"""The configuration key is a reference. Literal refresh values must still fail."""
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "scripts"))
from scan_secrets import scan


class SourceScanTest(unittest.TestCase):
    def test_only_exact_reference_is_safe_in_probe_source(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            source = root / "scheduled_live_read.py"
            reference = "CURATOR_LIVE_REFRESH_TOKEN"
            for value, flagged in ((reference, False), (reference + "_extra", True), ("X" * 40, True)):
                source.write_text('{"refresh_token": "' + value + '"}', encoding="utf-8")
                self.assertEqual(bool(scan(root)), flagged)
            source.write_text('{"refresh_token": "' + reference + '"}\n' +
                              '{"refresh_token": "' + "Z" * 40 + '"}', encoding="utf-8")
            self.assertEqual(len(scan(root)), 1)
