package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.ItemChange;
import com.roucoux.listo.domain.model.NewArticle;
import java.util.UUID;

public interface AddItemUseCase {

    ItemChange add(UUID memberId, UUID storeId, UUID mutationId, UUID articleId, int quantity);

    ItemChange add(UUID memberId, UUID storeId, UUID mutationId, NewArticle article, int quantity);
}
