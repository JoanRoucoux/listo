package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.RecipeDraft;
import com.roucoux.listo.domain.model.RecipeView;
import java.util.UUID;

public interface CreateRecipeUseCase {

    RecipeView create(UUID memberId, RecipeDraft draft);
}
