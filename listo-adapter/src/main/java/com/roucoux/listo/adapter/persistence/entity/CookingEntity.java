package com.roucoux.listo.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "cooking")
public class CookingEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID householdId;

    @Column(nullable = false)
    private UUID recipeId;

    @Column(nullable = false)
    private UUID cookedBy;

    @Column(nullable = false)
    private Instant cookedAt;

    @Column(nullable = false)
    private UUID mutationId;

    private UUID mealId;

    protected CookingEntity() {}

    public CookingEntity(
            UUID id, UUID householdId, UUID recipeId, UUID cookedBy, Instant cookedAt, UUID mutationId, UUID mealId) {
        this.id = id;
        this.householdId = householdId;
        this.recipeId = recipeId;
        this.cookedBy = cookedBy;
        this.cookedAt = cookedAt;
        this.mutationId = mutationId;
        this.mealId = mealId;
    }

    public UUID id() {
        return id;
    }

    public UUID householdId() {
        return householdId;
    }

    public UUID recipeId() {
        return recipeId;
    }

    public UUID cookedBy() {
        return cookedBy;
    }

    public Instant cookedAt() {
        return cookedAt;
    }

    public UUID mutationId() {
        return mutationId;
    }

    public UUID mealId() {
        return mealId;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    @Transient
    public boolean isNew() {
        return true;
    }
}
