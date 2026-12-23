package com.roucoux.listo.application.controller;

import com.roucoux.listo.application.mapper.CatalogueRestMapper;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.domain.port.in.ListArticlesUseCase;
import com.roucoux.listo.generated.api.CatalogueApi;
import com.roucoux.listo.generated.model.Article;
import com.roucoux.listo.generated.model.ArticleChange;
import com.roucoux.listo.infrastructure.transaction.CatalogueTransaction;
import com.roucoux.listo.infrastructure.transaction.HistoryTransaction;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class CatalogueController implements CatalogueApi {

    private final FindMemberUseCase members;
    private final ListArticlesUseCase catalogue;
    private final CatalogueRestMapper mapper;
    private final HistoryTransaction history;
    private final CatalogueTransaction changes;

    CatalogueController(
            FindMemberUseCase members,
            ListArticlesUseCase catalogue,
            CatalogueRestMapper mapper,
            HistoryTransaction history,
            CatalogueTransaction changes) {
        this.members = members;
        this.catalogue = catalogue;
        this.mapper = mapper;
        this.history = history;
        this.changes = changes;
    }

    @Override
    public ResponseEntity<List<Article>> listArticles() {
        return ResponseEntity.ok(
                mapper.toArticles(catalogue.articles(CurrentMember.of(members).id())));
    }

    @Override
    public ResponseEntity<List<Article>> listUsualArticles(UUID storeId) {
        return ResponseEntity.ok(mapper.toArticles(
                history.usualArticles(CurrentMember.of(members).id(), storeId)));
    }

    @Override
    public ResponseEntity<Article> editArticle(UUID articleId, ArticleChange change) {
        if (change.getName() == null && change.getAisle() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "One field at least");
        }
        Aisle aisle = change.getAisle() == null
                ? null
                : Aisle.ofCode(change.getAisle().getValue());
        return ResponseEntity.ok(
                mapper.toArticle(changes.edit(CurrentMember.of(members).id(), articleId, change.getName(), aisle)));
    }

    @Override
    public ResponseEntity<Void> removeArticle(UUID articleId) {
        changes.removeArticle(CurrentMember.of(members).id(), articleId);
        return ResponseEntity.noContent().build();
    }
}
