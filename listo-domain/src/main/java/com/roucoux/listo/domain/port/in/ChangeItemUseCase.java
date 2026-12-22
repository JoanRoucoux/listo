package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.ItemChange;
import java.util.UUID;

public interface ChangeItemUseCase {

    ItemChange change(UUID memberId, UUID itemId, int quantity);
}
