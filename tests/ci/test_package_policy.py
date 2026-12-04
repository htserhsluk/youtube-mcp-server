"""Keep production database exports out of review distributions."""

from pathlib import Path
import hashlib
import io
import json
import sys
import tempfile
import unittest
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "scripts"))
from package_release import distributable, fingerprint, verify_embedded_resources
from check_release import verify_and_extract


class PackagePolicyTest(unittest.TestCase):
    def test_extracts_archive_with_matching_fixture_evidence(self):
        jar = io.BytesIO()
        with zipfile.ZipFile(jar, "w") as application:
            application.writestr("BOOT-INF/classes/db/migration/V1__core.sql", "SELECT 1")
        files = {"README.md": b"fixture candidate", "target/curator.jar": jar.getvalue()}
        manifest = {name: hashlib.sha256(data).hexdigest() for name, data in files.items()}
        report = json.dumps({"overall": "PASS", "candidateSha256": fingerprint(manifest)})
        files["target/evidence/local-check.json"] = report.encode("utf-8")
        checksums = "".join(
            f"{hashlib.sha256(data).hexdigest()}  {name}\n" for name, data in files.items()
        )

        with tempfile.TemporaryDirectory() as temp:
            archive = Path(temp) / "candidate.zip"
            destination = Path(temp) / "extracted"
            with zipfile.ZipFile(archive, "w") as candidate:
                for name, data in files.items():
                    candidate.writestr(f"candidate/{name}", data)
                candidate.writestr("candidate/SHA256SUMS.txt", checksums)

            self.assertEqual(len(files), verify_and_extract(archive, destination))
            self.assertEqual(files["README.md"], (destination / "candidate/README.md").read_bytes())

    def test_changed_member_is_rejected_before_extraction(self):
        with tempfile.TemporaryDirectory() as temp:
            archive = Path(temp) / "candidate.zip"
            destination = Path(temp) / "extracted"
            with zipfile.ZipFile(archive, "w") as candidate:
                candidate.writestr("candidate/README.md", "changed fixture content")
                candidate.writestr("candidate/SHA256SUMS.txt", f"{'0' * 64}  README.md\n")

            with self.assertRaisesRegex(ValueError, "Checksum mismatch: README.md"):
                verify_and_extract(archive, destination)
            self.assertFalse(destination.exists())

    def test_local_approval_capability_is_excluded(self):
        self.assertFalse(distributable(Path("docs/accidental-copy.grant")))

    def test_sql_outside_versioned_migrations_is_excluded(self):
        for name in (
            "docs/account.SQL",
            "infra/backup.sql",
            "src/main/resources/db/migration/local-export.sql",
            "src/main/resources/db/migration/backups/V3__test.sql",
        ):
            with self.subTest(name=name):
                self.assertFalse(distributable(Path(name)))
        self.assertTrue(distributable(Path("src/main/resources/db/migration/V1__core.sql")))

    def test_postgres_custom_directory_and_compressed_exports_are_excluded(self):
        for name in (
            "docs/local-fixture.dump",
            "infra/local-fixture.backup",
            "docs/local-fixture.pgdump",
            "docs/local-fixture.sql.gz",
            "docs/export/toc.dat",
            "docs/export/1234.dat.gz",
            "docs/backups/export.txt",
        ):
            with self.subTest(name=name):
                self.assertFalse(distributable(Path(name)))

    def test_embedded_exports_are_rejected(self):
        for name, allowed in (
            ("db/migration/V1__core.sql", True),
            ("private/local-fixture.dump", False),
            ("db/local-fixture.sql", False),
        ):
            with self.subTest(name=name):
                jar = io.BytesIO()
                with zipfile.ZipFile(jar, "w") as application:
                    application.writestr("BOOT-INF/classes/" + name, "synthetic marker")
                if allowed:
                    verify_embedded_resources(jar)
                else:
                    with self.assertRaisesRegex(ValueError, "Restricted resource"):
                        verify_embedded_resources(jar)
