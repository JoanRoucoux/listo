package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.exception.business.ArticleExistsException;
import com.roucoux.listo.domain.exception.business.ArticleNotFoundException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ArticleName;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.port.in.EditArticleUseCase;
import com.roucoux.listo.domain.port.in.ListArticlesUseCase;
import com.roucoux.listo.domain.port.in.RemoveArticleUseCase;
import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.ListEventPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.RecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class CatalogueService implements ListArticlesUseCase, EditArticleUseCase, RemoveArticleUseCase {

    private final MemberRepositoryPort members;
    private final HouseholdRepositoryPort households;
    private final ArticleRepositoryPort articles;
    private final ListEventPort events;
    private final CatalogueChanges changes;
    private final Clock clock;

    public CatalogueService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            ArticleRepositoryPort articles,
            ShoppingListRepositoryPort lists,
            RecipeRepositoryPort recipes,
            ListEventPort events,
            Clock clock) {
        this.members = members;
        this.households = households;
        this.articles = articles;
        this.events = events;
        this.changes = new CatalogueChanges(articles, lists, recipes, events, clock);
        this.clock = clock;
    }

    @Override
    public List<Article> articles(UUID memberId) {
        return articles.findArticles(Memberships.householdOf(members, memberId));
    }

    @Override
    public Article edit(UUID memberId, UUID articleId, String name, Aisle aisle) {
        Member author = locked(memberId);
        Article current = kept(author.householdId(), articleId).orElseThrow(ArticleNotFoundException::new);
        Article edited = current.corrected(
                name == null ? current.name() : ArticleName.normalize(name), aisle == null ? current.aisle() : aisle);
        if (edited.equals(current)) {
            return current;
        }
        if (articles.findArticleNamed(author.householdId(), edited.name())
                .filter(other -> !other.id().equals(articleId))
                .isPresent()) {
            throw new ArticleExistsException();
        }
        articles.save(edited);
        announce(author);
        changes.tellWhatShows(author, articleId, null);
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
