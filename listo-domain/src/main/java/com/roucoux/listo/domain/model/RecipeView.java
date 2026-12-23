package com.roucoux.listo.domain.model;

import java.time.Instant;
import java.util.List;

public record RecipeView(
        Recipe recipe, Member author, List<IngredientView> ingredients, int cookedCount, Instant lastCookedAt) {}
