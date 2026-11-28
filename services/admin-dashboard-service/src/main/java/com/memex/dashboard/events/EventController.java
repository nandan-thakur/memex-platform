package com.memex.dashboard.events;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Fire-and-forget ingest used by the other services (AnalyticsClient). Internal token only. */
@RestController
@RequestMapping("/internal")
public class EventController {

    /** Event types the dashboard knows how to chart. Unknown types are rejected, not stored. */
    static final Set<String> TYPES = Set.of(
            "LOGIN", "SIGNUP", "SEARCH", "VERSION_RECORDED", "AI_ASK", "DOC_UPSERT", "DOC_DELETE");

    public record EventPayload(String type, String source, String userId, String documentId,
                               Instant occurredAt, Map<String, String> props) {}

    private final EventStore store;
    private final String internalToken;

    public EventController(EventStore store, @Value("${memex.internal.token}") String internalToken) {
        this.store = store;
        this.internalToken = internalToken;
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void ingest(@RequestBody EventPayload e, @RequestHeader("X-Internal-Token") String token) {
        if (!internalToken.equals(token)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "bad internal token");
        if (e.type() == null || !TYPES.contains(e.type())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "unknown event type");
        }
        store.insert(e.type(), e.source() == null ? "unknown" : e.source(), e.userId(), e.documentId(),
                e.props(), e.occurredAt());
    }
}
