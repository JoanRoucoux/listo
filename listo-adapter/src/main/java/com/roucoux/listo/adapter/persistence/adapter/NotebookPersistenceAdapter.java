package com.roucoux.listo.adapter.persistence.adapter;

import com.roucoux.listo.adapter.persistence.entity.RecipeEntity;
import com.roucoux.listo.adapter.persistence.repository.CookingJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.CupboardCheckJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.MealJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.MemberJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.RecipeJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.ShoppingListJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.StoreJpaRepository;
import com.roucoux.listo.domain.model.NotebookFacts;
import com.roucoux.listo.domain.port.out.NotebookFactsPort;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class NotebookPersistenceAdapter implements NotebookFactsPort {

    private final MemberJpaRepository members;
    private final ShoppingListJpaRepository lists;
    private final StoreJpaRepository stores;
    private final RecipeJpaRepository recipes;
    private final CookingJpaRepository cookings;
    private final MealJpaRepository meals;
    private final CupboardCheckJpaRepository checks;

    NotebookPersistenceAdapter(
            MemberJpaRepository members,
            ShoppingListJpaRepository lists,
            StoreJpaRepository stores,
            RecipeJpaRepository recipes,
            CookingJpaRepository cookings,
            MealJpaRepository meals,
            CupboardCheckJpaRepository checks) {
        this.members = members;
        this.lists = lists;
        this.stores = stores;
        this.recipes = recipes;
        this.cookings = cookings;
        this.meals = meals;
        this.checks = checks;
    }

    @Override
    public NotebookFacts read(UUID householdId) {
        return new NotebookFacts(
                members.findEnrolments(householdId),
                lists.findFinishedOfHousehold(householdId).stream()
                        .map(list -> new NotebookFacts.FinishedList(
                                list.startedAt(),
                                list.finishedAt(),
                                list.carriedAgain(),
                                Math.toIntExact(list.taken()),
                                Math.toIntExact(list.takers())))
                        .toList(),
                stores.findByHouseholdId(householdId).stream()
                        .map(store -> new NotebookFacts.StoreHistory(store.createdAt(), store.orderedAt()))
                        .toList(),
                recipes.findByHouseholdId(householdId).stream()
                        .map(recipe -> new NotebookFacts.RecipeHistory(
                                recipe.id(), recipe.createdAt(), sourcedAt(recipe), recipe.removedAt()))
                        .toList(),
                cookings.findByHouseholdId(householdId).stream()
                        .map(cooking -> new NotebookFacts.Cooked(cooking.recipeId(), cooking.cookedAt()))
                        .toList(),
                meals.findByHouseholdId(householdId).stream()
                        .map(meal ->
                                new NotebookFacts.MealHistory(MealPersistenceAdapter.toMeal(meal), meal.removedAt()))
                        .toList(),
                checks.findByHouseholdId(householdId).stream()
                        .map(check -> new NotebookFacts.CupboardSkip(check.checkedAt(), check.skipped()))
                        .toList());
    }

    private static Instant sourcedAt(RecipeEntity recipe) {
        if (recipe.sourcedAt() != null || recipe.sourceUrl() == null) {
            return recipe.sourcedAt();
        }
        return recipe.createdAt();
    }
}
