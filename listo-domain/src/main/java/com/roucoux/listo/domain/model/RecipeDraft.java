package com.roucoux.listo.domain.model;

import java.util.List;

public record RecipeDraft(
        String name,
        int servings,
        Integer minutes,
        List<RecipeLabel> labels,
        String sourceUrl,
        List<IngredientDraft> ingredients,
        List<String> steps) {}
