package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ListContent;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.ListLine;
import com.roucoux.listo.domain.model.ListRecipe;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.Share;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.ListRecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

final class ListViews {

    private final MemberRepositoryPort members;
    private final ArticleRepositoryPort articles;
    private final ShoppingListRepositoryPort lists;
    private final ListRecipeRepositoryPort listRecipes;

    ListViews(
            MemberRepositoryPort members,
            ArticleRepositoryPort articles,
            ShoppingListRepositoryPort lists,
            ListRecipeRepositoryPort listRecipes) {
        this.members = members;
        this.articles = articles;
        this.lists = lists;
        this.listRecipes = listRecipes;
    }

    ListContent content(UUID householdId, ShoppingList list) {
        List<ListItem> items = lists.findItems(list.id());
        Map<UUID, Article> known =
                articles
                        .findArticlesById(
                                householdId,
                                items.stream().map(ListItem::articleId).toList())
                        .stream()
                        .collect(Collectors.toMap(Article::id, Function.identity()));
        Map<UUID, Member> people = membersOf(householdId);
        Links links = links(list.id(), items);
        List<ListLine> lines = items.stream()
                .map(item -> new ListLine(
                        item,
                        known.get(item.articleId()),
                        people.get(item.addedBy()),
                        people.get(item.takenBy()),
                        links.of(item.id())))
                .toList();
        return new ListContent(list, !lists.hasFinished(householdId), lines, links.recipes());
    }

    ListLine line(UUID householdId, ListItem item, Article article) {
        Map<UUID, Member> people = membersOf(householdId);
        Links links = links(item.listId(), List.of(item));
        return new ListLine(item, article, people.get(item.addedBy()), people.get(item.takenBy()), links.of(item.id()));
    }

    private Links links(UUID listId, List<ListItem> items) {
        Set<UUID> present = items.stream().map(ListItem::id).collect(Collectors.toSet());
        List<Share> shares = listRecipes.findShares(listId).stream()
                .filter(share -> present.contains(share.itemId()))
                .toList();
        Set<UUID> sharing = shares.stream().map(Share::recipeId).collect(Collectors.toSet());
        List<ListRecipe> recipes = listRecipes.findListRecipes(listId).stream()
                .filter(recipe -> sharing.contains(recipe.recipeId()))
                .toList();
        return new Links(recipes, shares);
    }

    private Map<UUID, Member> membersOf(UUID householdId) {
        return members.findByHousehold(householdId).stream().collect(Collectors.toMap(Member::id, Function.identity()));
    }

    private record Links(List<ListRecipe> recipes, List<Share> shares) {

        List<UUID> of(UUID itemId) {
            Set<UUID> brought = shares.stream()
                    .filter(share -> share.itemId().equals(itemId))
                    .map(Share::recipeId)
                    .collect(Collectors.toSet());
            return recipes.stream()
                    .map(ListRecipe::recipeId)
                    .filter(brought::contains)
                    .toList();
        }
    }
}
