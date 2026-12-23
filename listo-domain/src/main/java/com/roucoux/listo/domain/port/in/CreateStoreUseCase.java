package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Store;
import java.util.UUID;

public interface CreateStoreUseCase {

    Store create(UUID memberId, String name, UUID copyFrom);
}
