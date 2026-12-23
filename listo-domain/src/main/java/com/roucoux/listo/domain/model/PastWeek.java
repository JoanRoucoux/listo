package com.roucoux.listo.domain.model;

import java.util.List;

public record PastWeek(Week week, List<String> recipes) {

    public PastWeek {
        recipes = List.copyOf(recipes);
    }
}
