package com.roucoux.listo.domain.model;

import java.time.LocalDate;
import java.util.UUID;

public record MealPlan(UUID mutationId, UUID recipeId, LocalDate day, MealSlot slot, int meals) {}
