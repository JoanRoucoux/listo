package com.roucoux.listo.domain.port.in;

import java.util.UUID;

public interface RemoveRecipeUseCase {

    void removeRecipe(UUID memberId, UUID recipeId);
}
