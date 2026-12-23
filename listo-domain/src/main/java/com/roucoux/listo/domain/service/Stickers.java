package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.Notebook;
import com.roucoux.listo.domain.model.NotebookFacts;
import com.roucoux.listo.domain.model.NotebookFacts.Cooked;
import com.roucoux.listo.domain.model.NotebookFacts.CupboardSkip;
import com.roucoux.listo.domain.model.NotebookFacts.FinishedList;
import com.roucoux.listo.domain.model.NotebookFacts.RecipeHistory;
import com.roucoux.listo.domain.model.NotebookFacts.StoreHistory;
import com.roucoux.listo.domain.model.Shopping;
import com.roucoux.listo.domain.model.Sticker;
import com.roucoux.listo.domain.model.StickerCode;
import com.roucoux.listo.domain.model.Week;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class Stickers {

    private static final LocalTime EARLY = LocalTime.of(9, 0);
    private static final int ITEMS_FOR_A_LIST = 5;
    private static final int EXPRESS_MINUTES = 20;
    private static final int TEAM = 2;
    private static final int TIMES_FOR_A_FAVOURITE = 5;

    private final NotebookFacts facts;
    private final ZoneId zone;
    private final NavigableMap<LocalDate, WeekRecord> weeks;

    private Stickers(NotebookFacts facts, ZoneId zone) {
        this.facts = facts;
        this.zone = zone;
        this.weeks = WeekRecord.byMonday(facts, zone);
    }

    static Notebook of(NotebookFacts facts, Instant now, ZoneId zone) {
        return new Stickers(facts, zone)
                .notebook(Week.of(LocalDate.ofInstant(now, zone)).monday());
    }

    private Notebook notebook(LocalDate monday) {
        WeekRecord current = weeks.getOrDefault(monday, WeekRecord.EMPTY);
        return new Notebook(
                streak(monday),
                current.firstList() != null,
                current.isMenuDone(),
                Arrays.stream(StickerCode.values()).map(this::sticker).toList());
    }

    private int streak(LocalDate current) {
        LocalDate monday = isClosed(current) ? current : current.minusWeeks(1);
        int streak = 0;
        while (isClosed(monday)) {
            streak++;
            monday = monday.minusWeeks(1);
        }
        return streak;
    }

    private boolean isClosed(LocalDate monday) {
        return weeks.getOrDefault(monday, WeekRecord.EMPTY).isClosed();
    }

    private Sticker sticker(StickerCode code) {
        int goal = code.goal();
        Reached reached = switch (code) {
            case FIRST_LIST, FIFTY_LISTS -> nth(lists(list -> true), goal);
            case TOGETHER, BIGGER_HOUSEHOLD -> nth(facts.enrolments().stream(), goal);
            case NOTHING_FORGOTTEN -> nth(lists(Stickers::forgotNothing), goal);
            case TEN_COOKED -> nth(facts.cookings().stream().map(Cooked::cookedAt), goal);
            case MENU_KEPT -> nth(weeks.values().stream().map(WeekRecord::keptSince), goal);
            case SECOND_STORE, THREE_STORES -> nth(facts.stores().stream().map(StoreHistory::createdAt), goal);
            case FIRST_IMPORT -> nth(facts.recipes().stream().map(RecipeHistory::sourcedAt), goal);
            case FIVE_WEEKS, TEN_WEEKS -> inARow(WeekRecord::closedOnce, goal);
            case EARLY_BIRD, MORNING_PERSON -> nth(lists(this::isEarly), goal);
            case TWENTY_RECIPES, FIFTY_RECIPES -> nth(facts.recipes().stream().map(RecipeHistory::createdAt), goal);
            case WELL_ORDERED -> nth(facts.stores().stream().map(StoreHistory::orderedAt), goal);
            case CLEVER_CUPBOARD -> leftInTheCupboard(goal);
            case SOMETHING_NEW -> nth(nthCookingOfEachRecipe(1), goal);
            case GOLDEN_MENU -> inARow(WeekRecord::keptSince, goal);
            case EXPRESS -> nth(lists(Stickers::isExpress), goal);
            case FAVOURITES -> nth(nthCookingOfEachRecipe(TIMES_FOR_A_FAVOURITE), goal);
            case FULL_MENU -> fullMenu(goal);
            case AS_A_TEAM -> nth(lists(list -> list.takers() >= TEAM), goal);
        };
        return new Sticker(code, reached.earnedAt(), reached.earnedAt() == null ? reached.progress() : goal);
    }

    private Stream<Instant> lists(Predicate<FinishedList> wanted) {
        return facts.shoppings().stream().filter(wanted).map(FinishedList::finishedAt);
    }

    private static boolean forgotNothing(FinishedList list) {
        return list.taken() >= ITEMS_FOR_A_LIST && Objects.equals(list.carriedAgain(), 0);
    }

    private static boolean isExpress(FinishedList list) {
        Integer minutes = new Shopping(list.startedAt(), list.finishedAt()).minutes();
        return list.taken() >= ITEMS_FOR_A_LIST && minutes != null && minutes < EXPRESS_MINUTES;
    }

    private boolean isEarly(FinishedList list) {
        return LocalTime.ofInstant(list.finishedAt(), zone).isBefore(EARLY);
    }

    private Stream<Instant> nthCookingOfEachRecipe(int nth) {
        return facts.cookings().stream()
                .collect(Collectors.groupingBy(
                        Cooked::recipeId, Collectors.mapping(Cooked::cookedAt, Collectors.toList())))
                .values()
                .stream()
                .filter(times -> times.size() >= nth)
                .map(times -> times.stream().sorted().toList().get(nth - 1));
    }

    private Reached leftInTheCupboard(int goal) {
        List<CupboardSkip> inOrder = facts.cupboard().stream()
                .sorted(Comparator.comparing(CupboardSkip::checkedAt))
                .toList();
        long left = 0;
        for (CupboardSkip check : inOrder) {
            left += check.skipped();
            if (left >= goal) {
                return new Reached(check.checkedAt(), goal);
            }
        }
        return new Reached(null, (int) left);
    }

    private Reached fullMenu(int goal) {
        Instant since = weeks.values().stream()
                .map(WeekRecord::fullSince)
                .filter(Objects::nonNull)
                .min(Comparator.naturalOrder())
                .orElse(null);
        int most = weeks.values().stream().mapToInt(WeekRecord::mostDays).max().orElse(0);
        return new Reached(since, Math.min(most, goal));
    }

    private Reached inARow(Function<WeekRecord, Instant> reachedAt, int goal) {
        List<Instant> row = new ArrayList<>();
        LocalDate expected = null;
        Instant first = null;
        int best = 0;
        for (Map.Entry<LocalDate, WeekRecord> week : weeks.entrySet()) {
            Instant reached = reachedAt.apply(week.getValue());
            if (reached == null) {
                continue;
            }
            if (!week.getKey().equals(expected)) {
                row.clear();
            }
            row.add(reached);
            expected = week.getKey().plusWeeks(1);
            best = Math.max(best, row.size());
            if (row.size() >= goal) {
                Instant completed = row.subList(row.size() - goal, row.size()).stream()
                        .max(Comparator.naturalOrder())
                        .orElseThrow();
                if (first == null || completed.isBefore(first)) {
                    first = completed;
                }
            }
        }
        return new Reached(first, Math.min(best, goal));
    }

    private static Reached nth(Stream<Instant> moments, int goal) {
        List<Instant> inOrder = moments.filter(Objects::nonNull).sorted().toList();
        return inOrder.size() >= goal ? new Reached(inOrder.get(goal - 1), goal) : new Reached(null, inOrder.size());
    }

    private record Reached(Instant earnedAt, int progress) {}
}
