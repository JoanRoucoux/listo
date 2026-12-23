package com.roucoux.listo.domain.port.out;

import com.roucoux.listo.domain.model.ScrapedRecipe;

public interface RecipePagePort {

    ScrapedRecipe read(String url);
}
