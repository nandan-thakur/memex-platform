package com.memex.document.internalapi;

import com.memex.document.auth.Role;
import com.memex.document.docs.Document;
import com.memex.document.docs.DocumentRepository;
import com.memex.document.outbox.OutboxAck;
import com.memex.document.outbox.OutboxAckRepository;
import com.memex.document.outbox.OutboxEvent;
import com.memex.document.outbox.OutboxEventRepository;
import java.util.Arrays;
import java.time.Instant;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Service-to-service endpoints. Not user-facing: callers authenticate with the
 * shared internal token, and the access rules here mirror DocumentService so
 * other services (version, search) can make the same decision without a join.
 */
@RestController
@RequestMapping("/internal")
public class InternalController {

    private final DocumentRepository documents;
    private final OutboxEventRepository outbox;
    private final OutboxAckRepository acks;
    private final List<String> consumers;
    private final String internalToken;

    public InternalController(DocumentRepository documents, OutboxEventRepository outbox,
                              OutboxAckRepository acks,
                              @Value("${memex.internal.token}") String internalToken,
                              @Value("${memex.outbox.consumers:search,ai}") String consumers) {
        this.documents = documents;
        this.outbox = outbox;
        this.acks = acks;
        this.consumers = Arrays.asList(consumers.split(","));
        this.internalToken = internalToken;
    }

    public record OutboxEventView(long id, String type, UUID documentId, Instant occurredAt) {}

    public record IndexDocView(UUID documentId, String title, String contentText,
                               String spaceName, String ownerName, Instant updatedAt) {}

    public record AckPayload(String consumer, long through) {}

    /** Events after {@code afterId}, oldest first. search-service polls this. */
    @GetMapping("/outbox")
    public List<OutboxEventView> outbox(@RequestParam(defaultValue = "0") long afterId,
                                        @RequestHeader("X-Internal-Token") String token) {
        requireToken(token);
        return outbox.findTop100ByIdGreaterThanOrderByIdAsc(afterId).stream()
                .map(e -> new OutboxEventView(e.getId(), e.getType(), e.getDocumentId(), e.getOccurredAt()))
                .toList();
    }

    /**
     * Ack processed events. An event is deleted only after every configured
     * consumer has acked past it, so consumers never starve each other.
     */
    @PostMapping("/outbox/ack")
    @Transactional
    public void ack(@RequestBody AckPayload payload, @RequestHeader("X-Internal-Token") String token) {
        requireToken(token);
        var ack = acks.findById(payload.consumer())
                .orElse(new OutboxAck(payload.consumer(), 0));
        ack.setThrough(Math.max(ack.getThrough(), payload.through()));
        acks.save(ack);
        if (acks.countByConsumerIn(consumers) >= consumers.size()) {
            acks.minThrough(consumers).ifPresent(outbox::deleteAcked);
        }
    }

    /** Everything search-service needs to index one document. */
    @GetMapping("/documents/{id}/index-doc")
    @Transactional(readOnly = true)
    public IndexDocView indexDoc(@PathVariable UUID id, @RequestHeader("X-Internal-Token") String token) {
        requireToken(token);
        return toIndexDoc(documents.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "document not found")));
    }

    /** Full backfill for a fresh index (first boot, reindex). */
    @GetMapping("/documents/index-all")
    @Transactional(readOnly = true)
    public List<IndexDocView> indexAll(@RequestHeader("X-Internal-Token") String token) {
        requireToken(token);
        return documents.findAll().stream().map(this::toIndexDoc).toList();
    }

    private IndexDocView toIndexDoc(Document doc) {
        return new IndexDocView(doc.getId(), doc.getTitle(), doc.getContentText(),
                doc.getSpace() == null ? null : doc.getSpace().getName(),
                doc.getOwner().getDisplayName(), doc.getUpdatedAt());
    }

    private void requireToken(String token) {
        if (!internalToken.equals(token)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "bad internal token");
        }
    }

    public record AccessView(boolean canRead, boolean canWrite) {}

    @GetMapping("/documents/{id}/access")
    public AccessView access(@PathVariable UUID id, @RequestParam UUID userId, @RequestParam String role,
                             @RequestHeader("X-Internal-Token") String token) {
        requireToken(token);
        var doc = documents.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "document not found"));
        Role r = Role.valueOf(role);
        boolean canRead = true; // every signed-in role reads everything
        boolean canWrite = r != Role.VIEWER && (r == Role.ADMIN || doc.getOwner().getId().equals(userId));
        return new AccessView(canRead, canWrite);
    }
}
