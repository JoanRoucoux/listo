package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Article;
import java.util.List;
import java.util.UUID;

public interface ListUsualArticlesUseCase {

    List<Article> usualArticles(UUID memberId, UUID storeId);
}
