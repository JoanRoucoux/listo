package com.roucoux.listo.domain.port.in;

import java.util.UUID;

public interface RemoveMealUseCase {

    void removeMeal(UUID memberId, UUID mealId);
}
