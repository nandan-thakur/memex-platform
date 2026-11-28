package com.memex.document.docs;

import com.memex.document.auth.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/**
 * A document. Content is stored twice: the editor's JSON document (contentJson)
 * and its extracted plain text (contentText) which feeds search and embeddings
 * later. The {@link Version} field gives optimistic concurrency: a save that
 * arrives with a stale version is rejected instead of silently overwriting.
 */
@Entity
@Table(name = "documents")
public class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String title;

    /** TipTap/ProseMirror JSON. Stored as jsonb on Postgres. */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String contentJson;

    /** Plain-text rendering of contentJson, maintained on every save. */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String contentText;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "space_id")
    private Space space;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Version
    private long version;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    protected Document() {}

    public Document(String title, String contentJson, String contentText, Space space, User owner) {
        this.title = title;
        this.contentJson = contentJson;
        this.contentText = contentText;
        this.space = space;
        this.owner = owner;
    }

    public UUID getId() { return id; }
    public String getTitle() { return title; }
    public String getContentJson() { return contentJson; }
    public String getContentText() { return contentText; }
    public Space getSpace() { return space; }
    public User getOwner() { return owner; }
    public long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void update(String title, String contentJson, String contentText, Space space) {
        this.title = title;
        this.contentJson = contentJson;
        this.contentText = contentText;
        this.space = space;
        this.updatedAt = Instant.now();
    }
}
