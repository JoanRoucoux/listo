package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.ListAddition;
import com.roucoux.listo.domain.model.ListContent;
import java.util.UUID;

public interface AddToListUseCase {

    ListContent addToList(UUID memberId, UUID storeId, ListAddition addition);
}
