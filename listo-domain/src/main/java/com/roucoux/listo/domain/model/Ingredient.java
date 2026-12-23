package com.roucoux.listo.domain.model;

import java.math.BigDecimal;
import java.util.UUID;

public record Ingredient(UUID articleId, Measure measure, BigDecimal amount) {

    public Ingredient {
        amount = amount == null ? null : amount.stripTrailingZeros();
    }
}
