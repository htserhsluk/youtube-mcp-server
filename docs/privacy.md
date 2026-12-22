# Local privacy and access notice

This is a local educational application. It uses YouTube API Services in live mode.
See [YouTube Terms of Service](https://www.youtube.com/t/terms) and the
[Google Privacy Policy](https://policies.google.com/privacy). Use implies agreement
to the YouTube terms. Review your MCP host's data retention and sharing settings
before connecting. Fixture mode uses synthetic records and needs no Google login.

## What the application handles

The server reads public video and channel metadata, your channel identity and bounded
samples of likes, subscriptions and owned playlists for recommendations and comparisons.
It cannot read watch history or infer viewing dates from publication. It returns metadata
and results to your chosen MCP host, which may send them to its model provider.
The local client creates private playlists and adds items only after exact CLI approval.
The separate scheduled check uses a dedicated read-only grant to check the expected channel.
Its protected GitHub environment stores client credentials, a refresh grant and the
expected channel ID. The check reports status and quota counts only.

## Storage and deletion

Windows protects interactive credentials with DPAPI. Metadata cache entries last up to
five minutes. PostgreSQL stores account-bound drafts, approval records, write outcomes
and quota accounting. Initial drafts expire after 30 minutes. Cleanup runs at startup
and hourly while running, removing expired proposals and retained drafts at seven days.
When the machine is offline, deletion waits for the next cleanup. A backup, external
host history or separately exported result needs its own retention controls.

Use the [local commands](google-cloud-setup.md) to delete account data or disconnect.
For an unreadable credential, use delete-account-data with the exact channel ID.
Check the reported revocation result. You can also revoke access from
[Google account permissions](https://security.google.com/settings/security/permissions).
Remove local data separately if you revoke through Google. Deleting local records leaves
YouTube playlists intact. Manage remote playlists through YouTube. To retire scheduled
access, disable the opt-in variable, remove its environment secrets and revoke the grant.
For privacy concerns, contact the repository owner privately. Keep credentials and account
data out of public issues. See the [policy review](oauth-scope-review.md) before distribution.
