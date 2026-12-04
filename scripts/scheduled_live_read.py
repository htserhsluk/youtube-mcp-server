"""Read the dedicated YouTube channel with a hard cap of one general unit."""

import json
import os
import re
import sys
from urllib.error import URLError
from urllib.parse import urlencode
from urllib.request import HTTPRedirectHandler, Request, build_opener

READ_SCOPE = "https://www.googleapis.com/auth/youtube.readonly"
TOKEN_URL = "https://oauth2.googleapis.com/token"
CHANNELS_URL = (
    "https://www.googleapis.com/youtube/v3/channels"
    "?part=id&mine=true&maxResults=1&fields=items(id),nextPageToken"
)
SECRET_NAMES = {
    "client_id": "CURATOR_LIVE_CLIENT_ID",
    "client_secret": "CURATOR_LIVE_CLIENT_SECRET",
    "refresh_token": "CURATOR_LIVE_REFRESH_TOKEN",
    "channel_id": "CURATOR_LIVE_CHANNEL_ID",
}


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


class ProbeFailure(Exception):
    """Failure with a reason code safe for CI output."""


def read_json(opener, request, reason):
    try:
        with opener.open(request, timeout=15) as response:
            data = json.loads(response.read(65537))
    except (OSError, URLError, ValueError):
        raise ProbeFailure(reason) from None
    if not isinstance(data, dict):
        raise ProbeFailure(reason)
    return data


def probe(env, opener, usage):
    if env.get("CURATOR_LIVE_READ_ENABLED") != "true":
        raise ProbeFailure("disabled")
    config = {key: env.get(name, "").strip() for key, name in SECRET_NAMES.items()}
    if not all(config.values()) or not re.fullmatch(r"UC[A-Za-z0-9_-]{22}", config["channel_id"]):
        raise ProbeFailure("missing_or_invalid_dedicated_configuration")
    if usage["generalAttempts"] >= min(usage["generalLimit"], 1):
        raise ProbeFailure("quota_budget_exhausted")

    token_request = Request(
        TOKEN_URL,
        data=urlencode({
            "grant_type": "refresh_token",
            "client_id": config["client_id"],
            "client_secret": config["client_secret"],
            "refresh_token": config["refresh_token"],
        }).encode("ascii"),
        headers={"Content-Type": "application/x-www-form-urlencoded"},
        method="POST",
    )
    token = read_json(opener, token_request, "oauth_failed")
    scope = token.get("scope")
    access = token.get("access_token")
    token_type = token.get("token_type")
    if (
        not isinstance(scope, str)
        or set(scope.split()) != {READ_SCOPE}
        or not isinstance(access, str)
        or not re.fullmatch(r"[A-Za-z0-9._~+/=-]+", access)
        or not isinstance(token_type, str)
        or token_type.lower() != "bearer"
    ):
        raise ProbeFailure("readonly_scope_unverified")

    request = Request(CHANNELS_URL, headers={"Authorization": f"Bearer {access}"}, method="GET")
    # Count the attempt before dispatch. No retries and no alternate YouTube endpoints.
    usage["generalAttempts"] += 1
    channel = read_json(opener, request, "youtube_read_failed")
    if channel.get("items") != [{"id": config["channel_id"]}] or channel.get("nextPageToken"):
        raise ProbeFailure("dedicated_channel_unverified")


def main():
    usage = {"generalLimit": 1, "generalAttempts": 0, "searchLimit": 0}
    try:
        probe(os.environ, build_opener(NoRedirect()), usage)
    except ProbeFailure as failure:
        print(json.dumps({"status": "FAIL", "reason": str(failure), **usage}))
        return 1
    print(json.dumps({"status": "PASS", **usage}))
    return 0


if __name__ == "__main__":
    sys.exit(main())
