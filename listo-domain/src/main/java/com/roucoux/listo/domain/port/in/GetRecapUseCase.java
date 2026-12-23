package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Recap;
import java.util.UUID;

public interface GetRecapUseCase {

    Recap recap(UUID memberId, UUID listId);
}
