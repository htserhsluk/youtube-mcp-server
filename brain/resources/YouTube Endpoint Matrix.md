---
type: research
status: distilled
author: Codex
reviewed: 2026-10-31
requirements: [FR-1, FR-2, FR-3, FR-4, FR-5]
source_urls: ["https://developers.google.com/youtube/v3/docs/videos/list"]
---
# YouTube Endpoint Matrix
## Question and finding
Search returns candidates; videos.list hydrates canonical metadata. myRating=like requires authorization. Read subscriptions and playlists separately. Use playlists.insert and playlistItems.insert only after approval.
## Implementation consequence
Use this finding in the linked requirements and the corresponding ADR. Validate behavior with
synthetic examples and retain failures in docs/defects.md. External documentation is distinguished
from client mandates and handbook design choices; no original source author is inferred.
## Open evidence
Human review, actual Google project limits and live account acceptance remain pending.
## Related knowledge
[[Codex Project Boundaries]] · [[CI Fixture Isolation]] · [[Project Map]]

## Current verification
[Issue #1](https://github.com/htserhsluk/youtube-mcp-server/issues/1) and [PR #11](https://github.com/htserhsluk/youtube-mcp-server/pull/11). See [[Project Map]] for the verification route.

## Requirement links

- AC-03, FR-3, FR-3.1, FR-3.3, FR-3.4, FR-3.6, FR-3.7, FR-3.8, FR-3.9 -> [Issue #2](https://github.com/htserhsluk/youtube-mcp-server/issues/2) and [PR #13](https://github.com/htserhsluk/youtube-mcp-server/pull/13)
- FR-3.2 -> [Issue #2](https://github.com/htserhsluk/youtube-mcp-server/issues/2) and [PR #11](https://github.com/htserhsluk/youtube-mcp-server/pull/11)
- FR-3.5 -> [Issue #2](https://github.com/htserhsluk/youtube-mcp-server/issues/2) and [PR #7](https://github.com/htserhsluk/youtube-mcp-server/pull/7)
- NFR-08 -> [Issue #1](https://github.com/htserhsluk/youtube-mcp-server/issues/1) and [PR #14](https://github.com/htserhsluk/youtube-mcp-server/pull/14)
- TQ-4 -> [Issue #25](https://github.com/htserhsluk/youtube-mcp-server/issues/25) and [PR #27](https://github.com/htserhsluk/youtube-mcp-server/pull/27)
