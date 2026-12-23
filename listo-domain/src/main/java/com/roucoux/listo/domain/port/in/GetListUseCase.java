package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.ListContent;
import java.util.UUID;

public interface GetListUseCase {

    ListContent list(UUID memberId, UUID storeId);
}
