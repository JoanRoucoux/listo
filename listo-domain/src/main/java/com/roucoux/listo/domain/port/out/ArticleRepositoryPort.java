package com.roucoux.listo.domain.port.out;

import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.Unit;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ArticleRepositoryPort {

    List<Article> findArticles(UUID householdId);

    List<Article> findArticlesById(UUID householdId, Collection<UUID> ids);

    List<Article> findKeptArticlesById(UUID householdId, Collection<UUID> ids);

    Optional<Article> findArticle(UUID householdId, UUID id);

    Optional<Article> findRemovedArticle(UUID householdId, String name, Unit unit);

    void removeArticle(UUID articleId, Instant removedAt);

    void restoreArticle(UUID articleId);

    Optional<Article> findArticleNamed(UUID householdId, String name);

    boolean hasArticleNamed(UUID householdId, String name);

    void save(Article article);

    void copyStarterCatalogue(UUID householdId);
}
