package com.roucoux.listo.domain.model;

import java.util.List;

public record ScrapedRecipe(
        String name,
        Integer servings,
        Integer minutes,
        String site,
        String sourceUrl,
        List<String> ingredients,
        List<String> steps) {}
