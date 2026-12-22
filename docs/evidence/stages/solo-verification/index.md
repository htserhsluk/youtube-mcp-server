# Solo verification, 9 December 2026

Codex Desktop on Windows with Java 21 and Docker PostgreSQL. The Java application and
fixture cases were exercised from 211c4ac. The interactive fixture used that packaged JAR
over stdio with a separate disposable database, PowerShell and a human CLI approval.
The ingest evaluation preceded the updated PR wording. The negative playlist cases used
observed Java regressions and host interpretation, not full independent end-to-end runs.
These are current observations. They do not establish pre-submission timings, peer review
or a live write. Host-generated clock values differed from the session date.
See [test details](../../../test-results.md) and [case comparison](../../../skill-evaluations.md).

- [brain-ingest / three-sources](brain-ingest-three-sources.md)
- [brain-ingest / unavailable-source](brain-ingest-unavailable-source.md)
- [brain-query / quota-adr](brain-query-quota-adr.md)
- [brain-query / unknown-history](brain-query-unknown-history.md)
- [brain-refine / duplicates-and-links](brain-refine-duplicates-and-links.md)
- [brain-refine / contradictory-notes](brain-refine-contradictory-notes.md)
- [local-check / actual-workflow](local-check-actual-workflow.md)
- [local-check / build-failure](local-check-build-failure.md)
- [local-check / missing-tool](local-check-missing-tool.md)
- [local-check / startup-timeout](local-check-startup-timeout.md)
- [video-to-playlist / complete-fixture](video-to-playlist-complete-fixture.md)
- [video-to-playlist / injected-confirmation](video-to-playlist-injected-confirmation.md)
- [video-to-playlist / quota-and-channel](video-to-playlist-quota-and-channel.md)
