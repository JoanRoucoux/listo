package com.roucoux.listo.domain.model;

import java.util.List;
import java.util.UUID;

public record RecipeDraft(
        UUID mutationId,
        String name,
        int servings,
        Integer minutes,
        List<RecipeLabel> labels,
        String sourceUrl,
        List<IngredientDraft> ingredients,
        List<String> steps) {}
