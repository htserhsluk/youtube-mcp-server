# Solo portfolio fixture prerelease

The scope of v0.1.0-fixture.1 is a source distribution of the synthetic demo.
Use the GitHub source ZIP, extract it to a short local path, then follow the
[Windows startup instructions](../README.md#run-the-fixture-server-on-windows).
Build locally. The GitHub source ZIP contains no prebuilt server. No Google
sign-in or YouTube write is needed. A successful smoke run initializes MCP,
discovers the tools and calls a read-only tool. Keep the database running while
using the server.

## Release checks

1. On the candidate with a clean worktree, run the local quality pipeline,
   dependency audit, package and extraction checks following the
   [Windows checks](setup-windows.md). Require a passing
   `python scripts/release_gate.py` and validate source coverage with
   `python scripts/validate_traceability.py --source-dir ..` on the maintainer
   checkout with the original private references.
2. Check the fixture workflow on the PR. Linux must pass the suite and produce
   one review archive. Windows must build from a fresh checkout and start both
   its own build and the extracted Linux package against native PostgreSQL.
   Verify the producer SHA-256 before extraction and the internal manifest.
3. Verify the merged main tree matches the tested source, scan the merged
   history for secrets and record the run link and target commit in the GitHub
   prerelease. Never attach the local review package or credentials.

These checks establish a reproducible demo. The [ranking cases](ranking-review.md)
measure four simple synthetic examples. They cannot predict the instructional
quality or order of live recommendations. See [live observations](evidence/solo-acceptance.md)
for a separate owner-authorized test. Public live use still needs policy review.
The [academic audit](acceptance-status.md) keeps its original criteria, including
independent participation and historical reviews. Its final gate stays separate.

## Follow a design decision through the code

What if a search runs out of quota after the server reserves general units?
The [quota note](../brain/resources/Quota%20Buckets%20and%20Reservation.md)
explains why the budgets are separate. [ADR 0007](adr/0007.md) requires reserving
the whole operation before contacting the provider.
[QuotaService.reserve](../src/main/java/org/example/videocurator/quota/QuotaService.java)
reserves both buckets in one transaction.
[QuotaIT](../src/test/java/org/example/videocurator/quota/QuotaIT.java)
exhausts search capacity and checks that failure rolls back the general
reservation. This protects a later operation that only needs general units.
