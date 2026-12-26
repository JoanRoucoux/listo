package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.roucoux.listo.domain.model.ArticleCorrection;
import com.roucoux.listo.domain.model.IngredientDraft;
import com.roucoux.listo.domain.model.ListAddition;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.Meal;
import com.roucoux.listo.domain.model.MealPlan;
import com.roucoux.listo.domain.model.MealShopping;
import com.roucoux.listo.domain.model.MealSlot;
import com.roucoux.listo.domain.model.Measure;
import com.roucoux.listo.domain.model.PlannedMeal;
import com.roucoux.listo.domain.model.RecipeDraft;
import com.roucoux.listo.domain.model.Unit;
import com.roucoux.listo.domain.model.UnplannedRecipe;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.Test;

class MenuShoppingTest {

    private static final LocalDate MONDAY = LocalDate.parse("2026-12-21");

    private final Scenario world = new Scenario();
    private final UUID alex = world.founderWithHousehold("Alex").member().id();
    private final UUID milk = world.catalogue.articles(alex).getFirst().id();

    private UUID recipe(String name) {
        return world.recipes
                .create(
                        alex,
                        new RecipeDraft(
                                null,
                                name,
                                4,
                                null,
                                List.of(),
                                null,
                                List.of(new IngredientDraft(milk, null, Measure.PIECE, null)),
                                List.of()))
                .recipe()
                .id();
    }

    private ListAddition addition(UUID recipe, int servings) {
        return new ListAddition(
                UUID.randomUUID(),
                List.of(new ListAddition.Servings(recipe, servings)),
                List.of(new ListAddition.Line(milk, 100, recipe)),
                0);
    }

    private void list(UUID recipe) {
        world.additions.addToList(alex, null, addition(recipe, 4));
    }

    private void buy(UUID store) {
        var content = world.lists.list(alex, store);
        content.lines().forEach(line -> world.lists.take(alex, line.item().id(), true));
        world.lists.finish(alex, content.list().id(), Set.of());
    }

    private void buy(UUID recipe, String at) {
        world.store.clock.set(at);
        list(recipe);
        buy((UUID) null);
    }

    private Meal plan(UUID recipe, LocalDate day, MealSlot slot) {
        MealPlan plan = new MealPlan(UUID.randomUUID(), recipe, day, slot, 1);
        world.menus.plan(alex, plan);
        return world.store.meals.values().stream()
                .filter(meal -> meal.mutationId().equals(plan.mutationId()))
                .findFirst()
                .orElseThrow();
    }

    private MealShopping shopping(Meal meal) {
        LocalDate monday = meal.day().with(java.time.DayOfWeek.MONDAY);
        return world.menus.menu(alex, monday).meals().stream()
                .filter(planned -> planned.meal().id().equals(meal.id()))
                .findFirst()
                .orElseThrow()
                .shopping();
    }

    private List<Tuple> unplanned(LocalDate week) {
        return world.menus.menu(alex, week).unplanned().stream()
                .map(recipe -> Tuple.tuple(recipe.name(), recipe.shopping()))
                .toList();
    }

    private long menuEvents() {
        return world.store.events.stream()
                .filter(event -> event.type() == ListEvent.Type.MENU_CHANGED)
                .count();
    }

    @Test
    void saysNothingOfAMealThatWasNeverShopped() {
        Meal meal = plan(recipe("Soupe"), MONDAY.plusDays(2), MealSlot.NOON);

        assertThat(shopping(meal)).isNull();
        assertThat(unplanned(MONDAY)).isEmpty();
    }

    @Test
    void marksAMealWhoseRecipeIsOnTheListOfAnyStore() {
        UUID soup = recipe("Soupe");
        Meal meal = plan(soup, MONDAY.plusDays(2), MealSlot.NOON);
        UUID other = world.stores.create(alex, "Lidl", null).id();
        world.additions.addToList(alex, other, addition(soup, 4));

        assertThat(shopping(meal)).isEqualTo(MealShopping.LISTED);

        world.stores.remove(alex, other);
        assertThat(shopping(meal)).isNull();
    }

    @Test
    void marksAMealPlannedBeforeItsShoppingAsBought() {
        UUID soup = recipe("Soupe");
        Meal meal = plan(soup, MONDAY.plusDays(5), MealSlot.NOON);
        buy(soup, "2026-12-22T12:00:00Z");
        world.store.clock.set("2026-12-22T13:00:00Z");
        plan(soup, MONDAY.plusDays(6), MealSlot.NOON);

        assertThat(shopping(meal)).isEqualTo(MealShopping.BOUGHT);

        list(soup);
        assertThat(shopping(meal)).isEqualTo(MealShopping.LISTED);
    }

    @Test
    void ignoresAShoppingWhereNothingOfTheRecipeWasTaken() {
        UUID soup = recipe("Soupe");
        Meal meal = plan(soup, MONDAY.plusDays(5), MealSlot.NOON);
        list(soup);
        world.lists.finish(alex, world.lists.list(alex, null).list().id(), Set.of());
        world.additions.withdraw(alex, null, soup);

        assertThat(shopping(meal)).isNull();
    }

    @Test
    void forgetsAShoppingOlderThanTheWeekBeforeTheMeal() {
        UUID soup = recipe("Soupe");
        world.store.clock.set("2026-12-13T22:59:00Z");
        Meal meal = plan(soup, MONDAY.plusDays(1), MealSlot.NOON);
        buy(soup, "2026-12-13T22:59:30Z");
        assertThat(shopping(meal)).isNull();

        buy(soup, "2026-12-13T23:00:00Z");
        assertThat(shopping(meal)).isEqualTo(MealShopping.BOUGHT);
    }

    @Test
    void marksAMealPlannedAfterTheShoppingUntilTheRecipeIsCooked() {
        UUID soup = recipe("Soupe");
        buy(soup, "2026-12-22T12:00:00Z");
        world.store.clock.set("2026-12-22T13:00:00Z");
        Meal meal = plan(soup, MONDAY.plusDays(5), MealSlot.NOON);
        assertThat(shopping(meal)).isEqualTo(MealShopping.BOUGHT);

        world.recipes.cook(alex, soup, UUID.randomUUID(), UUID.randomUUID());

        assertThat(shopping(meal)).isNull();
    }

    @Test
    void marksOnlyOneMealPlannedAfterTheShopping() {
        UUID soup = recipe("Soupe");
        buy(soup, "2026-12-22T12:00:00Z");
        world.store.clock.set("2026-12-22T13:00:00Z");
        Meal first = plan(soup, MONDAY.plusDays(5), MealSlot.NOON);
        Meal replanned = plan(soup, MONDAY.plusWeeks(1), MealSlot.NOON);

        assertThat(shopping(first)).isNull();
        assertThat(shopping(replanned)).isNull();

        world.menus.removeMeal(alex, replanned.id());
        assertThat(shopping(first)).isEqualTo(MealShopping.BOUGHT);
    }

    @Test
    void doesNotCountAMealDatedBeforeTheShopping() {
        UUID soup = recipe("Soupe");
        buy(soup, "2026-12-22T12:00:00Z");
        world.store.clock.set("2026-12-22T13:00:00Z");
        plan(soup, MONDAY, MealSlot.NOON);
        Meal meal = plan(soup, MONDAY.plusDays(5), MealSlot.NOON);

        assertThat(shopping(meal)).isEqualTo(MealShopping.BOUGHT);
    }

    @Test
    void saysNothingOfACookedMeal() {
        UUID soup = recipe("Soupe");
        Meal meal = plan(soup, MONDAY, MealSlot.NOON);
        list(soup);
        world.recipes.cook(alex, soup, UUID.randomUUID(), meal.id());

        assertThat(shopping(meal)).isNull();
    }

    @Test
    void showsTheShoppedRecipesWithoutAMealOnTheCurrentWeekOnly() {
        UUID tart = recipe("Épinards en tarte");
        UUID soup = recipe("Soupe");
        UUID planned = recipe("Riz");
        UUID gratin = recipe("Gratin");
        list(tart);
        buy((UUID) null);
        list(soup);
        list(planned);
        list(gratin);
        plan(planned, MONDAY.plusWeeks(3), MealSlot.NOON);
        plan(soup, MONDAY, MealSlot.NOON);

        assertThat(unplanned(MONDAY))
                .containsExactly(
                        Tuple.tuple("Épinards en tarte", MealShopping.BOUGHT),
                        Tuple.tuple("Gratin", MealShopping.LISTED),
                        Tuple.tuple("Soupe", MealShopping.LISTED));
        assertThat(world.menus.menu(alex, MONDAY).unplanned())
                .extracting(UnplannedRecipe::recipeId, UnplannedRecipe::servings)
                .first()
                .isEqualTo(Tuple.tuple(tart, 4));
        assertThat(unplanned(MONDAY.plusWeeks(1))).isEmpty();
        assertThat(unplanned(MONDAY.minusWeeks(1))).isEmpty();

        world.recipes.removeRecipe(alex, gratin);
        assertThat(unplanned(MONDAY))
                .extracting(found -> found.toList().getFirst())
                .containsExactly("Épinards en tarte", "Soupe");
    }

    @Test
    void forgetsAnUnplannedShoppingAfterSevenDaysOrOnceCookedOrPlanned() {
        UUID soup = recipe("Soupe");
        UUID rice = recipe("Riz");
        UUID tart = recipe("Tarte");
        buy(soup, "2026-12-22T12:00:00Z");
        buy(rice, "2026-12-22T12:00:00Z");
        buy(tart, "2026-12-22T12:00:00Z");
        world.store.clock.set("2026-12-23T12:00:00Z");
        world.recipes.cook(alex, rice, UUID.randomUUID(), null);
        Meal eaten = plan(tart, MONDAY.plusDays(1), MealSlot.NOON);
        assertThat(unplanned(MONDAY))
                .extracting(found -> found.toList().getFirst())
                .containsExactly("Soupe");

        world.menus.removeMeal(alex, eaten.id());
        world.store.clock.set("2026-12-29T12:00:00Z");
        assertThat(unplanned(MONDAY.plusWeeks(1)))
                .extracting(found -> found.toList().getFirst())
                .containsExactly("Soupe", "Tarte");

        world.store.clock.set("2026-12-29T12:00:01Z");
        assertThat(unplanned(MONDAY.plusWeeks(1))).isEmpty();
    }

    @Test
    void returnsBothWithEveryMenu() {
        UUID soup = recipe("Soupe");
        UUID rice = recipe("Riz");
        list(soup);
        list(rice);

        var menu = world.menus.plan(alex, new MealPlan(UUID.randomUUID(), soup, MONDAY.plusDays(2), MealSlot.NOON, 1));
        assertThat(menu.meals()).extracting(PlannedMeal::shopping).containsExactly(MealShopping.LISTED);
        assertThat(menu.unplanned()).extracting(UnplannedRecipe::name).containsExactly("Riz");

        var stretched =
                world.menus.changeMeal(alex, menu.meals().getFirst().meal().id(), 2);
        assertThat(stretched.unplanned()).hasSize(1);
        assertThat(world.menus.copyWeek(alex, MONDAY, MONDAY.plusWeeks(1)).meals())
                .extracting(PlannedMeal::shopping)
                .containsExactly(MealShopping.LISTED);
    }

    @Test
    void tellsTheMenuOnceWhenARecipeJoinsOrLeavesAList() {
        UUID soup = recipe("Soupe");
        world.store.events.clear();
        ListAddition first = addition(soup, 4);

        world.additions.addToList(alex, null, first);
        assertThat(menuEvents()).isEqualTo(1);
        world.additions.addToList(alex, null, first);
        world.additions.addToList(alex, null, addition(soup, 4));
        world.additions.addToList(alex, null, addition(soup, 6));
        world.additions.addToList(
                alex,
                null,
                new ListAddition(UUID.randomUUID(), List.of(), List.of(new ListAddition.Line(milk, 100, null)), 0));
        assertThat(menuEvents()).isEqualTo(1);

        world.additions.withdraw(alex, null, soup);
        world.additions.withdraw(alex, null, soup);
        assertThat(menuEvents()).isEqualTo(2);
    }

    @Test
    void tellsTheMenuOnceWhenAFinishedListHeldRecipes() {
        UUID soup = recipe("Soupe");
        list(soup);
        world.store.events.clear();
        UUID finished = world.lists.list(alex, null).list().id();

        world.lists.finish(alex, finished, Set.of());
        world.lists.finish(alex, finished, Set.of());
        assertThat(menuEvents()).isEqualTo(1);

        world.additions.withdraw(alex, null, soup);
        world.store.events.clear();
        buy((UUID) null);
        assertThat(menuEvents()).isZero();
    }

    private RecipeDraft rewrite(String name, int servings, Integer minutes) {
        return new RecipeDraft(
                null,
                name,
                servings,
                minutes,
                List.of(),
                null,
                List.of(new IngredientDraft(milk, null, Measure.PIECE, null)),
                List.of());
    }

    @Test
    void tellsTheMenuOnceForEveryNewCookingOfARecipeWithoutAMeal() {
        UUID soup = recipe("Soupe");
        UUID mutation = UUID.randomUUID();
        world.store.events.clear();

        world.recipes.cook(alex, soup, mutation, null);
        world.recipes.cook(alex, soup, mutation, null);

        assertThat(menuEvents()).isEqualTo(1);
    }

    @Test
    void tellsTheMenuOnceWhenARecipeIsRenamedResizedOrRemoved() {
        UUID soup = recipe("Soupe");
        world.store.events.clear();

        world.recipes.update(alex, soup, rewrite("Soupe", 4, null));
        world.recipes.update(alex, soup, rewrite("Soupe", 4, 20));
        assertThat(menuEvents()).isZero();

        world.recipes.update(alex, soup, rewrite("Potage", 4, 20));
        world.recipes.update(alex, soup, rewrite("Potage", 6, 20));
        assertThat(menuEvents()).isEqualTo(2);

        world.recipes.removeRecipe(alex, soup);
        world.recipes.removeRecipe(alex, soup);
        assertThat(menuEvents()).isEqualTo(3);
    }

    @Test
    void tellsTheMenuOnceWhenARemovedStoreHeldRecipes() {
        UUID soup = recipe("Soupe");
        UUID empty = world.stores.create(alex, "Halles", null).id();
        UUID other = world.stores.create(alex, "Lidl", null).id();
        world.additions.addToList(alex, other, addition(soup, 4));
        world.store.events.clear();

        world.stores.remove(alex, empty);
        assertThat(menuEvents()).isZero();

        world.stores.remove(alex, other);
        world.stores.remove(alex, other);
        assertThat(menuEvents()).isEqualTo(1);
    }

    @Test
    void tellsTheMenuWhenAnItemRemovedByHandTakesARecipeOffTheList() {
        UUID soup = recipe("Soupe");
        list(soup);
        UUID item = world.lists.list(alex, null).lines().getFirst().item().id();
        world.store.events.clear();

        world.lists.take(alex, item, true);
        world.lists.take(alex, item, false);
        world.lists.change(alex, item, 50);
        world.lists.change(alex, item, 200);
        assertThat(menuEvents()).isZero();

        world.lists.remove(alex, item);
        world.lists.remove(alex, item);
        assertThat(menuEvents()).isEqualTo(1);
    }

    @Test
    void tellsTheMenuWhenALineLoweredByHandDropsARecipe() {
        UUID soup = recipe("Soupe");
        UUID rice = recipe("Riz");
        list(soup);
        list(rice);
        UUID item = world.lists.list(alex, null).lines().getFirst().item().id();
        world.store.events.clear();

        world.lists.change(alex, item, 2);
        assertThat(menuEvents()).isZero();

        world.lists.change(alex, item, 1);
        assertThat(menuEvents()).isEqualTo(1);
    }

    @Test
    void tellsTheMenuWhenATakenItemAddedAgainDropsItsRecipes() {
        UUID soup = recipe("Soupe");
        list(soup);
        UUID item = world.lists.list(alex, null).lines().getFirst().item().id();
        world.lists.take(alex, item, true);
        world.store.events.clear();
        UUID mutation = UUID.randomUUID();

        world.lists.add(alex, null, mutation, milk, 1);
        world.lists.add(alex, null, mutation, milk, 1);
        world.lists.add(alex, null, UUID.randomUUID(), milk, 1);

        assertThat(menuEvents()).isEqualTo(1);
    }

    @Test
    void tellsTheMenuOnceWhenAChangeOfUnitDropsARecipe() {
        UUID soup = recipe("Soupe");
        UUID rice = recipe("Riz");
        list(soup);
        list(rice);
        UUID other = world.stores.create(alex, "Lidl", null).id();
        world.additions.addToList(alex, other, addition(soup, 4));
        world.additions.addToList(alex, other, addition(rice, 4));
        world.store.events.clear();

        world.catalogue.edit(alex, milk, new ArticleCorrection(null, null, Unit.WEIGHT, null));
        assertThat(menuEvents()).isZero();

        world.catalogue.edit(alex, milk, new ArticleCorrection(null, null, Unit.PIECE, null));
        assertThat(menuEvents()).isEqualTo(1);
    }
}
