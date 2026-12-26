package com.roucoux.listo.domain.port.out;

import com.roucoux.listo.domain.model.ListRecipe;
import com.roucoux.listo.domain.model.Share;
import com.roucoux.listo.domain.model.ShoppingList;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public interface ListRecipeRepositoryPort {

    List<ListRecipe> findListRecipes(UUID listId);

    List<Share> findShares(UUID listId);

    List<ShoppingList> findActiveListsWith(UUID householdId, UUID recipeId);

    Set<UUID> findListedRecipes(UUID householdId);

    Map<UUID, Instant> findBoughtRecipes(UUID householdId, Instant since);

    void saveListRecipe(UUID listId, ListRecipe recipe);

    void deleteListRecipe(UUID listId, UUID recipeId);

    void saveShare(Share share);

    void deleteShare(UUID itemId, UUID recipeId);

    void deleteShares(UUID itemId);

    void saveCupboardCheck(UUID householdId, Instant checkedAt, int skipped);
}
