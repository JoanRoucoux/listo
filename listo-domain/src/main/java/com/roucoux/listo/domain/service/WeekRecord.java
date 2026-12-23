package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.Meal;
import com.roucoux.listo.domain.model.NotebookFacts;
import com.roucoux.listo.domain.model.NotebookFacts.FinishedList;
import com.roucoux.listo.domain.model.NotebookFacts.MealHistory;
import com.roucoux.listo.domain.model.NotebookFacts.RecipeHistory;
import com.roucoux.listo.domain.model.Week;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

record WeekRecord(
        Instant firstList,
        Instant keptSince,
        Instant closedOnce,
        Instant fullSince,
        int mostDays,
        boolean cookedMealLeft) {

    static final int DAYS = 7;

    static final WeekRecord EMPTY = new WeekRecord(null, null, null, null, 0, false);

    boolean isClosed() {
        return firstList != null && keptSince != null;
    }

    boolean isMenuDone() {
        return keptSince != null && cookedMealLeft;
    }

    static NavigableMap<LocalDate, WeekRecord> byMonday(NotebookFacts facts, ZoneId zone) {
        Map<LocalDate, Instant> firstLists = facts.shoppings().stream()
                .map(FinishedList::finishedAt)
                .collect(Collectors.toMap(
                        finishedAt -> monday(LocalDate.ofInstant(finishedAt, zone)),
                        Function.identity(),
                        (one, other) -> one.isBefore(other) ? one : other));
        Map<UUID, Instant> removedRecipes = facts.recipes().stream()
                .filter(recipe -> recipe.removedAt() != null)
                .collect(Collectors.toMap(RecipeHistory::id, RecipeHistory::removedAt));
        Map<LocalDate, List<Presence>> meals = facts.meals().stream()
                .filter(history -> history.meal()
                        .plannedAt()
                        .isBefore(end(monday(history.meal().day()), zone)))
                .collect(Collectors.groupingBy(
                        history -> monday(history.meal().day()),
                        Collectors.mapping(
                                history -> Presence.of(
                                        history,
                                        removedRecipes.get(history.meal().recipeId())),
                                Collectors.toList())));
        NavigableMap<LocalDate, WeekRecord> weeks = new TreeMap<>();
        Stream.concat(firstLists.keySet().stream(), meals.keySet().stream())
                .distinct()
                .forEach(monday -> weeks.put(
                        monday,
                        read(meals.getOrDefault(monday, List.of()), firstLists.get(monday), end(monday, zone))));
        return weeks;
    }

    private static WeekRecord read(List<Presence> meals, Instant firstList, Instant end) {
        TreeSet<Instant> moments = meals.stream()
                .flatMap(presence -> Stream.of(
                        presence.from(), presence.until(), presence.meal().cookedAt()))
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(TreeSet::new));
        if (firstList != null) {
            moments.add(firstList);
        }
        Instant keptSince = null;
        Instant closedOnce = null;
        Instant fullSince = null;
        int mostDays = 0;
        for (Instant moment : moments) {
            List<Presence> present =
                    meals.stream().filter(presence -> presence.isThere(moment)).toList();
            if (keptSince == null) {
                if (!present.isEmpty() && present.stream().allMatch(presence -> presence.isCooked(moment))) {
                    keptSince = moment;
                }
            } else if (present.stream().anyMatch(presence -> presence.isAdded(moment) && !presence.isCooked(moment))) {
                keptSince = null;
            }
            if (closedOnce == null && keptSince != null && firstList != null && !moment.isBefore(firstList)) {
                closedOnce = moment;
            }
            if (moment.isBefore(end)) {
                int days = days(present);
                mostDays = Math.max(mostDays, days);
                if (fullSince == null && days == DAYS) {
                    fullSince = moment;
                }
            }
        }
        boolean cookedMealLeft = meals.stream()
                .anyMatch(
                        presence -> presence.until() == null && presence.meal().cookedAt() != null);
        return new WeekRecord(firstList, keptSince, closedOnce, fullSince, mostDays, cookedMealLeft);
    }

    private static int days(List<Presence> present) {
        return (int) present.stream()
                .map(Presence::meal)
                .flatMapToInt(meal -> IntStream.range(meal.firstSlot(), meal.firstSlot() + meal.meals()))
                .map(slot -> slot / 2)
                .distinct()
                .count();
    }

    private static LocalDate monday(LocalDate day) {
        return Week.of(day).monday();
    }

    private static Instant end(LocalDate monday, ZoneId zone) {
        return monday.plusWeeks(1).atStartOfDay(zone).toInstant();
    }

    private record Presence(Meal meal, Instant from, Instant until) {

        static Presence of(MealHistory history, Instant recipeRemovedAt) {
            Meal meal = history.meal();
            Instant from = meal.stretchedAt() == null ? meal.plannedAt() : meal.stretchedAt();
            Instant forgotten = meal.cookedAt() == null ? recipeRemovedAt : null;
            Instant until = Stream.of(history.removedAt(), forgotten)
                    .filter(Objects::nonNull)
                    .min(Comparator.naturalOrder())
                    .orElse(null);
            return new Presence(meal, from, until);
        }

        boolean isThere(Instant moment) {
            return !from.isAfter(moment) && (until == null || moment.isBefore(until));
        }

        boolean isAdded(Instant moment) {
            return meal.stretchedAt() == null && from.equals(moment);
        }

        boolean isCooked(Instant moment) {
            return meal.cookedAt() != null && !meal.cookedAt().isAfter(moment);
        }
    }
}
