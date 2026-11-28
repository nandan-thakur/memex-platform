package com.memex.common.analytics;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;

/**
 * Fire-and-forget publisher for analytics events. Posts to admin-dashboard-service
 * {@code /internal/events} with the shared internal token. Analytics must never
 * break a user request, so a blank URL disables it and every failure is swallowed.
 */
public class AnalyticsClient {

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final String url;
    private final String internalToken;
    private final String source;

    public AnalyticsClient(String baseUrl, String internalToken, String source) {
        this.url = baseUrl == null || baseUrl.isBlank() ? null : baseUrl.replaceAll("/+$", "") + "/internal/events";
        this.internalToken = internalToken;
        this.source = source;
    }

    public boolean enabled() {
        return url != null;
    }

    /** Emit one event. {@code userId} may be null; {@code props} values are rendered as strings. */
    public void emit(String type, String userId, Map<String, ?> props) {
        if (url == null) return;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(3))
                    .header("Content-Type", "application/json")
                    .header("X-Internal-Token", internalToken)
                    .POST(HttpRequest.BodyPublishers.ofString(toJson(source, type, userId, props)))
                    .build();
            http.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                    .exceptionally(e -> null);
        } catch (RuntimeException ignored) {
            // never fail the caller
        }
    }

    static String toJson(String source, String type, String userId, Map<String, ?> props) {
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"type\":").append(quote(type));
        sb.append(",\"source\":").append(quote(source));
        sb.append(",\"userId\":").append(userId == null ? "null" : quote(userId));
        sb.append(",\"occurredAt\":").append(quote(Instant.now().toString()));
        sb.append(",\"props\":{");
        boolean first = true;
        for (var e : new TreeMap<String, Object>(props == null ? Map.of() : props).entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append(quote(e.getKey())).append(':').append(quote(String.valueOf(e.getValue())));
        }
        return sb.append("}}").toString();
    }

    static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.append('"').toString();
    }
}
