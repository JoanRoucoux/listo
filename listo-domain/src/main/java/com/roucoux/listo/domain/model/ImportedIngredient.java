package com.roucoux.listo.domain.model;

import java.math.BigDecimal;
import java.util.UUID;

public record ImportedIngredient(
        String name, UUID articleId, Aisle aisle, Unit unit, Measure measure, BigDecimal amount, String packWord) {}
