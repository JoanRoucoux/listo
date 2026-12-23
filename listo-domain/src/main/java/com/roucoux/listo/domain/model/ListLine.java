package com.roucoux.listo.domain.model;

import java.util.List;
import java.util.UUID;

public record ListLine(ListItem item, Article article, Member addedBy, Member takenBy, List<UUID> recipeIds) {

    public ListLine {
        recipeIds = List.copyOf(recipeIds);
    }
}
