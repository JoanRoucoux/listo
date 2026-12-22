package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.ItemChange;
import java.util.UUID;

public interface RemoveItemUseCase {

    ItemChange remove(UUID memberId, UUID itemId);
}
