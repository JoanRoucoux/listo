package com.roucoux.listo.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "invitation")
public class InvitationEntity {

    @Id
    private UUID id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 64, unique = true)
    private String tokenHash;

    @Column(nullable = false)
    private UUID householdId;

    @Column(nullable = false)
    private UUID invitedBy;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(unique = true)
    private UUID memberId;

    @Column
    private Instant usedAt;

    protected InvitationEntity() {}

    public InvitationEntity(
            UUID id,
            String tokenHash,
            UUID householdId,
            UUID invitedBy,
            Instant createdAt,
            Instant expiresAt,
            UUID memberId,
            Instant usedAt) {
        this.id = id;
        this.tokenHash = tokenHash;
        this.householdId = householdId;
        this.invitedBy = invitedBy;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.memberId = memberId;
        this.usedAt = usedAt;
    }

    public UUID id() {
        return id;
    }

    public String tokenHash() {
        return tokenHash;
    }

    public UUID householdId() {
        return householdId;
    }

    public UUID invitedBy() {
        return invitedBy;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public UUID memberId() {
        return memberId;
    }

    public Instant usedAt() {
        return usedAt;
    }
}
