package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ArticleCorrection;
import java.util.UUID;

public interface EditArticleUseCase {

    Article edit(UUID memberId, UUID articleId, ArticleCorrection correction);
}
