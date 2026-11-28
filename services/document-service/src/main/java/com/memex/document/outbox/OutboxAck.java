package com.memex.document.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Per-consumer high-water mark. An event is deleted only once EVERY
 * configured consumer (search, ai) has acked past it, so one consumer's
 * progress never starves another.
 */
@Entity
@Table(name = "outbox_acks")
public class OutboxAck {

    @Id
    private String consumer;

    @Column(nullable = false)
    private long through;

    protected OutboxAck() {}

    public OutboxAck(String consumer, long through) {
        this.consumer = consumer;
        this.through = through;
    }

    public String getConsumer() { return consumer; }
    public long getThrough() { return through; }
    public void setThrough(long through) { this.through = through; }
}
