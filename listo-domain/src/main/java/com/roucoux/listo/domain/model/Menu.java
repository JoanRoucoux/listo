package com.roucoux.listo.domain.model;

import java.util.List;

public record Menu(Week week, List<PlannedMeal> meals, List<UnplannedRecipe> unplanned) {

    public Menu {
        meals = List.copyOf(meals);
        unplanned = List.copyOf(unplanned);
    }
}
