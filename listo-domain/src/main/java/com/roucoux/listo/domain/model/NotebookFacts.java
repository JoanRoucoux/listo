package com.roucoux.listo.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record NotebookFacts(
        List<Instant> enrolments,
        List<FinishedList> lists,
        List<StoreHistory> stores,
        List<RecipeHistory> recipes,
        List<Cooked> cookings,
        List<MealHistory> meals,
        List<CupboardSkip> cupboard) {

    public NotebookFacts {
        enrolments = List.copyOf(enrolments);
        lists = List.copyOf(lists);
        stores = List.copyOf(stores);
        recipes = List.copyOf(recipes);
        cookings = List.copyOf(cookings);
        meals = List.copyOf(meals);
        cupboard = List.copyOf(cupboard);
    }

    public List<FinishedList> shoppings() {
        return lists.stream().filter(list -> list.taken() > 0).toList();
    }

    public record FinishedList(Instant startedAt, Instant finishedAt, Integer carriedAgain, int taken, int takers) {}

    public record StoreHistory(Instant createdAt, Instant orderedAt) {}

    public record RecipeHistory(UUID id, Instant createdAt, Instant sourcedAt, Instant removedAt) {}

    public record Cooked(UUID recipeId, Instant cookedAt) {}

    public record MealHistory(Meal meal, Instant removedAt) {}

    public record CupboardSkip(Instant checkedAt, int skipped) {}
}
