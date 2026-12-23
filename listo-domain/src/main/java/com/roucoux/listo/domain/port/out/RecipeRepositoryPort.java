package com.roucoux.listo.domain.port.out;

import com.roucoux.listo.domain.model.Cookings;
import com.roucoux.listo.domain.model.PlannedRecipe;
import com.roucoux.listo.domain.model.Recipe;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RecipeRepositoryPort {

    List<Recipe> findRecipes(UUID householdId);

    Optional<Recipe> findRecipe(UUID householdId, UUID recipeId);

    boolean hasRemovedRecipe(UUID householdId, UUID recipeId);

    List<PlannedRecipe> findPlanned(UUID householdId, Collection<UUID> recipeIds);

    boolean usesArticle(UUID householdId, UUID articleId);

    int countRecipes(UUID householdId);

    void save(Recipe recipe);

    Optional<UUID> findCreatedBy(UUID householdId, UUID mutationId);

    void markCreatedBy(UUID recipeId, UUID mutationId);

    void removeRecipe(UUID recipeId, Instant removedAt);

    void markSourced(UUID recipeId, Instant sourcedAt);

    List<Cookings> countCookings(Collection<UUID> recipeIds);

    boolean hasCooking(UUID householdId, UUID mutationId);

    void saveCooking(UUID householdId, UUID recipeId, UUID cookedBy, Instant cookedAt, UUID mutationId, UUID mealId);
}
