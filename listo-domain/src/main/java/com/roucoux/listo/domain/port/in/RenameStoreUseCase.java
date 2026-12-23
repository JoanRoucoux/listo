package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Store;
import java.util.UUID;

public interface RenameStoreUseCase {

    Store rename(UUID memberId, UUID storeId, String name);
}
