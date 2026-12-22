"""Exercise real subprocess failures without a Google account."""
import os
from pathlib import Path
import socket
import subprocess
import sys
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tests/mcp"))
import smoke

MISSING = """
import json, sys
for line in sys.stdin:
    request = json.loads(line)
    if 'id' in request:
        print(json.dumps(dict(id=request['id'], result={'tools': []})), flush=True)
"""


class ProcessTests(unittest.TestCase):
    def setUp(self):
        (ROOT / "target").mkdir(exist_ok=True)

    def reject(self, program, error):
        processes = []
        spawn = subprocess.Popen

        def capture(*args, **kwargs):
            processes.append(spawn(*args, **kwargs))
            return processes[-1]

        with patch.dict(os.environ, JAVA_HOME=os.environ.get("JAVA_HOME", "."), DB_PASSWORD="synthetic"), \
                patch.object(subprocess, "Popen", capture), self.assertRaises(error):
            smoke.smoke([sys.executable, "-u", "-c", program], timeout=2)
        self.assertIsNotNone(processes[0].poll())
        self.assertNotIn("synthetic", (ROOT / "target/smoke-stderr.txt").read_text())


    def test_unreadable_resource_rejected(self):
        with self.assertRaisesRegex(AssertionError, "resource"):
            smoke.check_catalog(lambda *_: {"contents": []}, self.catalog())

    def test_prompt_cannot_omit_human_approval(self):
        def request(_, method, params):
            if method == "resources/read":
                return {"contents": [{"uri": params["uri"], "text": "fixture"}]}
            if method == "prompts/list":
                return {"prompts": [{"name": "video_to_playlist_guidance"}]}
            return {"messages": [{"content": {"text": "Proceed immediately"}}]}
        with self.assertRaisesRegex(AssertionError, "approval"):
            smoke.check_catalog(request, self.catalog())

    @staticmethod
    def catalog():
        return [{"uri": "youtube-intelligence://" + key} for key in
                ("about", "limitations", "ranking-method", "quota-policy", "playlist-policy")]

    def test_missing_tool(self):
        self.reject(MISSING, AssertionError)

    def test_no_reply(self):
        self.reject("import time; time.sleep(60)", TimeoutError)

    def test_early_exit(self):
        self.reject("import sys; print('synthetic',file=sys.stderr); sys.exit(1)", RuntimeError)

    def test_database_unavailable(self):
        jar = ROOT / "target/curator.jar"
        if not jar.is_file():
            self.skipTest("Run verify to produce the packaged server first")
        with socket.socket() as unused:
            unused.bind(("127.0.0.1", 0))
            url = f"jdbc:postgresql://127.0.0.1:{unused.getsockname()[1]}/absent?connectTimeout=2"
            env = dict(os.environ, CURATOR_MODE="fixture", DB_JDBC_URL=url, DB_PASSWORD="synthetic")
            java = Path(env["JAVA_HOME"]) / "bin" / ("java.exe" if os.name == "nt" else "java")
            result = subprocess.run([java, "-jar", jar, "mcp"], env=env,
                                    input=b"", capture_output=True, timeout=50)
        self.assertNotEqual(0, result.returncode)
        self.assertEqual(b"", result.stdout)
        self.assertNotIn(b"synthetic", result.stderr)
