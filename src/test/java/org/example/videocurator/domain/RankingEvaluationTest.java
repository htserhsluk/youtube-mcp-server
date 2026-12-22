package org.example.videocurator.domain;

import static org.example.videocurator.domain.Models.*;
import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class RankingEvaluationTest {
  private Video video(String id, String text) {
    return new Video(id, text, "", "UC0000000000000000000000", "27", List.of(), 600, "en");
  }

  private record Example(String seed, List<String> titles, Set<String> relevant) {}

  @Test
  void labeledPrecisionAndRepresentativeTiming() throws Exception {
    Example[] cases;
    try (var input = getClass().getResourceAsStream("/ranking-v1.json")) {
      assertNotNull(input);
      cases = new ObjectMapper().readValue(input, Example[].class);
    }
    assertEquals(4, cases.length);
    double precision = 0;
    for (var c : cases) {
      assertEquals(4, new HashSet<>(c.titles()).size());
      assertEquals(4, c.titles().size());
      assertEquals(2, c.relevant().size());
      var candidates = new ArrayList<Video>();
      var relevantIds = new HashSet<String>();
      for (int i = 0; i < c.titles().size(); i++) {
        String label = String.valueOf((char) ('A' + i));
        var item = video("CANDIDATE0" + label, c.titles().get(i));
        candidates.add(item);
        if (c.relevant().contains(label)) relevantIds.add(item.id());
      }
      assertEquals(2, relevantIds.size());
      var ranked = Ranking.videos(video("SEED0000001", c.seed()), candidates, 2);
      assertEquals(2, ranked.size());
      precision +=
          ranked.stream().map(v -> v.video().id()).distinct().filter(relevantIds::contains).count()
              / 2.0;
    }
    precision /= cases.length;
    assertEquals(1.0, precision);
    long started = System.nanoTime();
    var fifty = new ArrayList<Video>();
    for (int i = 0; i < 50; i++)
      fifty.add(
          video(String.format(Locale.ROOT, "CANDID%05d", i), "discrete convolution example " + i));
    for (int i = 0; i < 100; i++) {
      var ranked = Ranking.topic("discrete convolution", fifty);
      PlaylistSelector.select(
          ranked, new Constraints("discrete convolution", 7200, 1200, "en", 50));
    }
    double millis = (System.nanoTime() - started) / 1_000_000.0;
    assertTrue(millis < 10000, "100 bounded workflows exceeded 10 seconds");
    Files.createDirectories(Path.of("target/evidence"));
    Files.writeString(
        Path.of("target/evidence/ranking-evaluation.json"),
        "{\"status\":\"PASS\",\"precisionAt2\":"
            + precision
            + ",\"labeledCases\":4,\"candidateLimit\":50,\"iterations\":100,\"elapsedMillis\":"
            + millis
            + ",\"labels\":\"ranking-v1.json, synthetic titles independently labelled by maintainer\"}");
  }
}
