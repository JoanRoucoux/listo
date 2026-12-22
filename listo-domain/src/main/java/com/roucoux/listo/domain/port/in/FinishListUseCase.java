package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.ListContent;
import java.util.Set;
import java.util.UUID;

public interface FinishListUseCase {

    ListContent finish(UUID memberId, UUID listId, Set<UUID> forgottenItemIds);
}
