package com.memex.dashboard.stats;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

/** Admin-only dashboard data: live identity/content figures plus aggregated analytics events. */
@RestController
@RequestMapping("/api/admin/dashboard")
public class DashboardController {

    public record DayTypeCount(LocalDate day, String type, long count) {}

    public record DayCount(LocalDate day, long count) {}

    public record Overview(int days, Map<String, Object> identity, Map<String, Long> totalsByType,
                           List<DayTypeCount> activity, List<DayCount> activeUsersByDay) {}

    private final JdbcClient jdbc;
    private final RestClient http;
    private final String token;

    public DashboardController(JdbcClient jdbc, @Value("${memex.document-service.url}") String baseUrl,
                               @Value("${memex.internal.token}") String token) {
        this.jdbc = jdbc;
        this.http = RestClient.builder().baseUrl(baseUrl).build();
        this.token = token;
    }

    @GetMapping("/overview")
    public Overview overview(@RequestParam(defaultValue = "30") int days) {
        int window = Math.max(1, Math.min(days, 90));
        Timestamp since = Timestamp.from(Instant.now().minus(window, ChronoUnit.DAYS).truncatedTo(ChronoUnit.DAYS));

        Map<String, Long> totals = new LinkedHashMap<>();
        jdbc.sql("SELECT type, COUNT(*) AS n FROM analytics.analytics_events WHERE occurred_at >= :s "
                        + "GROUP BY type ORDER BY type")
                .param("s", since)
                .query((rs, i) -> Map.entry(rs.getString("type"), rs.getLong("n")))
                .list().forEach(e -> totals.put(e.getKey(), e.getValue()));

        List<DayTypeCount> activity = jdbc.sql("SELECT CAST(occurred_at AS DATE) AS d, type, COUNT(*) AS n "
                        + "FROM analytics.analytics_events WHERE occurred_at >= :s "
                        + "GROUP BY CAST(occurred_at AS DATE), type ORDER BY d, type")
                .param("s", since)
                .query((rs, i) -> new DayTypeCount(rs.getObject("d", LocalDate.class), rs.getString("type"), rs.getLong("n")))
                .list();

        List<DayCount> dau = jdbc.sql("SELECT CAST(occurred_at AS DATE) AS d, COUNT(DISTINCT user_id) AS n "
                        + "FROM analytics.analytics_events WHERE occurred_at >= :s AND type = 'LOGIN' AND user_id IS NOT NULL "
                        + "GROUP BY CAST(occurred_at AS DATE) ORDER BY d")
                .param("s", since)
                .query((rs, i) -> new DayCount(rs.getObject("d", LocalDate.class), rs.getLong("n")))
                .list();

        return new Overview(window, identityStats(), totals, activity, dau);
    }

    private Map<String, Object> identityStats() {
        try {
            return http.get().uri("/internal/stats").header("X-Internal-Token", token).retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "identity service unavailable");
        }
    }
}
