package com.roucoux.listo.domain.port.out;

import com.roucoux.listo.domain.model.Position;

public interface SavePositionPort {
    Position save(Position position);
}
