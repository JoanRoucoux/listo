package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.IngredientDraft;
import com.roucoux.listo.domain.model.Meal;
import com.roucoux.listo.domain.model.MealPlan;
import com.roucoux.listo.domain.model.MealSlot;
import com.roucoux.listo.domain.model.Measure;
import com.roucoux.listo.domain.model.Notebook;
import com.roucoux.listo.domain.model.RecipeDraft;
import com.roucoux.listo.domain.model.Sticker;
import com.roucoux.listo.domain.model.StickerCode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotebookServiceTest {

    private static final LocalDate MONDAY = LocalDate.parse("2026-12-21");

    private final Scenario world = new Scenario();
    private final UUID alex = world.founderWithHousehold("Alex").member().id();

    private RecipeDraft draft(String name, String source) {
        UUID article = world.catalogue.articles(alex).getFirst().id();
        return new RecipeDraft(
                null,
                name,
                4,
                null,
                List.of(),
                source,
                List.of(new IngredientDraft(article, null, Measure.PIECE, null)),
                List.of());
    }

    private UUID recipe(String name, String source) {
        return world.recipes.create(alex, draft(name, source)).recipe().id();
    }

    private Meal planned(UUID recipe, LocalDate day, MealSlot slot) {
        UUID mutation = UUID.randomUUID();
        world.menus.plan(alex, new MealPlan(mutation, recipe, day, slot, 1));
        return world.store.meals.values().stream()
                .filter(meal -> meal.mutationId().equals(mutation))
                .findFirst()
                .orElseThrow();
    }

    private Sticker sticker(UUID member, StickerCode code) {
        return world.notebooks.notebook(member).stickers().stream()
                .filter(found -> found.code() == code)
                .findFirst()
                .orElseThrow();
    }

    private Instant later() {
        world.store.clock.advance(Duration.ofMinutes(1));
        return world.store.clock.instant();
    }

    @Test
    void startsWithAnEmptyNotebook() {
        Notebook notebook = world.notebooks.notebook(alex);

        assertThat(notebook.streak()).isZero();
        assertThat(notebook.weekListDone()).isFalse();
        assertThat(notebook.weekMenuDone()).isFalse();
        assertThat(notebook.stickers())
                .hasSize(24)
                .allSatisfy(found -> assertThat(found.earnedAt()).isNull());
        assertThat(sticker(alex, StickerCode.TOGETHER).progress()).isEqualTo(1);
    }

    @Test
    void refusesAMemberWithoutAHousehold() {
        Scenario alone = new Scenario();
        UUID nobody = alone.founder("Sam").member().id();

        assertThatThrownBy(() -> alone.notebooks.notebook(nobody)).isInstanceOf(HouseholdMissingException.class);
    }

    @Test
    void keepsTheFullMenuReachedByAStretchWhenTheMealShrinksAgain() {
        UUID soup = recipe("Soupe", null);
        for (int day = 0; day < 5; day++) {
            planned(soup, MONDAY.plusDays(day), MealSlot.NOON);
        }
        Meal saturday = planned(soup, MONDAY.plusDays(5), MealSlot.EVENING);
        assertThat(sticker(alex, StickerCode.FULL_MENU).progress()).isEqualTo(6);

        Instant stretched = later();
        world.menus.changeMeal(alex, saturday.id(), 2);
        later();
        world.menus.changeMeal(alex, saturday.id(), 1);
        later();
        world.menus.removeMeal(alex, saturday.id());

        assertThat(sticker(alex, StickerCode.FULL_MENU)).isEqualTo(new Sticker(StickerCode.FULL_MENU, stretched, 7));
        assertThat(world.menus.menu(alex, MONDAY).meals()).hasSize(5);
    }

    @Test
    void remembersARecipeHadASourceOnceItIsTakenAway() {
        Instant written = world.store.clock.instant();
        UUID soup = recipe("Soupe", "https://example.org/soupe");
        later();
        world.recipes.update(alex, soup, draft("Soupe", null));

        assertThat(sticker(alex, StickerCode.FIRST_IMPORT).earnedAt()).isEqualTo(written);
    }

    @Test
    void datesASourceAddedToAnOlderRecipeFromThen() {
        UUID soup = recipe("Soupe", null);
        Instant sourced = later();
        world.recipes.update(alex, soup, draft("Soupe", "https://example.org/soupe"));
        later();
        world.recipes.update(alex, soup, draft("Soupe", null));
        later();
        world.recipes.update(alex, soup, draft("Soupe", "https://example.org/soupe"));

        assertThat(sticker(alex, StickerCode.FIRST_IMPORT).earnedAt()).isEqualTo(sourced);
    }

    @Test
    void datesAWellOrderedStoreFromItsFirstChangeOfOrder() {
        UUID market = world.stores.stores(alex).getFirst().store().id();
        world.stores.order(alex, market, world.stores.store(alex, market).aisles());
        assertThat(sticker(alex, StickerCode.WELL_ORDERED).earnedAt()).isNull();

        Instant first = later();
        world.stores.order(alex, market, List.of(Aisle.BAKERY, Aisle.FRESH));
        later();
        world.stores.order(alex, market, List.of(Aisle.FRESH, Aisle.BAKERY));
        world.stores.create(alex, "Halles", null);
        world.stores.remove(alex, market);

        assertThat(sticker(alex, StickerCode.WELL_ORDERED).earnedAt()).isEqualTo(first);
        assertThat(sticker(alex, StickerCode.SECOND_STORE).progress()).isEqualTo(2);
    }

    @Test
    void writesAndSaysNothing() {
        planned(recipe("Soupe", null), MONDAY, MealSlot.NOON);
        int events = world.store.events.size();
        int locks = world.store.locks.size();

        world.notebooks.notebook(alex);

        assertThat(world.store.events).hasSize(events);
        assertThat(world.store.locks).hasSize(locks);
    }
}
