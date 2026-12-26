package com.roucoux.listo.domain.model;

import java.util.UUID;

public record UnplannedRecipe(UUID recipeId, String name, int servings, MealShopping shopping) {}
