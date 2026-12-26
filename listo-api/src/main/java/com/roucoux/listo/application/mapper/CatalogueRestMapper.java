package com.roucoux.listo.application.mapper;

import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ArticleCorrection;
import com.roucoux.listo.domain.model.PackWord;
import com.roucoux.listo.generated.model.Aisle;
import com.roucoux.listo.generated.model.ArticleChange;
import com.roucoux.listo.generated.model.Unit;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class CatalogueRestMapper {

    public ArticleCorrection toCorrection(ArticleChange change) {
        return new ArticleCorrection(
                change.getName(),
                change.getAisle() == null
                        ? null
                        : com.roucoux.listo.domain.model.Aisle.ofCode(
                                change.getAisle().getValue()),
                change.getUnit() == null
                        ? null
                        : com.roucoux.listo.domain.model.Unit.ofCode(
                                change.getUnit().getValue()),
                change.getPackWord() == null
                        ? null
                        : PackWord.ofCode(change.getPackWord().getValue()));
    }

    public List<com.roucoux.listo.generated.model.Article> toArticles(List<Article> articles) {
        return articles.stream().map(this::toArticle).toList();
    }

    public com.roucoux.listo.generated.model.Article toArticle(Article article) {
        var dto = new com.roucoux.listo.generated.model.Article(
                article.id(),
                article.name(),
                Aisle.fromValue(article.aisle().code()),
                Unit.fromValue(article.unit().code()),
                article.usualQuantity(),
                article.uses());
        dto.setPackWord(article.packWord());
        return dto;
    }
}
