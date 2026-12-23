package com.roucoux.listo.application.controller;

import com.roucoux.listo.application.mapper.CatalogueRestMapper;
import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.domain.port.in.ListArticlesUseCase;
import com.roucoux.listo.generated.api.CatalogueApi;
import com.roucoux.listo.generated.model.Article;
import com.roucoux.listo.infrastructure.transaction.HistoryTransaction;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CatalogueController implements CatalogueApi {

    private final FindMemberUseCase members;
    private final ListArticlesUseCase catalogue;
    private final CatalogueRestMapper mapper;
    private final HistoryTransaction history;

    CatalogueController(
            FindMemberUseCase members,
            ListArticlesUseCase catalogue,
            CatalogueRestMapper mapper,
            HistoryTransaction history) {
        this.members = members;
        this.catalogue = catalogue;
        this.mapper = mapper;
        this.history = history;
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
}
