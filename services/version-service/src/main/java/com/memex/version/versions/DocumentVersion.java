package com.memex.version.versions;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * One saved version of a document's plain-text content. Storage is diff-based:
 * most rows hold only the line-level operations that turn the previous version
 * into this one; every SNAPSHOT_EVERY-th version (and the first) stores a full
 * snapshot so reconstruction never walks the whole history.
 */
@Entity
@Table(name = "document_versions", indexes = @Index(columnList = "documentId,versionNo", unique = true))
public class DocumentVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID documentId;

    @Column(nullable = false)
    private int versionNo;

    /** Full content, present on snapshot rows only. */
    @Column(columnDefinition = "TEXT")
    private String snapshot;

    /** JSON-encoded line ops (see DiffEngine) from the previous version, null on snapshots. */
    @Column(columnDefinition = "TEXT")
    private String ops;

    @Column(nullable = false)
    private UUID authorId;

    @Column(nullable = false)
    private String authorName;

    /** Title at save time, so the history list reads naturally. */
    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected DocumentVersion() {}

    public DocumentVersion(UUID documentId, int versionNo, String snapshot, String ops,
                           UUID authorId, String authorName, String title) {
        this.documentId = documentId;
        this.versionNo = versionNo;
        this.snapshot = snapshot;
        this.ops = ops;
        this.authorId = authorId;
        this.authorName = authorName;
        this.title = title;
    }

    public UUID getId() { return id; }
    public UUID getDocumentId() { return documentId; }
    public int getVersionNo() { return versionNo; }
    public String getSnapshot() { return snapshot; }
    public String getOps() { return ops; }
    public UUID getAuthorId() { return authorId; }
    public String getAuthorName() { return authorName; }
    public String getTitle() { return title; }
    public Instant getCreatedAt() { return createdAt; }
}
