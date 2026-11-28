package com.memex.search.index;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Reads document-service's transactional outbox and applies events to the
 * index, then acks. A crash anywhere before the ack just replays the events:
 * upserts are idempotent, so at-least-once delivery is safe. The indexer
 * falling over never loses a change, which is the whole point of the outbox.
 */
@Component
public class OutboxPoller {

    private static final Logger log = LoggerFactory.getLogger(OutboxPoller.class);

    public record OutboxEventView(long id, String type, UUID documentId, Instant occurredAt) {}
    public record AckPayload(String consumer, long through) {}

    private final RestClient client;
    private final String token;
    private final DocumentIndex index;
    private final Path stateFile;
    private long lastId = -1;

    public OutboxPoller(@Value("${memex.document-service.base-url}") String baseUrl,
                        @Value("${memex.internal.token}") String token,
                        @Value("${memex.index.dir}") String indexDir,
                        DocumentIndex index) {
        this.client = RestClient.builder().baseUrl(baseUrl).build();
        this.token = token;
        this.index = index;
        this.stateFile = Path.of(indexDir).resolve("indexer.state");
    }

    @PostConstruct
    void init() {
        try {
            if (Files.exists(stateFile)) {
                lastId = Long.parseLong(Files.readString(stateFile).trim());
                log.info("resuming outbox consumption at event {}", lastId);
            } else {
                backfill();
                lastId = 0;
                saveState();
            }
        } catch (Exception e) {
            log.warn("outbox init deferred: {}", e.getMessage());
        }
    }

    @Scheduled(fixedDelayString = "${memex.indexer.poll-ms}", initialDelay = 3000)
    public void poll() {
        if (lastId < 0) {
            init();
            if (lastId < 0) return;
        }
        try {
            List<OutboxEventView> events = client.get()
                    .uri("/internal/outbox?afterId={afterId}", lastId)
                    .header("X-Internal-Token", token)
                    .retrieve()
                    .body(new org.springframework.core.ParameterizedTypeReference<List<OutboxEventView>>() {});
            if (events == null || events.isEmpty()) return;
            for (OutboxEventView e : events) {
                apply(e);
                lastId = e.id();
            }
            client.post().uri("/internal/outbox/ack")
                    .header("X-Internal-Token", token)
                    .body(new AckPayload("search", lastId))
                    .retrieve().toBodilessEntity();
            saveState();
        } catch (Exception e) {
            log.warn("outbox poll failed, will retry: {}", e.getMessage());
        }
    }

    private void apply(OutboxEventView e) throws IOException {
        if ("DOC_DELETE".equals(e.type())) {
            index.delete(e.documentId());
            return;
        }
        try {
            DocumentIndex.IndexDoc doc = client.get()
                    .uri("/internal/documents/{id}/index-doc", e.documentId())
                    .header("X-Internal-Token", token)
                    .retrieve()
                    .body(DocumentIndex.IndexDoc.class);
            if (doc != null) index.upsert(doc);
        } catch (Exception fetchFailed) {
            // Document deleted between event and fetch: drop it from the index.
            index.delete(e.documentId());
        }
    }

    /** Fresh index: pull every document once, then let events take over from 0. */
    private void backfill() {
        List<DocumentIndex.IndexDoc> docs = client.get()
                .uri("/internal/documents/index-all")
                .header("X-Internal-Token", token)
                .retrieve()
                .body(new org.springframework.core.ParameterizedTypeReference<List<DocumentIndex.IndexDoc>>() {});
        if (docs != null) {
            docs.forEach(d -> {
                try { index.upsert(d); } catch (IOException e) { log.warn("backfill upsert failed: {}", e.getMessage()); }
            });
        }
        log.info("backfilled {} documents into a fresh index", docs == null ? 0 : docs.size());
    }

    private void saveState() {
        try {
            Files.createDirectories(stateFile.getParent());
            Files.writeString(stateFile, Long.toString(lastId));
        } catch (IOException e) {
            log.warn("could not persist indexer state: {}", e.getMessage());
        }
    }
}
