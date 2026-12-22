# Use with an existing MCP client

The project provides no custom chat interface. Use an existing host that launches stdio MCP servers.
Configure a command equivalent to:

```json
{
  "mcpServers": {
    "educational-video-curator": {
      "command": "powershell.exe",
      "args": ["-NoProfile", "-File", "C:\\absolute\\project\\scripts\\start-mcp.ps1", "-Mode", "fixture"]
    }
  }
}
```

Replace the absolute path locally; each host's import/configuration mechanism may differ. The launcher
loads the ignored local DB credential and starts the JAR without printing a banner. Start PostgreSQL first.
Default fixture mode is safe for rehearsal and uses only fictional IDs. `FIXTURE0001` and `@ExampleMath`
are example fixture inputs, not real video/channel identities. Every response labels fixture status.

Discover ten tools and five resources. Ask for a metadata overview, similar videos/channels, personal
recommendations and source-aware analysis. The personal results in fixture mode are synthetic.

Ask: `Make a 2-hour English playlist on Fourier transforms, maximum 20 minutes per video`.
The tool returns a private immutable proposal, ordered items, actual runtime, shortfall and fingerprint.
Review every material field. If you want to proceed, run the approval CLI yourself in a terminal:

```powershell
.\scripts\admin.ps1 -Mode fixture approve YOUR_DRAFT_UUID
```

The fixture approval demonstrates the real grant logic but does not authorize any live YouTube write.
Then ask the host to commit that draft ID. A successful fixture result has no real playlist URL.
Live authorization and approval use `-Mode live`; see [Google setup](google-cloud-setup.md).

The commit tool never accepts `confirmed=true` as consent. A replay of CREATED returns the saved
result. PARTIAL/NEEDS_MANUAL_REVIEW are not completed playlists; do not blindly retry them.
For an interrupted attempt, inspect `get_playlist_draft` and the YouTube account directly.
Stop other writers before attempting recovery. From a terminal, use `repair DRAFT_ID` for a known
partial playlist only when the existing remote order is an exact prefix of the approved draft.
Review and type the fresh repair fingerprint yourself. For an unknown creation or divergent order,
inspect the account and use `resolve DRAFT_ID` to record manual reconciliation. Use the same
`-Mode` as the draft. See [recovery and retention](maintenance.md).

## Install and invoke the project skills

In Codex, open the `youtube-intelligence-mcp` directory as the project and start a new session.
The checked-out `.agents/skills` directory provides all five project skills. Invoke the product skill
explicitly with `$video-to-playlist` and a seed URL or ID after configuring the MCP server above.
For other hosts with Agent Skills support, import each whole skill directory using that host's
project skill location. Keep the repository available so the skill can read its examples and
the `brain` vault. [OpenAI's repository skill setup](https://developers.openai.com/blog/skills-agents-sdk).

To rehearse, invoke `$video-to-playlist` with `FIXTURE0001`. Review its proposed seed topic and
give your target runtime, per-video maximum, language and item cap. Inspect every ordered item,
then follow the fixture approval step above. Confirm the final response distinguishes proposed
items from confirmed items and analyzes the confirmed items against the seed topic.

A host without Agent Skills import can use the MCP prompt `video_to_playlist_guidance` for a
guided tool sequence where it supports MCP prompts. Run a separate chosen-host evaluation
before claiming the five project skills executed through that host.

## Troubleshooting prompt verification

If the host lists tools and resources but has no prompt actions, check server
support separately. Run `python tests/mcp/smoke.py` from the built fixture
checkout with its database settings. For a dedicated fixture launcher use
`smoke(command=[...])` from that module with the actual fixture command and
arguments. Use the same database port and network permissions as the host.
A refusal during initialization means no prompt request ran. Check PostgreSQL
readiness and loopback access before changing the server or OAuth settings.

A passing probe requires `prompts/list` to advertise `video_to_playlist_guidance`
and `prompts/get` to return the approval instruction. Record native host actions
and [separate protocol observations](evidence/solo-gates.md) independently.
