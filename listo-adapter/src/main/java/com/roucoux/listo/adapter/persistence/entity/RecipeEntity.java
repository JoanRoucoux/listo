package com.roucoux.listo.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "recipe")
public class RecipeEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID householdId;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(nullable = false)
    private int servings;

    private Integer minutes;

    @Column(nullable = false, length = 40)
    private String labels;

    @Column(length = 2000)
    private String sourceUrl;

    @Column(nullable = false)
    private UUID author;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant removedAt;

    @Column(updatable = false)
    private Instant sourcedAt;

    @Column(updatable = false)
    private UUID mutationId;

    protected RecipeEntity() {}

    public RecipeEntity(
            UUID id,
            UUID householdId,
            String name,
            int servings,
            Integer minutes,
            String labels,
            String sourceUrl,
            UUID author,
            Instant createdAt,
            Instant removedAt) {
        this.id = id;
        this.householdId = householdId;
        this.name = name;
        this.servings = servings;
        this.minutes = minutes;
        this.labels = labels;
        this.sourceUrl = sourceUrl;
        this.author = author;
        this.createdAt = createdAt;
        this.removedAt = removedAt;
    }

    public UUID id() {
        return id;
    }

    public UUID householdId() {
        return householdId;
    }

    public String name() {
        return name;
    }

    public int servings() {
        return servings;
    }

    public Integer minutes() {
        return minutes;
    }

    public String labels() {
        return labels;
    }

    public String sourceUrl() {
        return sourceUrl;
    }

    public UUID author() {
        return author;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant removedAt() {
        return removedAt;
    }

    public Instant sourcedAt() {
        return sourcedAt;
    }

    public void remove(Instant at) {
        this.removedAt = at;
    }
}
