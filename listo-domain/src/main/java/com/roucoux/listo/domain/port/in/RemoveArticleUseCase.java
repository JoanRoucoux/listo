package com.roucoux.listo.domain.port.in;

import java.util.UUID;

public interface RemoveArticleUseCase {

    void removeArticle(UUID memberId, UUID articleId);
}
