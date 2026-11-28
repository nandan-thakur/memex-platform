package com.memex.document.docs;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentRepository extends JpaRepository<Document, UUID> {
    List<Document> findAllByOrderByUpdatedAtDesc();
    List<Document> findBySpaceIdOrderByUpdatedAtDesc(UUID spaceId);
}
