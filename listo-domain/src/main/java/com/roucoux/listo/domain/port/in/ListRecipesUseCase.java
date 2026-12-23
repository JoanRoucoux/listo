package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.RecipeView;
import java.util.List;
import java.util.UUID;

public interface ListRecipesUseCase {

    List<RecipeView> recipes(UUID memberId);
}
