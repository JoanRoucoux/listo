package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.RecipeView;
import java.util.UUID;

public interface CookRecipeUseCase {

    RecipeView cook(UUID memberId, UUID recipeId, UUID mutationId, UUID mealId);
}
