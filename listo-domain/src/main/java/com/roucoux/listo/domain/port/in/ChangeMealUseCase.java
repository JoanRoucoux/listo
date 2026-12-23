package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Menu;
import java.util.UUID;

public interface ChangeMealUseCase {

    Menu changeMeal(UUID memberId, UUID mealId, int meals);
}
