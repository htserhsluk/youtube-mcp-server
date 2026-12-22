# Verification on 9 December 2026

The session date differs from the execution machine clock and the displayed hosted log dates.
Use the commit hashes and linked run IDs for provenance. No timestamps have been rewritten.

## Clean hosted runs

[PR 31](https://github.com/htserhsluk/youtube-mcp-server/pull/31) merged as 5c3b5f7. The [Windows job](https://github.com/htserhsluk/youtube-mcp-server/actions/runs/51091001316/job/157760699995)
built c01e446 on Windows Server 2025 with Temurin 21, passed 60 unit tests without skips,
and launched the PowerShell server against a temporary native PostgreSQL cluster.
Initialization, tool discovery and the read-only quota call passed. Windows JAR SHA-256
was `BF354A8F2E16211AC8C0E95E4EBCD73FD9DB3B399DA353119D22220AD7593A80`.
The [Linux job](https://github.com/htserhsluk/youtube-mcp-server/actions/runs/51091001316/job/157760701433)
ran the Java suite including 32 integration tests and 21 Python checks. A separate
interactive desktop archive walkthrough remains unverified.

## Live Windows run

Codex Desktop drove an isolated stdio client with the Java 21 server and local PostgreSQL.
The tested JAR SHA-256 was `0487E76D1C3D62782ED09FA984F3C9CC7B06D8816B66D844FBD2EADE51E342F0`,
built from 354f753. There were no changes to src/main or pom.xml through 5c3b5f7.
The expired grant returned AUTH_EXPIRED_OR_REVOKED. A mismatched earlier client was
denied, then the owner authorized the separate Curator Interactive desktop client.
The following calls returned fixture=false. No collection contents or account identifiers
are included here.

| Requirement | Scenario and result |
|---|---|
| FR-1 | Metadata overview of a calculus seed followed by four ranked matches. Top score 0.476. |
| FR-2 | A public channel handle returned three similar channels. |
| FR-3 | The authorized sample returned three recommendations. |
| FR-4 | Engagement analysis returned a comparison for two adjacent monthly intervals. |
| FR-5 | Owner confirmed English, a 2100-second ceiling, at most three videos of 1260 seconds each. Ordered draft displayed before human console approval. The private commit reached CREATED with three confirmed items totaling 1880 seconds, a 220-second shortfall. Ordered IDs matched. Repeating the retained commit returned the identical recorded result. |

The original seed was absent. The sequence covers integration, a derivative perspective and
higher derivatives. It is a topical selection, without a guaranteed prerequisite order.
The [manual dedicated check](https://github.com/htserhsluk/youtube-mcp-server/actions/runs/51088666573) passed with one general read
and no searches. Its event type was workflow_dispatch. Cron evidence remains separate.
The local archive for 354f753 passed 213 file checks and the extracted launcher smoke test.
A redacted Gitleaks history scan of origin/main through 5c3b5f7 reported no findings.
These observations do not supply historical stage signoff, independent authorship or policy approval.

## Cross-machine fixture reproduction

[PR 33](https://github.com/htserhsluk/youtube-mcp-server/pull/33) at d619c27
merged with an identical file tree at acb924e.
[Linux](https://github.com/htserhsluk/youtube-mcp-server/actions/runs/51154224819/job/157982458644)
passed 60 unit, 32 integration and 26 offline tests and exercised a packaged read.
[Windows](https://github.com/htserhsluk/youtube-mcp-server/actions/runs/51154224819/job/157983649491)
passed 60 unit tests on its own checkout and started both its own build and the Linux
archive against native PostgreSQL. The archive matched the producer SHA-256
`d4044e4da50e7ba267bda86567d64d3e3b4a6afdfe707c5bf8a696d5f8482b5b`.
Windows verified 219 files and completed a read-only MCP call from extraction.
This demonstrates automated portability. The original three-person reproduction
requirement remains open. The [regression list](../defects.md) tracks original
observations separately from these reruns.
