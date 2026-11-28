package com.memex.document.outbox;

import java.util.Collection;
import java.util.OptionalLong;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutboxAckRepository extends JpaRepository<OutboxAck, String> {

    long countByConsumerIn(Collection<String> consumers);

    @Query("select min(a.through) from OutboxAck a where a.consumer in :consumers")
    OptionalLong minThrough(@Param("consumers") Collection<String> consumers);
}
