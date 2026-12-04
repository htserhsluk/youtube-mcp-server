"""Keep production database exports out of review distributions."""

from pathlib import Path
import io
import sys
import unittest
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "scripts"))
from package_release import distributable, verify_embedded_resources


class PackagePolicyTest(unittest.TestCase):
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
