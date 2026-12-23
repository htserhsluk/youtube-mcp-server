"""Check an automatic TQ-5 run on GitHub. No dispatch, YouTube calls or raw log output."""
import argparse
import json
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
REPO = "htserhsluk/youtube-mcp-server"
PREFIX = f"https://github.com/{REPO}/actions/runs/"
WORKFLOW = ".github/workflows/scheduled-live.yml"
STEP = "Read dedicated channel with a one-unit cap"
# Reviewed blobs bind the run to the exact read-only code, including its endpoint and budget.
BLOBS = {
    WORKFLOW: "53a77d68c1de07de94b643e25dd1811cd5c3183e",
    "scripts/scheduled_live_read.py": "72d0ef251e7fa30977448c5620747facaa936ba0",
}


def read(*args):
    return subprocess.check_output(args, cwd=ROOT, stderr=subprocess.DEVNULL,
                                   encoding="utf8", timeout=60).strip()


def validate_run(run, number):
    if run.get("event") != "schedule":
        raise ValueError("Expected an automatic schedule event")
    required = dict(id=number, html_url=PREFIX + str(number), path=WORKFLOW, head_branch="main",
                    run_attempt=1, status="completed", conclusion="success")
    if any(run.get(key) != value for key, value in required.items()):
        raise ValueError("Expected the successful original run on main for the dedicated workflow")
    if not re.fullmatch("[a-f0-9]{40}", run.get("head_sha", "")):
        raise ValueError("Invalid run revision")


def validate_revision(sha):
    for path, expected in BLOBS.items():
        for revision in (sha, "HEAD"):
            if read("git", "rev-parse", f"{revision}:{path}") != expected:
                raise ValueError("Workflow or probe changed. Review the new code before accepting evidence.")


def validate_jobs(jobs):
    if len(jobs) != 1 or jobs[0].get("name") != "read-only" or jobs[0].get("conclusion") != "success":
        raise ValueError("Missing successful dedicated job")
    steps = [step.get("conclusion") for step in jobs[0]["steps"] if step["name"] == STEP]
    if steps != ["success"]:
        raise ValueError("Expected exactly one successful probe step")


def validate_output(log):
    prefix = f"read-only\t{STEP}\t"
    records = []
    for line in log.splitlines():
        if line.startswith(prefix):
            payload = line[len(prefix):].partition(" ")[2].strip()
            if payload.startswith("{"):
                try:
                    records.append(json.loads(payload))
                except json.JSONDecodeError:
                    raise ValueError("Malformed probe record") from None
    expected = dict(status="PASS", generalLimit=1, generalAttempts=1, searchLimit=0)
    if records != [expected] or any(type(records[0][k]) is not type(v) for k, v in expected.items()):
        raise ValueError("Missing, repeated or unexpected probe result")


def verify(number):
    endpoint = f"repos/{REPO}/actions/runs/{number}"
    run = json.loads(read("gh", "api", endpoint))
    validate_run(run, number)
    validate_revision(run["head_sha"])
    jobs = json.loads(read("gh", "api", endpoint + "/attempts/1/jobs"))
    if jobs["total_count"] != 1:
        raise ValueError("Unexpected job count")
    validate_jobs(jobs["jobs"])
    validate_output(read("gh", "run", "view", str(number), "-R", REPO, "--attempt", "1", "--log"))
    return dict(url=PREFIX + str(number), revision=run["head_sha"], event="schedule",
                generalAttempts=1, searchLimit=0, writeCapability=False)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run_id", type=int)
    args = parser.parse_args()
    try:
        report = verify(args.run_id)
    except (OSError, subprocess.SubprocessError, KeyError, TypeError, AttributeError, ValueError) as exc:
        reason = str(exc) if type(exc) is ValueError else "Check Git history, CLI access and log availability"
        print(f"Evidence unverified. {reason}", file=sys.stderr)
        return 1
    print(json.dumps(report, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
