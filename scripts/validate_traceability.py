"""Validate the portable requirement index and the traceability evidence links."""

import argparse
import ast
from collections import Counter
import csv
import hashlib
import json
from pathlib import Path, PurePosixPath
import re

ROOT = Path(__file__).resolve().parents[1]
FIELDS = (
    "requirement", "issue", "pr", "artifact", "test", "skill", "brain_note",
    "status", "evidence_scope", "external_gates",
)
ISSUE = r"https://github\.com/[^/\s]+/[^/\s]+/issues/[1-9][0-9]*"
PR = r"https://github\.com/[^/\s]+/[^/\s]+/pull/[1-9][0-9]*"
LOCAL_ISSUE = r"L-(?:[0-3][0-9]|4[0-7])"
FROZEN_ID_COUNT = 139


def project_file(root, relative):
    path = PurePosixPath(relative)
    if (path.is_absolute() or path.as_posix() != relative or ".." in path.parts
            or "\\" in relative or ":" in relative):
        return None
    target = root / path
    return target if target.resolve().is_relative_to(root.resolve()) and target.is_file() else None


def has_test_method(target, method):
    contents = target.read_text(encoding="utf-8")
    if target.suffix == ".java":
        return re.search(
            r"(?m)^\s*@(Test|ParameterizedTest)\b[^\n]*\n"
            r"(?:\s*@[^\n]+\n)*\s*(?:(?:public|protected|private)\s+)?void\s+"
            + re.escape(method) + r"\s*\(",
            contents,
        ) is not None
    if target.suffix == ".py":
        return method.startswith("test_") and any(
            isinstance(node, ast.FunctionDef) and node.name == method
            for node in ast.walk(ast.parse(contents))
        )
    return False


def has_markdown_heading(target, anchor):
    for heading in re.findall(r"(?m)^#{1,6}\s+(.+)$", target.read_text(encoding="utf-8")):
        slug = re.sub(r"[^\w\- ]", "", heading.strip().lower()).replace(" ", "-")
        if slug == anchor:
            return True
    return False


def check_reference(root, key, reference):
    relative, _, fragment = reference.partition("#")
    target = project_file(root, relative)
    if target is None:
        return False
    if key == "test" and relative.startswith("src/test/java/"):
        return bool(fragment) and has_test_method(target, fragment)
    if key == "test" and relative.startswith("tests/ci/"):
        return bool(fragment) and has_test_method(target, fragment)
    if fragment:
        return target.suffix == ".md" and has_markdown_heading(target, fragment)
    return True


def validate(root, rows, final=False, source_dir=None):
    baseline = json.loads((root / "docs/requirements-baseline.json").read_text(encoding="utf-8"))
    manifest = json.loads((root / "docs/acceptance-evidence.json").read_text(encoding="utf-8"))
    gates = {gate["id"]: gate for gate in manifest["gates"] if gate["kind"] == "external"}
    required = baseline["requirements"]
    seen = Counter(row.get("requirement", "") for row in rows)
    errors = []

    if baseline["schemaVersion"] != 1 or len(required) != FROZEN_ID_COUNT:
        errors.append(f"Expected indexed baseline schema 1 with {FROZEN_ID_COUNT} IDs")
    for requirement, locations in required.items():
        if not locations or any(
            source not in baseline["sources"] or not pages
            or any(type(page) is not int or page < 1 for page in pages)
            for source, pages in locations.items()
        ):
            errors.append(f"{requirement}: invalid source locator")
    if source_dir is not None:
        for name, expected in baseline["sources"].items():
            path = project_file(source_dir, name)
            if path is None or hashlib.sha256(path.read_bytes()).hexdigest() != expected:
                errors.append(f"Missing or changed frozen source: {name}")
    for ids, label in ((required.keys() - seen.keys(), "Missing"),
                       (seen.keys() - required.keys(), "Unknown")):
        if ids:
            errors.append(f"{label} requirements: {', '.join(sorted(ids))}")
    errors.extend(f"Duplicate requirement: {req}" for req, count in seen.items() if count > 1)

    for row in rows:
        req = row.get("requirement", "")
        required_fields = set(FIELDS) - {"external_gates"}
        missing = sorted(field for field in required_fields if not (row.get(field) or "").strip())
        if missing:
            errors.extend(f"{req}: missing {field}" for field in missing)
        if row.keys() != set(FIELDS) or missing:
            if row.keys() != set(FIELDS):
                errors.append(f"{req}: unexpected CSV row shape")
            # Preserve a diagnosis of invalid external gates even on incomplete rows.
        for gate_id in filter(None, (row.get("external_gates") or "").split(";")):
            gate = gates.get(gate_id)
            if gate is None:
                errors.append(f"{req}: unknown external gate {gate_id}")
            elif final and (gate["status"] != "PASS" or not gate.get("evidence")):
                errors.append(f"{req}: unresolved external gate {gate_id}")
        if row.keys() != set(FIELDS) or missing:
            continue
        if not re.fullmatch(f"(?:{ISSUE}|{LOCAL_ISSUE}|DEFERRED)", row["issue"]):
            errors.append(f"{req}: invalid issue reference")
        if row["pr"] != "DEFERRED" and not re.fullmatch(PR, row["pr"]):
            errors.append(f"{req}: invalid PR reference")
        if row["status"] not in {"mapped", "historical", "pending"}:
            errors.append(f"{req}: invalid status")
        if final and (
            row["status"] != "mapped" or not re.fullmatch(ISSUE, row["issue"])
            or not re.fullmatch(PR, row["pr"])
            or row["issue"].rsplit("/issues/", 1)[0] != row["pr"].rsplit("/pull/", 1)[0]
        ):
            errors.append(f"{req}: unresolved current issue/PR trace")
        for key in ("artifact", "test"):
            for reference in row[key].split(";"):
                if not check_reference(root, key, reference):
                    errors.append(f"{req}: invalid {key} reference {reference}")
        for field, reference in (
            ("skill", f".agents/skills/{row['skill']}/SKILL.md"),
            ("brain_note", f"brain/resources/{row['brain_note']}.md"),
        ):
            if project_file(root, reference) is None:
                errors.append(f"{req}: missing {field} {row[field]}")
    return {
        "status": "FAIL" if errors else "PASS",
        "requirements": len(required),
        "rows": len(rows),
        "errors": errors,
        "sourceHashesChecked": source_dir is not None,
        "note": "Checks trace links and named tests. Actual test outcomes and human/live signoffs require their linked evidence.",
    }


def render_markdown(rows):
    """One readable view, with the CSV as the sole source of truth."""
    lines = [
        "# Requirements and verification",
        "",
        "Generated from [the CSV](traceability.csv) with `python scripts/validate_traceability.py --render`.",
        "Each issue tracks the work or its verification. The PR links implementation or later evidence.",
        "A mapped row does not certify acceptance. Check the [gate manifest](acceptance-evidence.json).",
        "",
        "| Requirement | Issue | PR | Artifacts and tests | Skill and note | Scope and required gates |",
        "|---|---|---|---|---|---|",
    ]
    from urllib.parse import quote
    def references(field):
        result = []
        for ref in field.split(";"):
            path, _, method = ref.partition("#")
            title = method or Path(path).name
            result.append(f"[{title}](../{quote(path)})")
        return "<br>".join(result)
    def link(url):
        return f"[#{url.rsplit('/', 1)[-1]}]({url})" if url.startswith("https://") else url
    for row in rows:
        skill, note = row["skill"], row["brain_note"]
        sources = references(row["artifact"]) + "<br>" + references(row["test"])
        knowledge = f"[{skill}](../.agents/skills/{skill}/SKILL.md)<br>[{note}](../brain/resources/{quote(note)}.md)"
        scope = row["evidence_scope"].replace("|", "&#124;")
        gates = row["external_gates"].replace(";", ", ")
        lines.append(f"| {row['requirement']} | {link(row['issue'])} | {link(row['pr'])} | "
                     f"{sources} | {knowledge} | {row['status']} - {scope}" + (f"<br>{gates}" if gates else "") + " |")
    return "\n".join(lines) + "\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--final", action="store_true")
    parser.add_argument("--source-dir", type=Path, help="Optional directory containing all three private baseline PDFs.")
    parser.add_argument("--render", action="store_true", help="Refresh the Markdown view from validated CSV")
    args = parser.parse_args()
    with (ROOT / "docs/traceability.csv").open(encoding="utf-8", newline="") as stream:
        reader = csv.DictReader(stream)
        if tuple(reader.fieldnames or ()) != FIELDS:
            parser.error("Unexpected traceability CSV header")
        rows = list(reader)
        report = validate(ROOT, rows, final=args.final, source_dir=args.source_dir)
    if args.render and report["status"] == "PASS":
        (ROOT / "docs/traceability.md").write_text(render_markdown(rows), encoding="utf-8", newline="\n")
    print(json.dumps(report, indent=2))
    return int(report["status"] != "PASS")


if __name__ == "__main__":
    raise SystemExit(main())
