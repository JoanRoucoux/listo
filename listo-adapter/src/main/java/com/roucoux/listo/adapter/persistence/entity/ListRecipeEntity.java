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
@Table(name = "list_recipe")
@IdClass(ListRecipeEntity.Key.class)
public class ListRecipeEntity {

    public record Key(UUID listId, UUID recipeId) implements Serializable {}

    @Id
    private UUID listId;

    @Id
    private UUID recipeId;

    @Column(nullable = false)
    private int servings;

    @Column(nullable = false)
    private Instant addedAt;

    protected ListRecipeEntity() {}

    public ListRecipeEntity(UUID listId, UUID recipeId, int servings, Instant addedAt) {
        this.listId = listId;
        this.recipeId = recipeId;
        this.servings = servings;
        this.addedAt = addedAt;
    }

    public UUID listId() {
        return listId;
    }

    public UUID recipeId() {
        return recipeId;
    }

    public int servings() {
        return servings;
    }

    public Instant addedAt() {
        return addedAt;
    }
}
