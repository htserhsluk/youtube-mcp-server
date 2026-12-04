"""Summarize Maven test reports without retaining raw test output."""

import argparse
import json
from pathlib import Path
import sys
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
REPORT_SUITES = {
    "unit": "surefire-reports",
    "integration": "failsafe-reports",
}
COUNT_FIELDS = ("tests", "failures", "errors", "skipped")


def test_totals(target):
    totals = {}
    for suite, folder in REPORT_SUITES.items():
        counts = dict.fromkeys(COUNT_FIELDS, 0)
        for report in sorted((target / folder).glob("TEST-*.xml")):
            root = ElementTree.parse(report).getroot()
            for field in COUNT_FIELDS:
                counts[field] += int(root.attrib[field])
        totals[suite] = counts
    totals["all"] = {
        field: sum(totals[suite][field] for suite in REPORT_SUITES)
        for field in COUNT_FIELDS
    }
    return totals


def complete(totals):
    return all(
        totals[suite]["tests"] > 0
        and not any(totals[suite][field] for field in ("failures", "errors", "skipped"))
        for suite in REPORT_SUITES
    )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--require-complete", action="store_true")
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    totals = test_totals(ROOT / "target")
    content = json.dumps(totals, indent=2) + "\n"
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(content, encoding="utf-8")
    print(content, end="")
    return int(args.require_complete and not complete(totals))


if __name__ == "__main__":
    sys.exit(main())
