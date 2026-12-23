package com.roucoux.listo.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "list_item_recipe")
@IdClass(ListItemRecipeEntity.Key.class)
public class ListItemRecipeEntity {

    public record Key(UUID itemId, UUID recipeId) implements Serializable {}

    @Id
    private UUID itemId;

    @Id
    private UUID recipeId;

    @Column(nullable = false)
    private int quantity;

    protected ListItemRecipeEntity() {}

    public ListItemRecipeEntity(UUID itemId, UUID recipeId, int quantity) {
        this.itemId = itemId;
        this.recipeId = recipeId;
        this.quantity = quantity;
    }

    public UUID itemId() {
        return itemId;
    }

    public UUID recipeId() {
        return recipeId;
    }

    public int quantity() {
        return quantity;
    }
}
