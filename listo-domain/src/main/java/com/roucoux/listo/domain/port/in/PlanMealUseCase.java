package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.MealPlan;
import com.roucoux.listo.domain.model.Menu;
import java.util.UUID;

public interface PlanMealUseCase {

    Menu plan(UUID memberId, MealPlan plan);
}
