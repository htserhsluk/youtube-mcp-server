package org.example.videocurator.provider;

import static org.example.videocurator.domain.Models.*;
import static org.example.videocurator.provider.YouTubeResponse.*;

import com.fasterxml.jackson.databind.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.example.videocurator.domain.*;
import org.example.videocurator.oauth.TokenVault;
import org.example.videocurator.quota.CostCatalog;
import org.example.videocurator.quota.QuotaService.Reservation;

public final class OfficialYouTubeProvider implements YouTubeProvider {
  private static final String VIDEO_ID = "[A-Za-z0-9_-]{11}";
  private static final String CHANNEL_ID = "UC[A-Za-z0-9_-]{22}";
  private static final String RESOURCE_ID = "[A-Za-z0-9_-]{1,160}";
  private final ObjectMapper json;
  private final TokenVault vault;
  private final HttpClient http;
  private final URI base;
  private final MetadataCache cache =
      new MetadataCache(Clock.systemUTC(), Duration.ofMinutes(5), 128);

  public OfficialYouTubeProvider(ObjectMapper json, TokenVault vault) {
    this(json, vault, URI.create("https://www.googleapis.com/youtube/v3/"));
  }

  /**
   * Alternate origin is restricted to loopback for WireMock, never selected from tool arguments.
   */
  public OfficialYouTubeProvider(ObjectMapper json, TokenVault vault, URI base) {
    if (!base.toString().equals("https://www.googleapis.com/youtube/v3/")
        && !("http".equals(base.getScheme())
            && Set.of("127.0.0.1", "localhost").contains(base.getHost())))
      throw new IllegalArgumentException("Unapproved API origin");
    this.json = json;
    this.vault = vault;
    this.base = base;
    http =
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
  }

  private JsonNode request(
      String method, String path, Map<String, String> params, Object body, Reservation r) {
    String account =
        vault.account(); // Validate credential generation before considering cached metadata.
    String bearer = vault.accessToken(); // authorization must succeed before quota is consumed
    String query =
        params.entrySet().stream()
            .sorted(Map.Entry.comparingByKey())
            .map(e -> enc(e.getKey()) + "=" + enc(e.getValue()))
            .reduce((a, b) -> a + "&" + b)
            .orElse("");
    boolean cacheable =
        method.equals("GET")
            && (path.equals("search")
                || path.equals("channels") && !params.containsKey("mine")
                || path.equals("videos") && params.containsKey("id"));
    String cacheKey = account + ":" + path + "?" + query;
    if (cacheable) {
      var hit = cache.get(cacheKey);
      if (hit != null) return hit;
    }
    try {
      var b =
          HttpRequest.newBuilder(base.resolve(path + "?" + query))
              .timeout(Duration.ofSeconds(25))
              .header("Authorization", "Bearer " + bearer)
              .header("Accept", "application/json");
      if (method.equals("POST"))
        b.header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
      else b.GET();
      if (path.equals("search")) r.search();
      else r.general(method.equals("POST") ? CostCatalog.write() : CostCatalog.read());
      var data = receive(http, b.build(), json);
      if (cacheable) cache.put(cacheKey, data);
      return data;
    } catch (CuratorException e) {
      throw e;
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new CuratorException(
          "UPSTREAM_AMBIGUOUS", "Request interrupted; write outcome may be unknown.");
    } catch (Exception e) {
      throw new CuratorException(
          "UPSTREAM_AMBIGUOUS",
          "Network outcome is unknown; writes are not automatically retried.");
    }
  }

  public static CuratorException mapError(int status, JsonNode data) {
    return YouTubeResponse.mapError(status, data);
  }

  private static String enc(String s) {
    return URLEncoder.encode(s, StandardCharsets.UTF_8);
  }

  private String text(JsonNode n, String key, int limit) {
    return displayText(optionalText(n, key), limit);
  }

  private String displayText(String s, int limit) {
    return s.substring(0, Math.min(limit, s.length()))
        .replaceAll("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]", " ");
  }

  private Video toVideo(JsonNode n) {
    var s = object(n, "snippet");
    var details = object(n, "contentDetails");
    String iso = optionalText(details, "duration");
    var tags = new ArrayList<String>();
    var tagNodes = s.path("tags");
    if (!tagNodes.isMissingNode()) {
      if (!tagNodes.isArray()) throw invalid("Invalid YouTube tags array.");
      for (var t : tagNodes) {
        if (!t.isTextual()) throw invalid("Invalid YouTube tag.");
        if (tags.size() < 30) tags.add(displayText(t.textValue(), 100));
      }
    }
    long duration = 0;
    try {
      duration = Input.duration(iso);
    } catch (CuratorException ignored) {
    }
    String liveStatus = optionalText(s, "liveBroadcastContent");
    if (!liveStatus.isEmpty() && !liveStatus.equals("none")) duration = 0;
    String language = optionalText(s, "defaultAudioLanguage");
    String channel = s.has("channelId") ? id(s, "channelId", CHANNEL_ID) : "";
    String category = s.has("categoryId") ? id(s, "categoryId", "[0-9]{1,10}") : "";
    return new Video(
        id(n, "id", VIDEO_ID),
        text(s, "title", 200),
        text(s, "description", 2000),
        channel,
        category,
        tags,
        duration,
        language.length() <= 128 ? displayText(language, 128) : "");
  }

  private Channel toChannel(JsonNode n) {
    var snippet = object(n, "snippet");
    return new Channel(
        id(n, "id", CHANNEL_ID), text(snippet, "title", 200), text(snippet, "description", 2000));
  }

  private List<JsonNode> items(String path, Map<String, String> params, Reservation r) {
    JsonNode data = request("GET", path, params, null, r);
    return YouTubeResponse.items(data);
  }

  private List<Video> hydrate(List<String> ids, Reservation r) {
    if (ids.isEmpty()) return List.of();
    return items(
            "videos",
            Map.of(
                "part",
                "snippet,contentDetails",
                "id",
                String.join(",", ids.stream().distinct().limit(50).toList())),
            r)
        .stream()
        .map(this::toVideo)
        .toList();
  }

  public Video video(String id, Reservation r) {
    var matches = items("videos", Map.of("part", "snippet,contentDetails,status", "id", id), r);
    if (matches.size() > 1) throw invalid("Unexpected YouTube video results.");
    if (!matches.isEmpty()) {
      var entry = matches.getFirst();
      if (!id.equals(id(entry, "id", VIDEO_ID))) throw invalid("Mismatched YouTube video ID.");
      var status = entry.has("status") ? object(entry, "status") : entry.path("status");
      String privacy = optionalText(status, "privacyStatus");
      String upload = optionalText(status, "uploadStatus");
      if (!privacy.equals("private") && !upload.equals("deleted")) return toVideo(entry);
    }
    throw new CuratorException("VIDEO_UNAVAILABLE", "Video is unavailable, private or deleted.");
  }

  public List<Video> searchVideos(String topic, Reservation r) {
    return hydrate(
        items(
                "search",
                Map.of("part", "snippet", "type", "video", "maxResults", "50", "q", topic),
                r)
            .stream()
            .map(n -> id(object(n, "id"), "videoId", VIDEO_ID))
            .toList(),
        r);
  }

  public Channel channel(String selector, Reservation r) {
    boolean handle = selector.startsWith("@");
    var matches =
        items("channels", Map.of("part", "snippet", handle ? "forHandle" : "id", selector), r);
    if (matches.isEmpty())
      throw new CuratorException("CHANNEL_UNAVAILABLE", "No accessible matching channel.");
    if (matches.size() > 1) throw invalid("Unexpected YouTube channel results.");
    var channel = toChannel(matches.getFirst());
    if (!handle && !selector.equals(channel.id())) throw invalid("Mismatched YouTube channel ID.");
    return channel;
  }

  public List<Channel> searchChannels(String topic, Reservation r) {
    var ids =
        items(
                "search",
                Map.of("part", "snippet", "type", "channel", "maxResults", "50", "q", topic),
                r)
            .stream()
            .map(n -> id(object(n, "id"), "channelId", CHANNEL_ID))
            .distinct()
            .limit(50)
            .toList();
    if (ids.isEmpty()) return List.of();
    return items("channels", Map.of("part", "snippet", "id", String.join(",", ids)), r).stream()
        .map(this::toChannel)
        .toList();
  }

  private record Page(List<JsonNode> items, boolean truncated) {}

  /** At most two pages, never beyond the stated item cap. Repeated tokens fail closed. */
  private Page page(String path, Map<String, String> params, Reservation r) {
    int cap = Integer.parseInt(params.get("maxResults"));
    var result = new ArrayList<JsonNode>();
    var tokens = new HashSet<String>();
    String next = "";
    for (int i = 0; i < 2; i++) {
      var query = new HashMap<>(params);
      query.put("maxResults", Integer.toString(Math.min((cap + 1) / 2, cap - result.size())));
      if (!next.isEmpty()) query.put("pageToken", next);
      var data = request("GET", path, query, null, r);
      for (var n : YouTubeResponse.items(data)) {
        if (result.size() >= cap) break;
        result.add(n);
      }
      next = optionalText(data, "nextPageToken");
      if (next.length() > 1024 || next.codePoints().anyMatch(Character::isISOControl))
        throw invalid("Invalid YouTube pagination token.");
      if (next.isEmpty()) return new Page(result, false);
      if (!tokens.add(next))
        throw new CuratorException("UPSTREAM_INVALID", "Repeated pagination token.");
      if (result.size() >= cap) break;
    }
    return new Page(result, !next.isEmpty());
  }

  public PersonalData personal(Reservation r) {
    var likes =
        page(
            "videos",
            Map.of("part", "snippet,contentDetails", "myRating", "like", "maxResults", "50"),
            r);
    var subscriptions =
        page("subscriptions", Map.of("part", "snippet", "mine", "true", "maxResults", "30"), r);
    var lists = page("playlists", Map.of("part", "snippet", "mine", "true", "maxResults", "5"), r);
    var channels = new ArrayList<Channel>();
    var events = new ArrayList<Event>();
    for (var n : subscriptions.items()) {
      var sn = object(n, "snippet");
      String id = id(object(sn, "resourceId"), "channelId", CHANNEL_ID);
      channels.add(new Channel(id, text(sn, "title", 200), text(sn, "description", 2000)));
      events.add(new Event("SUBSCRIPTION_ADDED_AT", id, instant(optionalText(sn, "publishedAt"))));
    }
    var videos = new LinkedHashMap<String, Video>();
    int itemCount = 0;
    boolean truncated = likes.truncated() || subscriptions.truncated() || lists.truncated();
    for (var list : lists.items()) {
      var p =
          page(
              "playlistItems",
              Map.of(
                  "part",
                  "snippet,contentDetails",
                  "playlistId",
                  id(list, "id", RESOURCE_ID),
                  "maxResults",
                  "30"),
              r);
      truncated |= p.truncated();
      itemCount += p.items().size();
      var ids = new ArrayList<String>();
      for (var n : p.items()) {
        String id = id(object(n, "contentDetails"), "videoId", VIDEO_ID);
        ids.add(id);
        events.add(
            new Event(
                "PLAYLIST_ITEM_ADDED_AT",
                id,
                instant(optionalText(object(n, "snippet"), "publishedAt"))));
      }
      for (Video v : hydrate(ids, r)) videos.putIfAbsent(v.id(), v);
    }
    return new PersonalData(
        likes.items().stream().map(this::toVideo).toList(),
        channels,
        List.copyOf(videos.values()),
        events,
        Map.of(
            "likesFetched",
            likes.items().size(),
            "subscriptionsFetched",
            channels.size(),
            "playlistsFetched",
            lists.items().size(),
            "playlistItemsFetched",
            itemCount,
            "truncated",
            truncated,
            "samplingPolicy",
            "at most two pages per source: 50 likes, 30 subscriptions, 5 playlists x 30 items"));
  }

  private Instant instant(String s) {
    try {
      return Instant.parse(s);
    } catch (Exception e) {
      return null;
    }
  }

  public String insertPlaylist(String title, String privacy, Reservation r) {
    return requiredId(
        request(
            "POST",
            "playlists",
            Map.of("part", "snippet,status"),
            Map.of("snippet", Map.of("title", title), "status", Map.of("privacyStatus", privacy)),
            r));
  }

  public String insertItem(String playlist, String video, int position, Reservation r) {
    return requiredId(
        request(
            "POST",
            "playlistItems",
            Map.of("part", "snippet"),
            Map.of(
                "snippet",
                Map.of(
                    "playlistId",
                    playlist,
                    "position",
                    position,
                    "resourceId",
                    Map.of("kind", "youtube#video", "videoId", video))),
            r));
  }

  private String requiredId(JsonNode n) {
    var id = n.path("id");
    if (!id.isTextual() || !id.textValue().matches(RESOURCE_ID))
      throw new CuratorException(
          "UPSTREAM_AMBIGUOUS", "Write response did not contain a valid resource ID.");
    return id.textValue();
  }

  public List<String> playlistVideoIds(String id, Reservation r) {
    var data =
        request(
            "GET",
            "playlistItems",
            Map.of("part", "contentDetails", "playlistId", id, "maxResults", "50"),
            null,
            r);
    var items = YouTubeResponse.items(data);
    // An approved proposal contains at most 50 items. A continuation cannot be an exact match.
    var next = data.path("nextPageToken");
    if (!next.isMissingNode() && !next.isTextual())
      throw new CuratorException("UPSTREAM_INVALID", "Invalid playlist continuation token.");
    if (items.size() > 50 || !next.asText("").isEmpty())
      throw new CuratorException(
          "READBACK_MISMATCH",
          "Remote playlist exceeds the exact readback bound; inspect it manually.");
    return items.stream().map(n -> id(object(n, "contentDetails"), "videoId", VIDEO_ID)).toList();
  }

  public void verifyAccount(Reservation r) {
    var mine =
        channelIds(request("GET", "channels", Map.of("part", "id", "mine", "true"), null, r));
    if (!mine.contains(account()))
      throw new CuratorException(
          "ACCOUNT_MISMATCH", "Authorized channel differs from saved proposal account.");
  }

  public String account() {
    return vault.account();
  }

  public boolean fixture() {
    return false;
  }
}
