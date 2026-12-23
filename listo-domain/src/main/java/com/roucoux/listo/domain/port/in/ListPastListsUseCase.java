package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.PastList;
import java.util.List;
import java.util.UUID;

public interface ListPastListsUseCase {

    List<PastList> pastLists(UUID memberId, UUID storeId);
}
