package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.RecipeDraft;
import com.roucoux.listo.domain.model.RecipeView;
import java.util.UUID;

public interface UpdateRecipeUseCase {

    RecipeView update(UUID memberId, UUID recipeId, RecipeDraft draft);
}
