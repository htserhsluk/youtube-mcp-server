package org.example.videocurator;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Locale;

final class FixtureDemo {
  private FixtureDemo() {}

  static String duration(int seconds) {
    return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
  }

  static void verifyReplay(JsonNode original, JsonNode replay, long before, long after) {
    assertTrue(before > 0);
    assertEquals(original.path("journal").size(), before);
    assertEquals(before, after, "Replay changed the write journal");
    assertEquals(original, replay, "Replay changed the result");
  }
}
