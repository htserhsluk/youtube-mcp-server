# Defect and regression log

| ID | Finding | Fix / evidence |
|---|---|---|
| D-001 | Scheme-less input produced NullPointerException from immutable Set.contains(null) | Explicit scheme-null guard; DomainTest.parsesSupportedIdsAndRejectsHostAndAmbiguousParameters |
| D-002 | Windows inherited temporary socket path broke Java selector startup | Short jdk.net.unixdomain.tmpdir; five WireMock tests passed after change; setup documentation updated |
| D-003 | Example wikilink in brain-query skill was treated as a nonexistent research citation | Replaced placeholder with plain prose; validate_docs.py passes |
| D-004 | First packaged MCP initialization timed out because headless configuration had no ObjectMapper bean | Explicit JavaTime-enabled ObjectMapper bean; protocol regression rerun required |
| D-005 | Partial date arguments were ignored when startA was absent | Require either all four dates or none; ServiceTest validates no provider call |
| D-006 | Regional language constraint was relaxed to primary language; malformed tag could index an empty split | Exact region matching and malformed-tag exclusion; DomainTest.languageRegionIsNotSilentlyRelaxedAndMalformedMetadataIsExcluded |

D-004 was subsequently verified by the passing packaged MCP test and standalone smoke probe.

[Retrospective tracking](https://github.com/htserhsluk/youtube-mcp-server/issues/28) for D-001–006 and the regressions below.
The original failures predate the current repository. Regression coverage arrived in
[domain](https://github.com/htserhsluk/youtube-mcp-server/pull/7), [service](https://github.com/htserhsluk/youtube-mcp-server/pull/13), [protocol](https://github.com/htserhsluk/youtube-mcp-server/pull/16)
and [documentation checks](https://github.com/htserhsluk/youtube-mcp-server/pull/20). See [test results](test-results.md).

| New finding | Reproduction and regression | Evidence |
|---|---|---|
| D-007 | Shortened UUID reached account lookup. ServiceTest.malformedDraftIdsFailBeforeAccountLookup now rejects it before accessing the provider. | [#25](https://github.com/htserhsluk/youtube-mcp-server/issues/25), [#27](https://github.com/htserhsluk/youtube-mcp-server/pull/27) |
| D-008 | The injection test never selected a hostile title. DatabaseIT.unapprovedAndInjectedMetadataNeverWrites asserts selection, no grant, no journal and no writes. | [#25](https://github.com/htserhsluk/youtube-mcp-server/issues/25), [#27](https://github.com/htserhsluk/youtube-mcp-server/pull/27) |
| D-009 | Process failures lacked direct coverage. test_mcp_process.py exercises early exit, missing tool, silent child, redaction and unavailable database. | [#25](https://github.com/htserhsluk/youtube-mcp-server/issues/25), [#27](https://github.com/htserhsluk/youtube-mcp-server/pull/27) |

D-010. The supplemental scanner treated the scheduled environment variable name as
a literal credential. The exact known reference in the probe is now distinguished from
a value. SourceScanTest checks near matches and a second literal in the same file.
See [regression tracking](https://github.com/htserhsluk/youtube-mcp-server/issues/28).

## Completion-audit regressions — 2026-11-02

- Credential file replacement/deletion was bypassed by cached access-token reuse: OAuthLifecycleTest.cachedTokenCannotOutliveCredentialReplacementOrDeletion.
- Failed revoke prevented local disconnect: OAuthLifecycleTest.failedRevocationStillRemovesLocalCredential.
- Planner exclusions disappeared at service boundary: DatabaseIT.retentionRemovesOldTerminalDraftsAndDiagnosticsSurviveRoundtrip.
- Partial result used proposed counts without labeling: DatabaseIT.partialReportAndHumanRepairReconcileBeforeAppending.
- Production caching absent: MetadataCacheTest and ProviderTest.cacheHitAvoidsUpstreamCharge.
- Collection pagination absent: ProviderTest.personalReadsAllSourcesWithBoundedPaginationAndTruthfulTimestamps and repeatedPaginationTokenStopsWithinBound.
- Terminal drafts had no retention limit: DatabaseIT.retentionRemovesOldTerminalDraftsAndDiagnosticsSurviveRoundtrip.
- Initial OAuth test encryption seam returned the same byte array that was then wiped; fixed the synthetic protection adapter to return a copy. This was a test defect, not a DPAPI bypass.
- Docker startup failed on a stale Windows runtime socket; preserved/recreated its run directory, with no volume deletion. Test infrastructure failures are not skipped tests.

## MCP error response regression

An unexpected service exception omitted the retry flag. A result that could not
be serialized returned plain text instead of the documented JSON error. A missing
boolean had also passed an assertion through a default value. CuratorTools now
uses the same JSON tree for text and structured results, drops failed payloads
and returns INTERNAL_ERROR with an explicit false retry flag. The
[regressions](../src/test/java/org/example/videocurator/mcp/CuratorToolsTest.java)
reproduced both defects before the fix and check that the failed serialization
does not issue a second commit. See [issue 28](https://github.com/htserhsluk/youtube-mcp-server/issues/28).

## Credential save and disconnect

A failed atomic replacement could leave a temporary credential. Logout also
printed the revocation result only after database cleanup and could return
success without a known account. [The fix](https://github.com/htserhsluk/youtube-mcp-server/commit/6b99f7b)
cleans up the individual temporary file and reports the vault result before
deletion. OAuthLifecycleTest.failedCredentialReplacementRemovesOnlyItsOwnTemporaryFile,
AdminCliTest.databaseFailureCannotHideRevocationOrClaimSuccessfulCleanup and
AdminCliTest.unknownAccountCannotBeReportedAsCleanAndFailedRevokeStillDeletesLocalData
reproduced the three problems before the fix. See [issue 3](https://github.com/htserhsluk/youtube-mcp-server/issues/3).
