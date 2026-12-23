package com.roucoux.listo.domain.port.out;

import com.roucoux.listo.domain.model.Meal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MealRepositoryPort {

    List<Meal> findMeals(UUID householdId, LocalDate from, LocalDate to);

    Optional<Meal> findMeal(UUID householdId, UUID mealId);

    boolean hasPlanned(UUID householdId, UUID mutationId);

    boolean hasMealsOf(UUID householdId, UUID recipeId);

    List<LocalDate> findPlannedDaysBefore(UUID householdId, LocalDate before, int limit);

    void save(Meal meal);

    void removeMeal(UUID mealId, Instant removedAt);
}
