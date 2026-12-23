# Fixture PR checks and scheduled live probe

[Fixture PR checks](../.github/workflows/fixture-pr.yml) run on `pull_request` with a read-only
GitHub token and no Google credentials. The job builds on Java 21, runs unit and Testcontainers
integration tests, checks formatting, validates documentation, traceability and skills, scans source
with checksum-pinned Gitleaks, and starts the packaged stdio server against a disposable fixture
PostgreSQL service. It uploads numeric test counts, the fixture smoke result and the redacted source scan. Raw test XML, process properties and environment details stay on the runner.
The owner of the [designated integration repository](https://github.com/htserhsluk/youtube-mcp-server) can configure its actual check context after the first hosted execution and
retains the separate academic review obligation. See [solo maintenance](team.md). See the CI Fixture Isolation note in the vault.

On Windows, run [local setup and checks](setup-windows.md). On Linux, CI sets up Docker and its own
PostgreSQL service. Neither job nor local fixture tests need Google consent. The source scan covers
the checkout. Repository-history and dependency-advisory review are separate release gates.

## Scheduled live probe

[Dedicated YouTube live read](../.github/workflows/scheduled-live.yml) is scheduled for Wednesday
04:41 UTC. It skips until the repository variable `CURATOR_ENABLE_SCHEDULED_LIVE` is `true`.
The `youtube-scheduled-read` environment was configured on 4 December 2026 to allow only the
`main` branch. The owner enabled the opt-in variable and installed the dedicated read-only credentials on 9 December. The same job supports manual dispatch from main for verification. Only a successful schedule event counts as scheduled evidence.
Provision a separate Google Cloud project/client and a
dedicated test account with a YouTube channel. The account owner must authorize an offline refresh
grant with exactly `https://www.googleapis.com/auth/youtube.readonly`. Use a fresh grant for the
dedicated client so prior broader scopes cannot be carried over. Set the client ID, client secret,
refresh token and channel ID as `CURATOR_LIVE_CLIENT_ID`, `CURATOR_LIVE_CLIENT_SECRET`,
`CURATOR_LIVE_REFRESH_TOKEN` and `CURATOR_LIVE_CHANNEL_ID` environment secrets. The existing
interactive Windows/DPAPI setup is independent. [Google OAuth setup and offline access](https://developers.google.com/identity/protocols/oauth2/web-server#offline).

The probe fails before YouTube if configuration, authorization or exact read-only scope verification
fails. It makes at most one `channels.list` request using `mine=true`, costing one general unit,
with zero search or write requests. Redirects, retries and pagination are disabled. An unexpected
channel fails the probe. It emits only a safe status, reason code and quota-attempt counts.
This checks dedicated-account OAuth and the official YouTube endpoint. The fixture job verifies
packaged MCP, and live FR walkthroughs remain separate acceptance checks.
[Google quota and endpoint reference](https://developers.google.com/youtube/v3/docs/channels/list).

Run the offline guard tests with `python -m unittest discover -s tests/ci`. They verify skip/invalid
configuration, read-only scope, request shape, channel matching and the one-attempt cap with synthetic
responses. True schedule execution and human/GitHub acceptance require hosted evidence.

## Hosted Windows scope

Every PR also runs a clean Java 21 package build, unit tests and the PowerShell fixture
launcher on Windows Server 2025. A temporary native PostgreSQL cluster listens only on
loopback for that job. The runner supplies [PostgreSQL tools](https://github.com/actions/runner-images/blob/main/images/windows/Windows2025-Readme.md#postgresql).
The test checks initialization, discovery, resource enumeration, a read-only quota call
and termination. The Linux job runs Docker integration tests separately. Neither job
can certify a second interactive Windows desktop, a human review or live consent.

## Cross-machine handoff

The Linux job runs the same quality coordinator as the local build, using the Maven
wrapper through Bash and the checksum-verified Gitleaks binary. It archives the tested
tree only after every phase succeeds. The ZIP is a seven-day Actions artifact. Its
SHA-256 travels separately as a job output. The Windows runner requires that digest
before extraction and validates the internal manifest, the candidate fingerprint
and the JAR resources before invoking the extracted PowerShell launcher. A mismatch
fails the job. The Windows job also builds and exercises its own checkout. No live
Google configuration is used. The two job logs identify the producer and consumer.
A local archive check alone cannot establish that two machines participated.

## Checking an automatic run for TQ-5

Use the [scheduled workflow history](https://github.com/htserhsluk/youtube-mcp-server/actions/workflows/scheduled-live.yml)
to find the numeric run ID. With a full checkout, recent main history and
GitHub CLI read access, run the following from the repository root.

    git fetch origin main
    python scripts/verify_scheduled_read.py RUN_ID

The [verifier](../scripts/verify_scheduled_read.py) reads GitHub metadata and
step output. It never starts a workflow or contacts YouTube. It requires an
automatic schedule event on main, successful first attempt, one successful
dedicated job and exactly one passing probe record with a one-unit budget,
one general attempt and no search allowance. The absence of writes follows
from the pinned read-only script. The verifier compares both the tested and
current committed workflow and probe with the reviewed Git blobs. A code
change requires inspecting the new files before updating either identifier.

Record the returned summary and run link for [issue 6](https://github.com/htserhsluk/youtube-mcp-server/issues/6)
while logs are available. Keep raw logs private. The command does not edit
the acceptance manifest. A manual dispatch, skipped job, rerun or unavailable
log is insufficient. A failing check leaves the gate pending.

During verification the [manual preflight](https://github.com/htserhsluk/youtube-mcp-server/actions/runs/51088666573)
had parseable one-read output but was rejected for its trigger. The
[skipped scheduled event](https://github.com/htserhsluk/youtube-mcp-server/actions/runs/49835221568)
was rejected for its result. Synthetic success tests cover the verifier only.
