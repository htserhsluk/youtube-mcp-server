"""Check acceptance evidence against the current candidate and its recorded scope."""

import argparse
import csv
import hashlib
import json
from pathlib import Path, PurePosixPath

from maven_test_totals import complete
from package_release import candidate_manifest, fingerprint
from validate_traceability import project_file, validate

ROOT = Path(__file__).resolve().parents[1]
QUALITY_REPORT = "target/evidence/local-check.json"
PACKAGE_REPORT = "target/evidence/package-check.json"
DEPENDENCY_REPORT = "target/evidence/dependency-audit.json"
DEPENDENCY_INPUTS = ("pom.xml", "src/main/resources/application.yml")


def read_report(path):
    return json.loads(path.read_text(encoding="utf-8"))


def local_evidence_error(root, gate_id, report, candidate, quality):
    if gate_id in {"LOCAL_QUALITY", "LOCAL_TESTS"}:
        if (report.get("candidateSha256") != fingerprint(candidate)
                or report.get("overall") != "PASS" or report.get("mode") != "fixture"):
            return "fixture report does not match the current candidate"
        if gate_id == "LOCAL_TESTS" and not (
            report.get("tests") == report.get("testReportCompleteness") == "PASS"
            and complete(report.get("testTotals", {}))
        ):
            return "complete passing unit and integration reports required"
    elif gate_id == "PACKAGE":
        archive_name = report.get("archive")
        archive = project_file(root, archive_name) if isinstance(archive_name, str) else None
        if (report.get("status") != "PASS" or report.get("candidateSha256") != fingerprint(candidate)
                or quality.get("overall") != "PASS" or quality.get("candidateSha256") != fingerprint(candidate)
                or archive is None or PurePosixPath(archive_name).parent != PurePosixPath("release")
                or archive.suffix.lower() != ".zip"
                or hashlib.sha256(archive.read_bytes()).hexdigest() != report.get("archiveSha256")):
            return "verified archive or exact-candidate package report is missing or stale"
    elif gate_id == "DEPENDENCIES" and (
        report.get("status") != "PASS" or report.get("service") != "OSV" or report.get("findings") != []
        or not isinstance(report.get("components"), int) or report["components"] < 1
        or report.get("inputSha256") != {name: candidate[name] for name in DEPENDENCY_INPUTS}
    ):
        return "passing dependency audit for the current build and transport inputs required"
    return None


def inspect(root, final):
    manifest = read_report(root / "docs/acceptance-evidence.json")
    missing = []
    try:
        candidate = candidate_manifest(root)
    except (OSError, ValueError) as error:
        candidate = None
        missing.append(f"Current release candidate unavailable: {error}")
    for item in manifest["gates"]:
        gate_id = item["id"]
        if item["kind"] == "external" and not final:
            continue
        if item["status"] != "PASS" or not item.get("evidence"):
            missing.append(gate_id)
            continue
        for relative in item["evidence"]:
            if relative.startswith("https://") and item["kind"] == "external":
                continue
            if project_file(root, relative) is None:
                missing.append(f"{gate_id}: missing {relative}")
        if candidate is None or item["kind"] != "local":
            continue
        expected = {
            "LOCAL_TESTS": QUALITY_REPORT,
            "LOCAL_QUALITY": QUALITY_REPORT,
            "PACKAGE": PACKAGE_REPORT,
            "DEPENDENCIES": DEPENDENCY_REPORT,
        }.get(gate_id)
        if expected not in item["evidence"]:
            missing.append(f"{gate_id}: current report required")
            continue
        try:
            error = local_evidence_error(
                root, gate_id, read_report(root / expected), candidate,
                read_report(root / QUALITY_REPORT) if gate_id == "PACKAGE" else {},
            )
        except (OSError, ValueError, KeyError, TypeError) as error:
            missing.append(f"{gate_id}: invalid or unavailable report ({error})")
        else:
            if error:
                missing.append(f"{gate_id}: {error}")
    if final:
        with (root / "docs/traceability.csv").open(encoding="utf-8", newline="") as matrix:
            report = validate(root, list(csv.DictReader(matrix)), final=True)
        if report["errors"]:
            missing.append(f"TRACEABILITY: {len(report['errors'])} unresolved checks (run validate_traceability.py --final)")
    return missing


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--final", action="store_true")
    final = parser.parse_args().final
    missing = inspect(ROOT, final)
    print(json.dumps({
        "mode": "final" if final else "local",
        "status": "FAIL" if missing else "PASS",
        "missing": missing,
        "review": "Human reviewers must verify external artifact contents, the evaluated commit and actual execution.",
    }, indent=2))
    return int(bool(missing))


if __name__ == "__main__":
    raise SystemExit(main())
