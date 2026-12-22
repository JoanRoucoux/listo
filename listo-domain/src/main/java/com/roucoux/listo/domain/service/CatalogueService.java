package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.port.in.ListArticlesUseCase;
import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import java.util.List;
import java.util.UUID;

public class CatalogueService implements ListArticlesUseCase {

    private final MemberRepositoryPort members;
    private final ArticleRepositoryPort articles;

    public CatalogueService(MemberRepositoryPort members, ArticleRepositoryPort articles) {
        this.members = members;
        this.articles = articles;
    }

    @Override
    public List<Article> articles(UUID memberId) {
        return articles.findArticles(Memberships.householdOf(members, memberId));
    }
}
