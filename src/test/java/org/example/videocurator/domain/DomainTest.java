package org.example.videocurator.domain;

import static org.example.videocurator.domain.Models.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class DomainTest {
  @Test
  void parsesSupportedIdsAndRejectsHostAndAmbiguousParameters() {
    for (String s :
        List.of(
            "ABCDEF12345",
            "https://youtu.be/ABCDEF12345",
            "HTTPS://youtu.be/ABCDEF12345",
            "https://WWW.YOUTUBE.COM/watch?v=ABCDEF12345&list=x",
            "https://youtube.com/shorts/ABCDEF12345")) assertEquals("ABCDEF12345", Input.video(s));
    for (String s :
        List.of(
            "https://youtube.com.evil.test/watch?v=ABCDEF12345",
            "https://youtube.com/watch?v=ABCDEF12345&v=other123456",
            "http://user@youtube.com/watch?v=ABCDEF12345",
            "https://youtube.com/%77atch?v=ABCDEF12345",
            "https://youtu.be/ABCDEF12345#fragment",
            "https://youtube.com:443/watch?v=ABCDEF12345",
            "https://youtu.be",
            "https://youtube.com:/watch?v=ABCDEF12345",
            "nope")) assertThrows(CuratorException.class, () -> Input.video(s));
  }

  @Test
  void durationIsExactAndPositive() {
    assertEquals(93600, Input.duration("P1DT2H"));
    assertEquals(45, Input.duration("PT45S"));
    for (String s : List.of("PT0S", "-PT1S", "PT0.5S", "bad"))
      assertThrows(CuratorException.class, () -> Input.duration(s));
  }

  @Test
  void tfidfAndZeroVectors() {
    var v =
        Ranking.vectors(
            List.of(
                "convolution discrete example", "convolution discrete example", "banana cooking"));
    assertEquals(1, Ranking.cosine(v.get(0), v.get(1)), 1e-9);
    assertEquals(0, Ranking.cosine(v.get(0), v.get(2)));
    assertEquals(0, Ranking.cosine(Map.of(), Map.of()));
  }

  @Test
  void languageSimilarityIgnoresCaseAndDistinguishesRegions() {
    var seed = rank("AAAAAAAAAAA", 600, "en-US", 0).video();
    var same = rank("BBBBBBBBBBB", 600, "EN-us", 0).video();
    var different = rank("CCCCCCCCCCC", 600, "en-GB", 0).video();

    var ranked = Ranking.videos(seed, List.of(different, same), 2);

    assertEquals(same, ranked.getFirst().video());
    assertEquals(1.0, ranked.getFirst().components().get("language"));
    assertEquals(0.0, ranked.getLast().components().get("language"));
  }

  @Test
  void matchingInvalidOrUndeterminedLanguageTagsGiveNoSimilarityCredit() {
    for (String language : List.of("", "en-12", "und", "und-US")) {
      var seed = rank("AAAAAAAAAAA", 600, language, 0).video();
      var candidate = rank("BBBBBBBBBBB", 600, language, 0).video();
      var result = Ranking.videos(seed, List.of(candidate), 1).getFirst();

      assertEquals(0.0, result.components().get("language"), language);
    }
  }

  @Test
  void malformedCandidateDoesNotMatchAValidTagByUnicodeCaseFolding() {
    var seed = rank("AAAAAAAAAAA", 600, "it", 0).video();
    var candidate = rank("BBBBBBBBBBB", 600, "\u0130T", 0).video();

    var result = Ranking.videos(seed, List.of(candidate), 1).getFirst();

    assertEquals(0.0, result.components().get("language"));
  }

  @Test
  void hardConstraintsAndUnknownLanguage() {
    var candidates =
        List.of(
            rank("AAAAAAAAAAA", 1200, "en", 1),
            rank("BBBBBBBBBBB", 1201, "en", 2),
            rank("CCCCCCCCCCC", 600, "", 3));
    var selected =
        PlaylistSelector.select(candidates, new Constraints("math", 1200, 1200, "en", 5));
    assertEquals(1200, selected.totalSeconds());
    assertEquals(1, selected.videos().size());
    assertEquals("AAAAAAAAAAA", selected.videos().getFirst().id());
  }

  @Test
  void itemCapAppliesEvenWhenAdditionalItemsFitTheTimeLimit() {
    var first = rank("AAAAAAAAAAA", 600, "en", 2);
    var second = rank("BBBBBBBBBBB", 600, "en", 1);
    var selection =
        PlaylistSelector.select(
            List.of(second, first), new Constraints("math", 1200, 600, "en", 1));
    assertEquals(List.of(first.video()), selection.videos());
    assertEquals(600, selection.totalSeconds());
    assertEquals(600, selection.shortfallSeconds());
    assertEquals(Map.of(second.video().id(), "CAPACITY"), selection.exclusions());
  }

  @Test
  void selectorDeterministicAndRepairsGreedyUnderfill() {
    var a = rank("AAAAAAAAAAA", 1200, "en", 1);
    var b = rank("BBBBBBBBBBB", 660, "en", .8);
    var c = rank("CCCCCCCCCCC", 660, "en", .7);
    var limits = new Constraints("math", 1320, 1320, "en", 5);
    assertEquals(
        PlaylistSelector.select(List.of(a, b, c), limits),
        PlaylistSelector.select(List.of(c, a, b), limits));
    assertEquals(0, PlaylistSelector.select(List.of(a, b, c), limits).shortfallSeconds());
  }

  @Test
  void selectorDoesNotSwapInDuplicateWithConflictingMetadata() {
    var first = rank("AAAAAAAAAAA", 1200, "en", 1);
    var valid = rank("BBBBBBBBBBB", 800, "en", .8);
    var duplicate = rank("BBBBBBBBBBB", 400, "fr", .79);
    var last = rank("CCCCCCCCCCC", 800, "en", .7);

    var selection =
        PlaylistSelector.select(
            List.of(duplicate, last, valid, first), new Constraints("math", 1320, 1320, "en", 5));

    assertEquals(List.of(first.video()), selection.videos());
    assertEquals(1200, selection.totalSeconds());
    assertEquals("CAPACITY", selection.exclusions().get(valid.video().id()));
  }

  @Test
  void textGrammarDoesNotGuessAmbiguousNumbers() {
    assertEquals(
        7200,
        PlaylistSelector.parse(
                "Make a 2-hour English playlist on Fourier transforms, maximum 20 minutes per video")
            .targetSeconds());
    assertThrows(
        CuratorException.class,
        () -> PlaylistSelector.parse("six 20-minute videos in a 2-hour playlist"));
    assertThrows(
        CuratorException.class, () -> PlaylistSelector.parse("Create a playlist on calculus"));
    assertThrows(
        CuratorException.class,
        () ->
            PlaylistSelector.parse(
                "Make a 9223372036854775807-hour English playlist on math, maximum 20 minutes per video"));
  }

  @Test
  void handlesAndAliases() {
    assertEquals("@ExampleMath", Input.channel("https://youtube.com/@ExampleMath"));
    assertThrows(CuratorException.class, () -> Input.channel("https://youtube.com/c/custom"));
  }

  @Test
  void languageRegionIsNotSilentlyRelaxedAndMalformedMetadataIsExcluded() {
    var choices =
        List.of(
            rank("AAAAAAAAAAA", 600, "en-GB", 3),
            rank("BBBBBBBBBBB", 600, "en-US", 2),
            rank("CCCCCCCCCCC", 600, "-", 4),
            rank("DDDDDDDDDDD", 600, "en-12", 5),
            rank("EEEEEEEEEEE", 600, "eN-Latn-GB", 1));
    var exact = PlaylistSelector.select(choices, new Constraints("math", 1800, 600, "en-US", 3));
    assertEquals(List.of("BBBBBBBBBBB"), exact.videos().stream().map(Video::id).toList());
    var primary = PlaylistSelector.select(choices, new Constraints("math", 1800, 600, "en", 3));
    assertEquals(
        List.of("AAAAAAAAAAA", "BBBBBBBBBBB", "EEEEEEEEEEE"),
        primary.videos().stream().map(Video::id).toList());
  }

  private RankedVideo rank(String id, long seconds, String language, double score) {
    return new RankedVideo(
        new Video(id, "math", "", "UC0000000000000000000000", "27", List.of(), seconds, language),
        score,
        Map.of());
  }
}
