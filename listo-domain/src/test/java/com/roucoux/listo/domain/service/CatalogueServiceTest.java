package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.ArticleExistsException;
import com.roucoux.listo.domain.exception.business.ArticleNotFoundException;
import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.exception.business.InvalidNameException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ArticleCorrection;
import com.roucoux.listo.domain.model.IngredientDraft;
import com.roucoux.listo.domain.model.ItemChange;
import com.roucoux.listo.domain.model.ListAddition;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.Measure;
import com.roucoux.listo.domain.model.NewArticle;
import com.roucoux.listo.domain.model.RecipeDraft;
import com.roucoux.listo.domain.model.RecipeView;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.model.Unit;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.Test;

class CatalogueServiceTest {

    private final Scenario world = new Scenario();
    private final UUID alex = world.founderWithHousehold("Alex").member().id();

    private static final NewArticle SODA = new NewArticle("soda", Aisle.DRINKS, Unit.PACK);

    private Article named(String name) {
        return world.catalogue.articles(alex).stream()
                .filter(article -> article.name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    private List<String> names() {
        return world.catalogue.articles(alex).stream().map(Article::name).toList();
    }

    private ItemChange add(UUID store, NewArticle article) {
        return world.lists.add(alex, store, UUID.randomUUID(), article, 1);
    }

    private ItemChange add(UUID store, UUID article) {
        return world.lists.add(alex, store, UUID.randomUUID(), article, 1);
    }

    private Article soda() {
        add(null, SODA);
        return named("Soda");
    }

    private static IngredientDraft known(UUID article) {
        return new IngredientDraft(article, null, Measure.PACK, BigDecimal.ONE);
    }

    private static IngredientDraft written(String name, Aisle aisle, Unit unit) {
        return new IngredientDraft(null, new NewArticle(name, aisle, unit), Measure.PIECE, BigDecimal.ONE);
    }

    private static RecipeDraft draft(String name, IngredientDraft... ingredients) {
        return new RecipeDraft(null, name, 4, 30, List.of(), null, List.of(ingredients), List.of());
    }

    private RecipeView recipeWith(UUID article) {
        return world.recipes.create(alex, draft("Punch", known(article)));
    }

    private UUID firstStore() {
        return world.stores.stores(alex).getFirst().store().id();
    }

    private ShoppingList active(UUID store) {
        return world.store.findActive(store);
    }

    private List<ListEvent.Type> events() {
        return world.store.events.stream().map(ListEvent::type).toList();
    }

    private void forgetEvents() {
        world.store.events.clear();
        world.store.locks.clear();
    }

    @Test
    void correctsTheNameAndTheAisleAndKeepsTheRest() {
        Article soda = soda();

        Article edited =
                world.catalogue.edit(alex, soda.id(), new ArticleCorrection("  limonade ", Aisle.GROCERY, null, null));

        assertThat(edited)
                .isEqualTo(new Article(
                        soda.id(), soda.householdId(), "Limonade", Aisle.GROCERY, Unit.PACK, "paquet", 1, 1));
        assertThat(names()).containsExactly("Lait", "Limonade");
    }

    @Test
    void changesOnlyWhatIsGiven() {
        Article soda = soda();

        assertThat(world.catalogue.edit(alex, soda.id(), new ArticleCorrection(null, Aisle.GROCERY, null, null)))
                .extracting(Article::name, Article::aisle)
                .containsExactly("Soda", Aisle.GROCERY);
        assertThat(world.catalogue.edit(alex, soda.id(), new ArticleCorrection("Cola", null, null, null)))
                .extracting(Article::name, Article::aisle)
                .containsExactly("Cola", Aisle.GROCERY);
    }

    @Test
    void refusesANameThatAnotherArticleCarries() {
        Article soda = soda();

        assertThatThrownBy(() -> world.catalogue.edit(alex, soda.id(), new ArticleCorrection("LAÏT", null, null, null)))
                .isInstanceOf(ArticleExistsException.class);
        assertThat(names()).containsExactly("Lait", "Soda");
    }

    @Test
    void acceptsAnAccentOrACapitalCorrectedOnItsOwnName() {
        Article soda = soda();

        assertThat(world.catalogue
                        .edit(alex, soda.id(), new ArticleCorrection("SODÀ", null, null, null))
                        .name())
                .isEqualTo("SODÀ");
    }

    @Test
    void acceptsTheNameOfARemovedArticle() {
        Article soda = soda();
        world.catalogue.removeArticle(alex, named("Lait").id());

        assertThat(world.catalogue
                        .edit(alex, soda.id(), new ArticleCorrection("Lait", null, null, null))
                        .name())
                .isEqualTo("Lait");
    }

    @Test
    void refusesANameThatFoldsToNothing() {
        Article soda = soda();

        assertThatThrownBy(
                        () -> world.catalogue.edit(alex, soda.id(), new ArticleCorrection("\u0301", null, null, null)))
                .isInstanceOf(InvalidNameException.class);
    }

    @Test
    void refusesAnUnknownARemovedAndAForeignArticle() {
        Article soda = soda();
        world.catalogue.removeArticle(alex, soda.id());
        Article foreign =
                new Article(UUID.randomUUID(), UUID.randomUUID(), "Cidre", Aisle.DRINKS, Unit.VOLUME, null, 75, 0);
        world.store.save(foreign);

        for (UUID article : List.of(soda.id(), foreign.id(), UUID.randomUUID())) {
            assertThatThrownBy(
                            () -> world.catalogue.edit(alex, article, new ArticleCorrection("Cola", null, null, null)))
                    .isInstanceOf(ArticleNotFoundException.class);
        }
        assertThatThrownBy(() -> world.catalogue.removeArticle(alex, foreign.id()))
                .isInstanceOf(ArticleNotFoundException.class);
        assertThatThrownBy(() -> world.catalogue.removeArticle(alex, UUID.randomUUID()))
                .isInstanceOf(ArticleNotFoundException.class);
    }

    @Test
    void refusesAMemberWithoutHousehold() {
        Scenario other = new Scenario();
        UUID sam = other.founder("Sam").member().id();

        assertThatThrownBy(() ->
                        other.catalogue.edit(sam, UUID.randomUUID(), new ArticleCorrection("Cola", null, null, null)))
                .isInstanceOf(HouseholdMissingException.class);
        assertThatThrownBy(() -> other.catalogue.removeArticle(sam, UUID.randomUUID()))
                .isInstanceOf(HouseholdMissingException.class);
    }

    @Test
    void locksTheHouseholdBeforeEveryWrite() {
        Article soda = soda();
        forgetEvents();

        world.catalogue.edit(alex, soda.id(), new ArticleCorrection("Cola", null, null, null));
        world.catalogue.removeArticle(alex, soda.id());

        assertThat(world.store.locks).containsExactly(soda.householdId(), soda.householdId());
    }

    @Test
    void hidesARemovedArticleFromTheCatalogueAndRemovesItOnce() {
        Article soda = soda();
        forgetEvents();

        world.catalogue.removeArticle(alex, soda.id());
        world.catalogue.removeArticle(alex, soda.id());

        assertThat(names()).containsExactly("Lait");
        assertThat(events()).containsExactly(ListEvent.Type.CATALOGUE_CHANGED);
        assertThat(world.store.events.getFirst().list()).isNull();
    }

    @Test
    void saysNothingWhenNothingChanges() {
        Article soda = soda();
        forgetEvents();

        world.catalogue.edit(alex, soda.id(), new ArticleCorrection("soda", Aisle.DRINKS, null, null));

        assertThat(events()).isEmpty();
    }

    @Test
    void tellsTheStoresThatShowTheArticleAndTheRecipesOnAnEdit() {
        Article soda = soda();
        Store second = world.stores.create(alex, "Lidl", null);
        Store third = world.stores.create(alex, "Biocoop", null);
        add(second.id(), soda.id());
        add(third.id(), named("Lait").id());
        recipeWith(soda.id());
        long first = active(firstStore()).revision();
        long untouched = active(third.id()).revision();
        forgetEvents();

        world.catalogue.edit(alex, soda.id(), new ArticleCorrection("Cola", null, null, null));

        assertThat(events())
                .containsExactly(
                        ListEvent.Type.CATALOGUE_CHANGED,
                        ListEvent.Type.LIST_CHANGED,
                        ListEvent.Type.LIST_CHANGED,
                        ListEvent.Type.RECIPES_CHANGED);
        assertThat(world.store.events)
                .filteredOn(event -> event.type() == ListEvent.Type.LIST_CHANGED)
                .extracting(event -> event.list().storeId())
                .containsExactlyInAnyOrder(firstStore(), second.id());
        assertThat(active(firstStore()).revision()).isEqualTo(first + 1);
        assertThat(active(third.id()).revision()).isEqualTo(untouched);
        assertThat(world.lists.list(alex, second.id()).lines())
                .extracting(line -> line.article().name())
                .containsExactly("Cola");
    }

    @Test
    void leavesTheRemovedStoresAndTheRemovedRecipesAlone() {
        Article soda = soda();
        Store second = world.stores.create(alex, "Lidl", null);
        add(second.id(), soda.id());
        world.stores.remove(alex, second.id());
        world.recipes.removeRecipe(alex, recipeWith(soda.id()).recipe().id());
        forgetEvents();

        world.catalogue.edit(alex, soda.id(), new ArticleCorrection("Cola", null, null, null));

        assertThat(events()).containsExactly(ListEvent.Type.CATALOGUE_CHANGED, ListEvent.Type.LIST_CHANGED);
    }

    @Test
    void keepsARemovedArticleOnItsListAndLetsItsItemLive() {
        UUID item = add(null, SODA).line().item().id();
        world.catalogue.removeArticle(alex, named("Soda").id());

        world.lists.change(alex, item, 3);
        world.lists.take(alex, item, true);
        ItemChange back = world.lists.take(alex, item, false);

        assertThat(back.line().article().name()).isEqualTo("Soda");
        assertThat(world.lists.list(alex, null).lines()).hasSize(1);
        assertThat(names()).containsExactly("Lait");
    }

    @Test
    void keepsARemovedArticleInItsRecipesAndListsItAgainWithoutBringingItBack() {
        Article soda = soda();
        Store second = world.stores.create(alex, "Lidl", null);
        RecipeView punch = recipeWith(soda.id());
        world.catalogue.removeArticle(alex, soda.id());

        RecipeView saved = world.recipes.update(alex, punch.recipe().id(), draft("Grand punch", known(soda.id())));
        world.additions.addToList(
                alex,
                second.id(),
                new ListAddition(UUID.randomUUID(), List.of(), List.of(new ListAddition.Line(soda.id(), 2, null)), 0));
        add(second.id(), soda.id());

        assertThat(saved.ingredients())
                .extracting(line -> line.article().name())
                .containsExactly("Soda");
        assertThat(world.lists.list(alex, second.id()).lines())
                .extracting(line -> line.article().name(), line -> line.item().quantity())
                .containsExactly(Tuple.tuple("Soda", 3));
        assertThat(names()).containsExactly("Lait");
    }

    @Test
    void keepsARemovedArticleInThePastListsButNotAmongTheUsualOnes() {
        for (int shopping = 0; shopping < 2; shopping++) {
            UUID item = add(null, shopping == 0 ? SODA : new NewArticle("Cidre", Aisle.DRINKS, Unit.VOLUME))
                    .line()
                    .item()
                    .id();
            world.lists.take(alex, item, true);
            world.lists.finish(alex, active(firstStore()).id(), Set.of());
            world.store.clock.advance(Duration.ofDays(7));
        }
        UUID soda = named("Soda").id();
        UUID item = add(null, soda).line().item().id();
        world.lists.take(alex, item, true);
        world.lists.finish(alex, active(firstStore()).id(), Set.of());
        assertThat(world.history.usualArticles(alex, null))
                .extracting(Article::name)
                .containsExactly("Soda");

        world.catalogue.removeArticle(alex, soda);

        assertThat(world.history.usualArticles(alex, null)).isEmpty();
        assertThat(world.history.pastLists(alex, null).getFirst().items())
                .extracting(past -> past.article().name())
                .containsExactly("Soda");
    }

    @Test
    void showsTheCorrectedNameInThePastListsSinceTheyReadTheArticle() {
        UUID item = add(null, SODA).line().item().id();
        world.lists.take(alex, item, true);
        world.lists.finish(alex, active(firstStore()).id(), Set.of());

        world.catalogue.edit(alex, named("Soda").id(), new ArticleCorrection("Cola", null, null, null));

        assertThat(world.history.pastLists(alex, null).getFirst().items())
                .extracting(past -> past.article().name())
                .containsExactly("Cola");
    }

    @Test
    void bringsBackARemovedArticleAddedAgainWithTheNameAndTheAisleJustGiven() {
        Article soda = soda();
        world.catalogue.removeArticle(alex, soda.id());

        ItemChange added = add(null, new NewArticle("sodâ", Aisle.GROCERY, Unit.PACK));

        assertThat(added.line().article())
                .extracting(Article::id, Article::name, Article::aisle, Article::uses)
                .containsExactly(soda.id(), "Sodâ", Aisle.GROCERY, 2);
        assertThat(names()).containsExactly("Sodâ", "Lait");
    }

    @Test
    void createsANewArticleWhenTheRemovedOneHasAnotherUnit() {
        Article soda = soda();
        world.catalogue.removeArticle(alex, soda.id());

        UUID added = add(null, new NewArticle("Soda", Aisle.DRINKS, Unit.VOLUME))
                .line()
                .article()
                .id();

        assertThat(added).isNotEqualTo(soda.id());
        assertThat(named("Soda").unit()).isEqualTo(Unit.VOLUME);
        assertThat(names()).containsExactly("Lait", "Soda");
    }

    @Test
    void bringsBackTheRemovedArticleThroughARecipeAndTellsWhatShowsIt() {
        Article soda = soda();
        Store second = world.stores.create(alex, "Lidl", null);
        add(second.id(), soda.id());
        recipeWith(soda.id());
        world.catalogue.removeArticle(alex, soda.id());
        forgetEvents();

        RecipeView created = world.recipes.create(alex, draft("Spritz", written("SODA", Aisle.GROCERY, Unit.PACK)));

        assertThat(created.ingredients())
                .extracting(line -> line.article().id(), line -> line.article().aisle())
                .containsExactly(Tuple.tuple(soda.id(), Aisle.GROCERY));
        assertThat(named("SODA").usualQuantity()).isEqualTo(1);
        assertThat(events())
                .containsExactly(
                        ListEvent.Type.LIST_CHANGED,
                        ListEvent.Type.LIST_CHANGED,
                        ListEvent.Type.RECIPES_CHANGED,
                        ListEvent.Type.RECIPES_CHANGED);
    }

    @Test
    void tellsTheOtherStoresWhenAnAdditionBringsBackAnArticleUnderANewAisle() {
        Article soda = soda();
        Store second = world.stores.create(alex, "Lidl", null);
        world.catalogue.removeArticle(alex, soda.id());
        forgetEvents();

        add(second.id(), new NewArticle("Soda", Aisle.GROCERY, Unit.PACK));

        assertThat(events()).containsExactly(ListEvent.Type.LIST_CHANGED, ListEvent.Type.ITEM_ADDED);
        assertThat(world.store.events.getFirst().list().storeId()).isEqualTo(firstStore());
    }

    @Test
    void stillRefusesASecondArticleWithTheNameOfOneThatIsThere() {
        soda();

        assertThatThrownBy(() -> add(null, new NewArticle("SODA", Aisle.DRINKS, Unit.PACK)))
                .isInstanceOf(ArticleExistsException.class);
    }
}
