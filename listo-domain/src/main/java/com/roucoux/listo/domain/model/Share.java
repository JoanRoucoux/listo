package com.roucoux.listo.domain.model;

import java.util.UUID;

public record Share(UUID itemId, UUID recipeId, int quantity) {}
