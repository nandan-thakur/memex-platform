package com.memex.version.versions;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentVersionRepository extends JpaRepository<DocumentVersion, UUID> {

    Optional<DocumentVersion> findTopByDocumentIdOrderByVersionNoDesc(UUID documentId);

    List<DocumentVersion> findByDocumentIdOrderByVersionNoDesc(UUID documentId);

    Optional<DocumentVersion> findTopByDocumentIdAndSnapshotIsNotNullAndVersionNoLessThanEqualOrderByVersionNoDesc(
            UUID documentId, int versionNo);

    List<DocumentVersion> findByDocumentIdAndVersionNoGreaterThanAndVersionNoLessThanEqualOrderByVersionNoAsc(
            UUID documentId, int fromExclusive, int toInclusive);
}
