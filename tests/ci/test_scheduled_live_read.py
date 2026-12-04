"""Verify scheduled probe limits without accessing Google."""

import io
import json
import sys
import unittest
from pathlib import Path
from unittest.mock import Mock

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "scripts"))
from scheduled_live_read import CHANNELS_URL, READ_SCOPE, TOKEN_URL, ProbeFailure, probe


class ScheduledReadTest(unittest.TestCase):
    def setUp(self):
        self.channel_id = "UC" + "a" * 22
        self.env = {
            "CURATOR_LIVE_READ_ENABLED": "true",
            "CURATOR_LIVE_CLIENT_ID": "fixture-client",
            "CURATOR_LIVE_CLIENT_SECRET": "fixture-secret",
            "CURATOR_LIVE_REFRESH_TOKEN": "fixture-refresh",
            "CURATOR_LIVE_CHANNEL_ID": self.channel_id,
        }
        self.usage = {"generalLimit": 1, "generalAttempts": 0}
        self.opener = Mock()
        self.token = {"scope": READ_SCOPE, "access_token": "fixture-access", "token_type": "Bearer"}

    def responses(self, *items):
        self.opener.open.side_effect = [
            item if isinstance(item, Exception) else io.BytesIO(json.dumps(item).encode())
            for item in items
        ]

    def test_disabled_and_missing_config_fail_before_network(self):
        for env in ({}, {"CURATOR_LIVE_READ_ENABLED": "true"}):
            with self.assertRaises(ProbeFailure):
                probe(env, self.opener, self.usage)
        self.opener.open.assert_not_called()
        self.assertEqual(self.usage["generalAttempts"], 0)

    def test_zero_remaining_budget_stops_before_network(self):
        usage = {"generalLimit": 0, "generalAttempts": 0}

        with self.assertRaisesRegex(ProbeFailure, "quota_budget_exhausted"):
            probe(self.env, self.opener, usage)

        self.opener.open.assert_not_called()
        self.assertEqual(usage["generalAttempts"], 0)

    def test_missing_or_broader_scope_prevents_youtube_call(self):
        for scope in ("", READ_SCOPE + " https://www.googleapis.com/auth/youtube"):
            self.opener.reset_mock()
            self.responses({**self.token, "scope": scope})
            with self.assertRaisesRegex(ProbeFailure, "readonly_scope_unverified"):
                probe(self.env, self.opener, self.usage)
            self.assertEqual(self.opener.open.call_count, 1)
            self.assertEqual(self.usage["generalAttempts"], 0)

    def test_exact_channel_uses_one_read(self):
        self.responses(self.token, {"items": [{"id": self.channel_id}]})
        probe(self.env, self.opener, self.usage)
        token, channel = [call.args[0] for call in self.opener.open.call_args_list]
        self.assertEqual((token.full_url, token.get_method()), (TOKEN_URL, "POST"))
        self.assertEqual((channel.full_url, channel.get_method()), (CHANNELS_URL, "GET"))
        self.assertEqual(self.usage["generalAttempts"], 1)

    def test_channel_mismatch_pagination_and_error_do_not_retry(self):
        for response in (
            {"items": [{"id": "other-channel"}]},
            {"items": [{"id": self.channel_id}], "nextPageToken": "extra"},
            OSError("upstream error"),
        ):
            self.opener.reset_mock()
            self.usage["generalAttempts"] = 0
            self.responses(self.token, response)
            with self.assertRaises(ProbeFailure):
                probe(self.env, self.opener, self.usage)
            self.assertEqual(self.opener.open.call_count, 2)
            self.assertEqual(self.usage["generalAttempts"], 1)
