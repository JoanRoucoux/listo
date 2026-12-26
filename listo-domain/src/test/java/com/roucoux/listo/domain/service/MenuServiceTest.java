package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.exception.business.InvalidRequestException;
import com.roucoux.listo.domain.exception.business.MealNotFoundException;
import com.roucoux.listo.domain.exception.business.RecipeNotFoundException;
import com.roucoux.listo.domain.exception.business.SlotTakenException;
import com.roucoux.listo.domain.model.IngredientDraft;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.Meal;
import com.roucoux.listo.domain.model.MealPlan;
import com.roucoux.listo.domain.model.MealSlot;
import com.roucoux.listo.domain.model.Measure;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.Menu;
import com.roucoux.listo.domain.model.PlannedMeal;
import com.roucoux.listo.domain.model.RecipeDraft;
import com.roucoux.listo.domain.model.Week;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MenuServiceTest {

    private static final LocalDate MONDAY = LocalDate.parse("2026-12-21");
    private static final LocalDate TUESDAY = MONDAY.plusDays(1);
    private static final LocalDate SUNDAY = MONDAY.plusDays(6);

    private final Scenario world = new Scenario();
    private final UUID alex = world.founderWithHousehold("Alex").member().id();

    private UUID recipe(String name) {
        return world.recipes
                .create(alex, new RecipeDraft(null, name, 4, null, List.of(), null, List.of(salt()), List.of()))
                .recipe()
                .id();
    }

    private IngredientDraft salt() {
        UUID article = world.catalogue.articles(alex).getFirst().id();
        return new IngredientDraft(article, null, Measure.PIECE, null);
    }

    private static MealPlan plan(UUID recipe, LocalDate day, MealSlot slot, int meals) {
        return new MealPlan(UUID.randomUUID(), recipe, day, slot, meals);
    }

    private Meal planned(UUID recipe, LocalDate day, MealSlot slot, int meals) {
        MealPlan plan = plan(recipe, day, slot, meals);
        world.menus.plan(alex, plan);
        return world.store.meals.values().stream()
                .filter(meal -> meal.mutationId().equals(plan.mutationId()))
                .findFirst()
                .orElseThrow();
    }

    private List<String> names(LocalDate week) {
        return world.menus.menu(alex, week).meals().stream()
                .map(meal -> meal.meal().day() + " " + meal.meal().slot().code() + " "
                        + meal.recipe().name())
                .toList();
    }

    private long menuEvents() {
        return world.store.events.stream()
                .filter(event -> event.type() == ListEvent.Type.MENU_CHANGED)
                .count();
    }

    private Meal stored(Meal meal) {
        return world.store.meals.get(meal.id());
    }

    private void refused(Runnable write, Class<? extends Exception> type) {
        assertThatThrownBy(write::run).isInstanceOf(type);
    }

    @Test
    void showsTheMealsOfOneWeekInOrder() {
        UUID soup = recipe("Soupe");
        planned(soup, SUNDAY, MealSlot.EVENING, 1);
        planned(soup, MONDAY, MealSlot.EVENING, 1);
        planned(soup, MONDAY, MealSlot.NOON, 1);
        planned(soup, MONDAY.plusWeeks(1), MealSlot.NOON, 1);

        Menu menu = world.menus.menu(alex, MONDAY);

        assertThat(menu.week()).isEqualTo(new Week(MONDAY));
        assertThat(names(MONDAY))
                .containsExactly("2026-12-21 noon Soupe", "2026-12-21 evening Soupe", "2026-12-27 evening Soupe");
        assertThat(menu.meals())
                .extracting(PlannedMeal::recipe)
                .allSatisfy(recipe -> assertThat(recipe.servings()).isEqualTo(4));
        assertThat(menuEvents()).isEqualTo(4);
    }

    @Test
    void takesOnlyMondaysAndDatesOfThisMillennium() {
        UUID soup = recipe("Soupe");

        refused(() -> world.menus.menu(alex, TUESDAY), InvalidRequestException.class);
        refused(() -> world.menus.copyWeek(alex, TUESDAY, MONDAY), InvalidRequestException.class);
        refused(() -> world.menus.copyWeek(alex, MONDAY, TUESDAY), InvalidRequestException.class);
        for (LocalDate day : List.of(LocalDate.of(999_999_999, 12, 31), LocalDate.of(-999_999_999, 1, 1))) {
            refused(() -> world.menus.plan(alex, plan(soup, day, MealSlot.NOON, 1)), InvalidRequestException.class);
        }
        refused(() -> world.menus.plan(alex, plan(soup, MONDAY, MealSlot.NOON, 4)), InvalidRequestException.class);
        assertThat(world.store.meals).isEmpty();
    }

    @Test
    void neverPutsTwoMealsOnASlot() {
        UUID soup = recipe("Soupe");
        planned(soup, TUESDAY, MealSlot.NOON, 2);
        long events = menuEvents();

        refused(() -> world.menus.plan(alex, plan(soup, TUESDAY, MealSlot.NOON, 1)), SlotTakenException.class);
        refused(() -> world.menus.plan(alex, plan(soup, TUESDAY, MealSlot.EVENING, 1)), SlotTakenException.class);
        refused(() -> world.menus.plan(alex, plan(soup, MONDAY, MealSlot.EVENING, 2)), SlotTakenException.class);
        refused(() -> world.menus.plan(alex, plan(soup, SUNDAY, MealSlot.EVENING, 2)), SlotTakenException.class);
        assertThat(world.store.meals).hasSize(1);
        assertThat(menuEvents()).isEqualTo(events);

        planned(soup, SUNDAY, MealSlot.NOON, 2);
        planned(soup, MONDAY, MealSlot.EVENING, 1);
    }

    @Test
    void stretchesAMealOnlyOverFreeSlots() {
        UUID soup = recipe("Soupe");
        Meal meal = planned(soup, MONDAY, MealSlot.NOON, 1);
        planned(soup, TUESDAY, MealSlot.NOON, 1);
        Meal last = planned(soup, SUNDAY, MealSlot.EVENING, 1);

        world.menus.changeMeal(alex, meal.id(), 2);
        long events = menuEvents();
        world.menus.changeMeal(alex, meal.id(), 2);
        assertThat(menuEvents()).isEqualTo(events);
        refused(() -> world.menus.changeMeal(alex, meal.id(), 3), SlotTakenException.class);
        refused(() -> world.menus.changeMeal(alex, last.id(), 2), SlotTakenException.class);
        refused(() -> world.menus.changeMeal(alex, UUID.randomUUID(), 2), MealNotFoundException.class);
        assertThat(stored(meal).meals()).isEqualTo(2);

        world.menus.changeMeal(alex, meal.id(), 1);
        assertThat(stored(meal).meals()).isEqualTo(1);
    }

    @Test
    void removesAMealOnce() {
        UUID soup = recipe("Soupe");
        Meal meal = planned(soup, MONDAY, MealSlot.NOON, 3);
        long events = menuEvents();

        world.menus.removeMeal(alex, meal.id());
        world.menus.removeMeal(alex, meal.id());
        world.menus.removeMeal(alex, UUID.randomUUID());

        assertThat(menuEvents()).isEqualTo(events + 1);
        assertThat(names(MONDAY)).isEmpty();
        refused(() -> world.menus.changeMeal(alex, meal.id(), 1), MealNotFoundException.class);
        planned(soup, MONDAY, MealSlot.EVENING, 1);
    }

    @Test
    void plansOnceForARepeatedMutation() {
        UUID soup = recipe("Soupe");
        MealPlan plan = plan(soup, MONDAY, MealSlot.NOON, 1);
        world.menus.plan(alex, plan);
        long events = menuEvents();

        assertThat(world.menus.plan(alex, plan).meals()).hasSize(1);
        world.menus.removeMeal(alex, world.store.meals.keySet().iterator().next());
        assertThat(world.menus.plan(alex, plan).meals()).isEmpty();
        world.recipes.removeRecipe(alex, soup);
        assertThat(world.menus.plan(alex, plan).meals()).isEmpty();

        assertThat(world.store.meals).hasSize(1);
        assertThat(menuEvents()).isEqualTo(events + 2);
    }

    @Test
    void keepsARemovedRecipeOnItsWeeksAndPlansItNoMore() {
        UUID soup = recipe("Soupe");
        planned(soup, MONDAY, MealSlot.NOON, 1);
        world.recipes.removeRecipe(alex, soup);

        refused(() -> world.menus.plan(alex, plan(soup, TUESDAY, MealSlot.NOON, 1)), RecipeNotFoundException.class);
        refused(
                () -> world.menus.plan(alex, plan(UUID.randomUUID(), TUESDAY, MealSlot.NOON, 1)),
                RecipeNotFoundException.class);
        assertThat(names(MONDAY)).containsExactly("2026-12-21 noon Soupe");
    }

    @Test
    void tellsTheMenuWhenAPlannedRecipeReadsOtherwise() {
        UUID soup = recipe("Soupe");
        UUID other = recipe("Autre");
        planned(soup, MONDAY, MealSlot.NOON, 1);
        long events = menuEvents();

        world.recipes.update(
                alex, other, new RecipeDraft(null, "B", 4, null, List.of(), null, List.of(salt()), List.of()));
        world.recipes.update(
                alex, soup, new RecipeDraft(null, "Soupe", 4, 10, List.of(), null, List.of(salt()), List.of()));
        assertThat(menuEvents()).isEqualTo(events + 1);

        world.recipes.update(
                alex, soup, new RecipeDraft(null, "Velouté", 4, 10, List.of(), null, List.of(salt()), List.of()));
        world.recipes.update(
                alex, soup, new RecipeDraft(null, "Velouté", 6, 10, List.of(), null, List.of(salt()), List.of()));

        assertThat(menuEvents()).isEqualTo(events + 3);
    }

    @Test
    void fillsTheFreeEveningsWithTheRecipesOfAnotherWeek() {
        UUID soup = recipe("Soupe");
        UUID rice = recipe("Riz");
        UUID pie = recipe("Tarte");
        UUID gone = recipe("Disparue");
        UUID kept = recipe("Gratin");
        LocalDate source = MONDAY.minusWeeks(1);
        planned(soup, source, MealSlot.NOON, 2);
        planned(kept, source.plusDays(1), MealSlot.NOON, 1);
        planned(gone, source.plusDays(2), MealSlot.EVENING, 1);
        planned(rice, source.plusDays(3), MealSlot.EVENING, 3);
        planned(soup, source.plusDays(5), MealSlot.EVENING, 1);
        planned(pie, source.plusDays(6), MealSlot.EVENING, 1);
        world.recipes.removeRecipe(alex, gone);
        planned(kept, MONDAY, MealSlot.NOON, 2);
        planned(recipe("Déjà"), TUESDAY, MealSlot.EVENING, 1);
        long events = menuEvents();

        Menu filled = world.menus.copyWeek(alex, source, MONDAY);

        assertThat(names(MONDAY))
                .containsExactly(
                        "2026-12-21 noon Gratin",
                        "2026-12-22 evening Déjà",
                        "2026-12-23 evening Soupe",
                        "2026-12-24 evening Riz",
                        "2026-12-25 evening Tarte");
        assertThat(filled.meals())
                .hasSize(5)
                .allSatisfy(meal -> assertThat(meal.meal().cookedAt()).isNull());
        assertThat(filled.meals())
                .filteredOn(meal -> meal.recipe().name().equals("Riz"))
                .singleElement()
                .satisfies(meal -> assertThat(meal.meal().meals()).isEqualTo(1));
        assertThat(menuEvents()).isEqualTo(events + 1);

        world.menus.copyWeek(alex, source, MONDAY);
        world.menus.copyWeek(alex, MONDAY, MONDAY);
        assertThat(world.menus.menu(alex, MONDAY).meals()).hasSize(5);
        assertThat(menuEvents()).isEqualTo(events + 1);
    }

    @Test
    void leavesTheEveningsAlreadyGoneAloneWhenItCopies() {
        UUID soup = recipe("Soupe");
        LocalDate source = MONDAY.minusWeeks(1);
        planned(soup, source, MealSlot.NOON, 1);

        world.store.clock.set("2026-12-23T22:59:00Z");
        world.menus.copyWeek(alex, source, MONDAY);
        assertThat(names(MONDAY)).containsExactly("2026-12-23 evening Soupe");

        world.store.meals.values().removeIf(meal -> !meal.day().isBefore(MONDAY));
        world.store.clock.set("2026-12-23T23:01:00Z");
        world.menus.copyWeek(alex, source, MONDAY);
        assertThat(names(MONDAY)).containsExactly("2026-12-24 evening Soupe");

        planned(recipe("Riz"), SUNDAY, MealSlot.NOON, 1);
        long events = menuEvents();
        world.menus.copyWeek(alex, MONDAY, source);
        assertThat(names(source)).containsExactly("2026-12-14 noon Soupe");
        assertThat(menuEvents()).isEqualTo(events);
    }

    @Test
    void showsTheEightLastWeeksThatHadMealsBeforeTheCurrentOne() {
        UUID soup = recipe("Soupe");
        UUID rice = recipe("Riz");
        for (int back = 1; back <= 10; back++) {
            LocalDate week = MONDAY.minusWeeks(back * 2L);
            for (int day = 0; day < 7; day++) {
                planned(soup, week.plusDays(day), MealSlot.NOON, 1);
                planned(soup, week.plusDays(day), MealSlot.EVENING, 1);
            }
        }
        LocalDate last = MONDAY.minusWeeks(1);
        planned(rice, last.plusDays(2), MealSlot.EVENING, 1);
        planned(soup, last.plusDays(1), MealSlot.EVENING, 1);
        planned(rice, last, MealSlot.NOON, 1);
        world.recipes.removeRecipe(alex, rice);
        planned(soup, MONDAY, MealSlot.NOON, 1);
        planned(soup, MONDAY.plusWeeks(1), MealSlot.NOON, 1);

        var weeks = world.menus.pastWeeks(alex);

        assertThat(weeks)
                .extracting(past -> past.week().monday())
                .containsExactly(
                        last,
                        MONDAY.minusWeeks(2),
                        MONDAY.minusWeeks(4),
                        MONDAY.minusWeeks(6),
                        MONDAY.minusWeeks(8),
                        MONDAY.minusWeeks(10),
                        MONDAY.minusWeeks(12),
                        MONDAY.minusWeeks(14));
        assertThat(weeks.getFirst().recipes()).containsExactly("Riz", "Soupe");
    }

    @Test
    void countsTheWeeksAndDaysOfParisAroundTheNewYearAndTheClockChanges() {
        record Case(String now, String today, String monday) {}
        UUID soup = recipe("Soupe");
        for (Case moment : List.of(
                new Case("2027-01-03T22:30:00Z", "2027-01-03", "2026-12-28"),
                new Case("2027-01-03T23:30:00Z", "2027-01-04", "2027-01-04"),
                new Case("2027-03-28T21:30:00Z", "2027-03-28", "2027-03-22"),
                new Case("2027-03-28T22:30:00Z", "2027-03-29", "2027-03-29"),
                new Case("2027-10-31T22:30:00Z", "2027-10-31", "2027-10-25"),
                new Case("2027-10-31T23:30:00Z", "2027-11-01", "2027-11-01"))) {
            world.store.meals.clear();
            world.store.clock.set(moment.now());
            LocalDate today = LocalDate.parse(moment.today());
            LocalDate monday = LocalDate.parse(moment.monday());
            Meal before = planned(soup, monday.minusDays(1), MealSlot.NOON, 1);
            Meal later = planned(soup, today.plusDays(1), MealSlot.NOON, 1);
            Meal due = planned(soup, today, MealSlot.EVENING, 1);

            world.recipes.cook(alex, soup, UUID.randomUUID(), null);
            world.recipes.cook(alex, soup, UUID.randomUUID(), null);

            assertThat(stored(due).cookedAt()).as(moment.now()).isEqualTo(Instant.parse(moment.now()));
            assertThat(stored(before).cookedAt()).as(moment.now()).isNull();
            assertThat(stored(later).cookedAt()).as(moment.now()).isNull();
            assertThat(world.menus.pastWeeks(alex))
                    .as(moment.now())
                    .extracting(past -> past.week().monday())
                    .containsExactly(monday.minusWeeks(1));
        }
    }

    @Test
    void marksTheEarliestMealDueWhenTheRecipeIsCooked() {
        UUID soup = recipe("Soupe");
        Meal evening = planned(soup, MONDAY, MealSlot.EVENING, 1);
        Meal noon = planned(soup, MONDAY, MealSlot.NOON, 1);
        long events = menuEvents();

        UUID mutation = UUID.randomUUID();
        world.recipes.cook(alex, soup, mutation, null);
        world.recipes.cook(alex, soup, mutation, null);

        assertThat(stored(noon).cookedAt()).isEqualTo(world.store.clock.instant());
        assertThat(stored(evening).cookedAt()).isNull();
        assertThat(menuEvents()).isEqualTo(events + 1);
        assertThat(world.store.cookings.values())
                .singleElement()
                .satisfies(cooking -> assertThat(cooking.mealId()).isEqualTo(noon.id()));
    }

    @Test
    void marksTheMealItIsToldAndNeverTwice() {
        UUID soup = recipe("Soupe");
        UUID rice = recipe("Riz");
        Meal first = planned(soup, MONDAY, MealSlot.NOON, 1);
        Meal later = planned(soup, SUNDAY, MealSlot.NOON, 1);
        Meal other = planned(rice, MONDAY, MealSlot.EVENING, 1);

        world.recipes.cook(alex, soup, UUID.randomUUID(), later.id());
        assertThat(stored(later).cookedAt()).isEqualTo(world.store.clock.instant());
        Instant cookedAt = stored(later).cookedAt();
        long events = menuEvents();
        world.store.clock.advance(Duration.ofHours(1));

        world.recipes.cook(alex, soup, UUID.randomUUID(), later.id());
        world.recipes.cook(alex, soup, UUID.randomUUID(), other.id());
        world.recipes.cook(alex, soup, UUID.randomUUID(), UUID.randomUUID());

        assertThat(stored(later).cookedAt()).isEqualTo(cookedAt);
        assertThat(stored(first).cookedAt()).isNull();
        assertThat(stored(other).cookedAt()).isNull();
        assertThat(menuEvents()).isEqualTo(events + 3);
        assertThat(world.store.cookings.values())
                .hasSize(4)
                .filteredOn(cooking -> cooking.mealId() != null)
                .hasSize(1);
    }

    @Test
    void datesEveryMealItPlansOrCopiesAndNotAStretch() {
        UUID soup = recipe("Soupe");
        Instant planned = world.store.clock.instant();
        Meal meal = planned(soup, MONDAY, MealSlot.NOON, 1);
        assertThat(meal.plannedAt()).isEqualTo(planned);
        world.store.clock.advance(Duration.ofDays(8));

        world.menus.changeMeal(alex, meal.id(), 2);
        world.recipes.cook(alex, soup, UUID.randomUUID(), meal.id());
        world.menus.copyWeek(alex, MONDAY, MONDAY.plusWeeks(1));

        assertThat(stored(meal).plannedAt()).isEqualTo(planned);
        assertThat(world.store.meals.values())
                .filteredOn(other -> !other.id().equals(meal.id()) && !world.store.removedMeals.containsKey(other.id()))
                .singleElement()
                .satisfies(copy -> assertThat(copy.plannedAt()).isEqualTo(world.store.clock.instant()));
        assertThat(world.store.removedMeals.keySet())
                .singleElement()
                .satisfies(former -> assertThat(world.store.meals.get(former))
                        .extracting(Meal::meals, Meal::plannedAt, Meal::stretchedAt)
                        .containsExactly(1, planned, null));
    }

    @Test
    void locksTheHouseholdBeforeEveryWrite() {
        UUID soup = recipe("Soupe");
        Meal meal = planned(soup, MONDAY, MealSlot.NOON, 1);
        for (Runnable write : List.<Runnable>of(
                () -> world.menus.plan(alex, plan(soup, TUESDAY, MealSlot.NOON, 1)),
                () -> world.menus.changeMeal(alex, meal.id(), 2),
                () -> world.menus.copyWeek(alex, MONDAY, MONDAY.plusWeeks(1)),
                () -> world.menus.removeMeal(alex, meal.id()))) {
            world.store.locks.clear();
            write.run();
            assertThat(world.store.locks).hasSize(1);
        }
    }

    @Test
    void keepsTheMenuToItsHousehold() {
        UUID soup = recipe("Soupe");
        Meal meal = planned(soup, MONDAY.minusWeeks(1), MealSlot.NOON, 1);
        var sam = new Member(
                UUID.randomUUID(),
                "Sam",
                "Sam",
                UUID.randomUUID(),
                null,
                world.store.clock.instant(),
                world.store.clock.instant());
        world.store.save(sam);
        UUID samId = sam.id();

        assertThat(world.menus.menu(samId, MONDAY.minusWeeks(1)).meals()).isEmpty();
        assertThat(world.menus.pastWeeks(samId)).isEmpty();
        assertThat(world.menus.copyWeek(samId, MONDAY.minusWeeks(1), MONDAY).meals())
                .isEmpty();
        refused(() -> world.menus.changeMeal(samId, meal.id(), 2), MealNotFoundException.class);
        refused(() -> world.menus.plan(samId, plan(soup, MONDAY, MealSlot.NOON, 1)), RecipeNotFoundException.class);
        world.menus.removeMeal(samId, meal.id());
        assertThat(world.store.removedMeals).isEmpty();
    }

    @Test
    void asksForAHousehold() {
        var outsider = new Member(
                UUID.randomUUID(), "Sam", "Sam", null, null, world.store.clock.instant(), world.store.clock.instant());
        world.store.save(outsider);

        refused(() -> world.menus.menu(outsider.id(), MONDAY), HouseholdMissingException.class);
        refused(() -> world.menus.pastWeeks(outsider.id()), HouseholdMissingException.class);
        refused(() -> world.menus.removeMeal(outsider.id(), UUID.randomUUID()), HouseholdMissingException.class);
    }
}
