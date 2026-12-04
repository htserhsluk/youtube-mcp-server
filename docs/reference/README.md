# Private source documents

The owner supplies authorized reviewers with the private originals. Release archives exclude all
source PDFs and their extracted text. The software license does not grant redistribution rights
to these documents.

- Project_1_YouTube_MCP.pdf defines the client product and test obligations.
- SDLC_and_Workflow.pdf defines the client engineering, knowledge and stage obligations.
- Team-FireExtinguisher_SRS.pdf is the frozen team specification with detailed requirement IDs and acceptance cases.
- YouTube_Intelligence_MCP_Server_Only_Handbook.pdf gives the implementation sequence and delivery guidance.

The [portable requirement index](../requirements-baseline.json) records identifiers, PDF page
locations and SHA-256 digests for the three requirement sources. A reviewer with authorized copies
can run `python scripts/validate_traceability.py --source-dir PATH` from the project root, using a
directory that contains all three named PDFs. The default command runs offline from a release archive.
