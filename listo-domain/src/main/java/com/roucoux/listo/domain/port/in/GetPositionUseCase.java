package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Position;
import java.util.Optional;
import java.util.UUID;

public interface GetPositionUseCase {
    Optional<Position> byId(UUID id);
}
