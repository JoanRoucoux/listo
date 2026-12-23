package com.roucoux.listo.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.io.Serializable;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "recipe_step")
@IdClass(RecipeStepEntity.Key.class)
public class RecipeStepEntity implements Persistable<RecipeStepEntity.Key> {

    public record Key(UUID recipeId, int position) implements Serializable {}

    @Id
    private UUID recipeId;

    @Id
    private int position;

    @Column(nullable = false, length = 1000)
    private String text;

    protected RecipeStepEntity() {}

    public RecipeStepEntity(UUID recipeId, int position, String text) {
        this.recipeId = recipeId;
        this.position = position;
        this.text = text;
    }

    public UUID recipeId() {
        return recipeId;
    }

    public int position() {
        return position;
    }

    public String text() {
        return text;
    }

    @Override
    public RecipeStepEntity.Key getId() {
        return new Key(recipeId, position);
    }

    @Override
    @Transient
    public boolean isNew() {
        return true;
    }
}
