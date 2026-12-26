package com.roucoux.listo.adapter.persistence.adapter;

import com.roucoux.listo.adapter.persistence.entity.CupboardCheckEntity;
import com.roucoux.listo.adapter.persistence.entity.ListItemRecipeEntity;
import com.roucoux.listo.adapter.persistence.entity.ListRecipeEntity;
import com.roucoux.listo.adapter.persistence.repository.CupboardCheckJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.ListItemRecipeJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.ListRecipeJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.ShoppingListJpaRepository;
import com.roucoux.listo.domain.model.ListRecipe;
import com.roucoux.listo.domain.model.Share;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.port.out.ListRecipeRepositoryPort;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
class ListRecipePersistenceAdapter implements ListRecipeRepositoryPort {

    private final ListRecipeJpaRepository listRecipes;
    private final ListItemRecipeJpaRepository shares;
    private final ShoppingListJpaRepository lists;
    private final CupboardCheckJpaRepository checks;

    ListRecipePersistenceAdapter(
            ListRecipeJpaRepository listRecipes,
            ListItemRecipeJpaRepository shares,
            ShoppingListJpaRepository lists,
            CupboardCheckJpaRepository checks) {
        this.listRecipes = listRecipes;
        this.shares = shares;
        this.lists = lists;
        this.checks = checks;
    }

    @Override
    public List<ListRecipe> findListRecipes(UUID listId) {
        return listRecipes.findNamed(listId).stream()
                .map(found -> new ListRecipe(found.recipeId(), found.name(), found.servings(), found.addedAt()))
                .toList();
    }

    @Override
    public List<Share> findShares(UUID listId) {
        return shares.findOfList(listId).stream()
                .map(found -> new Share(found.itemId(), found.recipeId(), found.quantity()))
                .toList();
    }

    @Override
    public List<ShoppingList> findActiveListsWith(UUID householdId, UUID recipeId) {
        return lists.findActiveWith(householdId, recipeId).stream()
                .map(ShoppingListPersistenceAdapter::toList)
                .toList();
    }

    @Override
    public Set<UUID> findListedRecipes(UUID householdId) {
        return Set.copyOf(listRecipes.findListed(householdId));
    }

    @Override
    public Map<UUID, Instant> findBoughtRecipes(UUID householdId, Instant since) {
        return listRecipes.findBought(householdId, since).stream()
                .collect(Collectors.toMap(
                        ListRecipeJpaRepository.Bought::recipeId, ListRecipeJpaRepository.Bought::finishedAt));
    }

    @Override
    public void saveListRecipe(UUID listId, ListRecipe recipe) {
        listRecipes.save(new ListRecipeEntity(listId, recipe.recipeId(), recipe.servings(), recipe.addedAt()));
    }

    @Override
    public void deleteListRecipe(UUID listId, UUID recipeId) {
        listRecipes.deleteOne(listId, recipeId);
    }

    @Override
    public void saveShare(Share share) {
        shares.save(new ListItemRecipeEntity(share.itemId(), share.recipeId(), share.quantity()));
    }

    @Override
    public void deleteShare(UUID itemId, UUID recipeId) {
        shares.deleteOne(itemId, recipeId);
    }

    @Override
    public void deleteShares(UUID itemId) {
        shares.deleteOfItem(itemId);
    }

    @Override
    public void saveCupboardCheck(UUID householdId, Instant checkedAt, int skipped) {
        checks.save(new CupboardCheckEntity(UUID.randomUUID(), householdId, checkedAt, skipped));
    }
}
