package com.roucoux.listo.domain.model;

import java.util.List;

public record ImportedRecipe(
        String name,
        String site,
        String sourceUrl,
        int servings,
        Integer minutes,
        List<ImportedIngredient> ingredients,
        List<String> steps) {}
