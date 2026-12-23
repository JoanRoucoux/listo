package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import java.util.UUID;

public interface EditArticleUseCase {

    Article edit(UUID memberId, UUID articleId, String name, Aisle aisle);
}
