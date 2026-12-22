package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Position;
import java.math.BigDecimal;

public interface CreatePositionUseCase {
    Position create(String isin, BigDecimal quantity);
}
