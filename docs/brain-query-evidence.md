# Brain-query applied — 2026-10-31
Question: Why stdio, and what changes if we expose /mcp?
Answer: [[MCP Stdio Semantics]] defines a host-launched process and protocol-only stdout.
[[Google OAuth Desktop PKCE]] binds Google access to one locally selected credential, not remote
callers. ADR-0001 chooses that narrower local trust boundary. A hosted endpoint would need a distinct
MCP client authentication layer, user isolation and TLS; Google OAuth alone would not provide those.
[[Codex Project Boundaries]] excludes that expansion. No remote server or PR evidence is claimed.

## 2026-12-04 verification on baseline 0c24848

**Why reserve both quotas before the first API call?** [[Quota Buckets and Reservation]] describes
distinct budgets. A search can fail preflight even when the general budget has room. ADR-0007
records the decision to reserve the entire bounded operation. The quota service checks remaining
capacity for both counters in the reservation transaction, charges an attempted call against its
reservation, and returns unused capacity on settlement. The application ledger uses configured
limits and cannot establish actual Google Cloud limits or usage from other clients.

**Which videos did the user watch yesterday?** The available evidence cannot answer that question.
[[Analytics Data Semantics]] identifies which dated events support trends. Upload dates, playlist
additions, subscription timestamps, and likes cannot establish viewing history.

These two cases cover grounded reasoning and a refusal to infer unavailable history. The
[Stage 2 issue](https://github.com/htserhsluk/youtube-mcp-server/issues/5) tracks the remaining
workflow evaluations and review.
