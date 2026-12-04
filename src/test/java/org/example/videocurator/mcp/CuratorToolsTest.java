package org.example.videocurator.mcp;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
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
    assertFalse(envelope.path("retryable").asBoolean());
    assertFalse(envelope.has("data"));
  }

  private JsonNode assertEquivalentRepresentations(CallToolResult result) throws Exception {
    var text = assertInstanceOf(TextContent.class, result.content().getFirst());
    var envelope = json.readTree(text.text());
    assertEquals(envelope, json.valueToTree(result.structuredContent()));
    return envelope;
  }
}
