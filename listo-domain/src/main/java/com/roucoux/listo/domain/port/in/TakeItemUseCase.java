package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.ItemChange;
import java.util.UUID;

public interface TakeItemUseCase {

    ItemChange take(UUID memberId, UUID itemId, boolean taken);
}
