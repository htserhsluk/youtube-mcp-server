# Educational Video Curator MCP

The Java 21 server provides YouTube discovery, recommendations, engagement analytics and
playlist planning over MCP stdio. The fixture mode uses synthetic data and connects to a local
PostgreSQL database. See [MCP API](docs/mcp-api.md) for tools and response contracts.

## Run the fixture server on Windows

Install JDK 21, Docker Desktop with Linux containers, and Python 3. Set JAVA_HOME to the JDK 21
directory, then run these commands from the project directory:

    .\scripts\start-db.ps1
    .\scripts\build.ps1
    python tests/mcp/smoke.py

Run .\scripts\start-mcp.ps1 -Mode fixture as the stdio command configured in your MCP host.
The fixture smoke test initializes the packaged server and invokes a read-only MCP tool. See
[Windows setup and reproducibility](docs/setup-windows.md) for the full local check, candidate
archive verification, and the evidence to record on a second machine.

PR CI uses a disposable database and synthetic fixtures. The source import comes from the
retained [existing implementation](https://github.com/htserhsluk/youtube-mcp-server/pull/4).
