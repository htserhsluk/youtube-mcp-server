"""Offline regressions for the exact-build Spring Boot applicability decision."""
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch
from zipfile import ZipFile
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "scripts"))
import advisory_scope as scope
import release_gate


class AdvisoryScopeTest(unittest.TestCase):
    def setUp(self):
        folder = TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.jar = Path(folder.name) / "fixture.jar"
        self.config = b"web-application-type: none\nstdio: true"
        self.entries = {
            "BOOT-INF/classes/application.yml": self.config,
            "BOOT-INF/classes/Test.class": b"ordinary",
            "BOOT-INF/lib/spring-boot-autoconfigure-3.5.16.jar": b"fixture library",
        }
        self.build()

    def build(self):
        with ZipFile(self.jar, "w") as jar:
            for name, data in self.entries.items():
                jar.writestr(name, data)

    def approved(self):
        with ZipFile(self.jar) as jar:
            return patch.object(scope, "REVIEWED", scope.digests(jar))

    def test_only_reviewed_build_and_exact_advisory(self):
        args = (self.jar, self.config, scope.PACKAGE, "3.5.16", scope.ADVISORY)
        self.assertFalse(scope.matches(*args))
        with self.approved():
            self.assertTrue(scope.matches(*args))
            self.assertFalse(scope.matches(*args[:-1], "unreviewed"))
            self.assertFalse(scope.matches(*args[:3], "3.5.17", scope.ADVISORY))
            self.assertFalse(scope.matches(*args[:2], "different", *args[3:]))
            self.assertFalse(scope.matches(self.jar, b"stdio: false", *args[2:]))
            self.entries["BOOT-INF/lib/spring-boot-autoconfigure-3.5.16.jar"] = b"changed"
            self.build()
            self.assertFalse(scope.matches(*args))

    def test_matchers_and_web_transport_reopen_even_if_digest_updated(self):
        for path, data in [
            ("BOOT-INF/classes/Test.class", b"EndpointRequest"),
            ("BOOT-INF/classes/Test.class", b"PathRequest"),
            ("BOOT-INF/lib/spring-web-1.jar", b"mock"),
            ("BOOT-INF/lib/spring-security-web-1.jar", b"mock"),
            ("BOOT-INF/classes/application.yml", b"stdio: false"),
        ]:
            with self.subTest(path=path, data=data):
                old = self.entries.copy()
                self.entries[path] = data
                self.build()
                with self.approved():
                    config = self.entries["BOOT-INF/classes/application.yml"]
                    self.assertFalse(scope.matches(self.jar, config, scope.PACKAGE, "3.5.16", scope.ADVISORY))
                self.entries = old

    def test_stale_jar_reopens_release_gate(self):
        candidate = {path: "unchanged" for path in release_gate.DEPENDENCY_INPUTS}
        report = dict(status="PASS", service="OSV", components=1, findings=[], inputSha256=candidate.copy())
        candidate["target/curator.jar"] = "different"
        self.assertTrue(release_gate.local_evidence_error(None, "DEPENDENCIES", report, candidate, {}))
        report["jarSha256"] = "original"
        self.assertTrue(release_gate.local_evidence_error(None, "DEPENDENCIES", report, candidate, {}))
        report["jarSha256"] = "different"
        self.assertIsNone(release_gate.local_evidence_error(None, "DEPENDENCIES", report, candidate, {}))
