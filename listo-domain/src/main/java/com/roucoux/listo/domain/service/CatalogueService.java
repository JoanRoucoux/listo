package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.exception.business.ArticleExistsException;
import com.roucoux.listo.domain.exception.business.ArticleNotFoundException;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ArticleCorrection;
import com.roucoux.listo.domain.model.ArticleName;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.port.in.EditArticleUseCase;
import com.roucoux.listo.domain.port.in.ListArticlesUseCase;
import com.roucoux.listo.domain.port.in.RemoveArticleUseCase;
import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.ListEventPort;
import com.roucoux.listo.domain.port.out.ListRecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.RecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class CatalogueService implements ListArticlesUseCase, EditArticleUseCase, RemoveArticleUseCase {

    private final MemberRepositoryPort members;
    private final HouseholdRepositoryPort households;
    private final ArticleRepositoryPort articles;
    private final ListEventPort events;
    private final CatalogueChanges changes;
    private final ShoppingListRepositoryPort lists;
    private final ListRecipeRepositoryPort listRecipes;
    private final Clock clock;

    public CatalogueService(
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
        this.events = events;
        this.changes = new CatalogueChanges(articles, lists, recipes, events, clock);
        this.lists = lists;
        this.listRecipes = listRecipes;
        this.clock = clock;
    }

    @Override
    public List<Article> articles(UUID memberId) {
        return articles.findArticles(Memberships.householdOf(members, memberId));
    }

    @Override
    public Article edit(UUID memberId, UUID articleId, ArticleCorrection correction) {
        Member author = locked(memberId);
        Article current = kept(author.householdId(), articleId).orElseThrow(ArticleNotFoundException::new);
        Article edited = current.corrected(
                        correction.name() == null ? current.name() : ArticleName.normalize(correction.name()),
                        correction.aisle() == null ? current.aisle() : correction.aisle())
                .recounted(correction.unit(), correction.packWord());
        if (edited.equals(current)) {
            return current;
        }
        if (articles.findArticleNamed(author.householdId(), edited.name())
                .filter(other -> !other.id().equals(articleId))
                .isPresent()) {
            throw new ArticleExistsException();
        }
        articles.save(edited);
        boolean recipesMoved = edited.unit() != current.unit() && recount(author.householdId(), current, edited);
        announce(author);
        changes.tellWhatShows(author, articleId, null);
        if (recipesMoved) {
            events.publish(
                    new ListEvent(ListEvent.Type.MENU_CHANGED, author.householdId(), null, author, null, null, null));
        }
        return edited;
    }

    @Override
    public void removeArticle(UUID memberId, UUID articleId) {
        Member author = locked(memberId);
        if (kept(author.householdId(), articleId).isEmpty()) {
            if (articles.findArticle(author.householdId(), articleId).isPresent()) {
                return;
            }
            throw new ArticleNotFoundException();
        }
        articles.removeArticle(articleId, clock.instant());
        announce(author);
    }

    private boolean recount(UUID householdId, Article before, Article after) {
        boolean recipesMoved = false;
        lists.keepCountingOfFinished(householdId, before.id(), before.counting());
        for (ShoppingList list : lists.findActiveListsShowing(householdId, before.id())) {
            Set<UUID> recipesBefore = ShareLowering.recipesOn(listRecipes, list.id());
            for (ListItem item : lists.findItems(list.id())) {
                int quantity = before.unit().converted(item.quantity(), after.unit());
                if (item.articleId().equals(before.id()) && quantity != item.quantity()) {
                    lists.save(item.withQuantity(quantity));
                    ShareLowering.rescale(listRecipes, list.id(), item.withQuantity(quantity), item.quantity());
                }
            }
            recipesMoved |= !ShareLowering.recipesOn(listRecipes, list.id()).equals(recipesBefore);
        }
        return recipesMoved;
    }

    private Optional<Article> kept(UUID householdId, UUID articleId) {
        return articles.findKeptArticlesById(householdId, List.of(articleId)).stream()
                .findFirst();
    }

    private void announce(Member author) {
        events.publish(
                new ListEvent(ListEvent.Type.CATALOGUE_CHANGED, author.householdId(), null, author, null, null, null));
    }

    private Member locked(UUID memberId) {
        Member author = Memberships.housedMember(members, memberId);
        households.lock(author.householdId());
        return author;
    }
}
