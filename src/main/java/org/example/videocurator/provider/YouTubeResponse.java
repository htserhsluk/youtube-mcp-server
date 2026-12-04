package org.example.videocurator.provider;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.StreamSupport;
import org.example.videocurator.domain.CuratorException;

/** Shared response policy for the official provider and login channel verification. */
public final class YouTubeResponse {
  private static final int MAX_CHARACTERS = 2_000_000;

  private YouTubeResponse() {}

  public static JsonNode receive(HttpClient http, HttpRequest request, ObjectMapper json)
      throws IOException, InterruptedException {
    var response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    if (response.body().length() > MAX_CHARACTERS)
      throw invalid("YouTube response exceeded the size limit.");
    JsonNode data;
    try {
      data =
          json.reader()
              .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
              .readTree(response.body());
    } catch (IOException e) {
      throw invalid("YouTube returned malformed JSON.");
    }
    if (data == null || !data.isObject()) throw invalid("Invalid YouTube response object.");
    if (response.statusCode() < 200 || response.statusCode() >= 300)
      throw mapError(response.statusCode(), data);
    return data;
  }

  public static CuratorException mapError(int status, JsonNode data) {
    String reason = data.path("error").path("errors").path(0).path("reason").asText();
    String code =
        switch (reason) {
          case "quotaExceeded", "dailyLimitExceeded", "dailyLimitExceededUnreg" ->
              "QUOTA_EXHAUSTED";
          case "youtubeSignupRequired" -> "YOUTUBE_CHANNEL_REQUIRED";
          case "channelNotFound" -> "CHANNEL_UNAVAILABLE";
          case "invalidCredentials", "authError" -> "AUTH_EXPIRED_OR_REVOKED";
          case "insufficientPermissions" -> "MISSING_SCOPE";
          case "rateLimitExceeded", "userRateLimitExceeded" -> "RATE_LIMITED";
          case "videoNotFound" -> "VIDEO_UNAVAILABLE";
          default ->
              status == 401
                  ? "AUTH_EXPIRED_OR_REVOKED"
                  : status == 429
                      ? "RATE_LIMITED"
                      : status >= 500 ? "UPSTREAM_TEMPORARY" : "UPSTREAM_REJECTED";
        };
    return new CuratorException(
        code,
        switch (code) {
          case "YOUTUBE_CHANNEL_REQUIRED" ->
              "Create a YouTube channel for this Google account, then authorize again.";
          default -> "YouTube request failed (HTTP " + status + ").";
        });
  }

  public static List<JsonNode> items(JsonNode data) {
    var items = data.path("items");
    if (!items.isArray() || items.size() > 50) throw invalid("Invalid YouTube items array.");
    return StreamSupport.stream(items.spliterator(), false)
        .map(
            item -> {
              if (!item.isObject()) throw invalid("Invalid YouTube item.");
              return item;
            })
        .toList();
  }

  public static List<String> channelIds(JsonNode data) {
    return items(data).stream().map(item -> id(item, "id", "UC[A-Za-z0-9_-]{22}")).toList();
  }

  static String id(JsonNode object, String key, String pattern) {
    String value = optionalText(object, key);
    if (!value.matches(pattern)) throw invalid("Invalid YouTube resource ID.");
    return value;
  }

  static String optionalText(JsonNode object, String key) {
    var value = object.path(key);
    if (value.isMissingNode()) return "";
    if (!value.isTextual()) throw invalid("Invalid YouTube text field.");
    return value.textValue();
  }

  static JsonNode object(JsonNode node, String key) {
    var child = node.path(key);
    if (!child.isObject()) throw invalid("Invalid nested YouTube object.");
    return child;
  }

  static CuratorException invalid(String message) {
    return new CuratorException("UPSTREAM_INVALID", message);
  }
}
