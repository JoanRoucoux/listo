package com.roucoux.listo.adapter.persistence.adapter;

import com.roucoux.listo.adapter.persistence.entity.ArticleEntity;
import com.roucoux.listo.adapter.persistence.repository.ArticleJpaRepository;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ArticleName;
import com.roucoux.listo.domain.model.Unit;
import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class ArticlePersistenceAdapter implements ArticleRepositoryPort {

    private final ArticleJpaRepository articles;

    ArticlePersistenceAdapter(ArticleJpaRepository articles) {
        this.articles = articles;
    }

    @Override
    public List<Article> findArticles(UUID householdId) {
        return articles.findByHouseholdIdOrderByUsesDescFoldedNameAsc(householdId).stream()
                .map(ArticlePersistenceAdapter::toArticle)
                .toList();
    }

    @Override
    public List<Article> findArticlesById(UUID householdId, Collection<UUID> ids) {
        return articles.findByHouseholdIdAndIdIn(householdId, ids).stream()
                .map(ArticlePersistenceAdapter::toArticle)
                .toList();
    }

    @Override
    public Optional<Article> findArticle(UUID householdId, UUID id) {
        return articles.findByHouseholdIdAndId(householdId, id).map(ArticlePersistenceAdapter::toArticle);
    }

    @Override
    public Optional<Article> findArticleNamed(UUID householdId, String name) {
        return articles.findByHouseholdIdAndFoldedName(householdId, ArticleName.fold(name))
                .map(ArticlePersistenceAdapter::toArticle);
    }

    @Override
    public boolean hasArticleNamed(UUID householdId, String name) {
        return articles.existsByHouseholdIdAndFoldedName(householdId, ArticleName.fold(name));
    }

    @Override
    public void save(Article article) {
        articles.save(new ArticleEntity(
                article.id(),
                article.householdId(),
                article.name(),
                ArticleName.fold(article.name()),
                article.aisle().code(),
                article.unit().code(),
                article.packWord(),
                article.usualQuantity(),
                article.uses()));
    }

    @Override
    public void copyStarterCatalogue(UUID householdId) {
        articles.copyStarterCatalogue(householdId);
    }

    private static Article toArticle(ArticleEntity found) {
        return new Article(
                found.id(),
                found.householdId(),
                found.name(),
                Aisle.ofCode(found.aisle()),
                Unit.ofCode(found.unit()),
                found.packWord(),
                found.usualQuantity(),
                found.uses());
    }
}
