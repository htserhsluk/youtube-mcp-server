# Architecture
Existing AI host → SDK MCP stdio adapter → application services → pure domain algorithms.
Services depend on YouTubeProvider, quota ledger, draft store and TokenVault boundaries.
OfficialYouTubeProvider uses fixed Google API origins. FixtureYouTubeProvider never contacts Google.
PostgreSQL stores drafts, grants, write journal and quota ledger. Flyway owns versioned schema.
The separate local CLI performs Google OAuth and interactive proposal approval. MCP exposes no approval tool.
The CLI issues an exact-draft local approval record outside PostgreSQL. Commit spends that record
before any provider mutation. PostgreSQL restores alone cannot recreate spent approval. See
[ADR-0011](adr/0011.md) and the [playlist sequence](diagrams/playlist-sequence.mmd).
Windows DPAPI protects credential bytes; token material never enters tool results.
MCP runs synchronously with bounded request sizes. SQL state transitions are short transactions;
remote API operations execute outside transactions. Persist write intent before sending a mutation.
An interrupted/ambiguous write is stopped for reconciliation/manual review, not blindly retried.
Production and fixture accounts are distinct. Fixture mode is explicit and reports synthetic data.
The [entity relationship diagram](diagrams/erd.mmd) reflects the Flyway schema. The quota reservation has a composite key (id, bucket) and references its bucket by (quota_date, bucket). The write journal has a composite key (draft_id, step); an approval has one row per draft. No public listener exists except temporary OAuth loopback during consent.
