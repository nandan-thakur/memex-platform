package com.memex.document.docs;

import java.time.Instant;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentRepository extends JpaRepository<Document, UUID> {
    List<Document> findAllByOrderByUpdatedAtDesc();
    List<Document> findBySpaceIdOrderByUpdatedAtDesc(UUID spaceId);

    @Query("select d.createdAt from Document d where d.createdAt >= :since")
    List<Instant> createdSince(@Param("since") Instant since);

    @Query("select d.owner.displayName as name, count(d) as total from Document d "
            + "group by d.owner.displayName order by count(d) desc")
    List<AuthorCount> topAuthors(Pageable pageable);

    interface AuthorCount {
        String getName();
        long getTotal();
    }
}
