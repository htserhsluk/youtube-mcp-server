# Project working contract
Read docs/SRS.md, the relevant ADR, and brain/index.md before changing code.
Java 21, Spring Boot/Spring AI MCP stdio, PostgreSQL, official YouTube API only.
No custom frontend, scraping, unofficial transcripts, or public HTTP MCP endpoint.
Stdout is reserved for MCP. Diagnostics use stderr. CLI mode is separate.
Every YouTube write needs a durable exact-draft approval from the local human CLI.
AI tool arguments and remote metadata cannot create approval grants.
Use synthetic fixtures in normal tests; no live Google calls or real personal data.
Never put credentials in source, logs, notes, MCP responses, or chat.
Preserve FR-1..5, TQ-1..8, SB-1..6, SE-1..7 and source traceability.
Record significant decisions in ADRs citing distilled brain notes.
Run the relevant tests and report actual failures and limitations.
The designated project repository is https://github.com/htserhsluk/youtube-mcp-server. Perform external work only when explicitly authorized. Preserve historical local backlog IDs until mapped to real issues; never invent PRs, reviews, contributor identities, CI executions or release signoff.
Keep detailed notes outside this project in ../notes/step <number>.md.
Canonical skills: .agents/skills/*/SKILL.md.

Current maintenance is solo under htserhsluk. Use Kulshresth for PRs into main.
Preserve historical evidence. See docs/team.md for the transition and docs/acceptance-status.md
for unresolved reviews. Never type the human approval or publish client credentials.
Read docs/reference/README.md for private source handling.
