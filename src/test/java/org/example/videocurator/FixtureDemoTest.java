package org.example.videocurator;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class FixtureDemoTest {
  private final ObjectMapper json = new ObjectMapper();

  @Test
  void showsWholeMinutesWithPaddedSeconds() {
    assertEquals("28:20", FixtureDemo.duration(1700));
    assertEquals("1:05", FixtureDemo.duration(65));
  }

  @Test
  void rejectsDuplicateWritesEvenIfThePlaylistIdIsUnchanged() throws Exception {
    var result = json.readTree("{\"playlistId\":\"same\",\"journal\":[{}, {}, {}]}");
    assertThrows(AssertionError.class, () -> FixtureDemo.verifyReplay(result, result, 3, 4));
    assertThrows(AssertionError.class, () -> FixtureDemo.verifyReplay(result, result, 0, 0));
    FixtureDemo.verifyReplay(result, result.deepCopy(), 3, 3);
  }

  @Test
  void rejectsReorderedItemsEvenWhenTheCountsMatch() throws Exception {
    var original = json.readTree("{\"items\":[1,2],\"journal\":[{},{},{}]}");
    var changed = json.readTree("{\"items\":[2,1],\"journal\":[{},{},{}]}");
    assertThrows(AssertionError.class, () -> FixtureDemo.verifyReplay(original, changed, 3, 3));
  }
}
