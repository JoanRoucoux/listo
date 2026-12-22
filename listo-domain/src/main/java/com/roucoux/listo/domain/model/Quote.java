package com.roucoux.listo.domain.model;

import java.math.BigDecimal;
import java.util.Objects;

public record Quote(String isin, BigDecimal price) {
    public Quote {
        Objects.requireNonNull(isin, "isin");
        Objects.requireNonNull(price, "price");
    }
}
