---
type: research
status: distilled
author: Codex
reviewed: 2026-10-31
requirements: [SE-2, TQ-3]
source_urls: ["https://docs.spring.io/spring-ai/reference/1.1/api/mcp/mcp-server-boot-starter-docs.html"]
---
# MCP Stdio Semantics
## Question and finding
The MCP host starts a child process and negotiates the protocol. Only protocol messages belong on stdout; diagnostic logging must go to stderr. Use the maintained SDK and test initialize, discovery and invocation.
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

- IF-01, IF-05, IF-06, IF-07, IF-08 -> [Issue #1](https://github.com/htserhsluk/youtube-mcp-server/issues/1) and [PR #14](https://github.com/htserhsluk/youtube-mcp-server/pull/14)
- IF-02, IF-14 -> [Issue #1](https://github.com/htserhsluk/youtube-mcp-server/issues/1) and [PR #15](https://github.com/htserhsluk/youtube-mcp-server/pull/15)
- IF-03, IF-04 -> [Issue #25](https://github.com/htserhsluk/youtube-mcp-server/issues/25) and [PR #27](https://github.com/htserhsluk/youtube-mcp-server/pull/27)
- IF-09, IF-10 -> [Issue #3](https://github.com/htserhsluk/youtube-mcp-server/issues/3) and [PR #15](https://github.com/htserhsluk/youtube-mcp-server/pull/15)
- IF-11, IF-12 -> [Issue #1](https://github.com/htserhsluk/youtube-mcp-server/issues/1) and [PR #11](https://github.com/htserhsluk/youtube-mcp-server/pull/11)
- IF-13 -> [Issue #3](https://github.com/htserhsluk/youtube-mcp-server/issues/3) and [PR #10](https://github.com/htserhsluk/youtube-mcp-server/pull/10)
- NFR-10 -> [Issue #3](https://github.com/htserhsluk/youtube-mcp-server/issues/3) and [PR #14](https://github.com/htserhsluk/youtube-mcp-server/pull/14)
- TQ-3 -> [Issue #1](https://github.com/htserhsluk/youtube-mcp-server/issues/1) and [PR #16](https://github.com/htserhsluk/youtube-mcp-server/pull/16)
