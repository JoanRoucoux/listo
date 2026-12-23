package com.roucoux.listo.domain.model;

import com.roucoux.listo.domain.exception.business.InvalidRequestException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

public record Meal(
        UUID id,
        UUID householdId,
        UUID recipeId,
        LocalDate day,
        MealSlot slot,
        int meals,
        UUID mutationId,
        Instant plannedAt,
        Instant cookedAt,
        Instant stretchedAt) {

    public static final int MAX_MEALS = 3;

    public static final int SLOTS_A_WEEK = 14;

    public Meal {
        if (meals < 1 || meals > MAX_MEALS) {
            throw new InvalidRequestException();
        }
    }

    public int firstSlot() {
        return (day.getDayOfWeek().getValue() - 1) * 2 + slot.ordinal();
    }

    public boolean covers(int weekSlot) {
        return weekSlot >= firstSlot() && weekSlot < firstSlot() + meals;
    }

    public boolean fitsBeside(List<Meal> others) {
        return IntStream.range(firstSlot(), firstSlot() + meals)
                .allMatch(wanted -> wanted < SLOTS_A_WEEK
                        && others.stream()
                                .filter(other -> !other.id().equals(id))
                                .noneMatch(other -> other.covers(wanted)));
    }

    public Meal covering(int count, Instant at) {
        return new Meal(id, householdId, recipeId, day, slot, count, mutationId, plannedAt, cookedAt, at);
    }

    public Meal formerShape() {
        return new Meal(
                UUID.randomUUID(),
                householdId,
                recipeId,
                day,
                slot,
                meals,
                UUID.randomUUID(),
                plannedAt,
                cookedAt,
                stretchedAt);
    }

    public Meal cooked(Instant at) {
        return new Meal(id, householdId, recipeId, day, slot, meals, mutationId, plannedAt, at, stretchedAt);
    }
}
