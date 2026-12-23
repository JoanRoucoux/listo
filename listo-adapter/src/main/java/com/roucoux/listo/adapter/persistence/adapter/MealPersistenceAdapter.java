package com.roucoux.listo.adapter.persistence.adapter;

import com.roucoux.listo.adapter.persistence.entity.MealEntity;
import com.roucoux.listo.adapter.persistence.repository.MealJpaRepository;
import com.roucoux.listo.domain.model.Meal;
import com.roucoux.listo.domain.model.MealSlot;
import com.roucoux.listo.domain.port.out.MealRepositoryPort;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

@Component
class MealPersistenceAdapter implements MealRepositoryPort {

    private final MealJpaRepository meals;

    MealPersistenceAdapter(MealJpaRepository meals) {
        this.meals = meals;
    }

    @Override
    public List<Meal> findMeals(UUID householdId, LocalDate from, LocalDate to) {
        return meals.findByHouseholdIdAndRemovedAtIsNullAndDayBetween(householdId, from, to).stream()
                .map(MealPersistenceAdapter::toMeal)
                .toList();
    }

    @Override
    public Optional<Meal> findMeal(UUID householdId, UUID mealId) {
        return meals.findByIdAndHouseholdIdAndRemovedAtIsNull(mealId, householdId)
                .map(MealPersistenceAdapter::toMeal);
    }

    @Override
    public boolean hasPlanned(UUID householdId, UUID mutationId) {
        return meals.existsByHouseholdIdAndMutationId(householdId, mutationId);
    }

    @Override
    public boolean hasMealsOf(UUID householdId, UUID recipeId) {
        return meals.existsByHouseholdIdAndRecipeIdAndRemovedAtIsNull(householdId, recipeId);
    }

    @Override
    public List<LocalDate> findPlannedDaysBefore(UUID householdId, LocalDate before, int limit) {
        return meals.findDaysBefore(householdId, before, Limit.of(limit));
    }

    @Override
    public void save(Meal meal) {
        meals.save(new MealEntity(
                meal.id(),
                meal.householdId(),
                meal.recipeId(),
                meal.day(),
                meal.slot().code(),
                meal.meals(),
                meal.mutationId(),
                meal.plannedAt(),
                meal.cookedAt(),
                meal.stretchedAt()));
    }

    @Override
    public void removeMeal(UUID mealId, Instant removedAt) {
        meals.findById(mealId).orElseThrow().remove(removedAt);
    }

    static Meal toMeal(MealEntity found) {
        return new Meal(
                found.id(),
                found.householdId(),
                found.recipeId(),
                found.day(),
                MealSlot.ofCode(found.slot()),
                found.meals(),
                found.mutationId(),
                found.plannedAt(),
                found.cookedAt(),
                found.stretchedAt());
    }
}
