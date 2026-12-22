package com.roucoux.listo.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Store(UUID id, UUID householdId, String name, Instant createdAt, List<Aisle> aisles) {

    public Store {
        aisles = List.copyOf(aisles);
    }
}
