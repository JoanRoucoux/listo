package com.roucoux.listo.domain.model;

import java.util.UUID;

public record PlannedRecipe(UUID id, String name, int servings, boolean removed) {}
