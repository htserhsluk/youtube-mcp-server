package org.example.videocurator.cli;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AdminCliTest {
  @Test
  void repairResultDisplaysLegacyTextWithoutTerminalControls() {
    var output = new ByteArrayOutputStream();
    try (var terminal = new PrintStream(output, false, StandardCharsets.UTF_8)) {
      AdminCli.reportRepair(Map.of("state", "CREATED", "playlistId", "abc\n\u202Edef"), terminal);
    }
    assertTrue(output.toString(StandardCharsets.UTF_8).contains("abc  def"));
  }

  @Test
  void repairExitsSuccessfullyOnlyAfterVerifiedCreation() {
    var output = new ByteArrayOutputStream();
    try (var terminal = new PrintStream(output, false, StandardCharsets.UTF_8)) {
      assertEquals(
          1,
          AdminCli.reportRepair(
              Map.of("state", "PARTIAL", "error", "READBACK_MISMATCH"), terminal));
      assertEquals(0, AdminCli.reportRepair(Map.of("state", "CREATED"), terminal));
    }
    assertTrue(output.toString(StandardCharsets.UTF_8).contains("READBACK_MISMATCH"));
    assertTrue(output.toString(StandardCharsets.UTF_8).contains("CREATED"));
  }
}
