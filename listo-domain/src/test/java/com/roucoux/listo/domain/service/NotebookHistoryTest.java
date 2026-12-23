package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.roucoux.listo.domain.exception.business.BusinessException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.IngredientDraft;
import com.roucoux.listo.domain.model.ListAddition;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.Meal;
import com.roucoux.listo.domain.model.MealPlan;
import com.roucoux.listo.domain.model.MealSlot;
import com.roucoux.listo.domain.model.Measure;
import com.roucoux.listo.domain.model.NewArticle;
import com.roucoux.listo.domain.model.Recipe;
import com.roucoux.listo.domain.model.RecipeDraft;
import com.roucoux.listo.domain.model.Sticker;
import com.roucoux.listo.domain.model.StickerCode;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.model.Unit;
import com.roucoux.listo.domain.model.Week;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotebookHistoryTest {

    private static final int HISTORIES = 40;
    private static final int STEPS = 600;
    private static final Set<StickerCode> UNDONE_WHILE_THE_WEEK_LASTS =
            EnumSet.of(StickerCode.MENU_KEPT, StickerCode.GOLDEN_MENU);

    private static final class History {

        private final Scenario world = new Scenario();
        private final Random random;
        private final List<UUID> members = new ArrayList<>();
        private final List<String> done = new ArrayList<>();
        private boolean addedAMealToAWeekStillRunning;
        private int names;

        History(long seed) {
            random = new Random(seed);
            members.add(world.founderWithHousehold("Alex").member().id());
            recipe();
        }

        private UUID member() {
            return pick(members);
        }

        private <T> T pick(List<T> found) {
            return found.get(random.nextInt(found.size()));
        }

        private LocalDate today() {
            return LocalDate.ofInstant(world.store.clock.instant(), Scenario.PARIS);
        }

        private List<Store> stores() {
            return world.store.findStores(
                    world.store.households.keySet().iterator().next());
        }

        private List<Recipe> recipes() {
            return world.store.findRecipes(
                    world.store.households.keySet().iterator().next());
        }

        private List<Meal> meals() {
            return world.store.meals.values().stream()
                    .filter(meal -> !world.store.removedMeals.containsKey(meal.id()))
                    .toList();
        }

        private RecipeDraft draft(String name) {
            UUID article =
                    world.catalogue.articles(members.getFirst()).getFirst().id();
            return new RecipeDraft(
                    null,
                    name,
                    4,
                    null,
                    List.of(),
                    random.nextInt(4) == 0 ? "https://example.org/" + name.length() : null,
                    List.of(new IngredientDraft(article, null, Measure.PIECE, null)),
                    List.of());
        }

        private void recipe() {
            world.recipes.create(member(), draft("Recette " + ++names));
        }

        private void running(LocalDate day) {
            Week week = Week.of(day);
            if (!week.sunday().isBefore(today())) {
                addedAMealToAWeekStillRunning = true;
            }
        }

        private void plan() {
            if (recipes().isEmpty()) {
                recipe();
                return;
            }
            LocalDate day = today().plusDays(random.nextInt(11) - 3);
            running(day);
            world.menus.plan(
                    member(),
                    new MealPlan(
                            UUID.randomUUID(),
                            pick(recipes()).id(),
                            day,
                            random.nextBoolean() ? MealSlot.NOON : MealSlot.EVENING,
                            1 + random.nextInt(3)));
        }

        private void cook(Meal meal) {
            boolean stillThere =
                    recipes().stream().anyMatch(recipe -> recipe.id().equals(meal.recipeId()));
            if (stillThere && !meal.day().isAfter(Week.of(today()).sunday())) {
                world.recipes.cook(member(), meal.recipeId(), UUID.randomUUID(), meal.id());
            }
        }

        private void shop() {
            List<Store> stores = stores();
            UUID store = pick(stores).id();
            int wanted = random.nextInt(8);
            for (int number = 0; number < wanted; number++) {
                world.lists.add(member(), store, UUID.randomUUID(), article(), 1);
            }
            List<ListItem> items =
                    world.store.findItems(world.store.findActive(store).id());
            for (ListItem item : items) {
                if (random.nextInt(5) > 0) {
                    world.lists.take(member(), item.id(), true);
                }
            }
            world.store.clock.advance(Duration.ofMinutes(random.nextInt(40)));
            world.lists.finish(member(), world.store.findActive(store).id(), Set.of());
        }

        private UUID article() {
            String name = "Chose " + random.nextInt(30);
            return world.catalogue.articles(members.getFirst()).stream()
                    .filter(found -> found.name().equals(name))
                    .findFirst()
                    .map(found -> found.id())
                    .orElseGet(() -> {
                        var change = world.lists.add(
                                members.getFirst(),
                                null,
                                UUID.randomUUID(),
                                new NewArticle(name, Aisle.GROCERY, Unit.PIECE),
                                1);
                        return change.line().article().id();
                    });
        }

        private void step() {
            addedAMealToAWeekStillRunning = false;
            int action = random.nextInt(20);
            done.add(world.store.clock.instant() + " " + action);
            switch (action) {
                case 0, 1, 2 -> plan();
                case 3 -> {
                    if (!meals().isEmpty()) {
                        cook(pick(meals()));
                    }
                }
                case 4, 5 -> {
                    Week week = Week.of(today());
                    meals().stream()
                            .filter(meal -> Week.of(meal.day()).equals(week) && meal.cookedAt() == null)
                            .toList()
                            .forEach(this::cook);
                }
                case 6 -> {
                    if (!meals().isEmpty()) {
                        world.menus.changeMeal(member(), pick(meals()).id(), 1 + random.nextInt(3));
                    }
                }
                case 7 -> {
                    if (!meals().isEmpty()) {
                        world.menus.removeMeal(member(), pick(meals()).id());
                    }
                }
                case 8 -> {
                    LocalDate to = Week.of(today().plusWeeks(random.nextInt(2))).monday();
                    running(to);
                    world.menus.copyWeek(member(), to.minusWeeks(1), to);
                }
                case 9 -> recipe();
                case 10 -> {
                    if (!recipes().isEmpty()) {
                        Recipe recipe = pick(recipes());
                        if (random.nextBoolean()) {
                            world.recipes.removeRecipe(member(), recipe.id());
                        } else {
                            world.recipes.update(member(), recipe.id(), draft(recipe.name()));
                        }
                    }
                }
                case 11 -> {
                    if (random.nextBoolean()) {
                        world.stores.create(member(), "Magasin " + ++names, null);
                    } else if (stores().size() > 1) {
                        world.stores.remove(member(), pick(stores()).id());
                    }
                }
                case 12 -> {
                    List<Aisle> order = new ArrayList<>(List.of(Aisle.values()));
                    Collections.shuffle(order, random);
                    world.stores.order(member(), pick(stores()).id(), order);
                }
                case 13, 14, 15 -> shop();
                case 16 ->
                    world.additions.addToList(
                            member(),
                            null,
                            new ListAddition(UUID.randomUUID(), List.of(), List.of(), random.nextInt(4)));
                case 17 -> {
                    if (members.size() < 4 && random.nextInt(5) == 0) {
                        var invitation = world.household.invite(members.getFirst());
                        var guest = world.enrolment.start(invitation.token().value(), "Sam" + ++names);
                        world.store.addPasskey(guest.username(), "key-" + guest.username());
                        members.add(world.enrolment
                                .complete(guest.id(), null, "key-" + guest.username())
                                .member()
                                .id());
                    }
                }
                default -> world.store.clock.advance(Duration.ofHours(1 + random.nextInt(30)));
            }
            world.store.clock.advance(Duration.ofSeconds(1 + random.nextInt(600)));
        }

        private Map<StickerCode, Instant> earned() {
            Map<StickerCode, Instant> found = new EnumMap<>(StickerCode.class);
            for (Sticker sticker : world.notebooks.notebook(members.getFirst()).stickers()) {
                if (sticker.earnedAt() != null) {
                    assertThat(sticker.progress()).isEqualTo(sticker.code().goal());
                    found.put(sticker.code(), sticker.earnedAt());
                } else {
                    assertThat(sticker.progress()).isBetween(0, sticker.code().goal() - 1);
                }
            }
            return found;
        }
    }

    @Test
    void neverTakesAStickerBackNorMovesItsDateButForAMenuKeptInAWeekStillRunning() {
        Set<StickerCode> seen = EnumSet.noneOf(StickerCode.class);
        for (long seed = 0; seed < HISTORIES; seed++) {
            History history = new History(seed);
            Map<StickerCode, Instant> held = history.earned();
            for (int step = 0; step < STEPS; step++) {
                try {
                    history.step();
                } catch (BusinessException refused) {
                    history.world.store.clock.advance(Duration.ofSeconds(1));
                }
                Map<StickerCode, Instant> now = history.earned();
                for (var sticker : held.entrySet()) {
                    if (!history.addedAMealToAWeekStillRunning
                            || !UNDONE_WHILE_THE_WEEK_LASTS.contains(sticker.getKey())) {
                        assertThat(now.get(sticker.getKey()))
                                .as(
                                        "seed %d step %d %s, after %s",
                                        seed, step, sticker.getKey(), history.done.getLast())
                                .isEqualTo(sticker.getValue());
                    }
                }
                held = now;
                seen.addAll(now.keySet());
            }
        }

        assertThat(seen)
                .contains(
                        StickerCode.FIRST_LIST,
                        StickerCode.MENU_KEPT,
                        StickerCode.GOLDEN_MENU,
                        StickerCode.FIVE_WEEKS,
                        StickerCode.FULL_MENU,
                        StickerCode.FAVOURITES,
                        StickerCode.TWENTY_RECIPES,
                        StickerCode.THREE_STORES,
                        StickerCode.FIRST_IMPORT,
                        StickerCode.WELL_ORDERED,
                        StickerCode.CLEVER_CUPBOARD,
                        StickerCode.EXPRESS,
                        StickerCode.AS_A_TEAM,
                        StickerCode.BIGGER_HOUSEHOLD);
    }
}
