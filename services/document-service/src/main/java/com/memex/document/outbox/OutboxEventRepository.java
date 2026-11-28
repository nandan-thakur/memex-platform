package com.memex.document.outbox;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    List<OutboxEvent> findTop100ByIdGreaterThanOrderByIdAsc(long afterId);

    @Modifying
    @Query("delete from OutboxEvent e where e.id <= :through")
    int deleteAcked(@Param("through") long through);
}
