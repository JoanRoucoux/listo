package com.roucoux.listo.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Position(
        UUID id, String isin, BigDecimal quantity, BigDecimal price, PositionStatus status, Instant createdAt) {
    public Position {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(isin, "isin");
        Objects.requireNonNull(quantity, "quantity");
        Objects.requireNonNull(price, "price");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
    }

    public static Position open(String isin, BigDecimal quantity, BigDecimal price) {
        return new Position(UUID.randomUUID(), isin, quantity, price, PositionStatus.OPEN, Instant.now());
    }

    public Position revalue(BigDecimal newPrice) {
        return new Position(id, isin, quantity, newPrice, status, createdAt);
    }
}
