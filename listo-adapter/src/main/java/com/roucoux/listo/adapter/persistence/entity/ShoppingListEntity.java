package com.roucoux.listo.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "shopping_list", indexes = @Index(columnList = "store_id"))
public class ShoppingListEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID storeId;

    @Column(nullable = false)
    private long revision;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant startedAt;

    private Instant finishedAt;

    private Integer carried;

    private Integer carriedAgain;

    private Integer completeRecipes;

    protected ShoppingListEntity() {}

    public ShoppingListEntity(
            UUID id,
            UUID storeId,
            long revision,
            Instant createdAt,
            Instant startedAt,
            Instant finishedAt,
            Integer carried,
            Integer carriedAgain,
            Integer completeRecipes) {
        this.id = id;
        this.storeId = storeId;
        this.revision = revision;
        this.createdAt = createdAt;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.carried = carried;
        this.carriedAgain = carriedAgain;
        this.completeRecipes = completeRecipes;
    }

    public UUID id() {
        return id;
    }

    public UUID storeId() {
        return storeId;
    }

    public long revision() {
        return revision;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant startedAt() {
        return startedAt;
    }

    public Instant finishedAt() {
        return finishedAt;
    }

    public Integer carried() {
        return carried;
    }

    public Integer carriedAgain() {
        return carriedAgain;
    }

    public Integer completeRecipes() {
        return completeRecipes;
    }
}
