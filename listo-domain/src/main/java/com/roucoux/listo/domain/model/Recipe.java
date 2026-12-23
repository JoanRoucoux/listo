package com.roucoux.listo.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Recipe(
        UUID id,
        UUID householdId,
        String name,
        int servings,
        Integer minutes,
        List<RecipeLabel> labels,
        String sourceUrl,
        UUID authorId,
        Instant createdAt,
        List<Ingredient> ingredients,
        List<String> steps) {

    public Recipe {
        labels = List.copyOf(labels);
        ingredients = List.copyOf(ingredients);
        steps = List.copyOf(steps);
    }
}
