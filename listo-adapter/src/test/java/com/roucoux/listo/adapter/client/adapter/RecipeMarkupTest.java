package com.roucoux.listo.adapter.client.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import com.roucoux.listo.domain.exception.business.PageUnreachableException;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class RecipeMarkupTest {

    private final RecipeMarkup markup = new RecipeMarkup();

    private static String script(String json) {
        return "<script type=\"application/ld+json\">" + json + "</script>";
    }

    private RecipeMarkup.Content read(String fields) {
        return markup.read(script("{\"@type\":\"Recipe\",\"name\":\"Tarte\"," + fields + "}"))
                .orElseThrow();
    }

    private static final String SOME = "\"recipeIngredient\":[\"1 oeuf\"]";

    private Integer servings(String yield) {
        return read(SOME + ",\"recipeYield\":" + yield).servings();
    }

    private Integer minutes(String fields) {
        return read(SOME + "," + fields).minutes();
    }

    private List<String> steps(String instructions) {
        return read("\"recipeInstructions\":" + instructions).steps();
    }

    @Test
    void findsTheRecipeAmongSeveralScriptsAndGraphsAndSkipsABrokenOne() {
        String page = "<html><head><script>var a = 1;</script>"
                + script("{broken")
                + script("{\"@type\":\"WebSite\",\"name\":\"Recettes\"}")
                + "<SCRIPT id=x TYPE='application/ld+json'>[{\"@context\":\"https://schema.org\",\"@graph\":["
                + "{\"@type\":[\"Thing\",\"Recipe\"],\"name\":\"Tarte\",\"recipeIngredient\":[\"1 oeuf\"]}]}]</SCRIPT>";

        assertThat(markup.read(page)).hasValueSatisfying(content -> {
            assertThat(content.name()).isEqualTo("Tarte");
            assertThat(content.ingredients()).containsExactly("1 oeuf");
        });
    }

    @Test
    void findsNothingWhereThereIsNoRecipe() {
        for (String page : List.of(
                "",
                "<p>Tarte</p>",
                "<script type=\"application/ld+json\">{\"@type\":\"Recipe\"",
                "<script",
                script(""),
                script("null"),
                script("\"Recipe\""),
                script("{\"@type\":\"RecipeBook\",\"name\":\"T\",\"recipeIngredient\":[\"a\"]}"),
                script("{\"@type\":\"Recipe\",\"recipeIngredient\":[\"a\"]}"),
                script("{\"@type\":\"Recipe\",\"name\":\"T\"}"),
                script("[".repeat(5000) + "]".repeat(5000)))) {
            assertThat(markup.read(page)).as(page).isEmpty();
        }
    }

    @Test
    void readsTheYieldAsANumberATextOrAList() {
        assertThat(servings("6")).isEqualTo(6);
        assertThat(servings("\"Pour 8 personnes\"")).isEqualTo(8);
        assertThat(servings("[\"quelques\",\"4 parts\"]")).isEqualTo(4);
        assertThat(servings("\"beaucoup\"")).isNull();
        assertThat(servings("{}")).isNull();
        assertThat(read(SOME).servings()).isNull();
    }

    @Test
    void readsTheTotalTimeElsePreparationPlusCooking() {
        assertThat(minutes("\"totalTime\":\"PT1H30M\",\"prepTime\":\"PT5M\"")).isEqualTo(90);
        assertThat(minutes("\"prepTime\":\"PT15M\",\"cookTime\":\"P0DT0H45M\"")).isEqualTo(60);
        assertThat(minutes("\"totalTime\":\"PT0M\",\"cookTime\":\"PT10M\"")).isEqualTo(10);
        assertThat(minutes("\"totalTime\":\"une heure\"")).isNull();
        assertThat(minutes("\"totalTime\":\"-PT5M\"")).isNull();
        assertThat(minutes("\"totalTime\":\"PT99999999999999999999H\"")).isNull();
        assertThat(minutes("\"totalTime\":\"PT999999999999H\"")).isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void readsTheInstructionsInTheirForms() {
        assertThat(steps("\"Couper.\\nCuire.<br/>Servir.\"")).containsExactly("Couper.", "Cuire.", "Servir.");
        assertThat(steps("[\"Couper.\",\"\",\"Cuire\\nlongtemps.\"]")).containsExactly("Couper.", "Cuire longtemps.");
        assertThat(
                        steps(
                                "[{\"@type\":\"HowToStep\",\"text\":\"Couper.\"},{\"@type\":\"HowToStep\",\"name\":\"Cuire.\"}]"))
                .containsExactly("Couper.", "Cuire.");
        assertThat(steps("[{\"@type\":\"HowToSection\",\"name\":\"Pâte\",\"itemListElement\":["
                        + "{\"@type\":\"HowToStep\",\"text\":\"Pétrir.\"}]},{\"@type\":\"ItemList\",\"itemListElement\":["
                        + "{\"@type\":\"ListItem\",\"item\":{\"@type\":\"HowToStep\",\"text\":\"Cuire.\"}}]}]"))
                .containsExactly("Pétrir.", "Cuire.");
        assertThat(steps("[" + "\"a\",".repeat(300) + "\"a\"]")).hasSize(200);
    }

    @Test
    void readsIngredientsUnderTheOldNameOrAsOneText() {
        assertThat(read("\"ingredients\":\"1 oeuf\\n2 pommes\"").ingredients()).containsExactly("1 oeuf", "2 pommes");
        assertThat(read("\"recipeIngredient\":[{\"name\":\"1 oeuf\"},\"\"]").ingredients())
                .containsExactly("1 oeuf");
    }

    @Test
    void keepsNothingButTextFromWhatThePageWrites() {
        var content = read("\"recipeIngredient\":[\"<b>200&nbsp;g</b> d&#39;&oelig;ufs &amp; lait\","
                + "\"&lt;script&gt;alert(1)&lt;/script&gt;sel\","
                + "\"&lt;img src=x onerror=alert(1)&gt;poivre\",\"a &lt; b &unknown; &#0; &#x110000; &#xE9;\"],"
                + "\"recipeInstructions\":[\"<p>Cuire\\u0000 &agrave; feu doux.</p>\"]");

        assertThat(content.ingredients())
                .containsExactly("200 g d'œufs & lait", "alert(1) sel", "poivre", "a < b &unknown; é");
        assertThat(content.steps()).containsExactly("Cuire à feu doux.");
        assertThat(read("\"recipeIngredient\":[\"" + "x".repeat(100_000) + "\"]")
                        .ingredients()
                        .getFirst())
                .hasSize(20_000);
    }

    @Test
    void toleratesRawControlCharactersAndTrailingSemicolons() {
        assertThat(markup.read(script(
                        "{\"@type\":\"https://schema.org/Recipe\",\"name\":\"Tarte\n\tau citron\"," + SOME + "};")))
                .hasValueSatisfying(content -> assertThat(content.name()).isEqualTo("Tarte au citron"));
    }

    @Test
    void searchesAHostileTagInNoTime() {
        String page = "<script type=" + " ".repeat(3 * 1024 * 1024) + "></script>";

        assertThat(assertTimeoutPreemptively(Duration.ofSeconds(5), () -> markup.read(page)))
                .isEmpty();
    }

    @Test
    void findsTheTypeHoweverItIsWritten() {
        String json = ">{\"@type\":\"Recipe\",\"name\":\"Tarte\"," + SOME + "}</script>";
        for (String type : List.of(
                "type=\"application/ld+json\"",
                "type='application/ld+json'",
                "type=application/ld+json",
                "type = \" application/ld+json\"")) {
            assertThat(markup.read("<script " + type + json)).as(type).isPresent();
        }
    }

    @Test
    void refusesLinkedDataOfTooManyTokens() {
        String many = "[" + "[0],".repeat(20_000) + "[0]]";

        assertThat(markup.read(script("{\"@type\":\"Recipe\",\"name\":\"T\"," + SOME + ",\"x\":" + many + "}")))
                .isEmpty();
    }

    @Test
    void stopsReadingOnceTheTimeIsOver() {
        String page = script("{\"@type\":\"Recipe\",\"name\":\"Tarte\"," + SOME + "}");

        assertThatThrownBy(() -> markup.read(page, System.nanoTime() - 1)).isInstanceOf(PageUnreachableException.class);
        assertThat(markup.read(page, System.nanoTime() + 1_000_000_000L)).isPresent();
    }

    @Test
    void keepsNoCharacterThatCannotBeSeen() {
        var content = read("\"recipeIngredient\":[\"2 \u202eoe\u00adufs &#x200B;\",\"\u200d\",\"👩\u200d🍳\"],"
                + "\"recipeInstructions\":[\"Cuire &#x202E;vite.\"]");

        assertThat(content.ingredients()).containsExactly("2 oeufs", "👩\u200d🍳");
        assertThat(content.steps()).containsExactly("Cuire vite.");
        assertThat(markup.read(script("{\"@type\":\"Recipe\",\"name\":\"\u202e\u200b\"," + SOME + "}")))
                .isEmpty();
    }

    @Test
    void readsADurationThatNamesNoYearNorMonth() {
        assertThat(minutes("\"totalTime\":\"P0Y0M0DT0H35M0.000S\"")).isEqualTo(35);
        assertThat(minutes("\"totalTime\":\"P0MT20M\"")).isEqualTo(20);
        assertThat(minutes("\"totalTime\":\"P1M\"")).isNull();
    }

    @Test
    void looksPastAnEmptyRecipeInTheSameScript() {
        String page = script("[{\"@type\":\"Recipe\"},{\"@type\":\"Recipe\",\"name\":\"Tarte\"," + SOME + "}]");

        assertThat(markup.read(page))
                .hasValueSatisfying(content -> assertThat(content.name()).isEqualTo("Tarte"));
    }
}
