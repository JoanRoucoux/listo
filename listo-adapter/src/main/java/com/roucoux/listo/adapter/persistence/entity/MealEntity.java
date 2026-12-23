package com.roucoux.listo.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(
        name = "meal",
        indexes = @Index(columnList = "household_id, day"),
        uniqueConstraints = @UniqueConstraint(columnNames = {"household_id", "mutation_id"}))
public class MealEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID householdId;

    @Column(nullable = false)
    private UUID recipeId;

    @Column(nullable = false)
    private LocalDate day;

    @Column(nullable = false, length = 7)
    private String slot;

    @Column(nullable = false)
    private int meals;

    @Column(nullable = false)
    private UUID mutationId;

    @Column(nullable = false)
    private Instant plannedAt;

    private Instant cookedAt;

    private Instant removedAt;

    private Instant stretchedAt;

    protected MealEntity() {}

    public MealEntity(
            UUID id,
            UUID householdId,
            UUID recipeId,
            LocalDate day,
            String slot,
            int meals,
            UUID mutationId,
            Instant plannedAt,
            Instant cookedAt,
            Instant stretchedAt) {
        this.id = id;
        this.householdId = householdId;
        this.recipeId = recipeId;
        this.day = day;
        this.slot = slot;
        this.meals = meals;
        this.mutationId = mutationId;
        this.plannedAt = plannedAt;
        this.cookedAt = cookedAt;
        this.stretchedAt = stretchedAt;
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

    public LocalDate day() {
        return day;
    }

    public String slot() {
        return slot;
    }

    public int meals() {
        return meals;
    }

    public UUID mutationId() {
        return mutationId;
    }

    public Instant plannedAt() {
        return plannedAt;
    }

    public Instant cookedAt() {
        return cookedAt;
    }

    public Instant stretchedAt() {
        return stretchedAt;
    }

    public Instant removedAt() {
        return removedAt;
    }

    public void remove(Instant at) {
        this.removedAt = at;
    }
}
