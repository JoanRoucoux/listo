package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Store;
import java.util.UUID;

public interface GetStoreUseCase {

    Store store(UUID memberId, UUID storeId);
}
