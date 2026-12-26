package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.ArticleNotFoundException;
import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.exception.business.InvalidNameException;
import com.roucoux.listo.domain.exception.business.InvalidRequestException;
import com.roucoux.listo.domain.exception.business.RecipeLimitException;
import com.roucoux.listo.domain.exception.business.RecipeNotFoundException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.IngredientDraft;
import com.roucoux.listo.domain.model.ListAddition;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.Measure;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.NewArticle;
import com.roucoux.listo.domain.model.Recipe;
import com.roucoux.listo.domain.model.RecipeDraft;
import com.roucoux.listo.domain.model.RecipeLabel;
import com.roucoux.listo.domain.model.RecipeView;
import com.roucoux.listo.domain.model.Unit;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecipeServiceTest {

    private final Scenario world = new Scenario();
    private final UUID alex = world.founderWithHousehold("Alex").member().id();

    private Article milk() {
        return world.catalogue.articles(alex).stream()
                .filter(article -> article.name().equals("Lait"))
                .findFirst()
                .orElseThrow();
    }

    private IngredientDraft milkIngredient() {
        return new IngredientDraft(milk().id(), null, Measure.VOLUME, new BigDecimal("50.00"));
    }

    private static IngredientDraft fresh(String name) {
        return new IngredientDraft(
                null, new NewArticle(name, Aisle.GROCERY, Unit.WEIGHT), Measure.WEIGHT, new BigDecimal("200"));
    }

    private static RecipeDraft draft(String name, IngredientDraft... ingredients) {
        return new RecipeDraft(null, name, 4, 30, List.of(), null, List.of(ingredients), List.of("Mélanger."));
    }

    private RecipeView create(String name) {
        return world.recipes.create(alex, draft(name, milkIngredient()));
    }

    private List<ListEvent.Type> events() {
        return world.store.events.stream().map(ListEvent::type).toList();
    }

    private void refused(RecipeDraft draft, Class<? extends Exception> type) {
        assertThatThrownBy(() -> world.recipes.create(alex, draft)).isInstanceOf(type);
    }

    @Test
    void keepsARecipeWithItsAuthorAndItsArticles() {
        RecipeView created = world.recipes.create(
                alex,
                new RecipeDraft(
                        null,
                        "  Crêpes  ",
                        6,
                        null,
                        List.of(RecipeLabel.OVEN, RecipeLabel.VEGETARIAN, RecipeLabel.OVEN),
                        "https://example.org/crepes",
                        List.of(milkIngredient(), fresh("farine"), fresh("FARINE")),
                        List.of("  Mélanger.\r\nLaisser reposer.  ")));

        assertThat(created.recipe().name()).isEqualTo("Crêpes");
        assertThat(created.recipe().labels()).containsExactly(RecipeLabel.VEGETARIAN, RecipeLabel.OVEN);
        assertThat(created.recipe().steps()).containsExactly("Mélanger.\nLaisser reposer.");
        assertThat(created.author().firstName()).isEqualTo("Alex");
        assertThat(created.cookedCount()).isZero();
        assertThat(created.lastCookedAt()).isNull();
        assertThat(created.ingredients())
                .extracting(line -> line.article().name())
                .containsExactly("Lait", "Farine", "Farine");
        assertThat(world.catalogue.articles(alex))
                .filteredOn(article -> article.name().equals("Farine"))
                .singleElement()
                .satisfies(flour -> {
                    assertThat(flour.uses()).isZero();
                    assertThat(flour.usualQuantity()).isEqualTo(250);
                });
        assertThat(milk().uses()).isEqualTo(1);
        assertThat(events()).contains(ListEvent.Type.RECIPES_CHANGED);
        assertThat(world.recipes.recipes(alex)).containsExactly(created);
    }

    private static RecipeDraft sentAs(UUID mutationId, String name, IngredientDraft... ingredients) {
        return new RecipeDraft(mutationId, name, 4, 30, List.of(), null, List.of(ingredients), List.of("Mélanger."));
    }

    @Test
    void createsARecipeSentAgainOnlyOnce() {
        UUID mutation = UUID.randomUUID();
        UUID recipe = world.recipes
                .create(alex, sentAs(mutation, "Flan", milkIngredient()))
                .recipe()
                .id();
        RecipeView current = world.recipes.update(alex, recipe, draft("Flan coco", milkIngredient()));
        int articles = world.store.articles.size();
        world.store.events.clear();

        RecipeView again = world.recipes.create(alex, sentAs(mutation, "Flan", fresh("Farine")));

        assertThat(again).isEqualTo(current);
        assertThat(world.recipes.recipes(alex)).containsExactly(current);
        assertThat(world.store.articles).hasSize(articles);
        assertThat(events()).isEmpty();
    }

    @Test
    void createsNothingAgainOnceTheRecipeWasRemoved() {
        UUID mutation = UUID.randomUUID();
        UUID recipe = world.recipes
                .create(alex, sentAs(mutation, "Flan", milkIngredient()))
                .recipe()
                .id();
        world.recipes.removeRecipe(alex, recipe);
        int articles = world.store.articles.size();
        world.store.events.clear();

        refused(sentAs(mutation, "Flan", fresh("Farine")), RecipeNotFoundException.class);

        assertThat(world.recipes.recipes(alex)).isEmpty();
        assertThat(world.store.articles).hasSize(articles);
        assertThat(events()).isEmpty();
    }

    @Test
    void keepsTheMutationOfACreationWhateverAnUpdateSends() {
        UUID mutation = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        UUID recipe = world.recipes
                .create(alex, sentAs(mutation, "Flan", milkIngredient()))
                .recipe()
                .id();

        world.recipes.update(alex, recipe, sentAs(other, "Flan coco", milkIngredient()));

        assertThat(world.recipes
                        .create(alex, sentAs(mutation, "Flan", milkIngredient()))
                        .recipe()
                        .id())
                .isEqualTo(recipe);
        assertThat(world.recipes
                        .create(alex, sentAs(other, "Flan", milkIngredient()))
                        .recipe()
                        .id())
                .isNotEqualTo(recipe);
    }

    @Test
    void sortsTheRecipesByTheirFoldedName() {
        create("tarte");
        create("Éclairs");
        create("Flan");

        assertThat(world.recipes.recipes(alex))
                .extracting(view -> view.recipe().name())
                .containsExactly("Éclairs", "Flan", "tarte");
    }

    @Test
    void refusesWhatARecipeCannotHold() {
        refused(draft("\u200b", milkIngredient()), InvalidNameException.class);
        refused(draft("A", new IngredientDraft(null, null, Measure.PIECE, null)), InvalidRequestException.class);
        refused(
                draft(
                        "A",
                        new IngredientDraft(
                                milk().id(), new NewArticle("x", Aisle.FRESH, Unit.PIECE), Measure.PIECE, null)),
                InvalidRequestException.class);
        refused(
                draft("A", new IngredientDraft(milk().id(), null, Measure.PIECE, new BigDecimal("0.125"))),
                InvalidRequestException.class);
        refused(
                draft("A", new IngredientDraft(UUID.randomUUID(), null, Measure.PIECE, null)),
                ArticleNotFoundException.class);
        for (String address : List.of("javascript:alert(1)", "ftp://example.org", "https://", "not an address")) {
            refused(
                    new RecipeDraft(null, "A", 4, null, List.of(), address, List.of(milkIngredient()), List.of()),
                    InvalidRequestException.class);
        }
        refused(
                new RecipeDraft(null, "A", 4, null, List.of(), null, List.of(milkIngredient()), List.of("a\u0000b")),
                InvalidRequestException.class);
        for (String blank : List.of("\u00a0", " \u202f ", "\u200b")) {
            refused(
                    new RecipeDraft(null, "A", 4, null, List.of(), null, List.of(milkIngredient()), List.of(blank)),
                    InvalidRequestException.class);
        }
        assertThat(world.recipes.recipes(alex)).isEmpty();
    }

    @Test
    void holdsAThousandRecipesAtMost() {
        RecipeView first = create("Flan");
        Recipe recipe = first.recipe();
        for (int index = 1; index < 1000; index++) {
            world.store.save(new Recipe(
                    UUID.randomUUID(),
                    recipe.householdId(),
                    "R" + index,
                    4,
                    null,
                    List.of(),
                    null,
                    alex,
                    recipe.createdAt(),
                    recipe.ingredients(),
                    List.of()));
        }

        assertThatThrownBy(() -> create("One more")).isInstanceOf(RecipeLimitException.class);
        world.store.markCreatedBy(recipe.id(), recipe.id());
        assertThat(world.recipes
                        .create(alex, sentAs(recipe.id(), "One more", milkIngredient()))
                        .recipe())
                .isEqualTo(recipe);
        world.recipes.removeRecipe(alex, recipe.id());
        assertThat(create("One more").recipe().name()).isEqualTo("One more");
    }

    @Test
    void lastsThroughAnUpdateAndSaysNothingWhenNothingChanges() {
        RecipeView created = create("Flan");
        world.store.clock.advance(Duration.ofDays(1));
        world.store.events.clear();

        assertThat(world.recipes.update(alex, created.recipe().id(), draft("Flan", milkIngredient())))
                .isEqualTo(created);
        assertThat(events()).isEmpty();

        RecipeView updated =
                world.recipes.update(alex, created.recipe().id(), draft("Flan pâtissier", milkIngredient()));

        assertThat(updated.recipe().name()).isEqualTo("Flan pâtissier");
        assertThat(updated.recipe().createdAt()).isEqualTo(created.recipe().createdAt());
        assertThat(events()).containsExactly(ListEvent.Type.RECIPES_CHANGED, ListEvent.Type.MENU_CHANGED);
    }

    @Test
    void hidesARemovedRecipeOnce() {
        UUID recipe = create("Flan").recipe().id();

        world.recipes.removeRecipe(alex, recipe);
        world.store.events.clear();
        world.recipes.removeRecipe(alex, recipe);

        assertThat(events()).isEmpty();
        assertThat(world.recipes.recipes(alex)).isEmpty();
        assertThatThrownBy(() -> world.recipes.update(alex, recipe, draft("Flan", milkIngredient())))
                .isInstanceOf(RecipeNotFoundException.class);
        assertThatThrownBy(() -> world.recipes.cook(alex, recipe, UUID.randomUUID(), null))
                .isInstanceOf(RecipeNotFoundException.class);
        assertThatThrownBy(() -> world.recipes.removeRecipe(alex, UUID.randomUUID()))
                .isInstanceOf(RecipeNotFoundException.class);
    }

    @Test
    void tellsTheListsWhenARecipeOnThemIsRenamedOrRemoved() {
        UUID recipe = create("Flan").recipe().id();
        world.additions.addToList(
                alex,
                null,
                new ListAddition(
                        UUID.randomUUID(),
                        List.of(new ListAddition.Servings(recipe, 4)),
                        List.of(new ListAddition.Line(milk().id(), 50, recipe)),
                        0));
        long revision = world.lists.list(alex, null).list().revision();
        world.store.events.clear();

        world.recipes.update(alex, recipe, draft("Flan coco", milkIngredient()));

        assertThat(world.lists.list(alex, null).list().revision()).isEqualTo(revision + 1);
        assertThat(events())
                .containsExactly(
                        ListEvent.Type.RECIPES_CHANGED, ListEvent.Type.MENU_CHANGED, ListEvent.Type.LIST_CHANGED);

        world.recipes.removeRecipe(alex, recipe);

        var content = world.lists.list(alex, null);
        assertThat(content.list().revision()).isEqualTo(revision + 2);
        assertThat(content.recipes()).isEmpty();
        assertThat(content.lines()).singleElement().satisfies(line -> {
            assertThat(line.item().quantity()).isEqualTo(50);
            assertThat(line.recipeIds()).isEmpty();
        });
    }

    @Test
    void countsOneCookingPerMutation() {
        UUID recipe = create("Flan").recipe().id();
        UUID mutation = UUID.randomUUID();

        world.recipes.cook(alex, recipe, mutation, null);
        world.store.events.clear();
        RecipeView again = world.recipes.cook(alex, recipe, mutation, null);

        assertThat(again.cookedCount()).isEqualTo(1);
        assertThat(events()).isEmpty();
        world.store.clock.advance(Duration.ofDays(1));
        RecipeView twice = world.recipes.cook(alex, recipe, UUID.randomUUID(), null);
        assertThat(twice.cookedCount()).isEqualTo(2);
        assertThat(twice.lastCookedAt()).isEqualTo(world.store.clock.instant());
    }

    @Test
    void locksTheHouseholdBeforeEveryWrite() {
        UUID recipe = create("Flan").recipe().id();
        world.store.locks.clear();

        world.recipes.update(alex, recipe, draft("Flan", milkIngredient()));
        world.recipes.cook(alex, recipe, UUID.randomUUID(), null);
        world.recipes.removeRecipe(alex, recipe);

        assertThat(world.store.locks).hasSize(3);
    }

    @Test
    void showsARecipeToNobodyElse() {
        UUID recipe = create("Flan").recipe().id();
        var outsider = new Member(
                UUID.randomUUID(), "Sam", "Sam", null, null, world.store.clock.instant(), world.store.clock.instant());
        world.store.save(outsider);

        assertThatThrownBy(() -> world.recipes.recipes(outsider.id())).isInstanceOf(HouseholdMissingException.class);
        assertThat(recipe).isNotNull();
    }
}
