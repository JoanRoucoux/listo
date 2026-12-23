package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.ImportedRecipe;
import java.util.UUID;

public interface ImportRecipeUseCase {

    ImportedRecipe importRecipe(UUID memberId, String url);
}
