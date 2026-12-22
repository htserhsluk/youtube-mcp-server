import csv
import sys
import unittest
from unittest.mock import patch
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts"))
import validate_traceability


class TraceabilityTest(unittest.TestCase):
    def setUp(self):
        with (ROOT / "docs/traceability.csv").open(encoding="utf-8", newline="") as matrix:
            self.rows = list(csv.DictReader(matrix))

    def test_frozen_baseline_has_139_valid_rows(self):
        report = validate_traceability.validate(ROOT, self.rows)
        self.assertEqual(report["errors"], [])
        self.assertEqual(report["requirements"], 139)
        self.assertEqual(report["rows"], 139)

    def test_missing_duplicate_and_unknown_ids_fail(self):
        index = next(i for i, row in enumerate(self.rows) if row["requirement"] == "FR-5.27")
        self.rows[index] = self.rows[0].copy()
        self.rows.append(self.rows[0] | {"requirement": "FR-5.999"})
        errors = "\n".join(validate_traceability.validate(ROOT, self.rows)["errors"])
        for message in ("Missing requirements: FR-5.27", "Duplicate requirement:", "Unknown requirements: FR-5.999"):
            self.assertIn(message, errors)

    def test_document_anchors_and_test_declarations_are_checked(self):
        row = next(row for row in self.rows if row["requirement"] == "FR-1.1")
        original = row.copy()
        row["test"] = original["test"].split("#")[0] + "#nonexistentMethod"
        row["artifact"] = "docs/SRS.md#missing-anchor"
        errors = "\n".join(validate_traceability.validate(ROOT, self.rows)["errors"])
        self.assertIn("nonexistentMethod", errors)
        self.assertIn("missing-anchor", errors)
        row["artifact"] = original["artifact"]
        row["test"] = "src/test/java/org/example/videocurator/McpProtocolIT.java#close"
        self.assertTrue(validate_traceability.validate(ROOT, self.rows)["errors"])

    def test_missing_fields_and_unknown_gate_fail(self):
        self.rows[0]["test"] = ""
        self.rows[0]["external_gates"] = "UNKNOWN_GATE"
        errors = "\n".join(validate_traceability.validate(ROOT, self.rows)["errors"])
        self.assertIn("missing test", errors)
        self.assertIn("UNKNOWN_GATE", errors)

    def test_final_requires_issue_pr_and_external_gate_evidence(self):
        # Force a missing gate without depending on the actual release status.
        parse = validate_traceability.json.loads
        with patch.object(validate_traceability.json, "loads") as loads:
            def incomplete(text):
                data = parse(text)
                for gate in data.get("gates", []):
                    if gate["id"] == "LIVE_FR1_FR5":
                        gate.update(status="PENDING", evidence=[])
                return data
            loads.side_effect = incomplete
            report = validate_traceability.validate(ROOT, self.rows, final=True)
        self.assertEqual(report["status"], "FAIL")
        errors = "\n".join(report["errors"])
        self.assertIn("FR-5:", errors)
        self.assertIn("LIVE_FR1_FR5", errors)

    def test_readable_matrix_matches_csv(self):
        self.assertEqual(
            (ROOT / "docs/traceability.md").read_text(encoding="utf-8"),
            validate_traceability.render_markdown(self.rows),
        )
