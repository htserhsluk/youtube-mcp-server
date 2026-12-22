# Verification by candidate

On 9 December 2026 the Windows Java 21 fixture run for [211c4ac](https://github.com/htserhsluk/youtube-mcp-server/commit/211c4ac)
passed 60 unit tests, 32 integration tests and 20 Python checks. No Java failures, errors
or skips. The [hosted fixture job](https://github.com/htserhsluk/youtube-mcp-server/actions/runs/51086388334) passed on the same PR.
The full local run used scripts/local-check.ps1 with Docker PostgreSQL 16, a loopback-only
fixture database and synthetic data. Build, verify, formatting, validation of skills,
documentation and traceability, secret scanning, stdio initialization and get_quota_status
all passed. The ranking benchmark completed 100 iterations in 312.5 ms. Precision@2 was
1.0 across four author-labelled synthetic cases. External label review remains due.

The host clock generated December 22 timestamps during the December 9 session.
Raw machine times are preserved. Use commit and run identifiers to reconcile results.
See [skill cases](skill-evaluations.md) for the separate host and workflow checks.
The subsequent matrix synchronization test raised the Python count to 21.
[PR 29 fixture CI](https://github.com/htserhsluk/youtube-mcp-server/actions/runs/51088041212) passed.
[Manual dispatch](https://github.com/htserhsluk/youtube-mcp-server/actions/runs/51088666573) on c4647aa completed exactly one
general attempt, no searches and no writes. It does not establish a successful cron run.
Earlier counts below apply only to their dated builds.

# Executed verification - 3 November 2026

For the current candidate, see `target/evidence/local-check.json` or the same path inside the local
review ZIP. Its `testTotals` records exact unit and integration results from the fresh fixture run,
including failures, errors and skips. The dated counts and archived artifacts below are historical.

**47 Java tests passed, with zero failures, errors or skips.** The full local pipeline
ran clean package, verify (including PostgreSQL Testcontainers and packaged MCP), formatting,
documentation, traceability, strict skill/case schema validation, Gitleaks and MCP startup/read.
After the final CLI help-text change, package reran all 32 unit tests successfully; the 15
integration results are from the preceding full verify. [Actual cases](evidence/test-summary.json).

| Suite | Tests | Failures | Errors | Skipped |
|---|---:|---:|---:|---:|
| DomainTest | 8 | 0 | 0 | 0 |
| RankingEvaluationTest | 1 | 0 | 0 | 0 |
| MetadataCacheTest | 1 | 0 | 0 | 0 |
| OAuthLifecycleTest | 7 | 0 | 0 | 0 |
| ProviderTest | 10 | 0 | 0 | 0 |
| SemanticsTest | 3 | 0 | 0 | 0 |
| ServiceTest | 2 | 0 | 0 | 0 |
| DatabaseIT | 14 | 0 | 0 | 0 |
| McpProtocolIT | 1 | 0 | 0 | 0 |

[Local pipeline](evidence/local-check.json), [MCP protocol](evidence/mcp-protocol.json),
[startup/read smoke](evidence/smoke.json), [coordinator negative cases](evidence/local-check-negative.json),
[ranking benchmark](evidence/ranking-evaluation.json), [dependency audit](evidence/dependency-audit.json)
and [runtime BOM](evidence/bom.json) record the executed checks. The ranking cases are synthetic;
they do not replace independent relevance evaluation. Gitleaks found no leaks in its configured scope.
OSV checked 66 exact Maven components: no undispositioned known advisory; one HTTP-only MCP advisory
is retained as not applicable to stdio, with independent human review still required.

[Package verification](evidence/package-check.json) records the final archive hash and an actual
extracted PowerShell launcher probe on this machine. It is not independent-machine acceptance.
Skill schemas and coordinator checks are not real agent-host behavioral evaluations.

Google setup/consent, native credential lifecycle, live FR-1 through FR-5, personally approved
playlist creation, host skill runs, peer review, independent machines, GitHub controls/CI/history
and final signoff remain explicit gates in acceptance-evidence.json and the external plan.md.
