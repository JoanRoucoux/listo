package com.roucoux.listo.domain.model;

import java.time.Instant;
import java.util.UUID;

public record ListRecipe(UUID recipeId, String name, int servings, Instant addedAt) {}
