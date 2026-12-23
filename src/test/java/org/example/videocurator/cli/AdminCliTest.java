package org.example.videocurator.cli;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.example.videocurator.persistence.DraftStore;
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

  @Test
  void databaseFailureCannotHideRevocationOrClaimSuccessfulCleanup() {
    var store = mock(DraftStore.class);
    when(store.deleteAccount("fixture-account"))
        .thenThrow(new IllegalStateException("private diagnostic"));
    var output = new ByteArrayOutputStream();
    try (var terminal = new PrintStream(output, false, StandardCharsets.UTF_8)) {
      assertEquals(
          1,
          AdminCli.finishLogout(
              Map.of("remoteRevocation", "confirmed", "localCredentialRemoved", true),
              store,
              "fixture-account",
              terminal));
    }
    var text = output.toString(StandardCharsets.UTF_8);
    assertTrue(text.contains("remoteRevocation=confirmed"));
    assertTrue(text.contains("localCredentialRemoved=true"));
    assertTrue(text.contains("delete-account-data"));
    assertFalse(text.contains("Local account drafts removed"));
    assertFalse(text.contains("private diagnostic"));
    assertFalse(text.contains("fixture-account"));
    verify(store).deleteAccount("fixture-account");
  }

  @Test
  void unknownAccountCannotBeReportedAsCleanAndFailedRevokeStillDeletesLocalData() {
    var store = mock(DraftStore.class);
    try (var terminal = new PrintStream(new ByteArrayOutputStream())) {
      var revoked =
          Map.<String, Object>of("remoteRevocation", "confirmed", "localCredentialRemoved", true);
      assertEquals(1, AdminCli.finishLogout(revoked, store, null, terminal));
      verifyNoInteractions(store);
      assertEquals(
          1,
          AdminCli.finishLogout(
              Map.of("remoteRevocation", "AUTH_REQUIRED", "localCredentialRemoved", true),
              store,
              "fixture-account",
              terminal));
      verify(store).deleteAccount("fixture-account");
      assertEquals(0, AdminCli.finishLogout(revoked, store, "fixture-account", terminal));
    }
  }
}
