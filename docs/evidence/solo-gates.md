# Solo evidence after the fixture prerelease

This record concerns [86a2361](https://github.com/htserhsluk/youtube-mcp-server/commit/86a2361752d3018ac16e1971dff4a3daf7f35be9)
and the follow-up verification changes. The owner reviewed the recorded outcomes
during solo maintenance. No teammate review, earlier stage timing or additional
YouTube write is inferred.

## Machine reproduction

The maintainer inspected and accepted the [Linux run](https://github.com/htserhsluk/youtube-mcp-server/actions/runs/51155158257/job/157985676094)
and [Windows run](https://github.com/htserhsluk/youtube-mcp-server/actions/runs/51155158257/job/157986904991)
for NFR-06 and the clean setup portion of AC-10. The tested 2ad4cc8 tree is identical
to 86a2361. Linux ran the ordinary suite with Java 21, Docker and PostgreSQL.
A separate hosted Windows checkout built with Java 21, ran unit tests and launched
its own build and the Linux archive against a temporary native PostgreSQL database.
Both machines completed an MCP read. Windows did not run the Linux container suite.
See the [workflow](../../.github/workflows/fixture-pr.yml) for the exact commands
and [previous cross-machine run](solo-acceptance.md) for the earlier archive digest.
The original [team walkthrough](https://github.com/htserhsluk/youtube-mcp-server/issues/3)
and personally authored teammate notes remain unverified.

## Live observations and limits

The owner reviewed the [live run](solo-acceptance.md) and [earlier recovery record](live-acceptance-2026-12-04.json).
The owner confirmed the declined draft, separate console authorization, private
creation and replay. The earlier four-item readback mismatch required authorized
repair. The later three-item example succeeded directly. FR-1 through FR-5 used
the live provider in the later run. No new writes were made for this comparison.

The live run used 354f753. Comparing it with 86a2361 produced no changes to
`src/main`, `pom.xml`, `scripts/start-mcp.ps1` or `scripts/admin.ps1`.
The application tree was `f5be39656a581dd9f5245e83a72a8924bdd6c097` at both commits.
This is source continuity. It does not assert identical JAR bytes or a new live session.

For AC-08 the owner confirmed successful Google sign-in, reported remote revocation,
local deletion, AUTH_REQUIRED after disconnect and restored access after reauthorization.
The earlier record covers two local drafts removed and stale-profile rejection.
The owner reopened the original private playlist after reconnecting and verified all
four videos remained. No channel, playlist ID, account data or credential is recorded here.

For IF-10 an empty pipe into the packaged Windows fixture approval command using a
synthetic UUID and disposable database produced INTERACTIVE_CONSOLE_REQUIRED and exit 1.
The [positive interactive run](stages/solo-verification/video-to-playlist-complete-fixture.md)
used a human at the console. The updated [smoke probe](../../tests/mcp/smoke.py)
negotiated 2024-11-05, discovered ten tools, read all five resources, retrieved
the human approval instruction and invoked the read-only quota tool.
This probe uses a separate stdio client. See the subsequent native rehearsal below for the coverage split.

## Requirement and knowledge links

Run these checks from a full checkout with GitHub CLI read access and the private
references outside the repository. Ordinary CI runs only the offline portion.

    git fetch origin main
    python scripts/validate_traceability.py --source-dir ..
    python scripts/verify_remote_trace.py
    python -m unittest discover -s tests/ci

The online check at 86a2361 verified the updated matrix against 8 repository issues
and 15 distinct merged PRs across all 139 rows. It checks the GitHub issue type,
main ancestry and whether the merge changed a listed artifact or test file.
It cannot decide whether a person understood or reviewed the change. Follow
[the matrix](../traceability.md) to the cited skills and research notes.
Each mapped note has a reverse route to the corresponding issue and PR.
For example, [quota](../../brain/resources/Quota%20Buckets%20and%20Reservation.md)
links TQ-6 to issue 1 and PR 9. SB-6 links to the actual vault import in PR 20.
The owner reviewed and accepted the links at [794121a](https://github.com/htserhsluk/youtube-mcp-server/commit/794121a).
The note history still shows a single Git author, so the authorship gate stays open.

## External dependencies

The main branch requires an up-to-date fixture check and a PR. The solo rule
requires zero approvals. Force pushes and deletion are disabled. The dedicated
read workflow is active with its opt-in enabled. The [one-read preflight](https://github.com/htserhsluk/youtube-mcp-server/actions/runs/51088666573)
was manual. The [previous scheduled event](https://github.com/htserhsluk/youtube-mcp-server/actions/runs/49835221568)
was skipped. Verify a successful schedule event and its one-attempt result before
closing [issue 6](https://github.com/htserhsluk/youtube-mcp-server/issues/6).
The original four stage deadlines, multi-author commits and peer decisions
require contemporaneous records. Current [skill evaluations](../skill-evaluations.md)
do not establish them.

## Native fixture rehearsal and prompt retry

The Codex host rehearsal used the extracted 9c5b34c package from
[PR 35](https://github.com/htserhsluk/youtube-mcp-server/pull/35).
The local evidence records 23 December 2026 IST. The fixture JAR matched the
verified build with SHA-256
`dc985ef681997ac8f84a5e1ccb060648b710bf0726f6e057a140e1f3802bee63`.
All tool envelopes carried the fixture flag. No YouTube playlist was created.

| Interface | Observed outcome |
|---|---|
| Native discovery | Ten tools and five resources. All five resources were read. |
| FR-1 through FR-4 | Metadata overview, similar videos, similar channels, recommendations and sampled engagement returned success. |
| FR-5 and the playlist skill | The host displayed the Fourier transforms draft before the human approved it at the CLI. The reread matched the proposal. The commit confirmed FIXTURE0001 then FIXTURE0003 in 1700 seconds, 100 seconds under target. |
| Replay | The entire result data matched, including the synthetic playlist ID, ordered items and three journal entries. Request IDs and observation times differed. |
| Negative input | An ambiguous natural-language request returned NEEDS_CLARIFICATION. The successful free-text path was outside this rehearsal. |
| Native prompt controls | The host did not expose list or get actions during the rehearsal. |

Two separate probes failed during initialization when the database connection
was refused. Neither reached the prompt methods. After checking PostgreSQL
readiness and loopback access, the [stdio probe](../../tests/mcp/smoke.py)
used the configured fixture command. On protocol 2024-11-05 it read the five
resources and quota, listed `video_to_playlist_guidance` and retrieved instructions
to wait for human CLI approval and stop on errors. No server code or credential
change was needed. This verifies the server prompt interface separately from
native host controls. Full host error presentation and independent review
remain open. Keep HOST_DEMO pending.

## Fixture error presentation

The registered Codex fixture launcher still uses the 9c5b34c package. During
the follow-up, each of the ten negative native calls below returned a tool
error with the fixture flag set, a message and an explicit false retry flag.

| Native input | Result |
|---|---|
| Missing video and missing channel, separately | VIDEO_UNAVAILABLE and CHANNEL_UNAVAILABLE |
| Malformed video, incomplete dates, zero recommendation limit and malformed draft ID | INVALID_INPUT in all four calls |
| Unsupported custom channel URL | UNSUPPORTED_CHANNEL_URL |
| Well-formed but absent draft ID | DRAFT_NOT_FOUND |
| Ambiguous playlist request | NEEDS_CLARIFICATION |
| Fourier transforms with a one-minute cap and target | NO_FEASIBLE_PLAYLIST |

A valid English free-text request for two hours of Fourier transforms with a
20-minute cap produced a private, three-item proposal lasting 2420 seconds.
The shortfall was 4780 seconds. The reread matched the draft ID and fingerprint.
The draft remained PROPOSED. No approval or write was requested.

The later [server fix](https://github.com/htserhsluk/youtube-mcp-server/commit/c9f310b)
was checked separately. McpProtocolIT exercises the packaged server with a
disposable database, including search budget refusal with unchanged draft and
journal counts. CuratorToolsTest supplies synthetic account, quota and draft
failures to verify response mapping. These are adapter tests. They do not
demonstrate the native display of live authorization or rate-limit errors.
Earlier live observations remain specific to their recorded revisions.

## Review history through PR 36

The GitHub audit covered all 27 merged PRs through
[PR 36](https://github.com/htserhsluk/youtube-mcp-server/pull/36).
For PRs 7 through 23, a different account approved the recorded head before
merge and posted a technical comment before approving. The comments concern
specific code or checks, including [quota rollback](https://github.com/htserhsluk/youtube-mcp-server/pull/9)
and [approval storage](https://github.com/htserhsluk/youtube-mcp-server/pull/12).
GitHub records cannot establish who performed an independent inspection.

[PR 24](https://github.com/htserhsluk/youtube-mcp-server/pull/24) has an approval
on the head but lacks the earlier substantive comment required by the team.
PR 27 and PRs 29 through 36 were merged without approval under solo maintenance.
The historical gap cannot be repaired by posting a later comment. The academic
review and authorship gates remain open.

## Disconnect and restore drill

At [6b99f7b](https://github.com/htserhsluk/youtube-mcp-server/commit/6b99f7b)
the Windows Java 21 fixture run passed 11 OAuth lifecycle tests, 4 CLI tests and
30 database integration tests. The Google endpoint was a loopback stub.
No personal grant was revoked. A blocked replacement left the prior destination
and unrelated temporary file intact and removed this attempt's temporary file.
The CLI preserved the revocation result when draft cleanup failed, omitted
the database diagnostic and returned a nonzero result.

The restore drill copied a proposed draft and its unused approval inside
disposable PostgreSQL, deleted the account and restored the rows. A reopened
store refused the commit with WRITE_REVIEW_REQUIRED. The provider write count
did not increase, the write journal remained empty and repeating deletion
removed the restored draft. This tests a database-only restore. It does not
prove deletion across external backups or establish independent review.
