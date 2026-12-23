package com.roucoux.listo.domain.model;

import java.time.Instant;
import java.util.UUID;

public record ShoppingList(
        UUID id,
        UUID storeId,
        long revision,
        Instant createdAt,
        Instant startedAt,
        Instant finishedAt,
        Integer carried,
        Integer carriedAgain,
        Integer completeRecipes) {

    public static ShoppingList open(UUID storeId, Instant now) {
        return new ShoppingList(UUID.randomUUID(), storeId, 0, now, null, null, null, null, null);
    }

    public ShoppingList changed(boolean anythingTaken, Instant now) {
        Instant since = null;
        if (anythingTaken) {
            since = startedAt == null ? now : startedAt;
        }
        return new ShoppingList(
                id, storeId, revision + 1, createdAt, since, finishedAt, carried, carriedAgain, completeRecipes);
    }

    public ShoppingList finished(Instant now, int carriedOn, int carriedBefore, int complete) {
        return new ShoppingList(
                id, storeId, revision + 1, createdAt, startedAt, now, carriedOn, carriedBefore, complete);
    }
}
