---
type: research
status: distilled
author: Codex
reviewed: 2026-10-31
requirements: [NFR-05]
source_urls: ["handbook:chapters-6-and-56"]
---
# Postgres Crash Recovery
## Question and finding
A local SQL transaction cannot roll back a remote YouTube write. Lock state only for short local transitions. Persist remote identifiers and item progress. Concurrent commits must not both create. Leave ambiguous attempts visible after restart.
## Implementation consequence
Use this finding in the linked requirements and the corresponding ADR. Validate behavior with
synthetic examples and retain failures in docs/defects.md. External documentation is distinguished
from client mandates and handbook design choices; no original source author is inferred.
## Open evidence
Human review, actual Google project limits and live account acceptance remain pending.
## Related knowledge
[[Codex Project Boundaries]] · [[CI Fixture Isolation]] · [[Project Map]]

## Current verification
[Issue #2](https://github.com/htserhsluk/youtube-mcp-server/issues/2) and [PR #12](https://github.com/htserhsluk/youtube-mcp-server/pull/12). See [[Project Map]] for the verification route.

## Requirement links

- AC-07 -> [Issue #2](https://github.com/htserhsluk/youtube-mcp-server/issues/2) and [PR #15](https://github.com/htserhsluk/youtube-mcp-server/pull/15)
- DATA-01, DATA-02, DATA-07 -> [Issue #3](https://github.com/htserhsluk/youtube-mcp-server/issues/3) and [PR #12](https://github.com/htserhsluk/youtube-mcp-server/pull/12)
- DATA-03 -> [Issue #3](https://github.com/htserhsluk/youtube-mcp-server/issues/3) and [PR #11](https://github.com/htserhsluk/youtube-mcp-server/pull/11)
- DATA-04 -> [Issue #3](https://github.com/htserhsluk/youtube-mcp-server/issues/3) and [PR #13](https://github.com/htserhsluk/youtube-mcp-server/pull/13)
- DATA-05 -> [Issue #3](https://github.com/htserhsluk/youtube-mcp-server/issues/3) and [PR #15](https://github.com/htserhsluk/youtube-mcp-server/pull/15)
- DATA-06 -> [Issue #25](https://github.com/htserhsluk/youtube-mcp-server/issues/25) and [PR #27](https://github.com/htserhsluk/youtube-mcp-server/pull/27)
- TQ-2 -> [Issue #1](https://github.com/htserhsluk/youtube-mcp-server/issues/1) and [PR #16](https://github.com/htserhsluk/youtube-mcp-server/pull/16)
