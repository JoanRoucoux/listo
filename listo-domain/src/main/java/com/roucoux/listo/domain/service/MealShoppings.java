package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.Cookings;
import com.roucoux.listo.domain.model.Meal;
import com.roucoux.listo.domain.model.MealShopping;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

record MealShoppings(
        Set<UUID> listed, Map<UUID, Instant> bought, Map<UUID, Cookings> cooked, List<Meal> later, ZoneId zone) {

    Optional<MealShopping> of(Meal meal) {
        if (meal.cookedAt() != null) {
            return Optional.empty();
        }
        if (listed.contains(meal.recipeId())) {
            return Optional.of(MealShopping.LISTED);
        }
        Instant end = bought.get(meal.recipeId());
        boolean covered =
                end != null && (meal.plannedAt().isBefore(end) || !eatenSince(meal.recipeId(), end, meal.id()));
        return covered ? Optional.of(MealShopping.BOUGHT) : Optional.empty();
    }

    Map<UUID, MealShopping> unplanned(LocalDate today, Instant recently) {
        Set<UUID> awaited = later.stream()
                .filter(meal -> meal.cookedAt() == null && !meal.day().isBefore(today))
                .map(Meal::recipeId)
                .collect(Collectors.toSet());
        return Stream.concat(listed.stream(), bought.keySet().stream())
                .distinct()
                .filter(recipeId -> !awaited.contains(recipeId))
                .filter(recipeId -> listed.contains(recipeId) || boughtAndLeft(recipeId, recently))
                .collect(Collectors.toMap(
                        recipeId -> recipeId,
                        recipeId -> listed.contains(recipeId) ? MealShopping.LISTED : MealShopping.BOUGHT));
    }

    private boolean boughtAndLeft(UUID recipeId, Instant recently) {
        Instant end = bought.get(recipeId);
        return !end.isBefore(recently) && !eatenSince(recipeId, end, null);
    }

    private boolean eatenSince(UUID recipeId, Instant end, UUID exceptMealId) {
        Cookings cookings = cooked.get(recipeId);
        LocalDate day = LocalDate.ofInstant(end, zone);
        return cookings != null && !cookings.last().isBefore(end)
                || later.stream()
                        .anyMatch(meal -> meal.recipeId().equals(recipeId)
                                && !meal.id().equals(exceptMealId)
                                && !meal.day().isBefore(day));
    }
}
