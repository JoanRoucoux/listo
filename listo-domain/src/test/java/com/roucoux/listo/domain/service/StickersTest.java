package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.roucoux.listo.domain.model.Meal;
import com.roucoux.listo.domain.model.MealSlot;
import com.roucoux.listo.domain.model.Notebook;
import com.roucoux.listo.domain.model.NotebookFacts;
import com.roucoux.listo.domain.model.NotebookFacts.Cooked;
import com.roucoux.listo.domain.model.NotebookFacts.CupboardSkip;
import com.roucoux.listo.domain.model.NotebookFacts.FinishedList;
import com.roucoux.listo.domain.model.NotebookFacts.MealHistory;
import com.roucoux.listo.domain.model.NotebookFacts.RecipeHistory;
import com.roucoux.listo.domain.model.NotebookFacts.StoreHistory;
import com.roucoux.listo.domain.model.Sticker;
import com.roucoux.listo.domain.model.StickerCode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.IntFunction;
import java.util.function.ObjIntConsumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class StickersTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");
    private static final LocalDate FIRST_MONDAY = LocalDate.parse("2026-01-05");
    private static final Instant MUCH_LATER = Instant.parse("2030-01-01T00:00:00Z");

    private static Instant paris(LocalDate day, String time) {
        return LocalDateTime.of(day, LocalTime.parse(time)).atZone(PARIS).toInstant();
    }

    private static LocalDate day(int week, int weekday) {
        return FIRST_MONDAY.plusWeeks(week).plusDays(weekday);
    }

    private static Instant at(int week, int weekday, String time) {
        return paris(day(week, weekday), time);
    }

    private static final class Facts {

        private final List<Instant> enrolments = new ArrayList<>();
        private final List<FinishedList> lists = new ArrayList<>();
        private final List<StoreHistory> stores = new ArrayList<>();
        private final List<RecipeHistory> recipes = new ArrayList<>();
        private final List<Cooked> cookings = new ArrayList<>();
        private final List<MealHistory> meals = new ArrayList<>();
        private final List<CupboardSkip> cupboard = new ArrayList<>();

        Facts list(Instant finishedAt) {
            return list(finishedAt, null, null, 1, 1);
        }

        Facts list(Instant finishedAt, Integer spent, Integer carriedAgain, int taken, int takers) {
            Instant startedAt = spent == null ? null : finishedAt.minus(Duration.ofMinutes(spent));
            lists.add(new FinishedList(startedAt, finishedAt, carriedAgain, taken, takers));
            return this;
        }

        Facts recipe(UUID id, Instant createdAt, Instant sourcedAt, Instant removedAt) {
            recipes.add(new RecipeHistory(id, createdAt, sourcedAt, removedAt));
            return this;
        }

        Facts meal(int week, int weekday, MealSlot slot, int count, Instant plannedAt, Instant cookedAt) {
            return meal(meal(week, weekday, slot, count, UUID.randomUUID(), plannedAt, cookedAt, null), null);
        }

        static Meal meal(
                int week,
                int weekday,
                MealSlot slot,
                int count,
                UUID recipe,
                Instant plannedAt,
                Instant cookedAt,
                Instant stretchedAt) {
            return new Meal(
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    recipe,
                    day(week, weekday),
                    slot,
                    count,
                    UUID.randomUUID(),
                    plannedAt,
                    cookedAt,
                    stretchedAt);
        }

        Facts meal(Meal meal, Instant removedAt) {
            meals.add(new MealHistory(meal, removedAt));
            return this;
        }

        Facts keptWeek(int week) {
            return meal(week, 0, MealSlot.EVENING, 1, at(week, 0, "08:00"), at(week, 2, "20:00"));
        }

        Facts closedWeek(int week) {
            return keptWeek(week).list(at(week, 1, "18:00"));
        }

        NotebookFacts done() {
            return new NotebookFacts(enrolments, lists, stores, recipes, cookings, meals, cupboard);
        }
    }

    private static Facts many(int count, ObjIntConsumer<Facts> one) {
        Facts facts = new Facts();
        IntStream.range(0, count).forEach(number -> one.accept(facts, number));
        return facts;
    }

    private static Notebook read(Facts facts) {
        return Stickers.of(facts.done(), MUCH_LATER, PARIS);
    }

    private static Sticker sticker(Notebook notebook, StickerCode code) {
        return notebook.stickers().stream()
                .filter(found -> found.code() == code)
                .findFirst()
                .orElseThrow();
    }

    private static Sticker sticker(Facts facts, StickerCode code) {
        return sticker(read(facts), code);
    }

    record Row(StickerCode code, IntFunction<Facts> facts, IntFunction<Instant> reached) {

        @Override
        public String toString() {
            return code.code();
        }
    }

    private static Row row(StickerCode code, IntFunction<Facts> facts, IntFunction<Instant> reached) {
        return new Row(code, facts, reached);
    }

    private static Instant hour(int number) {
        return at(0, 0, "10:00").plus(Duration.ofHours(number));
    }

    private static Instant dawn(int number) {
        return at(number, 0, "08:59");
    }

    static Stream<Row> goals() {
        IntFunction<Instant> nth = number -> hour(number - 1);
        IntFunction<Facts> enrolled = count -> many(count, (facts, n) -> facts.enrolments.add(hour(n)));
        IntFunction<Facts> shopped = count -> many(count, (facts, n) -> facts.list(hour(n)));
        IntFunction<Facts> stored =
                count -> many(count, (facts, n) -> facts.stores.add(new StoreHistory(hour(n), null)));
        IntFunction<Facts> written =
                count -> many(count, (facts, n) -> facts.recipe(UUID.randomUUID(), hour(n), null, hour(n + 1)));
        IntFunction<Facts> kept = count -> many(count, Facts::keptWeek);
        IntFunction<Facts> closed = count -> many(count, Facts::closedWeek);
        IntFunction<Instant> lastCooking = weeks -> at(weeks - 1, 2, "20:00");
        return Stream.of(
                row(StickerCode.FIRST_LIST, shopped, nth),
                row(StickerCode.TOGETHER, enrolled, nth),
                row(
                        StickerCode.NOTHING_FORGOTTEN,
                        count -> many(count, (facts, n) -> facts.list(hour(n), null, 0, 5, 1))
                                .list(at(0, 0, "09:00"), null, 0, 4, 1)
                                .list(at(0, 0, "09:00"), null, 1, 9, 1)
                                .list(at(0, 0, "09:00"), null, null, 9, 1),
                        nth),
                row(
                        StickerCode.TEN_COOKED,
                        count -> many(count, (facts, n) -> facts.cookings.add(new Cooked(UUID.randomUUID(), hour(n)))),
                        nth),
                row(StickerCode.MENU_KEPT, kept, lastCooking),
                row(StickerCode.SECOND_STORE, stored, nth),
                row(
                        StickerCode.FIRST_IMPORT,
                        count -> many(count, (facts, n) -> facts.recipe(UUID.randomUUID(), hour(n + 5), hour(n), null))
                                .recipe(UUID.randomUUID(), hour(0), null, null),
                        nth),
                row(StickerCode.FIVE_WEEKS, closed, lastCooking),
                row(
                        StickerCode.EARLY_BIRD,
                        count -> many(count, (facts, n) -> facts.list(dawn(n))).list(at(0, 0, "09:00")),
                        number -> dawn(number - 1)),
                row(StickerCode.TWENTY_RECIPES, written, nth),
                row(
                        StickerCode.WELL_ORDERED,
                        count -> many(count, (facts, n) -> facts.stores.add(new StoreHistory(hour(0), hour(n))))
                                .list(hour(0)),
                        nth),
                row(
                        StickerCode.CLEVER_CUPBOARD,
                        count -> many(count, (facts, n) -> facts.cupboard.add(new CupboardSkip(hour(n), 1))),
                        nth),
                row(
                        StickerCode.SOMETHING_NEW,
                        count -> many(count, (facts, n) -> {
                            UUID recipe = UUID.randomUUID();
                            facts.cookings.add(new Cooked(recipe, hour(n)));
                            facts.cookings.add(new Cooked(recipe, hour(n + 100)));
                        }),
                        nth),
                row(StickerCode.GOLDEN_MENU, kept, lastCooking),
                row(
                        StickerCode.EXPRESS,
                        count -> many(count, (facts, n) -> facts.list(hour(n), 19, 0, 5, 1))
                                .list(hour(0), 20, 0, 5, 1)
                                .list(hour(0), 19, 0, 4, 1)
                                .list(hour(0), 4, 0, 5, 1),
                        nth),
                row(StickerCode.TEN_WEEKS, closed, lastCooking),
                row(StickerCode.BIGGER_HOUSEHOLD, enrolled, nth),
                row(StickerCode.THREE_STORES, stored, nth),
                row(StickerCode.FIFTY_RECIPES, written, nth),
                row(StickerCode.FIFTY_LISTS, shopped, nth),
                row(
                        StickerCode.FAVOURITES,
                        count -> many(count + 1, (facts, n) -> {
                            UUID recipe = UUID.randomUUID();
                            IntStream.range(0, n < count ? 5 : 4)
                                    .forEach(time -> facts.cookings.add(new Cooked(recipe, hour(n * 10 + time))));
                        }),
                        number -> hour((number - 1) * 10 + 4)),
                row(
                        StickerCode.MORNING_PERSON,
                        count -> many(count, (facts, n) -> facts.list(dawn(n))).list(at(0, 0, "09:00")),
                        number -> dawn(number - 1)),
                row(
                        StickerCode.FULL_MENU,
                        count -> many(count, (facts, n) -> facts.meal(0, n, MealSlot.NOON, 1, hour(n), null)),
                        nth),
                row(
                        StickerCode.AS_A_TEAM,
                        count -> many(count, (facts, n) -> facts.list(hour(n), null, 0, 2, 2))
                                .list(hour(0), null, 0, 9, 1),
                        nth));
    }

    @ParameterizedTest
    @MethodSource("goals")
    void staysOutOfTheNotebookJustUnderItsGoal(Row row) {
        int under = row.code().goal() - 1;

        assertThat(sticker(row.facts().apply(under), row.code())).isEqualTo(new Sticker(row.code(), null, under));
    }

    @ParameterizedTest
    @MethodSource("goals")
    void isEarnedWhenItsGoalIsReachedAndStaysThere(Row row) {
        int goal = row.code().goal();
        Sticker earned = new Sticker(row.code(), row.reached().apply(goal), goal);

        assertThat(sticker(row.facts().apply(goal), row.code())).isEqualTo(earned);
        assertThat(sticker(row.facts().apply(goal + 1), row.code())).isEqualTo(earned);
    }

    @Test
    void holdsEveryStickerOfTheTableInTheOrderOfTheNotebook() {
        assertThat(read(new Facts()).stickers()).extracting(Sticker::code).containsExactly(StickerCode.values());
        assertThat(goals().map(Row::code)).containsExactly(StickerCode.values());
        assertThat(Arrays.stream(StickerCode.values()).map(StickerCode::goal))
                .containsExactly(1, 2, 1, 10, 1, 2, 1, 5, 1, 20, 1, 10, 10, 4, 1, 10, 3, 3, 50, 50, 5, 5, 7, 5);
    }

    @Test
    void addsUpTheLinesLeftInTheCupboard() {
        Facts facts = new Facts();
        facts.cupboard.add(new CupboardSkip(hour(2), 4));
        facts.cupboard.add(new CupboardSkip(hour(1), 6));
        facts.cupboard.add(new CupboardSkip(hour(3), 5));

        assertThat(sticker(facts, StickerCode.CLEVER_CUPBOARD))
                .isEqualTo(new Sticker(StickerCode.CLEVER_CUPBOARD, hour(2), 10));
    }

    @Test
    void readsNineOClockInParisWhateverTheSeason() {
        LocalDate summer = LocalDate.parse("2026-07-15");

        assertThat(sticker(new Facts().list(Instant.parse("2026-07-15T06:59:00Z")), StickerCode.EARLY_BIRD)
                        .earnedAt())
                .isEqualTo(paris(summer, "08:59"));
        assertThat(sticker(new Facts().list(Instant.parse("2026-07-15T07:00:00Z")), StickerCode.EARLY_BIRD)
                        .earnedAt())
                .isNull();
    }

    @Test
    void countsTheDaysThatAMealAndItsLeftoversCover() {
        Facts facts = new Facts()
                .meal(0, 0, MealSlot.NOON, 3, hour(0), null)
                .meal(0, 2, MealSlot.NOON, 3, hour(1), null)
                .meal(0, 4, MealSlot.NOON, 3, hour(2), null);

        assertThat(sticker(facts, StickerCode.FULL_MENU).progress()).isEqualTo(6);

        facts.meal(0, 6, MealSlot.EVENING, 1, hour(3), null);
        assertThat(sticker(facts, StickerCode.FULL_MENU)).isEqualTo(new Sticker(StickerCode.FULL_MENU, hour(3), 7));
    }

    @Test
    void datesAFullMenuFromTheStretchThatCompletedItAndKeepsItWhenTheMealShrinks() {
        UUID recipe = UUID.randomUUID();
        Facts facts = many(5, (found, n) -> found.meal(0, n, MealSlot.NOON, 1, hour(n), null));
        facts.meal(Facts.meal(0, 5, MealSlot.NOON, 1, recipe, hour(5), null, null), hour(20));
        facts.meal(Facts.meal(0, 5, MealSlot.NOON, 3, recipe, hour(5), null, hour(20)), hour(30));
        facts.meal(Facts.meal(0, 5, MealSlot.NOON, 1, recipe, hour(5), null, hour(30)), null);

        assertThat(sticker(facts, StickerCode.FULL_MENU)).isEqualTo(new Sticker(StickerCode.FULL_MENU, hour(20), 7));
    }

    @Test
    void neverAddsUpMealsThatWereNotPlannedAtTheSameTime() {
        Facts facts = many(5, (found, n) -> found.meal(0, n + 1, MealSlot.NOON, 1, hour(n), null));
        facts.meal(Facts.meal(0, 0, MealSlot.NOON, 1, UUID.randomUUID(), hour(0), null, null), hour(9));
        facts.meal(0, 6, MealSlot.NOON, 1, hour(10), null);

        assertThat(sticker(facts, StickerCode.FULL_MENU)).isEqualTo(new Sticker(StickerCode.FULL_MENU, null, 6));
    }

    @Test
    void ignoresWhatWasPlannedOnceTheWeekWasOver() {
        Instant sunday = at(0, 6, "23:59");
        Instant monday = at(1, 0, "00:00");
        Facts onTime = new Facts().closedWeek(0).meal(0, 6, MealSlot.EVENING, 1, sunday, null);
        Facts late = new Facts().closedWeek(0).meal(0, 6, MealSlot.EVENING, 1, monday, null);

        assertThat(sticker(onTime, StickerCode.MENU_KEPT).earnedAt()).isNull();
        assertThat(sticker(late, StickerCode.MENU_KEPT).earnedAt()).isEqualTo(at(0, 2, "20:00"));
    }

    @Test
    void lastsAMenuKeptUntilAMealIsAddedInTheSameWeek() {
        Facts facts = new Facts().keptWeek(0).meal(0, 4, MealSlot.EVENING, 1, at(0, 3, "09:00"), null);

        assertThat(sticker(facts, StickerCode.MENU_KEPT)).isEqualTo(new Sticker(StickerCode.MENU_KEPT, null, 0));

        Facts cooked = new Facts().keptWeek(0).meal(0, 4, MealSlot.EVENING, 1, at(0, 3, "09:00"), at(0, 4, "21:00"));
        assertThat(sticker(cooked, StickerCode.MENU_KEPT).earnedAt()).isEqualTo(at(0, 4, "21:00"));
    }

    @Test
    void closesAWeekWhenItsLastUncookedMealIsRemoved() {
        Facts facts = new Facts().keptWeek(0);
        facts.meal(
                Facts.meal(0, 4, MealSlot.EVENING, 1, UUID.randomUUID(), at(0, 0, "09:00"), null, null),
                at(2, 0, "09:00"));

        assertThat(sticker(facts, StickerCode.MENU_KEPT).earnedAt()).isEqualTo(at(2, 0, "09:00"));
    }

    @Test
    void keepsAMenuKeptWhenItsCookedMealIsRemoved() {
        Facts facts = new Facts();
        facts.meal(Facts.meal(0, 0, MealSlot.EVENING, 1, UUID.randomUUID(), hour(0), hour(1), null), hour(2));

        assertThat(sticker(facts, StickerCode.MENU_KEPT).earnedAt()).isEqualTo(hour(1));
    }

    @Test
    void forgetsAMealNeverCookedOfARecipeRemovedSince() {
        UUID gone = UUID.randomUUID();
        Instant removal = at(0, 5, "10:00");
        Facts alone = new Facts().recipe(gone, hour(0), null, removal);
        alone.meal(Facts.meal(0, 0, MealSlot.NOON, 1, gone, hour(0), null, null), null);

        assertThat(sticker(alone, StickerCode.MENU_KEPT).earnedAt()).isNull();

        alone.keptWeek(0);
        assertThat(sticker(alone, StickerCode.MENU_KEPT).earnedAt()).isEqualTo(removal);
    }

    @Test
    void keepsAWeekEverClosedWhenAMealAddedLaterReopensIt() {
        Facts facts = many(5, Facts::closedWeek).meal(4, 5, MealSlot.EVENING, 1, at(4, 4, "09:00"), null);

        Notebook notebook = Stickers.of(facts.done(), at(4, 4, "10:00"), PARIS);

        assertThat(sticker(notebook, StickerCode.FIVE_WEEKS))
                .isEqualTo(new Sticker(StickerCode.FIVE_WEEKS, at(4, 2, "20:00"), 5));
        assertThat(sticker(notebook, StickerCode.GOLDEN_MENU).earnedAt()).isEqualTo(at(3, 2, "20:00"));
        assertThat(notebook.streak()).isEqualTo(4);
        assertThat(notebook.weekListDone()).isTrue();
        assertThat(notebook.weekMenuDone()).isFalse();
    }

    @Test
    void closesAWeekOnlyWithAListFinishedInIt() {
        Facts facts = new Facts().keptWeek(0).list(at(1, 0, "00:00"));

        Notebook notebook = Stickers.of(facts.done(), at(0, 3, "10:00"), PARIS);

        assertThat(sticker(notebook, StickerCode.FIVE_WEEKS).progress()).isZero();
        assertThat(notebook.streak()).isZero();
        assertThat(notebook.weekListDone()).isFalse();
        assertThat(notebook.weekMenuDone()).isTrue();
    }

    @Test
    void countsNothingForAListFinishedWithoutAnythingTaken() {
        Facts facts = many(5, (found, n) -> found.keptWeek(n).list(at(n, 0, "08:00"), 12, 0, 0, 0));

        Notebook notebook = Stickers.of(facts.done(), at(4, 3, "10:00"), PARIS);

        assertThat(sticker(notebook, StickerCode.FIRST_LIST)).isEqualTo(new Sticker(StickerCode.FIRST_LIST, null, 0));
        assertThat(sticker(notebook, StickerCode.EARLY_BIRD).earnedAt()).isNull();
        assertThat(sticker(notebook, StickerCode.MORNING_PERSON).progress()).isZero();
        assertThat(sticker(notebook, StickerCode.FIFTY_LISTS).progress()).isZero();
        assertThat(sticker(notebook, StickerCode.FIVE_WEEKS).progress()).isZero();
        assertThat(notebook.streak()).isZero();
        assertThat(notebook.weekListDone()).isFalse();
    }

    @Test
    void closesAWeekFromItsFirstListWithSomethingTaken() {
        Facts facts = many(4, Facts::closedWeek)
                .keptWeek(4)
                .list(at(4, 3, "09:30"), null, 0, 0, 0)
                .list(at(4, 4, "18:00"));

        assertThat(sticker(facts, StickerCode.FIVE_WEEKS).earnedAt()).isEqualTo(at(4, 4, "18:00"));
    }

    @Test
    void saysTheMenuOfTheWeekIsDoneOnlyWhileACookedMealIsStillThere() {
        UUID recipe = UUID.randomUUID();
        Facts facts = new Facts().list(at(0, 1, "18:00"));
        facts.meal(
                Facts.meal(0, 0, MealSlot.NOON, 1, recipe, at(0, 0, "08:00"), at(0, 0, "13:00"), null),
                at(0, 2, "09:00"));

        Notebook emptied = Stickers.of(facts.done(), at(0, 3, "10:00"), PARIS);

        assertThat(emptied.weekMenuDone()).isFalse();
        assertThat(sticker(emptied, StickerCode.MENU_KEPT).earnedAt()).isEqualTo(at(0, 0, "13:00"));

        facts.meal(0, 1, MealSlot.NOON, 1, at(0, 0, "08:00"), at(0, 1, "13:00"));
        assertThat(Stickers.of(facts.done(), at(0, 3, "10:00"), PARIS).weekMenuDone())
                .isTrue();
    }

    @Test
    void countsTheWeeksInARowUpToTheLastOneAcrossAYearAndAClockChange() {
        LocalDate monday = LocalDate.parse("2026-12-28");
        Facts facts = new Facts();
        for (int week : new int[] {-40, -39, -38, -1, 0, 1}) {
            LocalDate start = monday.plusWeeks(week);
            facts.meal(
                            new Meal(
                                    UUID.randomUUID(),
                                    UUID.randomUUID(),
                                    UUID.randomUUID(),
                                    start,
                                    MealSlot.NOON,
                                    1,
                                    UUID.randomUUID(),
                                    paris(start, "00:00"),
                                    paris(start, "13:00"),
                                    null),
                            null)
                    .list(paris(start.plusDays(6), "23:30"));
        }
        LocalDate now = monday.plusWeeks(2);

        Notebook within = Stickers.of(facts.done(), paris(now, "00:30"), PARIS);
        Notebook later = Stickers.of(facts.done(), paris(now.plusWeeks(1), "00:30"), PARIS);

        assertThat(within.streak()).isEqualTo(3);
        assertThat(within.weekListDone()).isFalse();
        assertThat(within.weekMenuDone()).isFalse();
        assertThat(later.streak()).isZero();
        assertThat(sticker(within, StickerCode.FIVE_WEEKS).progress()).isEqualTo(3);
        assertThat(Stickers.of(facts.done(), paris(now.minusDays(1), "23:30"), PARIS)
                        .streak())
                .isEqualTo(3);
    }

    @Test
    void earnsAWeekCookedAfterItsSundayAtThatMoment() {
        Facts facts = many(4, Facts::closedWeek)
                .list(at(4, 1, "18:00"))
                .meal(4, 0, MealSlot.EVENING, 1, at(4, 0, "08:00"), at(6, 0, "12:00"));

        assertThat(sticker(facts, StickerCode.FIVE_WEEKS).earnedAt()).isEqualTo(at(6, 0, "12:00"));
        assertThat(sticker(facts, StickerCode.GOLDEN_MENU).earnedAt()).isEqualTo(at(3, 2, "20:00"));
    }
}
