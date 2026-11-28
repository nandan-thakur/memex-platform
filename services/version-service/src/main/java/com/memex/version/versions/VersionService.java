package com.memex.version.versions;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Diff-based versioning: a save stores only the line ops against the previous
 * version, every SNAPSHOT_EVERY-th version stores a full snapshot so reads
 * stay O(SNAPSHOT_EVERY) ops instead of O(history).
 */
@Service
public class VersionService {

    static final int SNAPSHOT_EVERY = 10;

    private final DocumentVersionRepository versions;
    private final DiffEngine diffEngine;
    private final DocumentAccessClient accessClient;

    public VersionService(DocumentVersionRepository versions, DiffEngine diffEngine,
                          DocumentAccessClient accessClient) {
        this.versions = versions;
        this.diffEngine = diffEngine;
        this.accessClient = accessClient;
    }

    @Transactional
    public DocumentVersion record(UUID documentId, UUID authorId, String role, String authorName,
                                  String title, String contentText) {
        var access = accessClient.access(documentId, authorId, role);
        if (!access.canWrite()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "no write access to this document");
        }
        int nextNo = versions.findTopByDocumentIdOrderByVersionNoDesc(documentId)
                .map(v -> v.getVersionNo() + 1).orElse(1);
        DocumentVersion v;
        if (nextNo == 1 || nextNo % SNAPSHOT_EVERY == 1) {
            v = new DocumentVersion(documentId, nextNo, contentText, null, authorId, authorName, title);
        } else {
            String previous = reconstruct(documentId, nextNo - 1);
            String ops = diffEngine.toJson(diffEngine.diff(previous, contentText));
            v = new DocumentVersion(documentId, nextNo, null, ops, authorId, authorName, title);
        }
        return versions.save(v);
    }

    @Transactional(readOnly = true)
    public List<DocumentVersion> list(UUID documentId, UUID userId, String role) {
        requireReadable(documentId, userId, role);
        return versions.findByDocumentIdOrderByVersionNoDesc(documentId);
    }

    /** Reconstructs the exact content of version {@code versionNo}. */
    @Transactional(readOnly = true)
    public String reconstruct(UUID documentId, int versionNo) {
        var base = versions
                .findTopByDocumentIdAndSnapshotIsNotNullAndVersionNoLessThanEqualOrderByVersionNoDesc(
                        documentId, versionNo);
        String text = base.map(DocumentVersion::getSnapshot).orElse("");
        int fromExclusive = base.map(DocumentVersion::getVersionNo).orElse(0);
        for (DocumentVersion v : versions
                .findByDocumentIdAndVersionNoGreaterThanAndVersionNoLessThanEqualOrderByVersionNoAsc(
                        documentId, fromExclusive, versionNo)) {
            if (v.getSnapshot() != null) {
                text = v.getSnapshot();
            } else {
                text = diffEngine.apply(text, diffEngine.fromJson(v.getOps()));
            }
        }
        return text;
    }

    /** Ops that turned version n-1 into n, for the diff view. Version 1 diffs against empty. */
    @Transactional(readOnly = true)
    public List<DiffEngine.Op> opsVsPrevious(UUID documentId, int versionNo) {
        String before = versionNo <= 1 ? "" : reconstruct(documentId, versionNo - 1);
        return diffEngine.diff(before, reconstruct(documentId, versionNo));
    }

    public DocumentVersion getMeta(UUID documentId, int versionNo) {
        return versions.findByDocumentIdOrderByVersionNoDesc(documentId).stream()
                .filter(v -> v.getVersionNo() == versionNo).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "version not found"));
    }

    public void requireReadable(UUID documentId, UUID userId, String role) {
        if (!accessClient.access(documentId, userId, role).canRead()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "no read access to this document");
        }
    }
}
