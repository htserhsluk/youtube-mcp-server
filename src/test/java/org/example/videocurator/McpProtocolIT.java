package org.example.videocurator;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.modelcontextprotocol.client.*;
import io.modelcontextprotocol.client.transport.*;
import io.modelcontextprotocol.json.jackson.JacksonMcpJsonMapper;
import io.modelcontextprotocol.spec.McpSchema.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.example.videocurator.persistence.DraftStore;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;

@Testcontainers
class McpProtocolIT {
  @Container
  static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

  final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule());
  McpSyncClient client;
  String walkthrough;
  final List<Object> evidence = new ArrayList<>();
  @TempDir Path local;

  @BeforeEach
  void start() {
    var env = new HashMap<String, String>(System.getenv());
    env.put("DB_JDBC_URL", postgres.getJdbcUrl());
    env.put("DB_USERNAME", postgres.getUsername());
    env.put("DB_PASSWORD", postgres.getPassword());
    env.put("CURATOR_MODE", "fixture");
    env.put("LOCALAPPDATA", local.toString());
    var args = new ArrayList<String>();
    args.add("-Djdk.net.unixdomain.tmpdir=" + Path.of("target").toAbsolutePath());
    args.addAll(List.of("-jar", Path.of("target/curator.jar").toAbsolutePath().toString(), "mcp"));
    var params =
        ServerParameters.builder(
                Path.of(
                        System.getProperty("java.home"),
                        "bin",
                        System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java")
                    .toString())
            .args(args)
            .env(env)
            .build();
    var transport = new StdioClientTransport(params, new JacksonMcpJsonMapper(json));
    transport.setStdErrorHandler(
        line -> {
          System.err.println(line.replace(postgres.getPassword(), "<redacted>"));
        });
    client = McpClient.sync(transport).requestTimeout(Duration.ofSeconds(40)).build();
    assertNotNull(client.initialize());
  }

  @AfterEach
  void close() throws Exception {
    if (client != null) client.closeGracefully();
    Files.createDirectories(Path.of("target/evidence"));
    json.writerWithDefaultPrettyPrinter()
        .writeValue(Path.of("target/evidence/mcp-protocol.json").toFile(), evidence);
    if (walkthrough != null) {
      Files.writeString(Path.of("target/evidence/demo.md"), walkthrough);
      System.out.println(walkthrough);
    }
  }

  private JsonNode call(String tool, Map<String, Object> args, boolean error) throws Exception {
    var response = client.callTool(new CallToolRequest(tool, args));
    assertEquals(error, Boolean.TRUE.equals(response.isError()), tool + ": " + response);
    var content = (TextContent) response.content().getFirst();
    JsonNode envelope = json.readTree(content.text());
    assertEquals(envelope, json.valueToTree(response.structuredContent()));
    assertTrue(envelope.path("fixture").asBoolean());
    if (error) {
      assertEquals("error", envelope.path("status").asText());
      assertEquals(json.valueToTree(false), envelope.get("retryable"));
      assertFalse(envelope.has("data"));
      assertFalse(envelope.path("message").asText().isBlank());
    }
    evidence.add(Map.of("tool", tool, "arguments", args, "response", envelope));
    return envelope;
  }

  @Test
  void allFunctionalRequirementsThroughRealMcpClient() throws Exception {
    var tools = client.listTools().tools();
    assertEquals(10, tools.size());
    evidence.add(Map.of("tools", tools));
    var resources = client.listResources().resources();
    var expectedResources =
        Map.of(
            "about", "Official API",
            "limitations", "watch history",
            "ranking-method", "Stable ID ties",
            "quota-policy", "Pacific midnight",
            "playlist-policy", "One-time account-bound grant");
    assertEquals(expectedResources.size(), resources.size());
    for (var entry : expectedResources.entrySet()) {
      var uri = "youtube-intelligence://" + entry.getKey();
      assertTrue(resources.stream().anyMatch(resource -> resource.uri().equals(uri)), uri);
      var contents = client.readResource(new ReadResourceRequest(uri)).contents();
      assertFalse(contents.isEmpty());
      var content = assertInstanceOf(TextResourceContents.class, contents.getFirst());
      assertEquals(uri, content.uri());
      assertTrue(content.text().contains(entry.getValue()));
    }
    var prompts = client.listPrompts().prompts();
    assertEquals(
        List.of("video_to_playlist_guidance"), prompts.stream().map(Prompt::name).toList());
    var messages =
        client.getPrompt(new GetPromptRequest("video_to_playlist_guidance", Map.of())).messages();
    assertFalse(messages.isEmpty());
    var instructions = assertInstanceOf(TextContent.class, messages.getFirst().content()).text();
    assertTrue(instructions.contains("human CLI approval"));
    var initialQuota = call("get_quota_status", Map.of(), false).path("data");
    assertEquals("America/Los_Angeles", initialQuota.path("timezone").asText());
    assertDoesNotThrow(() -> LocalDate.parse(initialQuota.path("date").asText()));
    assertEquals(
        "video_metadata",
        call("get_video_overview", Map.of("videoInput", "FIXTURE0001"), false)
            .path("data")
            .path("source")
            .asText());
    var videoResults =
        call(
                "find_similar_videos",
                Map.of("videoInput", "https://youtu.be/FIXTURE0001", "limit", 4),
                false)
            .path("data");
    assertEquals("tfidf-v1", videoResults.path("rankingVersion").asText());
    var videos = videoResults.path("candidates");
    assertEquals(4, videos.size());
    assertEquals("FIXTURE0003", videos.get(0).path("video").path("id").asText());
    assertEquals(
        "https://www.youtube.com/watch?v=FIXTURE0003",
        videos.get(0).path("video").path("url").asText());
    assertTrue(videos.get(0).path("components").path("text").asDouble() > 0);
    var seen = new HashSet<String>();
    for (var v : videos) assertTrue(seen.add(v.path("video").path("id").asText()));
    assertFalse(seen.contains("FIXTURE0001"));
    var channels =
        call("find_similar_channels", Map.of("channelInput", "@ExampleMath", "limit", 3), false)
            .path("data")
            .path("channels");
    assertEquals(2, channels.size());
    assertEquals(
        "https://www.youtube.com/channel/UC1111111111111111111111",
        channels.get(0).path("channel").path("url").asText());
    assertTrue(channels.get(0).path("score").asDouble() > channels.get(1).path("score").asDouble());
    for (String form :
        List.of(
            "UC0000000000000000000000",
            "https://www.youtube.com/@ExampleMath",
            "https://www.youtube.com/channel/UC0000000000000000000000")) {
      assertEquals(
          channels,
          call("find_similar_channels", Map.of("channelInput", form, "limit", 3), false)
              .path("data")
              .path("channels"));
    }
    var recommended = call("recommend_for_me", Map.of("limit", 3), false).path("data");
    var coverage = recommended.path("coverage");
    for (String key :
        List.of(
            "likesFetched", "subscriptionsFetched", "playlistsFetched", "playlistItemsFetched")) {
      assertEquals(1, coverage.path(key).asInt());
    }
    assertFalse(coverage.path("truncated").asBoolean(true));
    assertTrue(coverage.path("samplingPolicy").asText().contains("two pages"));
    var recommendations = recommended.path("recommendations");
    assertEquals(3, recommendations.size());
    assertEquals("FIXTURE0003", recommendations.get(0).path("video").path("id").asText());
    for (var v : recommendations) {
      assertFalse(
          Set.of("FIXTURE0001", "FIXTURE0002").contains(v.path("video").path("id").asText()));
    }
    var analysis =
        call(
                "analyze_my_engagement",
                Map.of(
                    "startA",
                    "2026-01-15",
                    "endA",
                    "2026-02-15",
                    "startB",
                    "2026-02-15",
                    "endB",
                    "2026-03-01"),
                false)
            .path("data");
    assertEquals(coverage, analysis.path("coverage"));
    assertEquals(json.readTree("{\"27\":2}"), analysis.path("categoryCounts"));
    assertEquals(
        json.readTree("{\"UC0000000000000000000000\":1,\"UC1111111111111111111111\":1}"),
        analysis.path("channelCounts"));
    assertEquals(
        json.readTree("{\"short_0_600\":1,\"medium_601_1200\":1}"), analysis.path("durationBins"));
    assertEquals(660.0, analysis.path("medianSeconds").asDouble());
    assertEquals(
        json.readTree("{\"SUBSCRIPTION_ADDED_AT:2026-01\":1,\"PLAYLIST_ITEM_ADDED_AT:2026-02\":1}"),
        analysis.path("trendsBySourceMonth"));
    var comparison = analysis.path("periodComparison");
    assertEquals(
        json.readTree("{\"status\":\"sampled_events_only\",\"periodA\":1,\"periodB\":0}"),
        comparison.path("SUBSCRIPTION_ADDED_AT"));
    assertEquals(
        json.readTree("{\"status\":\"sampled_events_only\",\"periodA\":0,\"periodB\":1}"),
        comparison.path("PLAYLIST_ITEM_ADDED_AT"));
    var proposal =
        call(
                "plan_playlist",
                Map.of(
                    "topic",
                    "Fourier transforms",
                    "targetSeconds",
                    1800,
                    "maxVideoSeconds",
                    1200,
                    "language",
                    "en",
                    "maxVideos",
                    3),
                false)
            .path("data");
    String id = proposal.path("id").asText();
    var persisted = proposal.path("proposal");
    assertEquals("private", persisted.path("privacy").asText());
    assertEquals(2, persisted.path("videos").size());
    assertEquals(2, proposal.path("itemCount").asInt());
    assertEquals(1700, persisted.path("totalSeconds").asInt());
    assertEquals(100, persisted.path("shortfallSeconds").asInt());
    assertEquals(
        "APPROVAL_REQUIRED",
        call("commit_playlist", Map.of("draftId", id, "confirmed", true), true)
            .path("code")
            .asText());
    assertEquals(proposal, call("get_playlist_draft", Map.of("draftId", id), false).path("data"));
    // Test-only local administrator simulation against the real durable grant path. No live
    // account.
    var ds =
        new DriverManagerDataSource(
            postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
    var db = new JdbcTemplate(ds);
    String journalSql = "SELECT count(*) FROM write_journal";
    long deniedRows = db.queryForObject(journalSql, Long.class);
    assertEquals(0L, deniedRows);
    var store =
        new DraftStore(
            db,
            new TransactionTemplate(new DataSourceTransactionManager(ds)),
            json,
            Clock.systemUTC(),
            local.resolve("EducationalVideoCurator-approvals"));
    store.approve(
        UUID.fromString(id), "fixture-account", "APPROVE " + proposal.path("fingerprint").asText());
    var result = call("commit_playlist", Map.of("draftId", id), false).path("data");
    assertEquals("CREATED", result.path("state").asText());
    assertEquals("", result.path("playlistUrl").asText());
    assertEquals(2, result.path("confirmedItemCount").asInt());
    assertEquals(1700, result.path("confirmedTotalSeconds").asInt());
    for (int position = 0; position < persisted.path("videos").size(); position++) {
      var item = result.path("items").get(position);
      assertEquals(persisted.path("videos").get(position).path("id"), item.path("videoId"));
      assertEquals(position, item.path("position").asInt());
      assertEquals("CONFIRMED", item.path("status").asText());
    }
    long beforeReplay = db.queryForObject(journalSql, Long.class);
    assertEquals(1 + persisted.path("videos").size(), beforeReplay);
    var replay = call("commit_playlist", Map.of("draftId", id), false).path("data");
    long afterReplay = db.queryForObject(journalSql, Long.class);
    FixtureDemo.verifyReplay(result, replay, beforeReplay, afterReplay);
    var textDraft =
        call(
            "plan_playlist_from_text",
            Map.of(
                "requestText",
                "Make a 2-hour English playlist on Fourier transforms, maximum 20 minutes per video"),
            false);
    assertEquals("private", textDraft.at("/data/proposal/privacy").asText());
    assertEquals(7200, textDraft.at("/data/proposal/constraints/targetSeconds").asInt());
    assertEquals(1200, textDraft.at("/data/proposal/constraints/maxVideoSeconds").asInt());
    assertEquals(
        "NEEDS_CLARIFICATION",
        call("plan_playlist_from_text", Map.of("requestText", "Make a playlist"), true)
            .path("code")
            .asText());
    assertEquals(
        "INVALID_INPUT",
        call("find_similar_videos", Map.of("videoInput", "bad", "limit", 5), true)
            .path("code")
            .asText());
    assertEquals(
        "VIDEO_UNAVAILABLE",
        call("get_video_overview", Map.of("videoInput", "DELETED0000"), true)
            .path("code")
            .asText());
    assertEquals(
        "CHANNEL_UNAVAILABLE",
        call("find_similar_channels", Map.of("channelInput", "@UnknownFixture", "limit", 3), true)
            .path("code")
            .asText());

    // No live quota is involved. Saturate the fixture search ledger only.
    var journalCount = db.queryForObject(journalSql, Long.class);
    var draftCount = db.queryForObject("SELECT count(*) FROM drafts", Long.class);
    var day = LocalDate.now(ZoneId.of("America/Los_Angeles"));
    // Cover a Pacific midnight rollover between seeding the database and calling the server.
    for (var date : List.of(day, day.plusDays(1))) {
      db.update(
          "INSERT INTO quota_buckets(quota_date,bucket,configured_limit,consumed) VALUES (?, 'SEARCH_CALLS', 1, 1) ON CONFLICT (quota_date,bucket) DO UPDATE SET consumed=quota_buckets.configured_limit",
          date);
    }
    assertEquals(
        "QUOTA_BUDGET_EXCEEDED",
        call(
                "plan_playlist_from_text",
                Map.of(
                    "requestText",
                    "Make a 2-hour English playlist on Fourier transforms, maximum 20 minutes per video"),
                true)
            .path("code")
            .asText());
    assertEquals(journalCount, db.queryForObject(journalSql, Long.class));
    assertEquals(draftCount, db.queryForObject("SELECT count(*) FROM drafts", Long.class));

    var top = videos.get(0);
    assertTrue(top.path("score").asDouble() > 0);
    var demo = new Formatter(Locale.ROOT);
    demo.format("## Fourier transforms | Synthetic MCP demo%n%n");
    demo.format(
        "Discovered %d tools, %d resources and %d prompt via stdio.%n%n",
        tools.size(), resources.size(), prompts.size());
    demo.format(
        "- Top of %d similar videos: %s (TF-IDF composite score %.3f)%n",
        videos.size(), top.at("/video/title").asText(), top.path("score").asDouble());
    demo.format(
        "- %d related channels, %d recommendations, median sampled runtime %s%n",
        channels.size(),
        recommendations.size(),
        FixtureDemo.duration(analysis.path("medianSeconds").asInt()));
    demo.format(
        "- Private draft: %s of %s (%s short)%n%n",
        FixtureDemo.duration(persisted.path("totalSeconds").asInt()),
        FixtureDemo.duration(persisted.at("/constraints/targetSeconds").asInt()),
        FixtureDemo.duration(persisted.path("shortfallSeconds").asInt()));
    int index = 1;
    for (var video : persisted.path("videos")) {
      assertFalse(video.path("title").asText().isBlank());
      assertTrue(video.path("seconds").asInt() > 0);
      demo.format(
          "%d. %s (%s)%n",
          index++,
          video.path("title").asText(),
          FixtureDemo.duration(video.path("seconds").asInt()));
    }
    demo.format("%n- Before approval: APPROVAL_REQUIRED, %d journal entries%n", deniedRows);
    demo.format(
        "- Simulated approval: %d fixture items in draft order%n",
        result.path("confirmedItemCount").asInt());
    demo.format(
        "- Replay: identical result, PostgreSQL journal unchanged (%d -> %d rows)%n",
        beforeReplay, afterReplay);
    demo.format(
        "- Exhausted search budget: no extra draft or write%n%nNo YouTube playlist was created.%n");
    Files.createDirectories(Path.of("target/evidence"));
    walkthrough = demo.toString();
  }
}
