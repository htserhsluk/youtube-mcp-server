"""Verify a candidate archive and run the extracted Windows fixture launcher."""

import argparse
import hashlib
import io
import importlib.util
import json
import os
from pathlib import Path, PurePosixPath
import tempfile
import zipfile

from package_release import ROOT, distributable, fingerprint, verify_embedded_resources


def verify_and_extract(archive, destination):
    name = archive.stem
    with zipfile.ZipFile(archive) as package:
        members = package.namelist()
        if len(members) != len(set(member.lower() for member in members)):
            raise ValueError("Duplicate archive path")
        manifest_path = f"{name}/SHA256SUMS.txt"
        checksums = package.read(manifest_path).decode("utf-8")
        expected = dict(line.split("  ", 1)[::-1] for line in checksums.splitlines())
        if len(expected) != len(checksums.splitlines()):
            raise ValueError("Duplicate package manifest entry")
        data_files = set(members) - {manifest_path}
        if data_files != {f"{name}/{relative}" for relative in expected}:
            raise ValueError("Archive members do not match the manifest")
        for relative, digest in expected.items():
            path = PurePosixPath(relative)
            if (
                path.is_absolute()
                or ".." in path.parts
                or path.as_posix() != relative
                or "\\" in relative
                or ":" in relative
                or (
                    relative != "target/evidence/local-check.json"
                    and not distributable(path)
                )
            ):
                raise ValueError(f"Unsafe package member: {relative}")
            if hashlib.sha256(package.read(f"{name}/{relative}")).hexdigest() != digest:
                raise ValueError(f"Checksum mismatch: {relative}")
        quality = json.loads(package.read(f"{name}/target/evidence/local-check.json"))
        candidate = {
            path: digest
            for path, digest in expected.items()
            if path not in {"README-QUICKSTART.md", "target/evidence/local-check.json"}
        }
        if quality.get("overall") != "PASS" or quality.get("candidateSha256") != fingerprint(candidate):
            raise ValueError("Archive does not match fresh fixture evidence")
        verify_embedded_resources(io.BytesIO(package.read(f"{name}/target/curator.jar")))
        package.extractall(destination)
    return len(expected)


def archive_digest(archive, expected=None):
    actual = hashlib.sha256(archive.read_bytes()).hexdigest()
    if expected is not None and actual != expected.lower():
        raise ValueError("Archive digest differs from the expected build output")
    return actual


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    parser.add_argument("--expected-sha256", help="Digest from the producing job")
    args = parser.parse_args()
    archive = args.archive.resolve()
    digest = archive_digest(archive, args.expected_sha256)
    (ROOT / "target/evidence").mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="release-probe-", dir=ROOT / "target") as directory:
        destination = Path(directory)
        count = verify_and_extract(archive, destination)
        package = destination / archive.stem
        quality = json.loads((package / "target/evidence/local-check.json").read_text(encoding="utf-8"))
        spec = importlib.util.spec_from_file_location("package_smoke", package / "tests/mcp/smoke.py")
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)
        jdk = next((ROOT / ".tools").glob("jdk-21*"), None)
        if jdk:
            os.environ["JAVA_HOME"] = str(jdk)
        if not os.environ.get("DB_PASSWORD"):
            os.environ["DB_PASSWORD"] = (ROOT / ".local/db-password").read_text().strip()
        os.environ.setdefault("CURATOR_SOCKET_DIR", str(ROOT / "target"))
        result = module.smoke([
            "powershell.exe", "-NoProfile", "-File", str(package / "scripts/start-mcp.ps1"),
            "-Mode", "fixture",
        ])
    report = {
        "status": "PASS",
        "checkedFiles": count,
        "archive": archive.relative_to(ROOT).as_posix() if archive.is_relative_to(ROOT) else str(archive),
        "candidateSha256": quality["candidateSha256"],
        "archiveSha256": digest,
        "launchMethod": "extracted PowerShell fixture launcher",
        "externalDigestVerified": args.expected_sha256 is not None,
        "independentMachine": None if args.expected_sha256 else False,
        "protocol": result,
    }
    output = json.dumps(report, indent=2)
    (ROOT / "target/evidence/package-check.json").write_text(output + "\n", encoding="utf-8")
    print(output)


if __name__ == "__main__":
    main()
