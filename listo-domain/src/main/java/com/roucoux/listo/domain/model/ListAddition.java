package com.roucoux.listo.domain.model;

import java.util.List;
import java.util.UUID;

public record ListAddition(UUID mutationId, List<Servings> recipes, List<Line> lines, int skipped) {

    public record Servings(UUID recipeId, int servings) {}

    public record Line(UUID articleId, int quantity, UUID recipeId) {}
}
