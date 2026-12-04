"""Create a fixture-verified local distribution without overwriting an older ZIP."""

import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
import re
import zipfile

ROOT = Path(__file__).resolve().parents[1]
PREFIX = "educational-video-curator-mcp-0.1.0-local"
ROOTS = ("src", "scripts", "tests", "infra", "docs", "brain", ".agents", "evals", ".mvn", ".github")
FILES = (
    "pom.xml", "mvnw", "mvnw.cmd", ".gitignore", ".gitattributes", ".gitleaks.toml",
    ".gitleaksignore", "README.md", "AGENTS.md", "LICENSE", "target/curator.jar",
)
PRIVATE_DIRS = {
    "__pycache__", "source-text", ".local", ".tools", ".git", ".codex", ".aws",
    ".obsidian", ".t", "target", "release", "backup", "backups",
}
PRIVATE_NAMES = {"desktop-client.json", "workspace.json", "workspace-mobile.json", "db-password", "toc.dat"}
PRIVATE_SUFFIXES = {
    ".pdf", ".dpapi", ".grant", ".log", ".key", ".pem", ".p12", ".pfx", ".zip", ".bak",
    ".dump", ".pgdump", ".backup", ".dat", ".tar", ".gz", ".bz2", ".xz", ".zst", ".7z",
}
MIGRATION_DIR = "src/main/resources/db/migration"

QUICKSTART = """# Local review distribution 0.1.0

Install JDK 21, Docker Desktop and Python 3. Set JAVA_HOME to the JDK 21 directory.
Follow docs/setup-windows.md to install the quality tools and start the fixture database.
Configure an MCP host to launch scripts/start-mcp.ps1 with -Mode fixture.
The supplied source and target/curator.jar were checked in fixture mode.
docs/evidence contains historical evidence. The fresh local quality report is under target/evidence.
Client PDFs and private credentials are distributed separately by their owner.
See README.md and docs/acceptance-status.md for live and human acceptance gates.
"""


def distributable(relative):
    if relative.as_posix() == "target/curator.jar":
        return True
    name = relative.name.lower()
    if relative.suffix.lower() == ".sql":
        return (
            relative.parent.as_posix() == MIGRATION_DIR
            and re.fullmatch(r"V[0-9]+__[a-zA-Z0-9_]+\.sql", relative.name) is not None
        )
    return (
        not any(part.lower() in PRIVATE_DIRS for part in relative.parts)
        and name not in PRIVATE_NAMES
        and not name.startswith((".env", "client_secret", "tokens"))
        and relative.suffix.lower() not in PRIVATE_SUFFIXES
    )


def candidate_entries(root=ROOT):
    for relative in map(Path, FILES):
        yield relative
    if (root / "CHANGELOG.md").is_file():
        yield Path("CHANGELOG.md")
    for folder in ROOTS:
        for path in (root / folder).rglob("*"):
            relative = path.relative_to(root)
            if path.is_file() and distributable(relative):
                yield relative


def verify_embedded_resources(jar):
    with zipfile.ZipFile(jar) as application:
        for entry in application.infolist():
            if entry.is_dir() or not entry.filename.startswith("BOOT-INF/classes/"):
                continue
            name = entry.filename.removeprefix("BOOT-INF/classes/")
            resource = PurePosixPath("src/main/resources") / name
            if not distributable(resource):
                raise ValueError(f"Restricted resource in packaged JAR: {resource}")


def candidate_manifest(root=ROOT):
    verify_embedded_resources(root / "target/curator.jar")
    hashes = {}
    for relative in sorted(candidate_entries(root)):
        path = root / relative
        if any(item.is_symlink() for item in (path, *path.parents) if item != root):
            raise ValueError(f"Symlink in package inputs: {relative}")
        if not path.resolve().is_relative_to(root.resolve()):
            raise ValueError(f"Package input outside project: {relative}")
        hashes[relative.as_posix()] = hashlib.sha256(path.read_bytes()).hexdigest()
    return hashes


def fingerprint(manifest):
    return hashlib.sha256(json.dumps(manifest, sort_keys=True).encode("utf-8")).hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--label", required=True, help="New review label, such as srs-remediation")
    label = parser.parse_args().label
    if not re.fullmatch(r"[a-z0-9]+(?:-[a-z0-9]+)*", label):
        parser.error("Expected a lowercase alphanumeric label with optional hyphens.")

    release = ROOT / "release"
    name = f"{PREFIX}-{label}"
    archive = release / f"{name}.zip"
    if archive.exists():
        parser.error("The candidate archive already exists. Use a new label.")

    report_bytes = (ROOT / "target/evidence/local-check.json").read_bytes()
    report = json.loads(report_bytes)
    manifest = candidate_manifest()
    if report.get("overall") != "PASS" or report.get("candidateSha256") != fingerprint(manifest):
        parser.error("Run the full local-check against these exact candidate files first.")

    release.mkdir(exist_ok=True)
    with zipfile.ZipFile(archive, "x", zipfile.ZIP_DEFLATED, compresslevel=6) as output:
        entries = {
            "README-QUICKSTART.md": QUICKSTART.encode("utf-8"),
            "target/evidence/local-check.json": report_bytes,
        }
        for relative, checksum in manifest.items():
            data = (ROOT / relative).read_bytes()
            if hashlib.sha256(data).hexdigest() != checksum:
                raise ValueError(f"Package input changed during archiving: {relative}")
            output.writestr(f"{name}/{relative}", data)
        for relative, data in entries.items():
            output.writestr(f"{name}/{relative}", data)
            manifest[relative] = hashlib.sha256(data).hexdigest()
        checksums = "".join(f"{digest}  {path}\n" for path, digest in sorted(manifest.items()))
        output.writestr(f"{name}/SHA256SUMS.txt", checksums)

    with zipfile.ZipFile(archive) as package:
        damaged = package.testzip()
        if damaged:
            raise ValueError(f"Corrupt archive member: {damaged}")

    print(json.dumps({
        "package": str(archive),
        "files": len(manifest) + 1,
        "bytes": archive.stat().st_size,
        "sha256": hashlib.sha256(archive.read_bytes()).hexdigest(),
    }, indent=2))


if __name__ == "__main__":
    main()
