# Educational Video Curator MCP

This change brings the Java 21 domain slice of the existing implementation into the repository.
Its code and unit tests cover YouTube identifier normalization, metadata ranking, and constrained
playlist selection. The private course documents and local runtime state stay outside the repository.

## Check this slice

Install JDK 21 and set JAVA_HOME. Run the Maven wrapper from the project root:

    ./mvnw -Dspring-boot.repackage.skip=true verify spotless:check

On Windows use mvnw.cmd with the same arguments. Fixture CI runs this build and a source secret
scan. The provider, database, MCP application, and full skill and knowledge validation belong to
later integration changes.

The source for this import is the retained integration snapshot in
[closed PR #4](https://github.com/htserhsluk/youtube-mcp-server/pull/4). The imported files keep
their license attribution. [Issue #2](https://github.com/htserhsluk/youtube-mcp-server/issues/2)
tracks ranking and playlist verification. [Issue #3](https://github.com/htserhsluk/youtube-mcp-server/issues/3)
tracks Windows reproduction and release evidence.
