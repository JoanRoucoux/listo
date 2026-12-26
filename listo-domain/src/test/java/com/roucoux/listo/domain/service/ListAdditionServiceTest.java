package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.ArticleNotFoundException;
import com.roucoux.listo.domain.exception.business.InvalidRequestException;
import com.roucoux.listo.domain.exception.business.RecipeNotFoundException;
import com.roucoux.listo.domain.exception.business.StoreNotFoundException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.IngredientDraft;
import com.roucoux.listo.domain.model.ListAddition;
import com.roucoux.listo.domain.model.ListContent;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.ListLine;
import com.roucoux.listo.domain.model.ListRecipe;
import com.roucoux.listo.domain.model.Measure;
import com.roucoux.listo.domain.model.NewArticle;
import com.roucoux.listo.domain.model.RecipeDraft;
import com.roucoux.listo.domain.model.Share;
import com.roucoux.listo.domain.model.Unit;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ListAdditionServiceTest {

    private final Scenario world = new Scenario();
    private final UUID alex = world.founderWithHousehold("Alex").member().id();

    private final UUID flour = article("Farine");
    private final UUID eggs = article("Œufs");
    private final UUID sugar = article("Sucre");
    private final UUID crepes = recipe("Crêpes");
    private final UUID cake = recipe("Gâteau");

    private UUID article(String name) {
        UUID id = world.lists
                .add(alex, null, UUID.randomUUID(), new NewArticle(name, Aisle.GROCERY, Unit.PIECE), 1)
                .line()
                .article()
                .id();
        world.lists.remove(alex, item(id).id());
        return id;
    }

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
                                List.of(new IngredientDraft(flour, null, Measure.PIECE, null)),
                                List.of()))
                .recipe()
                .id();
    }

    private static ListAddition.Line of(UUID article, int quantity, UUID recipe) {
        return new ListAddition.Line(article, quantity, recipe);
    }

    private static ListAddition addition(List<UUID> recipes, ListAddition.Line... lines) {
        return new ListAddition(
                UUID.randomUUID(),
                recipes.stream().map(id -> new ListAddition.Servings(id, 4)).toList(),
                List.of(lines),
                2);
    }

    private ListContent add(List<UUID> recipes, ListAddition.Line... lines) {
        world.store.clock.advance(Duration.ofSeconds(1));
        return world.additions.addToList(alex, null, addition(recipes, lines));
    }

    private ListContent withdraw(UUID recipe) {
        return world.additions.withdraw(alex, null, recipe);
    }

    private ListContent list() {
        return world.lists.list(alex, null);
    }

    private ListItem item(UUID article) {
        return line(list(), article).item();
    }

    private static ListLine line(ListContent content, UUID article) {
        return content.lines().stream()
                .filter(line -> line.article().id().equals(article))
                .findFirst()
                .orElseThrow();
    }

    private static List<String> summary(ListContent content) {
        return content.lines().stream()
                .map(line -> line.article().name() + " " + line.item().quantity() + " "
                        + line.recipeIds().size())
                .sorted()
                .toList();
    }

    private Article known(UUID id) {
        return world.store
                .findArticle(world.store.members.get(alex).householdId(), id)
                .orElseThrow();
    }

    private void change(UUID article, int quantity) {
        world.lists.change(alex, item(article).id(), quantity);
    }

    private void plainAdd(UUID article, int quantity) {
        world.lists.add(alex, null, UUID.randomUUID(), article, quantity);
    }

    private void take(UUID article) {
        world.lists.take(alex, item(article).id(), true);
    }

    private void finish(UUID... forgottenArticles) {
        Set<UUID> forgotten = Set.copyOf(
                Arrays.stream(forgottenArticles).map(id -> item(id).id()).toList());
        world.lists.finish(alex, list().list().id(), forgotten);
    }

    @Test
    void addsRecipesAndArticlesInOneRevisionAndOneEvent() {
        long revision = list().list().revision();
        Article before = known(flour);
        world.store.events.clear();

        ListContent content = add(
                List.of(crepes, cake),
                of(flour, 250, crepes),
                of(flour, 200, cake),
                of(eggs, 3, crepes),
                of(sugar, 1, null));

        assertThat(summary(content)).containsExactly("Farine 450 2", "Sucre 1 0", "Œufs 3 1");
        assertThat(content.recipes()).extracting(ListRecipe::name).containsExactlyInAnyOrder("Crêpes", "Gâteau");
        assertThat(line(content, flour).recipeIds()).containsExactlyInAnyOrder(crepes, cake);
        assertThat(content.list().revision()).isEqualTo(revision + 1);
        assertThat(world.store.events)
                .extracting(ListEvent::type)
                .containsExactly(ListEvent.Type.LIST_CHANGED, ListEvent.Type.MENU_CHANGED);
        assertThat(known(flour)).isEqualTo(before);
        assertThat(world.store.checks).containsExactly(2);
    }

    @Test
    void appliesAMutationOnce() {
        ListAddition addition = addition(List.of(crepes), of(flour, 250, crepes));
        world.additions.addToList(alex, null, addition);
        long revision = list().list().revision();
        world.store.events.clear();

        ListContent again = world.additions.addToList(alex, null, addition);

        assertThat(summary(again)).containsExactly("Farine 250 1");
        assertThat(again.list().revision()).isEqualTo(revision);
        assertThat(world.store.events).isEmpty();
        assertThat(world.store.checks).hasSize(1);
        var reused = world.lists.add(alex, null, addition.mutationId(), flour, 5);
        assertThat(reused.line()).isNull();
        assertThat(item(flour).quantity()).isEqualTo(250);
    }

    @Test
    void replacesWhatARecipeHadBrought() {
        plainAdd(flour, 100);
        add(List.of(crepes, cake), of(flour, 250, crepes), of(eggs, 3, crepes), of(flour, 200, cake));
        UUID eggItem = item(eggs).id();

        ListContent content = add(List.of(crepes), of(flour, 500, crepes), of(eggs, 6, crepes));

        assertThat(summary(content)).containsExactly("Farine 800 2", "Œufs 6 1");
        assertThat(item(eggs).id()).isEqualTo(eggItem);
        assertThat(summary(withdraw(crepes))).containsExactly("Farine 300 1");
        assertThat(summary(withdraw(cake))).containsExactly("Farine 100 0");
    }

    @Test
    void dropsWhatARecipeNoLongerNeeds() {
        add(List.of(crepes), of(flour, 250, crepes), of(eggs, 3, crepes));

        ListContent content = add(List.of(crepes), of(flour, 250, crepes));

        assertThat(summary(content)).containsExactly("Farine 250 1");
        assertThat(add(List.of(crepes), of(sugar, 1, null)).recipes()).isEmpty();
    }

    @Test
    void keepsTheRevisionWhenARecipeBringsTheSameAgain() {
        add(List.of(crepes), of(flour, 250, crepes));
        long revision = list().list().revision();
        world.store.events.clear();

        ListContent content = add(List.of(crepes), of(flour, 250, crepes));

        assertThat(content.list().revision()).isEqualTo(revision);
        assertThat(world.store.events).isEmpty();
    }

    @Test
    void neverMovesWhatMembersAddedThemselves() {
        plainAdd(flour, 100);
        add(List.of(crepes), of(flour, 250, crepes), of(eggs, 3, crepes));
        plainAdd(eggs, 2);
        world.store.events.clear();

        ListContent content = withdraw(crepes);

        assertThat(summary(content)).containsExactly("Farine 100 0", "Œufs 2 0");
        assertThat(content.recipes()).isEmpty();
        assertThat(world.store.events)
                .extracting(ListEvent::type)
                .containsExactly(ListEvent.Type.LIST_CHANGED, ListEvent.Type.MENU_CHANGED);
        assertThat(world.store.shares).isEmpty();
    }

    @Test
    void neverGoesBelowZeroAfterAChangeByHand() {
        add(List.of(crepes, cake), of(flour, 250, crepes), of(eggs, 3, crepes), of(flour, 250, cake));
        change(flour, 100);
        change(eggs, 10);

        ListContent content = withdraw(crepes);

        assertThat(summary(content)).containsExactly("Farine 50 1", "Œufs 7 0");
        assertThat(content.recipes()).extracting(ListRecipe::recipeId).containsExactly(cake);
    }

    @Test
    void leavesATakenItemAndOnlyDropsItsLink() {
        add(List.of(crepes), of(flour, 250, crepes), of(eggs, 3, crepes));
        take(eggs);

        ListContent content = withdraw(crepes);

        assertThat(summary(content)).containsExactly("Œufs 3 0");
        assertThat(line(content, eggs).item().isTaken()).isTrue();
        assertThat(content.list().startedAt()).isNotNull();
    }

    @Test
    void changesNothingForARecipeThatIsNotThere() {
        add(List.of(crepes), of(flour, 250, crepes));
        long revision = list().list().revision();
        world.store.events.clear();

        assertThat(withdraw(cake).list().revision()).isEqualTo(revision);
        assertThat(withdraw(UUID.randomUUID()).list().revision()).isEqualTo(revision);
        assertThat(world.store.events).isEmpty();
    }

    @Test
    void putsATakenItemBackWithTheNewQuantityAndNoOlderShare() {
        add(List.of(cake), of(flour, 200, cake));
        take(flour);

        ListContent content = add(List.of(crepes), of(flour, 250, crepes), of(flour, 10, null));

        assertThat(summary(content)).containsExactly("Farine 260 1");
        assertThat(item(flour).isTaken()).isFalse();
        assertThat(line(content, flour).recipeIds()).containsExactly(crepes);
        assertThat(content.recipes()).extracting(ListRecipe::recipeId).containsExactly(crepes);
    }

    @Test
    void dropsTheOlderSharesWhenAPlainAdditionBringsATakenItemBack() {
        add(List.of(crepes), of(flour, 250, crepes));
        take(flour);

        plainAdd(flour, 1);

        assertThat(summary(list())).containsExactly("Farine 1 0");
        assertThat(world.store.shares).isEmpty();
    }

    @Test
    void forgetsTheSharesOfARemovedItem() {
        add(List.of(crepes), of(flour, 250, crepes));

        world.lists.remove(alex, item(flour).id());

        assertThat(world.store.shares).isEmpty();
        assertThat(list().recipes()).isEmpty();
    }

    @Test
    void neverSharesMoreThanTheLargestQuantityAllows() {
        plainAdd(flour, ListItem.MAX_QUANTITY - 10);
        add(List.of(crepes), of(flour, 250, crepes));

        assertThat(summary(withdraw(crepes))).containsExactly("Farine " + (ListItem.MAX_QUANTITY - 10) + " 0");
    }

    @Test
    void takesTheRecipesOfTheCarriedItemsToTheNextList() {
        add(List.of(crepes, cake), of(flour, 250, crepes), of(eggs, 3, cake), of(sugar, 1, cake));
        take(flour);
        UUID archived = list().list().id();

        finish(sugar);

        assertThat(summary(list())).containsExactly("Œufs 3 1");
        assertThat(list().recipes()).extracting(ListRecipe::recipeId).containsExactly(cake);
        assertThat(world.store.findListRecipes(archived))
                .extracting(ListRecipe::recipeId)
                .containsExactlyInAnyOrder(crepes, cake);
        assertThat(world.store.findShares(archived)).hasSize(2);
    }

    @Test
    void keepsTheRecipesOfOneStoreOutOfAnother() {
        UUID lidl = world.stores.create(alex, "Lidl", null).id();
        add(List.of(crepes), of(flour, 250, crepes));

        ListContent other = world.additions.addToList(alex, lidl, addition(List.of(crepes), of(flour, 100, crepes)));

        assertThat(summary(other)).containsExactly("Farine 100 1");
        assertThat(summary(list())).containsExactly("Farine 250 1");
        world.additions.withdraw(alex, lidl, crepes);
        assertThat(summary(list())).containsExactly("Farine 250 1");
    }

    @Test
    void refusesWhatItCannotAdd() {
        UUID unknown = UUID.randomUUID();
        refused(addition(List.of(unknown), of(flour, 1, unknown)), RecipeNotFoundException.class);
        refused(addition(List.of(), of(unknown, 1, null)), ArticleNotFoundException.class);
        refused(addition(List.of(), of(flour, 1, crepes)), InvalidRequestException.class);
        refused(addition(List.of(crepes, crepes), of(flour, 1, crepes)), InvalidRequestException.class);
        assertThatThrownBy(() -> world.additions.addToList(alex, unknown, addition(List.of(), of(flour, 1, null))))
                .isInstanceOf(StoreNotFoundException.class);
        assertThatThrownBy(() -> world.additions.withdraw(alex, unknown, crepes))
                .isInstanceOf(StoreNotFoundException.class);
        assertThat(list().lines()).isEmpty();
        assertThat(world.store.checks).isEmpty();
    }

    private void refused(ListAddition addition, Class<? extends Exception> type) {
        assertThatThrownBy(() -> world.additions.addToList(alex, null, addition))
                .isInstanceOf(type);
    }

    @Test
    void givesBackNoMoreThanWhatIsLeftOfItsShareAfterALowering() {
        add(List.of(crepes), of(eggs, 3, crepes));
        change(eggs, 1);
        plainAdd(eggs, 2);

        assertThat(summary(withdraw(crepes))).containsExactly("Œufs 2 0");
    }

    @Test
    void keepsTheOtherRecipeWhenALineIsLowered() {
        add(List.of(crepes, cake), of(eggs, 3, crepes), of(eggs, 2, cake));
        change(eggs, 3);

        ListContent content = withdraw(crepes);

        assertThat(summary(content)).containsExactly("Œufs 1 1");
        assertThat(content.recipes()).extracting(ListRecipe::recipeId).containsExactly(cake);
    }

    @Test
    void dropsAShareThatALoweringLeavesAtZeroAndLeavesTheOthersOnARaise() {
        add(List.of(crepes, cake), of(eggs, 8, crepes), of(eggs, 1, cake));
        change(eggs, 20);
        assertThat(world.store.shares.values()).extracting(Share::quantity).containsExactlyInAnyOrder(8, 1);

        change(eggs, 2);

        assertThat(world.store.shares.values()).extracting(Share::quantity).containsExactly(2);
    }
}
