package com.roucoux.listo.domain.port.out;

import com.roucoux.listo.domain.model.Position;
import java.util.Optional;
import java.util.UUID;

public interface LoadPositionPort {
    Optional<Position> findById(UUID id);
}
