package org.example.videocurator;

import static org.example.videocurator.domain.Models.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.example.videocurator.application.CuratorService;
import org.example.videocurator.domain.CuratorException;
import org.example.videocurator.persistence.DraftStore;
import org.example.videocurator.provider.YouTubeProvider;
import org.example.videocurator.quota.QuotaService;
import org.junit.jupiter.api.Test;

class ServiceTest {
  @Test
  void malformedDraftIdsFailBeforeAccountLookup() {
    var provider = mock(YouTubeProvider.class);
    var quota = mock(QuotaService.class);
    var store = mock(DraftStore.class);
    var service = new CuratorService(provider, quota, store, Clock.systemUTC());
    for (String id :
        List.of(
            "1-1-1-1-1",
            "0000000+1-0001-0001-0001-000000000001",
            "00000001-0001-0001-0001-00000000000x")) {
      assertEquals(
          "INVALID_INPUT", assertThrows(CuratorException.class, () -> service.commit(id)).code());
    }
    verifyNoInteractions(provider, quota, store);
    var canonical = java.util.UUID.randomUUID();
    assertEquals(
        canonical, CuratorService.uuid(canonical.toString().toUpperCase(java.util.Locale.ROOT)));
  }

  @Test
  void invalidInputsCauseNoProviderOrQuotaCall() {
    var provider = mock(YouTubeProvider.class);
    var quota = mock(QuotaService.class);
    var s = new CuratorService(provider, quota, mock(DraftStore.class), Clock.systemUTC());
    assertThrows(CuratorException.class, () -> s.similar("https://evil.example/video", 4));
    assertThrows(CuratorException.class, () -> s.channels("bad", 4));
    assertThrows(CuratorException.class, () -> s.analyze(null, "2026-03-01", null, null));
    assertThrows(
        CuratorException.class,
        () -> s.analyze("+10000-01-01", "+10000-02-01", "2026-02-01", "2026-03-01"));
    assertThrows(
        CuratorException.class,
        () -> s.plan(new Constraints("math\u007F", 1800, 1200, "en", 3), "typed"));
    assertThrows(
        CuratorException.class,
        () -> s.analyze("2026-03-01", "2026-01-01", "2026-02-01", "2026-03-01"));
    verifyNoInteractions(provider, quota);
  }

  @Test
  void everyReadWorkflowRejectsBeforeProviderWhenPreflightFails() {
    var provider = mock(YouTubeProvider.class);
    var quota = mock(QuotaService.class);
    when(quota.reserve(anyLong(), anyLong()))
        .thenThrow(new CuratorException("QUOTA_BUDGET_EXCEEDED", "No budget"));
    var s = new CuratorService(provider, quota, mock(DraftStore.class), Clock.systemUTC());
    assertThrows(CuratorException.class, () -> s.overview("FIXTURE0001"));
    assertThrows(CuratorException.class, () -> s.similar("FIXTURE0001", 5));
    assertThrows(CuratorException.class, () -> s.channels("@ExampleMath", 5));
    assertThrows(CuratorException.class, () -> s.recommend(5));
    assertThrows(CuratorException.class, () -> s.analyze(null, null, null, null));
    verifyNoInteractions(provider);
  }

  @Test
  void emptyPersonalSourcesStopBeforeCandidateSearch() {
    var provider = mock(YouTubeProvider.class);
    var quota = mock(QuotaService.class);
    var budget = mock(QuotaService.Reservation.class);
    when(quota.reserve(anyLong(), anyLong())).thenReturn(budget);
    when(provider.personal(budget))
        .thenReturn(new PersonalData(List.of(), List.of(), List.of(), List.of(), Map.of()));
    var s = new CuratorService(provider, quota, mock(DraftStore.class), Clock.systemUTC());
    assertEquals(
        "INSUFFICIENT_PROFILE", assertThrows(CuratorException.class, () -> s.recommend(5)).code());
    verify(provider).personal(budget);
    verifyNoMoreInteractions(provider);
  }

  @Test
  void inaccessiblePersonalSourceStopsRecommendationsAndAnalysis() {
    var provider = mock(YouTubeProvider.class);
    var quota = mock(QuotaService.class);
    var budget = mock(QuotaService.Reservation.class);
    when(quota.reserve(anyLong(), anyLong())).thenReturn(budget);
    when(provider.personal(budget)).thenThrow(new CuratorException("UPSTREAM_REJECTED", "Test"));
    var s = new CuratorService(provider, quota, mock(DraftStore.class), Clock.systemUTC());
    assertEquals(
        "UPSTREAM_REJECTED", assertThrows(CuratorException.class, () -> s.recommend(5)).code());
    assertEquals(
        "UPSTREAM_REJECTED",
        assertThrows(CuratorException.class, () -> s.analyze(null, null, null, null)).code());
    verify(provider, times(2)).personal(budget);
    verifyNoMoreInteractions(provider);
  }

  @Test
  void channelRankingKeepsOnlyOneResultPerChannelId() {
    var provider = mock(YouTubeProvider.class);
    var quota = mock(QuotaService.class);
    var budget = mock(QuotaService.Reservation.class);
    when(quota.reserve(anyLong(), anyLong())).thenReturn(budget);
    var seed = new Channel("UC0000000000000000000000", "Fourier", "Mathematics");
    var candidate = new Channel("UC1111111111111111111111", "Fourier", "Transforms");
    when(provider.channel("@ExampleMath", budget)).thenReturn(seed);
    when(provider.searchChannels(seed.title(), budget))
        .thenReturn(List.of(seed, candidate, new Channel(candidate.id(), "Fourier", "Series")));
    var service = new CuratorService(provider, quota, mock(DraftStore.class), Clock.systemUTC());
    var result = (Map<?, ?>) service.channels("@ExampleMath", 5);
    var channels = (List<?>) result.get("channels");
    assertEquals(1, channels.size());
    assertEquals(candidate, ((Map<?, ?>) channels.getFirst()).get("channel"));
  }

  @Test
  void recommendationsDeduplicateCandidatesWithOnlyOnePopulatedSource() {
    var provider = mock(YouTubeProvider.class);
    var quota = mock(QuotaService.class);
    var budget = mock(QuotaService.Reservation.class);
    when(quota.reserve(anyLong(), anyLong())).thenReturn(budget);
    var liked = new Video("FIXTURE0001", "Fourier", "", "", "", List.of(), 600, "en");
    var candidate = new Video("FIXTURE0002", "Fourier", "", "", "", List.of(), 720, "en");
    var coverage =
        Map.<String, Object>of(
            "likesFetched",
            1,
            "subscriptionsFetched",
            0,
            "playlistsFetched",
            0,
            "playlistItemsFetched",
            0);
    when(provider.personal(budget))
        .thenReturn(new PersonalData(List.of(liked), List.of(), List.of(), List.of(), coverage));
    when(provider.searchVideos("fourier", budget))
        .thenReturn(
            List.of(
                liked,
                candidate,
                new Video(candidate.id(), "Fourier series", "", "", "", List.of(), 720, "en")));
    var service = new CuratorService(provider, quota, mock(DraftStore.class), Clock.systemUTC());
    var result = (Map<?, ?>) service.recommend(5);
    var recommendations = (List<?>) result.get("recommendations");
    assertEquals(coverage, result.get("coverage"));
    assertEquals(1, recommendations.size());
    var recommendation = assertInstanceOf(RankedVideo.class, recommendations.getFirst());
    assertEquals(candidate, recommendation.video());
    assertEquals(1.0, recommendation.score(), 1e-9);
  }
}
