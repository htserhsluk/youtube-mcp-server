---
type: research
status: distilled
author: Codex
reviewed: 2026-10-31
requirements: [FR-1, FR-2]
source_urls: ["handbook:chapter-9"]
---
# TF-IDF and Cosine Similarity
## Question and finding
Use a shared seed-plus-candidate corpus, smoothed IDF log((N+1)/(df+1))+1, normalized term frequency, and cosine with zero for empty vectors. Stable ties sort by ID. Missing tags must not imply perfect agreement. Weight text, tags, category, duration and language with documented constants.
## Implementation consequence
Use this finding in the linked requirements and the corresponding ADR. Validate behavior with
synthetic examples and retain failures in docs/defects.md. External documentation is distinguished
from client mandates and handbook design choices; no original source author is inferred.
## Open evidence
Human review, actual Google project limits and live account acceptance remain pending.
## Related knowledge
[[Codex Project Boundaries]] · [[CI Fixture Isolation]] · [[Project Map]]

## Current verification
[Issue #2](https://github.com/htserhsluk/youtube-mcp-server/issues/2) and [PR #7](https://github.com/htserhsluk/youtube-mcp-server/pull/7). See [[Project Map]] for the verification route.

## Requirement links

- AC-01, FR-1, FR-1.1, FR-1.2, FR-1.3, FR-1.4, FR-1.5 -> [Issue #2](https://github.com/htserhsluk/youtube-mcp-server/issues/2) and [PR #13](https://github.com/htserhsluk/youtube-mcp-server/pull/13)
- FR-1.6, FR-1.7 -> [Issue #2](https://github.com/htserhsluk/youtube-mcp-server/issues/2) and [PR #7](https://github.com/htserhsluk/youtube-mcp-server/pull/7)
- NFR-02, TQ-1 -> [Issue #1](https://github.com/htserhsluk/youtube-mcp-server/issues/1) and [PR #13](https://github.com/htserhsluk/youtube-mcp-server/pull/13)
- NFR-03 -> [Issue #1](https://github.com/htserhsluk/youtube-mcp-server/issues/1) and [PR #14](https://github.com/htserhsluk/youtube-mcp-server/pull/14)
