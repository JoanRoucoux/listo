package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.exception.business.ListNotFoundException;
import com.roucoux.listo.domain.exception.business.StoreNotFoundException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.IngredientDraft;
import com.roucoux.listo.domain.model.ListAddition;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.Measure;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.NewArticle;
import com.roucoux.listo.domain.model.PastList;
import com.roucoux.listo.domain.model.Recap;
import com.roucoux.listo.domain.model.RecipeDraft;
import com.roucoux.listo.domain.model.Unit;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class HistoryServiceTest {

    private final Scenario world = new Scenario();
    private final UUID alex = world.founderWithHousehold("Alex").member().id();

    private UUID add(UUID store, String name) {
        var known = world.catalogue.articles(alex).stream()
                .filter(article -> article.name().equals(name))
                .findFirst();
        world.store.clock.advance(Duration.ofSeconds(1));
        var change = known.isPresent()
                ? world.lists.add(alex, store, UUID.randomUUID(), known.get().id(), 2)
                : world.lists.add(alex, store, UUID.randomUUID(), new NewArticle(name, Aisle.GROCERY, Unit.PIECE), 2);
        return change.line().item().id();
    }

    private void take(UUID item) {
        world.lists.take(alex, item, true);
    }

    private UUID finish(UUID store, UUID... forgotten) {
        UUID list = world.lists.list(alex, store).list().id();
        world.lists.finish(alex, list, Set.of(forgotten));
        return list;
    }

    private UUID shop(UUID store, Duration spent, String... names) {
        List<UUID> items = new ArrayList<>();
        for (String name : names) {
            items.add(add(store, name));
        }
        items.forEach(this::take);
        world.store.clock.advance(spent);
        return finish(store);
    }

    private static String[] things(int count) {
        return IntStream.range(0, count).mapToObj(number -> "Chose " + number).toArray(String[]::new);
    }

    private Recap recap(UUID list) {
        return world.history.recap(alex, list);
    }

    private static List<String> names(PastList list) {
        return list.items().stream().map(item -> item.article().name()).toList();
    }

    @Test
    void showsTheLastTwentyListsOfAStoreWithWhatWasTaken() {
        UUID market = world.stores.stores(alex).getFirst().store().id();
        UUID other = world.stores.create(alex, "Halles", null).id();
        List<UUID> finished = new ArrayList<>();
        for (int number = 0; number < 21; number++) {
            finished.add(shop(market, Duration.ofMinutes(10), "Pain " + number));
        }
        UUID elsewhere = shop(other, Duration.ofMinutes(5), "Cidre");
        add(market, "Oublié");
        take(add(market, "Pris"));
        UUID last = finish(market);

        List<PastList> past = world.history.pastLists(alex, null);

        assertThat(past).hasSize(20);
        assertThat(past.getFirst()).satisfies(list -> {
            assertThat(list.id()).isEqualTo(last);
            assertThat(list.storeId()).isEqualTo(market);
            assertThat(list.finishedAt()).isEqualTo(world.store.clock.instant());
            assertThat(names(list)).containsExactly("Pris");
            assertThat(list.items().getFirst().quantity()).isEqualTo(2);
        });
        assertThat(past.get(1).id()).isEqualTo(finished.getLast());
        assertThat(past).extracting(PastList::id).doesNotContain(finished.getFirst(), finished.get(1), elsewhere);
        assertThat(world.history.pastLists(alex, other))
                .extracting(PastList::id)
                .containsExactly(elsewhere);
    }

    @Test
    void timesAListFromItsFirstItemTakenAndNotBeyondFourHours() {
        UUID quick = shop(null, Duration.ofSeconds(90), "Pain");
        UUID longest = shop(null, Duration.ofHours(4), "Beurre");
        UUID forgottenPhone = shop(null, Duration.ofHours(4).plusSeconds(1), "Sel");
        add(null, "Riz");
        UUID untouched = finish(null);

        assertThat(recap(quick).list().minutes()).isNull();
        assertThat(recap(longest).list().minutes()).isEqualTo(240);
        assertThat(recap(forgottenPhone).list().minutes()).isNull();
        assertThat(recap(untouched).list().minutes()).isNull();
    }

    @Test
    void neitherTimesNorRecordsAShoppingOfLessThanFiveMinutes() {
        UUID instant = shop(null, Duration.ofMinutes(5).minusSeconds(1), things(5));

        assertThat(recap(instant).list().minutes()).isNull();
        assertThat(recap(instant).recordMinutes()).isNull();
        UUID real = shop(null, Duration.ofMinutes(5), things(5));
        assertThat(recap(real).list().minutes()).isEqualTo(5);
        assertThat(recap(instant).recordMinutes()).isEqualTo(5);
    }

    @Test
    void storesHowManyNeedsWentOnForTheSecondTime() {
        add(null, "Pain");
        UUID first = finish(null);
        add(null, "Sel");
        UUID second = finish(null);
        UUID third = finish(null, itemNamed("Pain"));

        assertThat(List.of(first, second, third))
                .extracting(list -> world.store.lists.get(list).carriedAgain())
                .containsExactly(0, 1, 1);
    }

    @Test
    void keepsTheShortestTimeOfTheHouseholdAmongListsOfFiveItemsTaken() {
        UUID first = shop(null, Duration.ofMinutes(1), things(4));
        assertThat(recap(first).recordMinutes()).isNull();

        UUID other = world.stores.create(alex, "Halles", null).id();
        UUID fast = shop(other, Duration.ofMinutes(12), things(5));
        assertThat(recap(fast).recordMinutes()).isEqualTo(12);
        UUID slow = shop(null, Duration.ofMinutes(30), things(6));
        world.stores.remove(alex, other);

        assertThat(recap(slow).recordMinutes()).isEqualTo(12);
        assertThat(recap(first).recordMinutes()).isEqualTo(12);
        assertThat(recap(fast).list().items()).hasSize(5);
        assertThatThrownBy(() -> world.history.pastLists(alex, other)).isInstanceOf(StoreNotFoundException.class);
        assertThatThrownBy(() -> world.history.usualArticles(alex, other)).isInstanceOf(StoreNotFoundException.class);
    }

    @Test
    void countsWhatWentOnAndHowOftenEachNeedDid() {
        add(null, "Pain");
        UUID forgotten = add(null, "Sel");
        take(add(null, "Riz"));
        UUID first = finish(null, forgotten);
        UUID second = finish(null);

        assertThat(recap(first).carried()).isEqualTo(1);
        assertThat(recap(second).carried()).isEqualTo(1);
        ListItem bread = world.lists.list(alex, null).lines().getFirst().item();
        assertThat(bread.carried()).isEqualTo(2);

        world.lists.change(alex, bread.id(), 5);
        take(bread.id());
        world.lists.take(alex, bread.id(), false);
        assertThat(world.lists.list(alex, null).lines().getFirst().item().carried())
                .isEqualTo(2);
        take(bread.id());
        add(null, "Pain");
        assertThat(world.lists.list(alex, null).lines().getFirst().item().carried())
                .isZero();
    }

    private UUID recipe(String name, String... ingredients) {
        List<IngredientDraft> drafts = new ArrayList<>();
        for (String ingredient : ingredients) {
            drafts.add(new IngredientDraft(
                    null, new NewArticle(ingredient, Aisle.GROCERY, Unit.PIECE), Measure.PIECE, null));
        }
        return world.recipes
                .create(alex, new RecipeDraft(null, name, 4, null, List.of(), null, drafts, List.of()))
                .recipe()
                .id();
    }

    private void bring(UUID recipe) {
        var lines = world.recipes.recipes(alex).stream()
                .filter(view -> view.recipe().id().equals(recipe))
                .flatMap(view -> view.ingredients().stream())
                .map(ingredient -> new ListAddition.Line(ingredient.article().id(), 1, recipe))
                .toList();
        world.additions.addToList(
                alex,
                null,
                new ListAddition(UUID.randomUUID(), List.of(new ListAddition.Servings(recipe, 4)), lines, 0));
    }

    private UUID itemNamed(String name) {
        return world.lists.list(alex, null).lines().stream()
                .filter(line -> line.article().name().equals(name))
                .findFirst()
                .orElseThrow()
                .item()
                .id();
    }

    @Test
    void countsTheRecipesWhoseEveryItemWasTaken() {
        UUID whole = recipe("Entière", "Riz", "Lait de riz");
        UUID halfCarried = recipe("Reportée", "Farine", "Levure");
        UUID halfForgotten = recipe("Oubliée", "Cacao", "Miel");
        UUID gone = recipe("Disparue", "Thon");
        UUID removedLater = recipe("Effacée", "Maïs");
        List.of(whole, halfCarried, halfForgotten, gone, removedLater).forEach(this::bring);
        world.recipes.removeRecipe(alex, gone);
        List.of("Riz", "Lait de riz", "Farine", "Cacao", "Thon", "Maïs").forEach(name -> take(itemNamed(name)));

        UUID list = finish(null, itemNamed("Miel"));

        assertThat(recap(list).completeRecipes()).isEqualTo(3);
        world.recipes.removeRecipe(alex, removedLater);
        assertThat(recap(list).completeRecipes()).isEqualTo(3);

        take(itemNamed("Levure"));
        assertThat(recap(finish(null)).completeRecipes()).isEqualTo(1);
        assertThat(recap(finish(null)).completeRecipes()).isZero();
    }

    @Test
    void proposesWhatWasTakenTwiceInTheLastSixListsOfTheStore() {
        UUID other = world.stores.create(alex, "Halles", null).id();
        shop(null, Duration.ZERO, "Ancien");
        shop(null, Duration.ZERO, "Ancien", "Pain");
        shop(null, Duration.ZERO, "Pain", "Lait");
        shop(null, Duration.ZERO, "Lait", "Riz");
        shop(null, Duration.ZERO, "Lait", "Une fois");
        add(null, "Jamais pris");
        finish(null);
        finish(null);
        shop(other, Duration.ZERO, "Riz");
        shop(other, Duration.ZERO, "Riz");

        assertThat(world.history.usualArticles(alex, null))
                .extracting(Article::name)
                .containsExactly("Lait", "Pain");
        assertThat(world.history.usualArticles(alex, other))
                .extracting(Article::name)
                .containsExactly("Riz");
    }

    @Test
    void proposesTwelveArticlesAtMost() {
        shop(null, Duration.ZERO, things(15));
        shop(null, Duration.ZERO, things(15));

        assertThat(world.history.usualArticles(alex, null)).hasSize(12);
    }

    @Test
    void findsNoRecapOfAListThatIsActiveUnknownOrOfAnotherHousehold() {
        UUID done = shop(null, Duration.ZERO, "Pain");
        UUID active = world.lists.list(alex, null).list().id();
        var sam = new Member(
                UUID.randomUUID(),
                "Sam",
                "Sam",
                UUID.randomUUID(),
                null,
                world.store.clock.instant(),
                world.store.clock.instant());
        world.store.save(sam);

        assertThatThrownBy(() -> recap(active)).isInstanceOf(ListNotFoundException.class);
        assertThatThrownBy(() -> recap(UUID.randomUUID())).isInstanceOf(ListNotFoundException.class);
        assertThatThrownBy(() -> world.history.recap(sam.id(), done)).isInstanceOf(ListNotFoundException.class);
    }

    @Test
    void asksForAHousehold() {
        var outsider = new Member(
                UUID.randomUUID(), "Sam", "Sam", null, null, world.store.clock.instant(), world.store.clock.instant());
        world.store.save(outsider);

        assertThatThrownBy(() -> world.history.pastLists(outsider.id(), null))
                .isInstanceOf(HouseholdMissingException.class);
        assertThatThrownBy(() -> world.history.recap(outsider.id(), UUID.randomUUID()))
                .isInstanceOf(HouseholdMissingException.class);
        assertThatThrownBy(() -> world.history.usualArticles(outsider.id(), null))
                .isInstanceOf(HouseholdMissingException.class);
    }
}
