package com.roucoux.listo.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "applied_mutation")
@IdClass(AppliedMutationEntity.Key.class)
public class AppliedMutationEntity {

    public record Key(UUID householdId, UUID mutationId) implements Serializable {}

    @Id
    private UUID householdId;

    @Id
    private UUID mutationId;

    @Column(nullable = false)
    private UUID articleId;

    @Column(nullable = false)
    private Instant appliedAt;

    protected AppliedMutationEntity() {}

    public AppliedMutationEntity(UUID householdId, UUID mutationId, UUID articleId, Instant appliedAt) {
        this.householdId = householdId;
        this.mutationId = mutationId;
        this.articleId = articleId;
        this.appliedAt = appliedAt;
    }

    public UUID householdId() {
        return householdId;
    }

    public UUID mutationId() {
        return mutationId;
    }

    public UUID articleId() {
        return articleId;
    }

    public Instant appliedAt() {
        return appliedAt;
    }
}
