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
@Table(name = "member")
public class MemberEntity {

    @Id
    private UUID id;

    @Column(nullable = false, length = 40)
    private String firstName;

    @Column(nullable = false, length = 60, unique = true)
    private String username;

    @Column
    private UUID householdId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 64, unique = true)
    private String recoveryCodeHash;

    @Column(nullable = false)
    private Instant createdAt;

    @Column
    private Instant enrolledAt;

    protected MemberEntity() {}

    public MemberEntity(
            UUID id,
            String firstName,
            String username,
            UUID householdId,
            String recoveryCodeHash,
            Instant createdAt,
            Instant enrolledAt) {
        this.id = id;
        this.firstName = firstName;
        this.username = username;
        this.householdId = householdId;
        this.recoveryCodeHash = recoveryCodeHash;
        this.createdAt = createdAt;
        this.enrolledAt = enrolledAt;
    }

    public UUID id() {
        return id;
    }

    public String firstName() {
        return firstName;
    }

    public String username() {
        return username;
    }

    public UUID householdId() {
        return householdId;
    }

    public String recoveryCodeHash() {
        return recoveryCodeHash;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant enrolledAt() {
        return enrolledAt;
    }
}
