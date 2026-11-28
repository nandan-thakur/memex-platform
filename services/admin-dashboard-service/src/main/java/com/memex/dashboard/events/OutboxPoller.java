package com.memex.dashboard.events;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Consumes document-service's transactional outbox as consumer "analytics":
 * document upserts and deletes become analytics events. Cursor and events are
 * stored before the ack, so a crash replays at worst (at-least-once).
 */
@Component
public class OutboxPoller {

    static final String CONSUMER = "analytics";
    private static final Logger log = LoggerFactory.getLogger(OutboxPoller.class);

    private final RestClient http;
    private final String token;
    private final EventStore store;
    private final boolean enabled;

    public OutboxPoller(@Value("${memex.document-service.url}") String baseUrl,
                        @Value("${memex.internal.token}") String token,
                        @Value("${memex.poller.enabled}") boolean enabled, EventStore store) {
        this.http = RestClient.builder().baseUrl(baseUrl).build();
        this.token = token;
        this.enabled = enabled;
        this.store = store;
    }

    @Scheduled(fixedDelayString = "${memex.poller.interval-ms}", initialDelay = 3000)
    public void poll() {
        if (!enabled) return;
        try {
            pollOnce();
        } catch (RuntimeException e) {
            log.debug("outbox poll skipped: {}", e.getMessage());
        }
    }

    /** Processes one page; returns the number of events stored. Package-visible for tests. */
    int pollOnce() {
        long cursor = store.cursor(CONSUMER);
        List<Map<String, Object>> page = http.get().uri("/internal/outbox?afterId={a}", cursor)
                .header("X-Internal-Token", token).retrieve()
                .body(new ParameterizedTypeReference<List<Map<String, Object>>>() {});
        if (page == null || page.isEmpty()) return 0;
        long max = cursor;
        for (Map<String, Object> ev : page) {
            long id = ((Number) ev.get("id")).longValue();
            store.insert(String.valueOf(ev.get("type")), "document-service", null,
                    String.valueOf(ev.get("documentId")), Map.of(), Instant.parse(String.valueOf(ev.get("occurredAt"))));
            max = Math.max(max, id);
        }
        store.saveCursor(CONSUMER, max);
        http.post().uri("/internal/outbox/ack").header("X-Internal-Token", token)
                .body(Map.of("consumer", CONSUMER, "through", max)).retrieve().toBodilessEntity();
        return page.size();
    }
}
