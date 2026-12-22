"""Read-only maintainer audit. Run after git fetch origin main, outside ordinary CI."""
import csv
import json
import subprocess

from validate_traceability import ROOT, validate

REPO = "htserhsluk/youtube-mcp-server"
URL = "https://github.com/" + REPO


def audit(rows, issues, pulls, changes):
    tickets = {i["html_url"] for i in issues if "pull_request" not in i
               and i["html_url"].startswith(URL + "/issues/")}
    merges = {p["html_url"]: p["merge_commit_sha"] for p in pulls
              if p["merged_at"] and p["base"]["ref"] == "main"
              and p["html_url"].startswith(URL + "/pull/")}
    errors = []
    for row in rows:
        req = row["requirement"]
        if row["issue"] not in tickets:
            errors.append(f"{req}: missing repository issue")
        sha = merges.get(row["pr"])
        if sha not in changes:
            errors.append(f"{req}: missing merge on main")
            continue
        paths = {ref.partition("#")[0] for key in ("artifact", "test")
                 for ref in row[key].split(";")}
        if not paths.intersection(changes[sha]):
            errors.append(f"{req}: no linked artifact or test changed in PR")
    return errors


def read(*cmd):
    return subprocess.check_output(cmd, cwd=ROOT, encoding="utf8").strip()


def pages(endpoint, fields):
    # Each page is filtered before it leaves gh. Never store bodies or user details.
    data = read("gh", "api", "--paginate", f"repos/{REPO}/{endpoint}&per_page=100",
                "--jq", ".[] | " + fields + " | @json")
    return [json.loads(line) for line in data.splitlines()]


def main():
    with (ROOT / "docs/traceability.csv").open(encoding="utf8", newline="") as source:
        rows = list(csv.DictReader(source))
    errors = validate(ROOT, rows)["errors"]
    head = read("gh", "api", f"repos/{REPO}/commits/main", "--jq", ".sha")
    if head != read("git", "rev-parse", "origin/main"):
        raise SystemExit("Fetch origin/main before checking merge ancestry")
    history = set(read("git", "rev-list", "--first-parent", head).splitlines())
    issues = pages("issues?state=all", "select(.pull_request == null) | {html_url}")
    pulls = pages("pulls?state=closed", "{html_url,merged_at,merge_commit_sha,base:{ref:.base.ref}}")
    links = {r["pr"] for r in rows}
    changes = {}
    for pr in pulls:
        sha = pr["merge_commit_sha"]
        if pr["html_url"] in links and sha in history:
            changes[sha] = set(read("git", "diff", "--name-only", sha + "^1", sha).splitlines())
    errors.extend(audit(rows, issues, pulls, changes))
    print(json.dumps(dict(main=head, rows=len(rows), issues=len({r["issue"] for r in rows}),
                          pullRequests=len(links), errors=errors,
                          scope="Link and file provenance only. Review and authorship are separate."), indent=2))
    return int(bool(errors))


if __name__ == "__main__":
    raise SystemExit(main())
