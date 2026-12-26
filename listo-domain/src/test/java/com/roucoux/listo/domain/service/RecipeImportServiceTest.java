package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.ImportedIngredient;
import com.roucoux.listo.domain.model.ImportedRecipe;
import com.roucoux.listo.domain.model.Measure;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.NewArticle;
import com.roucoux.listo.domain.model.ScrapedRecipe;
import com.roucoux.listo.domain.model.Unit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecipeImportServiceTest {

    private final Scenario world = new Scenario();
    private final UUID alex = world.founderWithHousehold("Alex").member().id();
    private final List<String> read = new ArrayList<>();

    private UUID article(String name, Aisle aisle, Unit unit) {
        return world.lists
                .add(alex, null, UUID.randomUUID(), new NewArticle(name, aisle, unit), 1)
                .line()
                .article()
                .id();
    }

    private ImportedRecipe imported(ScrapedRecipe page) {
        return new RecipeImportService(world.store, world.store, url -> {
                    read.add(url);
                    return page;
                })
                .importRecipe(alex, "https://example.org/r");
    }

    private static ScrapedRecipe page(Integer servings, Integer minutes, String... ingredients) {
        return new ScrapedRecipe(
                "Risotto",
                servings,
                minutes,
                "example.org",
                "https://example.org/r",
                List.of(ingredients),
                List.of("Cuire."));
    }

    private ImportedIngredient ingredient(String line) {
        return imported(page(4, null, line)).ingredients().getFirst();
    }

    @Test
    void recognisesTheArticlesOfTheHousehold() {
        UUID onions = article("Oignons", Aisle.FRUITS_VEGETABLES, Unit.WEIGHT);
        UUID eggs = article("Œufs", Aisle.FRESH, Unit.PIECE);
        UUID potatoes = article("Pommes de terre", Aisle.FRUITS_VEGETABLES, Unit.WEIGHT);
        article("Pommes", Aisle.FRUITS_VEGETABLES, Unit.PIECE);

        assertThat(ingredient("2 oignons jaunes").articleId()).isEqualTo(onions);
        assertThat(ingredient("1 oignon").articleId()).isEqualTo(onions);
        assertThat(ingredient("1 œuf").articleId()).isEqualTo(eggs);
        assertThat(ingredient("500 g de pommes de terre nouvelles").articleId()).isEqualTo(potatoes);
        assertThat(ingredient("2 oignons jaunes"))
                .isEqualTo(new ImportedIngredient(
                        "Oignons",
                        onions,
                        Aisle.FRUITS_VEGETABLES,
                        Unit.WEIGHT,
                        Measure.PIECE,
                        ingredient("2 oignons").amount(),
                        null));
    }

    @Test
    void keepsThePackWordOfALineForAnArticleTheHouseholdDoesNotKnow() {
        assertThat(ingredient("2 boites de pois chiches").packWord()).isEqualTo("boîte");
        assertThat(ingredient("1 tete d'ail noir").packWord()).isEqualTo("tête");
        assertThat(ingredient("1 bouteille de vin blanc").packWord()).isEqualTo("bouteille");
        assertThat(ingredient("2 barquettes de framboises").packWord()).isEqualTo("barquette");
        assertThat(ingredient("1 gousse de vanille").packWord()).isEqualTo("paquet");
        assertThat(ingredient("200 g de riz").packWord()).isNull();
        assertThat(ingredient("2 filets de poisson"))
                .extracting(ImportedIngredient::unit, ImportedIngredient::packWord)
                .containsExactly(Unit.PIECE, null);
    }

    @Test
    void givesAKnownArticleItsOwnUnitAndWord() {
        article("Coulis", Aisle.GROCERY, Unit.PACK);
        article("Sucre", Aisle.GROCERY, Unit.WEIGHT);

        assertThat(ingredient("2 bouteilles de coulis").packWord()).isEqualTo("paquet");
        assertThat(ingredient("1 sachet de sucre"))
                .extracting(ImportedIngredient::unit, ImportedIngredient::packWord)
                .containsExactly(Unit.WEIGHT, null);
    }

    @Test
    void doesNotTakeADriedIngredientForTheFreshArticle() {
        UUID coriander = article("Coriandre", Aisle.FRUITS_VEGETABLES, Unit.PACK);
        UUID grapes = article("Raisin", Aisle.FRUITS_VEGETABLES, Unit.WEIGHT);
        article("Gingembre", Aisle.FRUITS_VEGETABLES, Unit.WEIGHT);
        article("Basilic", Aisle.FRUITS_VEGETABLES, Unit.PACK);
        article("Menthe", Aisle.FRUITS_VEGETABLES, Unit.PACK);

        for (String line : List.of(
                "1 c. à café de coriandre moulue",
                "1 c. à café de gingembre moulu",
                "50 g de raisins secs",
                "1 raisin sec",
                "1 c. à soupe de basilic séché",
                "1 c. à café de menthe séchée")) {
            assertThat(ingredient(line))
                    .as(line)
                    .satisfies(found -> assertThat(found.articleId()).isNull())
                    .satisfies(found -> assertThat(found.aisle()).isNotEqualTo(Aisle.FRUITS_VEGETABLES));
        }
        assertThat(ingredient("coriandre").articleId()).isEqualTo(coriander);
        assertThat(ingredient("1 botte de coriandre fraîche").articleId()).isEqualTo(coriander);
        assertThat(ingredient("1 raisin blanc").articleId()).isEqualTo(grapes);
    }

    @Test
    void stillRecognisesAnArticleNamedAfterTheDriedIngredient() {
        article("Coriandre", Aisle.FRUITS_VEGETABLES, Unit.PACK);
        UUID ground = article("Coriandre moulue", Aisle.GROCERY, Unit.PACK);

        assertThat(ingredient("1 c. à café de coriandre moulue").articleId()).isEqualTo(ground);
    }

    @Test
    void doesNotMistakeACompoundForItsFirstWord() {
        ImportedIngredient coconut = ingredient("40 cl de lait de coco");

        assertThat(coconut.articleId()).isNull();
        assertThat(coconut.name()).isEqualTo("Lait de coco");
        assertThat(coconut.aisle()).isEqualTo(Aisle.GROCERY);
        assertThat(coconut.unit()).isEqualTo(Unit.VOLUME);
    }

    @Test
    void givesANewArticleTheUnitOfItsMeasureAndAnAisleOnlyWhenOneIsSure() {
        article("Vinaigre", Aisle.GROCERY, Unit.VOLUME);
        article("Cidre", Aisle.DRINKS, Unit.VOLUME);

        assertThat(ingredient("10 cl de vinaigre de cidre").aisle()).isEqualTo(Aisle.GROCERY);
        assertThat(ingredient("10 cl de sauce au cidre et au vinaigre").aisle()).isNull();
        assertThat(ingredient("10 cl de vin blanc sec")).satisfies(wine -> {
            assertThat(wine.aisle()).isEqualTo(Aisle.DRINKS);
            assertThat(wine.unit()).isEqualTo(Unit.VOLUME);
        });
        assertThat(ingredient("200 g de riz").unit()).isEqualTo(Unit.WEIGHT);
        assertThat(ingredient("1 sachet de levure").unit()).isEqualTo(Unit.PACK);
        assertThat(ingredient("2 gousses d'ail").unit()).isEqualTo(Unit.PACK);
        assertThat(ingredient("2 c. à soupe de miel").unit()).isEqualTo(Unit.PIECE);
        assertThat(ingredient("1 pincée de sel").unit()).isEqualTo(Unit.PIECE);
    }

    @Test
    void suggestsTheAisleOfAUsualIngredientWithoutRecognisingAnArticle() {
        assertThat(imported(page(4, null, "20 cl de crème", "1 pincée de muscade", "1 boîte de lait de coco"))
                        .ingredients())
                .allSatisfy(ingredient -> assertThat(ingredient.articleId()).isNull())
                .extracting(ImportedIngredient::aisle)
                .containsExactly(Aisle.FRESH, Aisle.GROCERY, Aisle.GROCERY);
    }

    @Test
    void fitsThePageIntoWhatARecipeHolds() {
        var steps = new ArrayList<>(Collections.nCopies(50, "Cuire encore. ".repeat(200)));
        var page = new ScrapedRecipe(
                "Très long ".repeat(30),
                40,
                5000,
                "example.org",
                "https://example.org/r",
                Collections.nCopies(70, "200 g de farine"),
                steps);

        ImportedRecipe recipe = imported(page);

        assertThat(recipe.name()).hasSizeLessThanOrEqualTo(80);
        assertThat(recipe.minutes()).isNull();
        assertThat(recipe.servings()).isEqualTo(20);
        assertThat(recipe.ingredients()).hasSize(60);
        assertThat(recipe.ingredients().getFirst().amount()).isEqualByComparingTo("100");
        assertThat(recipe.steps())
                .hasSize(40)
                .allSatisfy(step -> assertThat(step).hasSizeLessThanOrEqualTo(1000));
        assertThat(read).containsExactly("https://example.org/r");
    }

    @Test
    void servesFourWhenThePageDoesNotSayAndSkipsEmptyLines() {
        ImportedRecipe recipe = imported(page(null, 40, "200 g de riz", "\u200b", "  "));

        assertThat(recipe.servings()).isEqualTo(4);
        assertThat(recipe.minutes()).isEqualTo(40);
        assertThat(recipe.ingredients()).extracting(ImportedIngredient::name).containsExactly("Riz");
    }

    @Test
    void storesNothing() {
        int before = world.store.articles.size();

        imported(page(4, null, "200 g de riz"));

        assertThat(world.store.articles).hasSize(before);
        assertThat(world.store.recipes).isEmpty();
    }

    @Test
    void readsNoPageForAMemberWithoutHousehold() {
        var outsider = new Member(
                UUID.randomUUID(), "Sam", "Sam", null, null, world.store.clock.instant(), world.store.clock.instant());
        world.store.save(outsider);
        var service = new RecipeImportService(world.store, world.store, url -> {
            throw new AssertionError("read");
        });

        assertThatThrownBy(() -> service.importRecipe(outsider.id(), "https://example.org"))
                .isInstanceOf(HouseholdMissingException.class);
    }

    @Test
    void takesNoArticleForOneThatOnlyLooksLikeItsPlural() {
        UUID pasta = article("Pâtes", Aisle.GROCERY, Unit.WEIGHT);
        UUID salt = article("Sel", Aisle.GROCERY, Unit.WEIGHT);
        article("Poivre", Aisle.GROCERY, Unit.PACK);

        assertThat(ingredient("1 pâte brisée").articleId()).isNull();
        assertThat(ingredient("1 pâte brisée").name()).isEqualTo("Pâte brisée");
        assertThat(ingredient("500 g de pâtes fraîches").articleId()).isEqualTo(pasta);
        assertThat(imported(page(4, null, "sel, poivre")).ingredients())
                .extracting(ImportedIngredient::name)
                .containsExactly("Sel", "Poivre");
        assertThat(ingredient("sel, poivre").articleId()).isEqualTo(salt);
    }

    @Test
    void takesNoDoughForTheArticleItsFirstWordNames() {
        article("Pâtes", Aisle.GROCERY, Unit.WEIGHT);

        for (String written : List.of("2 pâtes brisées", "1 pâte brisée", "2 pâtes feuilletées", "1 pâte sablée")) {
            assertThat(ingredient(written)).as(written).satisfies(dough -> {
                assertThat(dough.articleId()).isNull();
                assertThat(dough.aisle()).isEqualTo(Aisle.FRESH);
            });
        }
        assertThat(ingredient("2 pâtes brisées").name()).isEqualTo("Pâtes brisées");
    }
}
