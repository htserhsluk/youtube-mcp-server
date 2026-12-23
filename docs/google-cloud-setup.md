# Google authorization

Read the [privacy and access notice](privacy.md) before enabling live mode.

1. In one Google Cloud project enable **YouTube Data API v3**. Do not create extra projects for quota.
2. Configure the OAuth consent application and add your dedicated demo account as a test user where
   required. Create an OAuth client of type **Desktop app**.
3. Download its client JSON to a private directory outside this repository. Ensure the Google account
   has a usable YouTube channel. Check the project's actual quota limits and remaining usage.
4. In your own terminal set `GOOGLE_CLIENT_FILE` to that local JSON path and `CURATOR_PROFILE` to a
   simple local profile name, then run:

```powershell
$env:GOOGLE_CLIENT_FILE = 'C:\your-private-directory\desktop-client.json'
$env:CURATOR_PROFILE = 'local-user'
.\scripts\admin.ps1 -Mode live auth login
.\scripts\admin.ps1 -Mode live auth status
```

The login opens Google's own consent page. It uses a temporary loopback callback with state and
PKCE, then verifies the channel within quota. Refresh credentials are stored encrypted by Windows
DPAPI CurrentUser under LOCALAPPDATA/EducationalVideoCurator. Existing credentials are retained if
repeat consent provides no refresh token. No tokens enter the project database or MCP arguments.

Scope: youtube.force-ssl is needed for this product's authorized reads and playlist insert operations.
For an external OAuth app in Testing mode, refresh credentials can expire after seven days.
If the server reports AUTH_EXPIRED_OR_REVOKED, run the local interactive `auth login` command
again and restart the MCP server so it loads the verified replacement credential.
The installed desktop client is public; its client-secret field is not treated as a confidential server key.

Configure the MCP host to launch the script with `-Mode live` and the same profile and DB environment.
Start with read-only tools. For writes, review the exact proposal and run:

```powershell
.\scripts\admin.ps1 -Mode live approve YOUR_DRAFT_UUID
```

Type the complete displayed approval fingerprint yourself. Approval alone does not create a playlist;
the host then invokes commit_playlist. Live writes are not performed by setup or tests automatically.
Record the actual result and quota cost in a sanitized demo report only after success.

Disconnect with `admin.ps1 -Mode live auth logout` (interactive confirmation). This requests revocation and removes local credentials and accessible account drafts. `delete-data` deletes local account data while retaining the grant;
it does not delete remote playlists. `cleanup` removes expired uncommitted proposals.

Official references: [desktop OAuth](https://developers.google.com/identity/protocols/oauth2/native-app),
[quota costs](https://developers.google.com/youtube/data/determine_quota_cost),
[playlist-item insert scopes](https://developers.google.com/youtube/v3/docs/playlistItems/insert).

## Disconnect clarification

Logout attempts local removal even when Google revocation fails. The command reports local removal and remote revocation separately and exits with code 1 if revocation remains unconfirmed. Restart running MCP after login/logout. For unreadable vaults use interactive delete-account-data with the exact channel ID. Do not send client JSON or tokens to any agent. The 16-day plan schedules Google setup early; GitHub credentials do not authorize Google consent.

## Separate interactive and scheduled clients

Use two distinct Desktop clients within the same Google Cloud project. Curator Interactive
is the local Windows client for personal discovery and approved writes. Select its downloaded
JSON explicitly when setting GOOGLE_CLIENT_FILE. Do not assume an older desktop-client.json
belongs to this project. A 403 on a different app name means the client and tester list
need checking before consenting. Never disable the test-user restriction to fix a mismatch.

The [dedicated scheduled client](ci-local.md) uses only youtube.readonly. Its protected
environment holds a distinct grant. Never give that workflow the interactive token. An
expired interactive grant requires auth login with the intended client and a server restart.
See [current verification](evidence/solo-acceptance.md) for scope and limitations.

## Incomplete logout

Check each outcome before retiring a profile. The CLI reports the vault result
before attempting draft deletion. A successful remote revocation can coexist
with a failed local cleanup. Exit 1 means at least one step is unconfirmed.

If the account could not be identified or draft deletion failed, stop the
server. Check database availability and local approval storage permissions.
Use the interactive `delete-account-data` command with the exact channel ID
and confirm the deletion locally. Never put the ID or terminal transcript
in a public issue. If remote revocation was unconfirmed, check the grant
in Google account settings separately. See the [restore procedure](maintenance.md#restoring-account-data).
