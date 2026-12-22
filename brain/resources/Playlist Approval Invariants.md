---
type: research
status: distilled
author: Codex
reviewed: 2026-10-31
requirements: [FR-5]
source_urls: ["handbook:chapters-14-and-56"]
---
# Playlist Approval Invariants
## Question and finding
Persist immutable ordered proposals and canonical SHA-256 digests. Bind one-time approval to account, digest and expiry. Claim creation rights atomically before remote mutation. Journal intent before every write. Ambiguous remote responses require review, never blind retry.
## Implementation consequence
Use this finding in the linked requirements and the corresponding ADR. Validate behavior with
synthetic examples and retain failures in docs/defects.md. External documentation is distinguished
from client mandates and handbook design choices; no original source author is inferred.
## Open evidence
Human review, actual Google project limits and live account acceptance remain pending.
## Related knowledge
[[Codex Project Boundaries]] · [[CI Fixture Isolation]] · [[Project Map]]

## Current verification
[Issue #25](https://github.com/htserhsluk/youtube-mcp-server/issues/25) and [PR #27](https://github.com/htserhsluk/youtube-mcp-server/pull/27). See [[Project Map]] for the verification route.

## Requirement links

- AC-05, FR-5.12, FR-5.13 -> [Issue #1](https://github.com/htserhsluk/youtube-mcp-server/issues/1) and [PR #15](https://github.com/htserhsluk/youtube-mcp-server/pull/15)
- AC-06, FR-5.18, FR-5.19, FR-5.20, FR-5.21, FR-5.25, FR-5.27, NFR-05 -> [Issue #2](https://github.com/htserhsluk/youtube-mcp-server/issues/2) and [PR #13](https://github.com/htserhsluk/youtube-mcp-server/pull/13)
- FR-5, FR-5.22, FR-5.24, FR-5.26 -> [Issue #2](https://github.com/htserhsluk/youtube-mcp-server/issues/2) and [PR #15](https://github.com/htserhsluk/youtube-mcp-server/pull/15)
- FR-5.1, FR-5.6, FR-5.8, FR-5.9, FR-5.10, FR-5.16, FR-5.17 -> [Issue #1](https://github.com/htserhsluk/youtube-mcp-server/issues/1) and [PR #13](https://github.com/htserhsluk/youtube-mcp-server/pull/13)
- FR-5.2, FR-5.3, FR-5.4, FR-5.5, FR-5.7 -> [Issue #1](https://github.com/htserhsluk/youtube-mcp-server/issues/1) and [PR #7](https://github.com/htserhsluk/youtube-mcp-server/pull/7)
- FR-5.11, FR-5.14 -> [Issue #1](https://github.com/htserhsluk/youtube-mcp-server/issues/1) and [PR #12](https://github.com/htserhsluk/youtube-mcp-server/pull/12)
- FR-5.15 -> [Issue #25](https://github.com/htserhsluk/youtube-mcp-server/issues/25) and [PR #27](https://github.com/htserhsluk/youtube-mcp-server/pull/27)
- FR-5.23 -> [Issue #2](https://github.com/htserhsluk/youtube-mcp-server/issues/2) and [PR #14](https://github.com/htserhsluk/youtube-mcp-server/pull/14)
- SK-05 -> [Issue #26](https://github.com/htserhsluk/youtube-mcp-server/issues/26) and [PR #20](https://github.com/htserhsluk/youtube-mcp-server/pull/20)
