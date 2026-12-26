package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.InvalidRequestException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ArticleCorrection;
import com.roucoux.listo.domain.model.IngredientDraft;
import com.roucoux.listo.domain.model.ListAddition;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.ListLine;
import com.roucoux.listo.domain.model.Measure;
import com.roucoux.listo.domain.model.NewArticle;
import com.roucoux.listo.domain.model.PackWord;
import com.roucoux.listo.domain.model.PastItem;
import com.roucoux.listo.domain.model.RecipeDraft;
import com.roucoux.listo.domain.model.Share;
import com.roucoux.listo.domain.model.Unit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.Test;

class UnitChangeTest {

    private final Scenario world = new Scenario();
    private final UUID alex = world.founderWithHousehold("Alex").member().id();

    private UUID article(String name, Unit unit, int quantity) {
        UUID id = world.lists
                .add(alex, null, UUID.randomUUID(), new NewArticle(name, Aisle.GROCERY, unit), quantity)
                .line()
                .article()
                .id();
        world.lists.remove(alex, line(null, id).item().id());
        return id;
    }

    private void add(UUID store, UUID article, int quantity) {
        world.lists.add(alex, store, UUID.randomUUID(), article, quantity);
    }

    private ListLine line(UUID store, UUID article) {
        return world.lists.list(alex, store).lines().stream()
                .filter(line -> line.article().id().equals(article))
                .findFirst()
                .orElseThrow();
    }

    private Article recounted(UUID article, Unit unit, PackWord word) {
        return world.catalogue.edit(alex, article, new ArticleCorrection(null, null, unit, word));
    }

    private UUID recipe(String name, UUID article) {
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
                                List.of(new IngredientDraft(article, null, Measure.PIECE, null)),
                                List.of()))
                .recipe()
                .id();
    }

    private void addFromRecipes(UUID article, List<UUID> recipes, int... quantities) {
        world.additions.addToList(
                alex,
                null,
                new ListAddition(
                        UUID.randomUUID(),
                        recipes.stream()
                                .map(id -> new ListAddition.Servings(id, 4))
                                .toList(),
                        java.util.stream.IntStream.range(0, recipes.size())
                                .mapToObj(
                                        index -> new ListAddition.Line(article, quantities[index], recipes.get(index)))
                                .toList(),
                        0));
    }

    private int share(UUID article, UUID recipe) {
        UUID item = line(null, article).item().id();
        return world.store.shares.values().stream()
                .filter(share -> share.itemId().equals(item) && share.recipeId().equals(recipe))
                .mapToInt(Share::quantity)
                .findFirst()
                .orElse(0);
    }

    @Test
    void rewritesTheOpenLinesOfEveryStoreAndKeepsWhetherTheyAreTaken() {
        UUID rice = article("Riz rond", Unit.WEIGHT, 1000);
        UUID other = world.stores.create(alex, "Lidl", null).id();
        add(null, rice, 800);
        add(other, rice, 300);
        world.lists.take(alex, line(null, rice).item().id(), true);
        long first = world.lists.list(alex, null).list().revision();
        long second = world.lists.list(alex, other).list().revision();
        world.store.events.clear();

        Article edited = recounted(rice, Unit.VOLUME, null);

        assertThat(edited)
                .extracting(Article::unit, Article::packWord, Article::usualQuantity)
                .containsExactly(Unit.VOLUME, null, 50);
        assertThat(line(null, rice).item())
                .extracting(ListItem::quantity, ListItem::isTaken)
                .containsExactly(50, true);
        assertThat(line(other, rice).item())
                .extracting(ListItem::quantity, ListItem::isTaken)
                .containsExactly(50, false);
        assertThat(world.lists.list(alex, null).list().revision()).isEqualTo(first + 1);
        assertThat(world.lists.list(alex, other).list().revision()).isEqualTo(second + 1);
        assertThat(world.store.events)
                .extracting(ListEvent::type)
                .containsExactly(
                        ListEvent.Type.CATALOGUE_CHANGED, ListEvent.Type.LIST_CHANGED, ListEvent.Type.LIST_CHANGED);
    }

    @Test
    void keepsTheQuantityBetweenPiecesAndPacks() {
        UUID eggs = article("Œufs frais", Unit.PIECE, 6);
        add(null, eggs, 6);

        assertThat(recounted(eggs, Unit.PACK, null))
                .extracting(Article::packWord, Article::usualQuantity)
                .containsExactly("paquet", 1);
        assertThat(line(null, eggs).item().quantity()).isEqualTo(6);

        assertThat(recounted(eggs, Unit.PIECE, null).packWord()).isNull();
        assertThat(line(null, eggs).item().quantity()).isEqualTo(6);

        recounted(eggs, Unit.WEIGHT, null);
        assertThat(line(null, eggs).item().quantity()).isEqualTo(250);
    }

    @Test
    void changesTheWordAloneWithoutRewritingAnything() {
        UUID soda = article("Soda", Unit.PACK, 1);
        add(null, soda, 3);
        world.store.events.clear();

        assertThat(recounted(soda, null, PackWord.BOUTEILLE).packWord()).isEqualTo("bouteille");
        assertThat(line(null, soda).item().quantity()).isEqualTo(3);
        assertThat(world.store.events)
                .extracting(ListEvent::type)
                .containsExactly(ListEvent.Type.CATALOGUE_CHANGED, ListEvent.Type.LIST_CHANGED);

        world.store.events.clear();
        assertThat(recounted(soda, Unit.PACK, null).packWord()).isEqualTo("bouteille");
        assertThat(recounted(soda, null, PackWord.BOUTEILLE).packWord()).isEqualTo("bouteille");
        assertThat(world.store.events).isEmpty();
    }

    @Test
    void refusesAWordForWhatIsNotAPack() {
        UUID rice = article("Riz rond", Unit.WEIGHT, 1000);
        UUID soda = article("Soda", Unit.PACK, 1);

        assertThatThrownBy(() -> recounted(rice, null, PackWord.POT)).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> recounted(soda, Unit.PIECE, PackWord.POT)).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> new NewArticle("Riz", Aisle.GROCERY, Unit.WEIGHT, PackWord.POT))
                .isInstanceOf(InvalidRequestException.class);
        assertThat(recounted(rice, Unit.PACK, PackWord.SACHET).packWord()).isEqualTo("sachet");
    }

    @Test
    void rescalesTheSharesOfARewrittenLineAndKeepsEveryRecipeOnIt() {
        UUID milk = article("Lait cru", Unit.VOLUME, 100);
        UUID crepes = recipe("Crêpes", milk);
        UUID cake = recipe("Gâteau", milk);
        addFromRecipes(milk, List.of(crepes, cake), 999, 1);

        recounted(milk, Unit.WEIGHT, null);
        assertThat(line(null, milk).item().quantity()).isEqualTo(250);
        assertThat(share(milk, crepes)).isEqualTo(249);
        assertThat(share(milk, cake)).isEqualTo(1);
    }

    @Test
    void dropsAShareOnlyWhenTheQuantityCannotHoldOneForEachRecipe() {
        UUID flour = article("Farine", Unit.WEIGHT, 1000);
        UUID crepes = recipe("Crêpes", flour);
        UUID cake = recipe("Gâteau", flour);
        addFromRecipes(flour, List.of(crepes, cake), 600, 200);

        recounted(flour, Unit.PIECE, null);

        assertThat(line(null, flour).item().quantity()).isEqualTo(1);
        assertThat(share(flour, crepes)).isEqualTo(1);
        assertThat(share(flour, cake)).isZero();
    }

    @Test
    void raisesTheShareOfALineBroughtByOneRecipeSoThatWithdrawingRemovesIt() {
        UUID eggs = article("Œufs frais", Unit.PIECE, 6);
        UUID crepes = recipe("Crêpes", eggs);
        addFromRecipes(eggs, List.of(crepes), 4);

        recounted(eggs, Unit.WEIGHT, null);

        assertThat(line(null, eggs).item().quantity()).isEqualTo(250);
        assertThat(share(eggs, crepes)).isEqualTo(250);
        world.additions.withdraw(alex, null, crepes);
        assertThat(world.lists.list(alex, null).lines()).isEmpty();
    }

    @Test
    void splitsANewQuantityBetweenRecipesInTheProportionTheyHad() {
        UUID eggs = article("Œufs frais", Unit.PIECE, 6);
        UUID crepes = recipe("Crêpes", eggs);
        UUID cake = recipe("Gâteau", eggs);
        addFromRecipes(eggs, List.of(crepes, cake), 1, 3);

        recounted(eggs, Unit.WEIGHT, null);

        assertThat(share(eggs, crepes)).isBetween(62, 63);
        assertThat(share(eggs, crepes) + share(eggs, cake)).isEqualTo(250);
        world.additions.withdraw(alex, null, crepes);
        world.additions.withdraw(alex, null, cake);
        assertThat(world.lists.list(alex, null).lines()).isEmpty();
    }

    @Test
    void keepsWhatWasAddedByHandInProportion() {
        UUID eggs = article("Œufs frais", Unit.PIECE, 6);
        UUID crepes = recipe("Crêpes", eggs);
        addFromRecipes(eggs, List.of(crepes), 2);
        add(null, eggs, 2);

        recounted(eggs, Unit.WEIGHT, null);

        assertThat(share(eggs, crepes)).isEqualTo(125);
        world.additions.withdraw(alex, null, crepes);
        assertThat(line(null, eggs).item().quantity()).isEqualTo(125);
    }

    @Test
    void keepsTheUnitAFinishedListWasBoughtIn() {
        UUID rice = article("Riz rond", Unit.WEIGHT, 1000);
        add(null, rice, 800);
        world.lists.take(alex, line(null, rice).item().id(), true);
        UUID bought = world.lists.list(alex, null).list().id();
        world.lists.finish(alex, bought, Set.of());

        recounted(rice, Unit.PACK, PackWord.SACHET);
        recounted(rice, Unit.VOLUME, null);

        assertThat(world.history.pastLists(alex, null).getFirst().items())
                .extracting(
                        past -> past.article().unit(), past -> past.article().packWord(), PastItem::quantity)
                .containsExactly(Tuple.tuple(Unit.WEIGHT, null, 800));
        assertThat(world.history.recap(alex, bought).list().items())
                .extracting(past -> past.article().unit())
                .containsExactly(Unit.WEIGHT);

        add(null, rice, 75);
        world.lists.take(alex, line(null, rice).item().id(), true);
        world.lists.finish(alex, world.lists.list(alex, null).list().id(), Set.of());
        assertThat(world.history.pastLists(alex, null))
                .extracting(list -> list.items().getFirst().article().unit())
                .containsExactlyInAnyOrder(Unit.VOLUME, Unit.WEIGHT);
    }
}
