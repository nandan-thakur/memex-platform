package com.memex.document.internalapi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.memex.document.outbox.OutboxAck;
import com.memex.document.outbox.OutboxAckRepository;
import com.memex.document.outbox.OutboxEvent;
import com.memex.document.outbox.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * The reaper rule: an event is deleted only once EVERY configured consumer
 * (search AND ai here) has acked past it.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:outbox-reaper-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class OutboxAckReaperTest {

    private static final String TOKEN = "dev-internal-token-change-me";

    @Autowired InternalController controller;
    @Autowired OutboxEventRepository outbox;
    @Autowired OutboxAckRepository acks;

    @BeforeEach
    void setUp() {
        outbox.deleteAll();
        acks.deleteAll();
    }

    private void ack(String consumer, long through) {
        controller.ack(new InternalController.AckPayload(consumer, through), TOKEN);
    }

    @Test
    void eventsSurviveUntilAllConsumersAck() {
        outbox.save(new OutboxEvent(OutboxEvent.DOC_UPSERT, java.util.UUID.randomUUID()));
        outbox.save(new OutboxEvent(OutboxEvent.DOC_UPSERT, java.util.UUID.randomUUID()));
        long max = outbox.findAll().stream().mapToLong(OutboxEvent::getId).max().orElseThrow();

        ack("search", max);
        assertEquals(2, outbox.count()); // ai has not acked: nothing deleted

        ack("ai", max);
        assertEquals(0, outbox.count()); // both acked: reaped
    }

    @Test
    void reaperRespectsTheSlowestConsumer() {
        outbox.save(new OutboxEvent(OutboxEvent.DOC_UPSERT, java.util.UUID.randomUUID()));
        outbox.save(new OutboxEvent(OutboxEvent.DOC_UPSERT, java.util.UUID.randomUUID()));
        var ids = outbox.findAll().stream().map(OutboxEvent::getId).sorted().toList();

        ack("search", ids.get(1)); // search is fully caught up
        ack("ai", ids.get(0));     // ai is one behind: only the first event may go
        assertEquals(1, outbox.count());
        assertEquals(ids.get(1), outbox.findAll().getFirst().getId());
    }

    @Test
    void ackIsMonotonicAndUnknownConsumersDontReap() {
        outbox.save(new OutboxEvent(OutboxEvent.DOC_UPSERT, java.util.UUID.randomUUID()));
        long id = outbox.findAll().getFirst().getId();

        ack("mystery", id); // a consumer outside the configured set
        assertEquals(1, outbox.count());

        ack("search", id);
        ack("search", 0); // a stale lower ack never moves the high-water mark back
        assertEquals(id, acks.findById("search").map(OutboxAck::getThrough).orElseThrow());
        assertEquals(1, outbox.count()); // ai still missing
    }

    @Test
    void badTokenIsRejected() {
        var ex = assertThrows(ResponseStatusException.class,
                () -> controller.ack(new InternalController.AckPayload("search", 1), "wrong"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }
}
