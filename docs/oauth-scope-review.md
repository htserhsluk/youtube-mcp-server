# Technical review for solo maintenance

Checked 9 December 2026 against the official
[installed app flow](https://developers.google.com/identity/protocols/oauth2/native-app),
[channels](https://developers.google.com/youtube/v3/docs/channels/list),
[subscriptions](https://developers.google.com/youtube/v3/docs/subscriptions/list),
[videos](https://developers.google.com/youtube/v3/docs/videos/list),
[playlist insertion](https://developers.google.com/youtube/v3/docs/playlists/insert)
and [playlist item insertion](https://developers.google.com/youtube/v3/docs/playlistItems/insert).
Interactive access requires a grant supporting both inserts. The scheduled read checks
the exact read-only scope before channel lookup. The two clients use separate grants.

## Distribution blockers

[Developer Policies, III.E and III.L](https://developers.google.com/youtube/terms/developer-policies)
and the [policy guide](https://developers.google.com/youtube/terms/developer-policies-guide)
restrict new metrics derived from API data. Confirm the treatment of locally computed
similarity scores, personalization and collection aggregates before offering this as
a public service. No audited analytics exception is documented. Attribution alone
does not establish permission. Seek clarification or an approved scope change before
distributing affected workflows. Review disclosure, external host storage and offline
deletion, including backups and revocation outside the client. A successful API call
does not supply compliance sign-off. The [local notice](privacy.md) records current behavior.

# OAuth scope review — 2026-11-02

Public search, channels and ID video lookup do not inherently need user delegation; this implementation uses the selected authorized profile for one consistent identity boundary. The initial build does not add a separate API-key credential surface.

| Operation | User delegation | Scope decision |
|---|---|---|
| videos.list(myRating=like) | Required | youtube.force-ssl supports the unified workflow |
| subscriptions.list(mine=true) | Required | same selected profile |
| playlists.list(mine=true), private playlistItems.list | Required for private account data | same selected profile |
| playlists.insert, playlistItems.insert | Required | youtube.readonly cannot authorize writes; youtube.force-ssl is an explicitly supported insert scope |
| channels.list(mine=true) | Required | verifies selected channel before write |

Do not request youtubepartner or unrelated account/email scopes. A separate read-only product would use narrower consent, but the required product includes approved writes. Desktop client secret is not a confidential server credential. Human reviewer must verify the current method pages before live use; document any changed scopes as an ADR and re-consent.

Sources: https://developers.google.com/identity/protocols/oauth2/native-app and https://developers.google.com/youtube/v3/docs/playlistItems/insert ; method index https://developers.google.com/youtube/v3/docs/ . Policies: https://developers.google.com/youtube/terms/developer-policies . Current compliance review is still a release gate; this technical table is not legal signoff.

## Solo distribution review

The current [playlist creation](https://developers.google.com/youtube/data/reference/rest/v3/playlists/insert)
and [item insertion](https://developers.google.com/youtube/data/reference/rest/v3/playlistItems/insert)
methods list youtube.force-ssl. The dedicated scheduled reader enforces
youtube.readonly and rejects a broader grant. Neither credential belongs in source.

[Developer policies](https://developers.google.com/youtube/terms/developer-policies)
III.E.4 and III.L affect live deployment. Ranking and analytics calculate new
scores and statistics from API data. No applicable audited-developer permission
has been established. Keep the distributed demo on synthetic data. Before live
distribution obtain a determination covering these calculations or remove the
affected live outputs and reassess the requirements.

The owner confirmed local deletion and remote playlist retention in the
[disconnect check](evidence/solo-gates.md). That exercise covers local logout.
It does not prove timely cleanup of backups or offline installations after
external revocation. Before wider distribution, document deletion ownership and
verify the applicable revocation deadlines, including the seven-day account
deletion case, across retained copies. Keep policy signoff open.
