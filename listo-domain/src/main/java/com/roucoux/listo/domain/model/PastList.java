package com.roucoux.listo.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PastList(UUID id, UUID storeId, Instant finishedAt, Integer minutes, List<PastItem> items) {

    public PastList {
        items = List.copyOf(items);
    }
}
