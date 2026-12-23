package org.example.videocurator.mcp;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import java.util.List;
import java.util.Map;
import org.example.videocurator.application.CuratorService;
import org.example.videocurator.domain.CuratorException;
import org.junit.jupiter.api.Test;

class CuratorToolsTest {
  private final ObjectMapper json = new ObjectMapper();
  private final CuratorService service = mock(CuratorService.class);
  private final CuratorTools tools = new CuratorTools(service, json);

  @Test
  void rendersTheSameFixtureLabelAndPayloadInBothRepresentations() throws Exception {
    when(service.fixture()).thenReturn(true);
    when(service.overview("AAAAAAAAAAA")).thenReturn(Map.of("title", "Fixture lesson"));

    var result = tools.overview("AAAAAAAAAAA");
    var envelope = assertEquivalentRepresentations(result);

    assertFalse(Boolean.TRUE.equals(result.isError()));
    assertTrue(envelope.path("fixture").asBoolean());
    assertEquals("ok", envelope.path("status").asText());
    assertEquals("Fixture lesson", envelope.path("data").path("title").asText());
  }

  @Test
  void reportsMissingApprovalAsATypedError() throws Exception {
    when(service.commit("fixture-draft"))
        .thenThrow(new CuratorException("APPROVAL_REQUIRED", "Local approval required."));

    var result = tools.commit("fixture-draft");
    var envelope = assertEquivalentRepresentations(result);

    assertTrue(Boolean.TRUE.equals(result.isError()));
    assertEquals("error", envelope.path("status").asText());
    assertEquals("APPROVAL_REQUIRED", envelope.path("code").asText());
    assertEquals(json.valueToTree(false), envelope.get("retryable"));
    assertFalse(envelope.has("data"));
  }

  @Test
  void preservesAccountAndQuotaRefusalsForTheHost() throws Exception {
    when(service.fixture()).thenReturn(true);
    for (String code :
        List.of(
            "AUTH_REQUIRED",
            "AUTH_EXPIRED_OR_REVOKED",
            "MISSING_SCOPE",
            "YOUTUBE_CHANNEL_REQUIRED",
            "QUOTA_EXHAUSTED",
            "RATE_LIMITED",
            "INSUFFICIENT_PROFILE")) {
      doThrow(new CuratorException(code, "Stop the request.")).when(service).recommend(3);
      assertRefusal(tools.recommend(3), code);
    }
  }

  @Test
  void preservesDraftRefusalsWithoutReplayingTheCommit() throws Exception {
    when(service.fixture()).thenReturn(true);
    for (String code : List.of("DRAFT_EXPIRED", "DRAFT_MISMATCH", "WRITE_REVIEW_REQUIRED")) {
      doThrow(new CuratorException(code, "Inspect the draft.")).when(service).commit(code);
      assertRefusal(tools.commit(code), code);
      verify(service, times(1)).commit(code);
    }
  }

  private void assertRefusal(CallToolResult result, String code) throws Exception {
    var envelope = assertEquivalentRepresentations(result);
    assertEquals(Boolean.TRUE, result.isError());
    assertEquals("error", envelope.path("status").asText());
    assertEquals(code, envelope.path("code").asText());
    assertEquals(json.valueToTree(false), envelope.get("retryable"));
    assertTrue(envelope.path("fixture").asBoolean());
    assertFalse(envelope.has("data"));
  }

  @Test
  void unexpectedFailureDisablesRetryWithoutLeakingProviderDetails() throws Exception {
    when(service.fixture()).thenReturn(true);
    when(service.commit("fixture-draft"))
        .thenThrow(new IllegalStateException("private diagnostic"));
    assertInternalFailure(tools.commit("fixture-draft"));
  }

  @Test
  void serializationFailurePreservesTheStructuredErrorContract() throws Exception {
    when(service.fixture()).thenReturn(true);
    when(service.commit("fixture-draft")).thenReturn(Map.of("bad", new Object()));
    assertInternalFailure(tools.commit("fixture-draft"));
    verify(service, times(1)).commit("fixture-draft");
  }

  private void assertInternalFailure(CallToolResult result) throws Exception {
    var envelope = assertEquivalentRepresentations(result);
    assertEquals(Boolean.TRUE, result.isError());
    assertEquals("error", envelope.path("status").asText());
    assertEquals("INTERNAL_ERROR", envelope.path("code").asText());
    assertEquals(json.valueToTree(false), envelope.get("retryable"));
    assertTrue(envelope.path("fixture").asBoolean());
    assertFalse(envelope.has("data"));
    assertFalse(envelope.toString().contains("private diagnostic"));
    assertFalse(envelope.path("message").asText().isBlank());
  }

  private JsonNode assertEquivalentRepresentations(CallToolResult result) throws Exception {
    var text = assertInstanceOf(TextContent.class, result.content().getFirst());
    var envelope = json.readTree(text.text());
    assertEquals(envelope, json.valueToTree(result.structuredContent()));
    return envelope;
  }
}
