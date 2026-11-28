package com.memex.dashboard.events;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/** Writes raw events into the analytics schema (owned by this service). */
@Repository
public class EventStore {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public EventStore(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public void insert(String type, String source, String userId, String documentId,
                       Map<String, String> props, Instant occurredAt) {
        String propsJson = json.writeValueAsString(props == null ? Map.of() : props);
        if (propsJson.length() > 2000) propsJson = "{}";
        jdbc.sql("INSERT INTO analytics.analytics_events (type, source, user_id, document_id, props, occurred_at) "
                        + "VALUES (:type, :source, :userId, :documentId, :props, :at)")
                .param("type", type).param("source", source).param("userId", userId)
                .param("documentId", documentId).param("props", propsJson)
                .param("at", Timestamp.from(occurredAt == null ? Instant.now() : occurredAt))
                .update();
    }

    public long cursor(String consumer) {
        return jdbc.sql("SELECT through FROM analytics.poll_cursor WHERE consumer = :c").param("c", consumer)
                .query(Long.class).optional().orElse(0L);
    }

    public void saveCursor(String consumer, long through) {
        int updated = jdbc.sql("UPDATE analytics.poll_cursor SET through = :t WHERE consumer = :c")
                .param("t", through).param("c", consumer).update();
        if (updated == 0) {
            jdbc.sql("INSERT INTO analytics.poll_cursor (consumer, through) VALUES (:c, :t)")
                    .param("c", consumer).param("t", through).update();
        }
    }
}
