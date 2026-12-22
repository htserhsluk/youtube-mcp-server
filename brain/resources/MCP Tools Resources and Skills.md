---
type: research
status: distilled
author: Codex
reviewed: 2026-10-31
requirements: [SK-05, SE-7]
source_urls: ["https://docs.spring.io/spring-ai/reference/1.1/api/mcp/mcp-server-boot-starter-docs.html"]
---
# MCP Tools Resources and Skills
## Question and finding
Tools execute typed operations. Resources expose contextual information. Filesystem Agent Skills describe workflows and are not automatically discovered as MCP tools. Publish real resources and test reads.
## Implementation consequence
Use this finding in the linked requirements and the corresponding ADR. Validate behavior with
synthetic examples and retain failures in docs/defects.md. External documentation is distinguished
from client mandates and handbook design choices; no original source author is inferred.
## Open evidence
Human review, actual Google project limits and live account acceptance remain pending.
## Related knowledge
[[Codex Project Boundaries]] · [[CI Fixture Isolation]] · [[Project Map]]

## Current verification
[Issue #26](https://github.com/htserhsluk/youtube-mcp-server/issues/26) and [PR #20](https://github.com/htserhsluk/youtube-mcp-server/pull/20). See [[Project Map]] for the verification route.
