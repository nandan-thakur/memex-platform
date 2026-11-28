package com.memex.document.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Transactional outbox row. Written in the SAME database transaction as the
 * document change it describes, so a change never lands without its event
 * (the failure mode of a naive dual write: document saved, index call fails).
 * search-service polls these and acks once indexed; un-acked rows survive
 * restarts and are simply replayed.
 */
@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

    public static final String DOC_UPSERT = "DOC_UPSERT";
    public static final String DOC_DELETE = "DOC_DELETE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String type;

    @Column(nullable = false)
    private UUID documentId;

    @Column(nullable = false)
    private Instant occurredAt = Instant.now();

    protected OutboxEvent() {}

    public OutboxEvent(String type, UUID documentId) {
        this.type = type;
        this.documentId = documentId;
    }

    public Long getId() { return id; }
    public String getType() { return type; }
    public UUID getDocumentId() { return documentId; }
    public Instant getOccurredAt() { return occurredAt; }
}
