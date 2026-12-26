package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.exception.business.ArticleNotFoundException;
import com.roucoux.listo.domain.exception.business.InvalidRequestException;
import com.roucoux.listo.domain.exception.business.RecipeNotFoundException;
import com.roucoux.listo.domain.model.ListAddition;
import com.roucoux.listo.domain.model.ListContent;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.ListRecipe;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.port.in.AddToListUseCase;
import com.roucoux.listo.domain.port.in.WithdrawRecipeUseCase;
import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.ListEventPort;
import com.roucoux.listo.domain.port.out.ListRecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.RecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public class ListAdditionService implements AddToListUseCase, WithdrawRecipeUseCase {

    private final MemberRepositoryPort members;
    private final HouseholdRepositoryPort households;
    private final ArticleRepositoryPort articles;
    private final ShoppingListRepositoryPort lists;
    private final ListRecipeRepositoryPort listRecipes;
    private final RecipeRepositoryPort recipes;
    private final ListEventPort events;
    private final ListViews views;
    private final Clock clock;

    public ListAdditionService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            ArticleRepositoryPort articles,
            ShoppingListRepositoryPort lists,
            ListRecipeRepositoryPort listRecipes,
            RecipeRepositoryPort recipes,
            ListEventPort events,
            Clock clock) {
        this.members = members;
        this.households = households;
        this.articles = articles;
        this.lists = lists;
        this.listRecipes = listRecipes;
        this.recipes = recipes;
        this.events = events;
        this.views = new ListViews(members, articles, lists, listRecipes);
        this.clock = clock;
    }

    @Override
    public ListContent addToList(UUID memberId, UUID storeId, ListAddition addition) {
        Member author = locked(memberId);
        UUID householdId = author.householdId();
        Store store = Stores.target(households, householdId, storeId);
        ShoppingList list = lists.findActive(store.id());
        if (lists.hasMutation(householdId, addition.mutationId())) {
            return views.content(householdId, list);
        }
        check(householdId, addition);
        ListBasket basket = basket(list);
        Map<UUID, ListRecipe> listed = listed(list);
        addition.recipes().forEach(recipe -> basket.giveBack(recipe.recipeId()));
        Instant now = clock.instant();
        addition.lines().forEach(line -> basket.add(line.articleId(), line.quantity(), line.recipeId(), memberId, now));
        basket.save(lists, listRecipes);
        boolean changed = basket.changed();
        for (ListAddition.Servings recipe : addition.recipes()) {
            ListRecipe previous = listed.get(recipe.recipeId());
            if (!basket.brought(recipe.recipeId())) {
                listRecipes.deleteListRecipe(list.id(), recipe.recipeId());
            } else if (previous == null || previous.servings() != recipe.servings()) {
                Instant since = previous == null ? now : previous.addedAt();
                listRecipes.saveListRecipe(
                        list.id(), new ListRecipe(recipe.recipeId(), null, recipe.servings(), since));
                changed = true;
            }
        }
        lists.saveMutation(householdId, addition.mutationId(), null, now);
        listRecipes.saveCupboardCheck(householdId, now, addition.skipped());
        ShoppingList shown = changed ? announced(author, list, basket, now) : list;
        if (basket.movedRecipes()) {
            announceMenu(author);
        }
        return views.content(householdId, shown);
    }

    @Override
    public ListContent withdraw(UUID memberId, UUID storeId, UUID recipeId) {
        Member author = locked(memberId);
        Store store = Stores.target(households, author.householdId(), storeId);
        ShoppingList list = lists.findActive(store.id());
        ListBasket basket = basket(list);
        if (!basket.brought(recipeId)) {
            return views.content(author.householdId(), list);
        }
        basket.giveBack(recipeId);
        basket.save(lists, listRecipes);
        listRecipes.deleteListRecipe(list.id(), recipeId);
        ShoppingList shown = announced(author, list, basket, clock.instant());
        announceMenu(author);
        return views.content(author.householdId(), shown);
    }

    private void check(UUID householdId, ListAddition addition) {
        Set<UUID> named =
                addition.recipes().stream().map(ListAddition.Servings::recipeId).collect(Collectors.toSet());
        if (named.size() != addition.recipes().size()
                || addition.lines().stream()
                        .map(ListAddition.Line::recipeId)
                        .filter(Objects::nonNull)
                        .anyMatch(recipeId -> !named.contains(recipeId))) {
            throw new InvalidRequestException();
        }
        if (named.stream().anyMatch(id -> recipes.findRecipe(householdId, id).isEmpty())) {
            throw new RecipeNotFoundException();
        }
        Set<UUID> wanted =
                addition.lines().stream().map(ListAddition.Line::articleId).collect(Collectors.toSet());
        if (articles.findArticlesById(householdId, wanted).size() != wanted.size()) {
            throw new ArticleNotFoundException();
        }
    }

    private ListBasket basket(ShoppingList list) {
        return new ListBasket(list.id(), lists.findItems(list.id()), listRecipes.findShares(list.id()));
    }

    private Map<UUID, ListRecipe> listed(ShoppingList list) {
        List<ListRecipe> found = listRecipes.findListRecipes(list.id());
        return found.stream().collect(Collectors.toMap(ListRecipe::recipeId, Function.identity()));
    }

    private ShoppingList announced(Member author, ShoppingList list, ListBasket basket, Instant now) {
        ShoppingList changed = list.changed(basket.anythingTaken(), now);
        lists.save(changed);
        events.publish(
                new ListEvent(ListEvent.Type.LIST_CHANGED, author.householdId(), changed, author, null, null, null));
        return changed;
    }

    private void announceMenu(Member author) {
        events.publish(
                new ListEvent(ListEvent.Type.MENU_CHANGED, author.householdId(), null, author, null, null, null));
    }

    private Member locked(UUID memberId) {
        Member author = Memberships.housedMember(members, memberId);
        households.lock(author.householdId());
        return author;
    }
}
