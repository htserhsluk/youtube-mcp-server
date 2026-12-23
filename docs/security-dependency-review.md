# Dependency review — completion remediation

Generate a CycloneDX BOM with the pinned plugin and run scripts/dependency_audit.py. It submits only public Maven package coordinates/versions to OSV and fails on unresolved findings or network errors. Gitleaks 8.30.1 is checksum-verified by install-quality-tools.ps1. Its one scoped ignore is prose in the original extracted handbook, not a credential; generated/private tool folders are excluded from source scans. Release contents must be scanned separately.

The original Boot 3.5.7 dependency tree had advisory matches. Boot 3.5.16 and explicit Jackson 2.21.7, Logback 1.5.34, Log4j 2.25.5, PostgreSQL driver 42.7.12 replace affected versions while retaining Spring AI 1.1.8. See current generated inventory for transitive versions.

GHSA-8jxr-pr72-r468 concerns DNS rebinding of an HTTP MCP server. The shipped server has web-application-type none and stdio true, no web MCP starter. The advisory also explicitly identifies Spring AI as a protected configuration. The scan retains a not-affected disposition only while those transport conditions hold; a remote transport change reopens it. Independent human review of this applicability decision remains required, not silently preapproved.

Source: https://github.com/modelcontextprotocol/java-sdk/security/advisories/GHSA-8jxr-pr72-r468 . OSV API: https://google.github.io/osv.dev/api/ . This is a dated known-advisory review, not a claim of vulnerability-free code. Refresh before release and triage every new finding with evidence; no blanket allowlist.

## Spring Boot HTTP request matchers

[Spring's advisory for CVE-2026-59414](https://spring.io/security/cve-2026-59414/)
includes 3.5.16. The correction for the 3.5 line is 3.5.18 under enterprise
support. This repository still uses 3.5.16. The [OSV match](https://github.com/advisories/GHSA-qrf8-rpgm-gx6r)
remains visible in the report. The concern involves authorization using
EndpointRequest or PathRequest. Neither is part of this stdio application.

The maintainer accepted a limited applicability assessment for the c9f310b
application code built locally on Windows with Java 21. The inspected executable
contains 64 nested libraries and 40 application classes. No Spring Web or Spring
Security library or application matcher reference was found. The packaged
configuration disables web mode and activates stdio. Independent review remains
pending. This assessment does not cover another application or a web deployment.

Run the quality build first, generate the BOM, then run the audit against the
same target/curator.jar. The [scope check](../scripts/advisory_scope.py)
requires the exact component, version and advisory. It fingerprints the names
and bytes of every library, application class and resource in the two Boot
runtime directories. A differing compiler or resource encoding can trigger
reassessment. Never refresh those digests automatically. Check the updated
inventory, code and transport and seek a patched release before extending
the decision. The release gate checks the whole JAR digest against the audit.
Other advisories are assessed separately.

### Reassessment for PR 38

The maintainer accepted the updated Windows Java 21 stdio build at
[9aafffd](https://github.com/htserhsluk/youtube-mcp-server/commit/9aafffd6afb2ce887db582245754be714f828958).
Comparing the package against the previously reviewed d39eeb4 build identified
only AdminCli.class and WindowsTokenVault.class as changed. All library bytes
and configuration resources matched. The application class scan again found
no affected matcher or Spring Security references. The prior class digest
rejected the rebuilt package before reassessment.

The [scope check](../scripts/advisory_scope.py) now accepts only the updated
runtime digests. The version, advisory, transport and reference checks remain
unchanged. This decision covers the reviewed runtime only. Independent review
remains pending.
