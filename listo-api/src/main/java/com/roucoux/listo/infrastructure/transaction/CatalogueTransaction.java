package com.roucoux.listo.infrastructure.transaction;

import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ArticleCorrection;
import com.roucoux.listo.domain.port.in.EditArticleUseCase;
import com.roucoux.listo.domain.port.in.RemoveArticleUseCase;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class CatalogueTransaction {

    private final EditArticleUseCase editing;
    private final RemoveArticleUseCase removing;

    CatalogueTransaction(EditArticleUseCase editing, RemoveArticleUseCase removing) {
        this.editing = editing;
        this.removing = removing;
    }

    @Transactional
    public Article edit(UUID memberId, UUID articleId, ArticleCorrection correction) {
        return editing.edit(memberId, articleId, correction);
    }

    @Transactional
    public void removeArticle(UUID memberId, UUID articleId) {
        removing.removeArticle(memberId, articleId);
    }
}
