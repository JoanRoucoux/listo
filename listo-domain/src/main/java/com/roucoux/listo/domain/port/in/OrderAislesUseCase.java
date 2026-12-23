package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Store;
import java.util.List;
import java.util.UUID;

public interface OrderAislesUseCase {

    Store order(UUID memberId, UUID storeId, List<Aisle> aisles);
}
