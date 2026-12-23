package com.roucoux.listo.domain.port.in;

import java.util.UUID;

public interface RemoveStoreUseCase {

    void remove(UUID memberId, UUID storeId);
}
