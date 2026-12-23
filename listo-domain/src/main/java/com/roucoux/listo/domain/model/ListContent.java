package com.roucoux.listo.domain.model;

import java.util.List;

public record ListContent(ShoppingList list, boolean first, List<ListLine> lines, List<ListRecipe> recipes) {

    public ListContent {
        lines = List.copyOf(lines);
        recipes = List.copyOf(recipes);
    }
}
