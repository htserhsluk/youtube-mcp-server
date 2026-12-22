# Acceptance status — solo maintenance

[PR #4](https://github.com/htserhsluk/youtube-mcp-server/pull/4) was closed. The staged delivery reached main through
PRs #7–24, followed by [validation and operational regressions](https://github.com/htserhsluk/youtube-mcp-server/pull/27).
[Issue #26](https://github.com/htserhsluk/youtube-mcp-server/issues/26) tracks the evidence reconciliation. See the
[latest results](test-results.md), [current skill cases](skill-evaluations.md) and
[maintenance model](team.md). Historic team contributions and independent review
cannot be inferred from solo merges. No release is certified here.

Implemented locally: all five FRs through MCP; strict approval and quota; protected OAuth; credential
generation checks; local deletion even when revoke fails; bounded five-minute account-keyed metadata
cache; two-page sampled personal reads; schema-2 exclusions/URLs; proposed-versus-confirmed write
results; exact-prefix human-authorized partial repair; manual ambiguous resolution; startup/hourly
retention; expanded OAuth/provider/database tests; relevance benchmark; strict schema/trace/secret
quality gates. No Google call is required by ordinary tests.

Final acceptance still requires stage skill-host evidence, review of live behavior and recovery,
the original teammate walkthrough, a scheduled live read, the required peer review, and release
sign-off. See the [acceptance manifest](acceptance-evidence.json) for owners and linked evidence.
The [manual preflight](https://github.com/htserhsluk/youtube-mcp-server/actions/runs/51088666573) passed on c4647aa with one general attempt and zero searches. The scheduler must still produce its own successful event.
The [team plan](team-plan.md) describes the stage and release gates.

Windows-only DPAPI live vault, declared metadata-language policy, supported bounded text grammar,
private playlists and heuristic optimization are explicit scope choices. Sampling is up to two pages
per personal source within 50 likes/30 subscriptions/5 playlists x 30 items. Unknown create outcomes
are never replayed; only known PARTIAL exact-prefix playlists can be repaired with fresh CLI approval.
The quota ledger estimates project usage and cannot observe other Google clients' spending.

Final command: python scripts/release_gate.py --final. PENDING gates must remain pending until actual
evidence and human review exist. No final date or passing test count overrides those obligations.

See [solo verification](evidence/solo-gates.md) for the owner observations, hosted reproduction and online trace audit.

## Live progress update â€” 4 November 2026

Google consent, live public reads and two personally approved playlist creations through native Codex tools were observed on 3 November. See [live demonstration status](live-demo-status-2026-11-04.md). These partially satisfy the external work; they do not close all live/host/skill/review gates. The active connection must be rechecked after restart.


## Verification on 4 December 2026

At commit `62953a1`, GitHub fixture CI passed. The local fixture pipeline passed 52 unit and
29 integration tests, 13 offline guard tests, and startup with a read-only MCP call. All 13
supplemental workflow cases passed with the retained artifacts. The ZIP passed checksum verification
and launched successfully from extraction on the integration machine. The dependency check covered
66 Maven components. See [hosted checks](https://github.com/htserhsluk/youtube-mcp-server/actions/runs/47346341862).

The [live evidence](evidence/live-acceptance-2026-12-04.json) records live calls for FR-1 through
FR-5, approved private playlist writes, replay verification, and revocation followed by
reauthorization. These observations are attached to their original candidate and exercise scope.

## Current live and Windows verification

[Observed results](evidence/solo-acceptance.md) cover all five live workflows, ordered
playlist creation and replay, the clean hosted Windows build and Linux fixture checks.
See [policy review](oauth-scope-review.md) before any public deployment.
