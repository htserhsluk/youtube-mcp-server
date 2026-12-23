# Maintenance and operator recovery

Run local-check after source/dependency changes. Keep notes, traceability and regression cases current.
Review Spring AI/MCP compatibility, Google endpoint/scope/quota rules and dependency advisories before
upgrading. Re-run packaged protocol discovery after SDK updates. Do not expose this server over HTTP
without a new authorization/user-isolation architecture and ADR.

Use cleanup regularly to delete expired uncommitted drafts. Use delete-data when finished with a
profile; it deletes local proposals/grants/journals, not remote playlists or Google account activity.
Retain only necessary local evidence. Automatic and manual cleanup use the same retention rules.
Review current YouTube retention rules before use beyond coursework.

If a write is PARTIAL/NEEDS_MANUAL_REVIEW or remains CREATING after a crash, inspect its journal
and the account directly. Do not edit approvals or rerun inserts to force completion. Confirm which
remote resources exist, resolve them manually, and obtain a fresh approval for any new proposal.
Abandoned quota reservations are conservatively retained for their quota day; they do not consume
the next Pacific day's ledger. No automatic reset claims actual Google Console usage.

Use `pg_dump` for PostgreSQL backups. Keep dumps encrypted and accessible only to the local
operator. Exclude them from source, release and evidence bundles. Account deletion also requires
deleting any dumps containing that account's data. Never delete the Compose volume as a
troubleshooting shortcut. OAuth credentials are bound to Windows CurrentUser and require
reauthorization on another OS/user.

Stop the MCP server and any local administrative writers before restoring. Keep the current
`%LOCALAPPDATA%\EducationalVideoCurator-approvals` directory on Windows
(`~/EducationalVideoCurator-approvals` when `LOCALAPPDATA` is unset) outside all restore inputs.
The directory contains short-lived, exact-draft grant records. A PostgreSQL snapshot alone
cannot restore a spent grant, and a missing local record blocks playlist creation. In an OS
recovery that could roll back this directory, remove the restored directory while all writers
are stopped before starting the curator. Pending approvals then require a new draft and a new
interactive approval. A grant issued before this change also requires a new draft. Inspect
YouTube directly before planning a replacement for any draft with an uncertain outcome.

Future additions need a measured requirement: global optimizer, public metadata cache, richer
pagination, remote authenticated MCP, or additional secure OS vaults. No Redis/Kafka/Kubernetes/UI
is needed for this local assignment.

## Revised retention and recovery (ADR-0010)

The service runs cleanup at startup and hourly; run `admin.ps1 cleanup` before reusing an installation that has been offline. Expired uncommitted drafts are removed, and all draft metadata/grants/journals are deleted seven days after creation. Quota rows older than seven Pacific days are removed. Inspect unresolved writes before the seven-day deadline. Remote playlists are never deleted by cleanup. Local records removed by retention cannot be used to justify replay.

Stop all other writers before recovery. `admin.ps1 -Mode live repair DRAFT_ID` previews the known partial playlist and requires the full REPAIR fingerprint. It checks the remote list is an exact prefix, records that prefix in one transaction and appends only missing items. Confirmations from earlier attempts do not contribute to the repaired result until the remote prefix is read again. A diverged playlist or unknown create ID requires human inspection. Use `resolve DRAFT_ID` to record manual resolution without a YouTube mutation. A crash during repair stays REPAIRING and requires inspection. Never force a state with SQL. New operations require immutable drafts and approval.

On reauthorization restart the MCP process. Old processes reject changed credential generations. Logout removes local credentials even when network revocation fails, and reports the actual outcome. If the vault is unreadable, `delete-account-data CHANNEL_ID` provides an interactive orphan-data removal path. Revoke a still-active grant in Google's account settings if remote revocation was not confirmed. Keep all credentials and raw private account reports outside repository/evidence.

## Restoring account data

The solo maintainer owns the restore and deletion checks. Avoid backing up
personal drafts, OAuth vaults, approval files and private exports. A database
snapshot can contain account data even though it cannot by itself restore a
revoked local approval.

1. Keep the restored database isolated from running MCP and CLI writers.
   Check the deletion requests and retention cutoff applicable to the snapshot.
2. Run cleanup and repeat interactive account deletion for any account removed
   since the snapshot. If that history is unknown, start with a fresh database
   instead of reconnecting the old snapshot. Never restore approval files
   alongside database rows.
3. Confirm deletion before reopening access. Address retained copies and exports
   separately. Record only the check date, copy type and outcome in the operator
   log. Escalate copies that cannot be purged within the applicable deadline.

[The restore drill](evidence/solo-gates.md#disconnect-and-restore-drill)
uses disposable PostgreSQL. It cannot attest to the contents of external backups.
