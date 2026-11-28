package com.memex.document.admin;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Append-only record of admin actions on user accounts. Lives with the identity owner. */
@Entity
@Table(name = "audit_log")
public class AuditEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String actorId;

    @Column(nullable = false)
    private String actorEmail;

    @Column(nullable = false)
    private String action;

    @Column(nullable = false)
    private String targetUserId;

    @Column(nullable = false)
    private String targetEmail;

    @Column(length = 500)
    private String detail;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected AuditEntry() {}

    public AuditEntry(String actorId, String actorEmail, String action,
                      String targetUserId, String targetEmail, String detail) {
        this.actorId = actorId;
        this.actorEmail = actorEmail;
        this.action = action;
        this.targetUserId = targetUserId;
        this.targetEmail = targetEmail;
        this.detail = detail;
    }

    public Long getId() { return id; }
    public String getActorId() { return actorId; }
    public String getActorEmail() { return actorEmail; }
    public String getAction() { return action; }
    public String getTargetUserId() { return targetUserId; }
    public String getTargetEmail() { return targetEmail; }
    public String getDetail() { return detail; }
    public Instant getCreatedAt() { return createdAt; }
}
