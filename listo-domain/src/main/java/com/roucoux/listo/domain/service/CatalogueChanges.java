package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.PackWord;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.ListEventPort;
import com.roucoux.listo.domain.port.out.RecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

final class CatalogueChanges {

    private final ArticleRepositoryPort articles;
    private final ShoppingListRepositoryPort lists;
    private final RecipeRepositoryPort recipes;
    private final ListEventPort events;
    private final Clock clock;

    CatalogueChanges(
            ArticleRepositoryPort articles,
            ShoppingListRepositoryPort lists,
            RecipeRepositoryPort recipes,
            ListEventPort events,
            Clock clock) {
        this.articles = articles;
        this.lists = lists;
        this.recipes = recipes;
        this.events = events;
        this.clock = clock;
    }

    Optional<Article> bringBack(Member author, Article wanted, PackWord word, UUID storeToldAlready) {
        return articles.findRemovedArticle(author.householdId(), wanted.name(), wanted.unit())
                .map(removed -> {
                    Article back =
                            removed.corrected(wanted.name(), wanted.aisle()).recounted(null, word);
                    articles.restoreArticle(back.id());
                    articles.save(back);
                    if (!back.equals(removed)) {
                        tellWhatShows(author, back.id(), storeToldAlready);
                    }
                    return back;
                });
    }

    void tellWhatShows(Member author, UUID articleId, UUID storeToldAlready) {
        for (ShoppingList list : lists.findActiveListsShowing(author.householdId(), articleId)) {
            if (list.storeId().equals(storeToldAlready)) {
                continue;
            }
            ShoppingList changed =
                    list.changed(lists.findItems(list.id()).stream().anyMatch(ListItem::isTaken), clock.instant());
            lists.save(changed);
            events.publish(new ListEvent(
                    ListEvent.Type.LIST_CHANGED, author.householdId(), changed, author, null, null, null));
        }
        if (recipes.usesArticle(author.householdId(), articleId)) {
            events.publish(new ListEvent(
                    ListEvent.Type.RECIPES_CHANGED, author.householdId(), null, author, null, null, null));
        }
    }
}
