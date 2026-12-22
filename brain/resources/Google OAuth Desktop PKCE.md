---
type: research
status: distilled
author: Codex
reviewed: 2026-10-31
requirements: [FR-3, FR-5]
source_urls: ["https://developers.google.com/identity/protocols/oauth2/native-app"]
---
# Google OAuth Desktop PKCE
## Question and finding
Installed applications are public clients. Use an ephemeral loopback receiver, unpredictable state, S256 PKCE and browser consent. Keep refresh credentials in Windows-protected storage, separate from model arguments.
## Implementation consequence
Use this finding in the linked requirements and the corresponding ADR. Validate behavior with
synthetic examples and retain failures in docs/defects.md. External documentation is distinguished
from client mandates and handbook design choices; no original source author is inferred.
## Open evidence
Human review, actual Google project limits and live account acceptance remain pending.
## Related knowledge
[[Codex Project Boundaries]] · [[CI Fixture Isolation]] · [[Project Map]]

## Current verification
[Issue #3](https://github.com/htserhsluk/youtube-mcp-server/issues/3) and [PR #10](https://github.com/htserhsluk/youtube-mcp-server/pull/10). See [[Project Map]] for the verification route.

## Requirement links

- AC-08, AUTH-05 -> [Issue #3](https://github.com/htserhsluk/youtube-mcp-server/issues/3) and [PR #15](https://github.com/htserhsluk/youtube-mcp-server/pull/15)
- AUTH-01, AUTH-02, AUTH-03, AUTH-06 -> [Issue #3](https://github.com/htserhsluk/youtube-mcp-server/issues/3) and [PR #10](https://github.com/htserhsluk/youtube-mcp-server/pull/10)
- AUTH-04 -> [Issue #3](https://github.com/htserhsluk/youtube-mcp-server/issues/3) and [PR #11](https://github.com/htserhsluk/youtube-mcp-server/pull/11)
- NFR-01 -> [Issue #1](https://github.com/htserhsluk/youtube-mcp-server/issues/1) and [PR #15](https://github.com/htserhsluk/youtube-mcp-server/pull/15)
- NFR-07 -> [Issue #3](https://github.com/htserhsluk/youtube-mcp-server/issues/3) and [PR #12](https://github.com/htserhsluk/youtube-mcp-server/pull/12)
