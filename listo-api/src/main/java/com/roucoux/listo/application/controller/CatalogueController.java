package com.roucoux.listo.application.controller;

import com.roucoux.listo.application.mapper.CatalogueRestMapper;
import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.domain.port.in.ListArticlesUseCase;
import com.roucoux.listo.generated.api.CatalogueApi;
import com.roucoux.listo.generated.model.Article;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CatalogueController implements CatalogueApi {

    private final FindMemberUseCase members;
    private final ListArticlesUseCase catalogue;
    private final CatalogueRestMapper mapper;

    CatalogueController(FindMemberUseCase members, ListArticlesUseCase catalogue, CatalogueRestMapper mapper) {
        this.members = members;
        this.catalogue = catalogue;
        this.mapper = mapper;
    }

    @Override
    public ResponseEntity<List<Article>> listArticles() {
        return ResponseEntity.ok(
                mapper.toArticles(catalogue.articles(CurrentMember.of(members).id())));
    }
}
