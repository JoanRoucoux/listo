package com.roucoux.listo.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "recipe_ingredient")
@IdClass(RecipeIngredientEntity.Key.class)
public class RecipeIngredientEntity implements Persistable<RecipeIngredientEntity.Key> {

    public record Key(UUID recipeId, int position) implements Serializable {}

    @Id
    private UUID recipeId;

    @Id
    private int position;

    @Column(nullable = false)
    private UUID articleId;

    @Column(nullable = false, length = 12)
    private String measure;

    @Column(precision = 7, scale = 2)
    private BigDecimal amount;

    protected RecipeIngredientEntity() {}

    public RecipeIngredientEntity(UUID recipeId, int position, UUID articleId, String measure, BigDecimal amount) {
        this.recipeId = recipeId;
        this.position = position;
        this.articleId = articleId;
        this.measure = measure;
        this.amount = amount;
    }

    public UUID recipeId() {
        return recipeId;
    }

    public int position() {
        return position;
    }

    public UUID articleId() {
        return articleId;
    }

    public String measure() {
        return measure;
    }

    public BigDecimal amount() {
        return amount;
    }

    @Override
    public RecipeIngredientEntity.Key getId() {
        return new Key(recipeId, position);
    }

    @Override
    @Transient
    public boolean isNew() {
        return true;
    }
}
