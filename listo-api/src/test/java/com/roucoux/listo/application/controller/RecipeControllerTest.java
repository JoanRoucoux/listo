package com.roucoux.listo.application.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.roucoux.listo.domain.exception.business.InvalidRequestException;
import com.roucoux.listo.domain.exception.business.PageUnreachableException;
import com.roucoux.listo.domain.exception.business.PageWithoutRecipeException;
import com.roucoux.listo.domain.exception.business.RecipeLimitException;
import com.roucoux.listo.domain.exception.business.RecipeNotFoundException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ImportedIngredient;
import com.roucoux.listo.domain.model.ImportedRecipe;
import com.roucoux.listo.domain.model.Ingredient;
import com.roucoux.listo.domain.model.IngredientDraft;
import com.roucoux.listo.domain.model.IngredientView;
import com.roucoux.listo.domain.model.ListAddition;
import com.roucoux.listo.domain.model.ListContent;
import com.roucoux.listo.domain.model.ListRecipe;
import com.roucoux.listo.domain.model.Measure;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.NewArticle;
import com.roucoux.listo.domain.model.Recipe;
import com.roucoux.listo.domain.model.RecipeDraft;
import com.roucoux.listo.domain.model.RecipeLabel;
import com.roucoux.listo.domain.model.RecipeView;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.model.Unit;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest
@DirtiesContext
class RecipeControllerTest extends ControllerSupport {

    private static final UUID RECIPE = UUID.fromString("00000000-0000-0000-0000-000000000101");
    private static final UUID ARTICLE = UUID.fromString("00000000-0000-0000-0000-000000000102");
    private static final UUID MUTATION = UUID.fromString("00000000-0000-0000-0000-000000000103");

    private static final String INGREDIENT =
            "{\"articleId\":\"" + ARTICLE + "\",\"measure\":\"volume\",\"amount\":12.5}";

    private static final String DRAFT = "{\"mutationId\":\"" + MUTATION
            + "\",\"name\":\"Flan\",\"servings\":4,\"minutes\":30,\"labels\":[\"oven\"],"
            + "\"sourceUrl\":\"https://example.org\",\"ingredients\":[" + INGREDIENT + ","
            + "{\"article\":{\"name\":\"Vanille\",\"aisle\":\"grocery\",\"unit\":\"piece\"},\"measure\":\"piece\"}],"
            + "\"steps\":[\"Cuire.\"]}";

    private static final RecipeDraft EXPECTED = new RecipeDraft(
            MUTATION,
            "Flan",
            4,
            30,
            List.of(RecipeLabel.OVEN),
            "https://example.org",
            List.of(
                    new IngredientDraft(ARTICLE, null, Measure.VOLUME, BigDecimal.valueOf(12.5)),
                    new IngredientDraft(
                            null, new NewArticle("Vanille", Aisle.GROCERY, Unit.PIECE), Measure.PIECE, null)),
            List.of("Cuire."));

    private ResultActions send(RequestPostProcessor session, String method, String path, String body) throws Exception {
        var request = request(HttpMethod.valueOf(method), path).with(session).with(csrf());
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    private static RecipeView view(Integer minutes, int cooked) {
        Member alex = new Member(ALEX_ID, "Alex", "Alex", null, null, NOW, NOW);
        Article milk = new Article(ARTICLE, UUID.randomUUID(), "Lait", Aisle.FRESH, Unit.PACK, "boîte", 1, 0);
        Ingredient ingredient = new Ingredient(ARTICLE, Measure.VOLUME, new BigDecimal("12.50"));
        Recipe recipe = new Recipe(
                RECIPE,
                UUID.randomUUID(),
                "Flan",
                4,
                minutes,
                List.of(RecipeLabel.VEGETARIAN),
                minutes == null ? null : "https://example.org",
                ALEX_ID,
                NOW,
                List.of(ingredient),
                List.of("Cuire."));
        return new RecipeView(
                recipe, alex, List.of(new IngredientView(ingredient, milk)), cooked, cooked == 0 ? null : NOW);
    }

    @Test
    void showsTheRecipes() throws Exception {
        var session = member();
        when(readingRecipes.recipes(ALEX_ID)).thenReturn(List.of(view(30, 2), view(null, 0)));

        send(session, "GET", "/recipes", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(RECIPE.toString()))
                .andExpect(jsonPath("$[0].name").value("Flan"))
                .andExpect(jsonPath("$[0].servings").value(4))
                .andExpect(jsonPath("$[0].minutes").value(30))
                .andExpect(jsonPath("$[0].labels[0]").value("vegetarian"))
                .andExpect(jsonPath("$[0].sourceUrl").value("https://example.org"))
                .andExpect(jsonPath("$[0].author.firstName").value("Alex"))
                .andExpect(jsonPath("$[0].createdAt").value("2026-12-22T10:00:00Z"))
                .andExpect(jsonPath("$[0].ingredients[0].articleId").value(ARTICLE.toString()))
                .andExpect(jsonPath("$[0].ingredients[0].name").value("Lait"))
                .andExpect(jsonPath("$[0].ingredients[0].aisle").value("fresh"))
                .andExpect(jsonPath("$[0].ingredients[0].unit").value("pack"))
                .andExpect(jsonPath("$[0].ingredients[0].packWord").value("boîte"))
                .andExpect(jsonPath("$[0].ingredients[0].measure").value("volume"))
                .andExpect(jsonPath("$[0].ingredients[0].amount").value(12.5))
                .andExpect(jsonPath("$[0].steps[0]").value("Cuire."))
                .andExpect(jsonPath("$[0].cookedCount").value(2))
                .andExpect(jsonPath("$[0].lastCookedAt").value("2026-12-22T10:00:00Z"))
                .andExpect(jsonPath("$[1].minutes").doesNotExist())
                .andExpect(jsonPath("$[1].sourceUrl").doesNotExist())
                .andExpect(jsonPath("$[1].lastCookedAt").doesNotExist());
    }

    @Test
    void writesAndRemovesARecipe() throws Exception {
        var session = member();
        when(creatingRecipes.create(ALEX_ID, EXPECTED)).thenReturn(view(30, 0));
        when(updatingRecipes.update(ALEX_ID, RECIPE, EXPECTED)).thenReturn(view(30, 0));

        send(session, "POST", "/recipes", DRAFT)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Flan"));
        send(session, "PUT", "/recipes/" + RECIPE, DRAFT)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Flan"));
        send(session, "DELETE", "/recipes/" + RECIPE, null).andExpect(status().isNoContent());
        verify(removingRecipes).removeRecipe(ALEX_ID, RECIPE);
    }

    @Test
    void saysThatARecipeWasCooked() throws Exception {
        var session = member();
        when(cooking.cook(ALEX_ID, RECIPE, MUTATION, null)).thenReturn(view(30, 1));

        send(session, "POST", "/recipes/" + RECIPE + "/cookings", "{\"mutationId\":\"" + MUTATION + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cookedCount").value(1));
    }

    @Test
    void saysWhichPlannedMealWasCooked() throws Exception {
        var session = member();
        UUID meal = UUID.fromString("00000000-0000-0000-0000-000000000104");
        when(cooking.cook(ALEX_ID, RECIPE, MUTATION, meal)).thenReturn(view(30, 1));

        send(
                        session,
                        "POST",
                        "/recipes/" + RECIPE + "/cookings",
                        "{\"mutationId\":\"" + MUTATION + "\",\"mealId\":\"" + meal + "\"}")
                .andExpect(status().isOk());

        verify(cooking).cook(ALEX_ID, RECIPE, MUTATION, meal);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{}",
                "{\"name\":\"A\",\"servings\":4.5,\"labels\":[],\"ingredients\":[{\"articleId\":"
                        + "\"00000000-0000-0000-0000-000000000102\",\"measure\":\"piece\"}],\"steps\":[]}",
                "{\"name\":\"A\",\"servings\":0,\"labels\":[],\"ingredients\":[],\"steps\":[]}",
                "{\"name\":\"A\",\"servings\":1,\"labels\":[],\"ingredients\":[],\"steps\":[]}",
                "{\"name\":\"A\",\"servings\":1,\"labels\":[],\"ingredients\":[null],\"steps\":[]}",
                "{\"name\":\"A\",\"servings\":1,\"labels\":[null],\"ingredients\":[{\"articleId\":"
                        + "\"00000000-0000-0000-0000-000000000102\",\"measure\":\"piece\"}],\"steps\":[]}",
                "{\"name\":\"A\",\"servings\":1,\"labels\":[],\"ingredients\":[{\"articleId\":"
                        + "\"00000000-0000-0000-0000-000000000102\",\"measure\":\"piece\"}],\"steps\":[null]}",
                "{\"name\":\"A\",\"servings\":1,\"labels\":[],\"ingredients\":[{\"articleId\":"
                        + "\"00000000-0000-0000-0000-000000000102\",\"measure\":\"piece\"}],\"steps\":[\" \"]}",
                "{\"name\":\"A\",\"servings\":1,\"labels\":[],\"ingredients\":[{\"measure\":\"piece\"}],\"steps\":[]}",
                "{\"name\":\"A\",\"servings\":1,\"labels\":[],\"ingredients\":[{\"articleId\":"
                        + "\"00000000-0000-0000-0000-000000000102\",\"measure\":\"piece\",\"amount\":100000}],"
                        + "\"steps\":[]}",
                "{\"name\":\"A\",\"servings\":21,\"labels\":[],\"ingredients\":[{\"articleId\":"
                        + "\"00000000-0000-0000-0000-000000000102\",\"measure\":\"piece\"}],\"steps\":[]}"
            })
    void refusesARecipeThatIsNotValid(String body) throws Exception {
        send(member(), "POST", "/recipes", body).andExpect(status().isBadRequest());
        verifyNoInteractions(creatingRecipes);
    }

    @Test
    void wordsItsRefusals() throws Exception {
        var session = member();
        when(creatingRecipes.create(any(), any()))
                .thenThrow(new RecipeLimitException())
                .thenThrow(new InvalidRequestException());
        when(cooking.cook(any(), any(), any(), any())).thenThrow(new RecipeNotFoundException());

        send(session, "POST", "/recipes", DRAFT)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("recipe-limit"));
        send(session, "POST", "/recipes", DRAFT).andExpect(status().isBadRequest());
        send(session, "POST", "/recipes/" + RECIPE + "/cookings", "{\"mutationId\":\"" + MUTATION + "\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("recipe-not-found"));
    }

    @Test
    void showsWhatAnImportedPageSays() throws Exception {
        var session = member();
        when(importing.importRecipe(ALEX_ID, "https://example.org/r"))
                .thenReturn(new ImportedRecipe(
                        "Riz",
                        "example.org",
                        "https://example.org/r",
                        4,
                        20,
                        List.of(
                                new ImportedIngredient(
                                        "Riz",
                                        ARTICLE,
                                        Aisle.GROCERY,
                                        Unit.WEIGHT,
                                        Measure.WEIGHT,
                                        BigDecimal.TEN,
                                        null),
                                new ImportedIngredient("Vin", null, null, Unit.VOLUME, Measure.VOLUME, null, null),
                                new ImportedIngredient("Pois", null, null, Unit.PACK, Measure.PACK, null, "boîte")),
                        List.of("Cuire.")));

        send(session, "POST", "/recipes/imports", "{\"url\":\"https://example.org/r\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Riz"))
                .andExpect(jsonPath("$.site").value("example.org"))
                .andExpect(jsonPath("$.sourceUrl").value("https://example.org/r"))
                .andExpect(jsonPath("$.servings").value(4))
                .andExpect(jsonPath("$.minutes").value(20))
                .andExpect(jsonPath("$.ingredients[0].articleId").value(ARTICLE.toString()))
                .andExpect(jsonPath("$.ingredients[0].aisle").value("grocery"))
                .andExpect(jsonPath("$.ingredients[0].amount").value(10.0))
                .andExpect(jsonPath("$.ingredients[1].articleId").doesNotExist())
                .andExpect(jsonPath("$.ingredients[1].aisle").doesNotExist())
                .andExpect(jsonPath("$.ingredients[1].amount").doesNotExist())
                .andExpect(jsonPath("$.ingredients[1].packWord").doesNotExist())
                .andExpect(jsonPath("$.ingredients[2].packWord").value("boîte"))
                .andExpect(jsonPath("$.steps[0]").value("Cuire."));
    }

    @Test
    void refusesAPageAndThenSlowsAMemberDown() throws Exception {
        var session = member();
        when(importing.importRecipe(any(), any()))
                .thenThrow(new PageUnreachableException())
                .thenThrow(new PageWithoutRecipeException());
        String body = "{\"url\":\"https://example.org\"}";

        send(session, "POST", "/recipes/imports", body)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("page-unreachable"));
        send(session, "POST", "/recipes/imports", body)
                .andExpect(jsonPath("$.code").value("page-without-recipe"));
        for (int attempt = 3; attempt <= 20; attempt++) {
            send(session, "POST", "/recipes/imports", body);
        }
        send(session, "POST", "/recipes/imports", body)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void addsToTheListAndWithdraws() throws Exception {
        var session = member();
        ShoppingList list = new ShoppingList(RECIPE, ARTICLE, 2, NOW, null, null, null, null, null);
        ListContent content = new ListContent(list, true, List.of(), List.of(new ListRecipe(RECIPE, "Flan", 6, NOW)));
        ListAddition addition = new ListAddition(
                MUTATION,
                List.of(new ListAddition.Servings(RECIPE, 6)),
                List.of(new ListAddition.Line(ARTICLE, 2, RECIPE), new ListAddition.Line(ARTICLE, 1, null)),
                3);
        when(addingSeveral.addToList(ALEX_ID, ARTICLE, addition)).thenReturn(content);
        when(withdrawing.withdraw(ALEX_ID, null, RECIPE)).thenReturn(content);

        send(
                        session,
                        "POST",
                        "/list/additions?storeId=" + ARTICLE,
                        "{\"mutationId\":\"" + MUTATION + "\",\"recipes\":[{\"recipeId\":\"" + RECIPE
                                + "\",\"servings\":6}],\"lines\":[{\"articleId\":\"" + ARTICLE
                                + "\",\"quantity\":2,\"recipeId\":\"" + RECIPE + "\"},{\"articleId\":\"" + ARTICLE
                                + "\",\"quantity\":1}],\"skipped\":3}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recipes[0].recipeId").value(RECIPE.toString()))
                .andExpect(jsonPath("$.recipes[0].name").value("Flan"))
                .andExpect(jsonPath("$.recipes[0].servings").value(6));
        send(session, "DELETE", "/list/recipes/" + RECIPE, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(2));
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "{}",
                "{\"mutationId\":\"00000000-0000-0000-0000-000000000103\",\"recipes\":[],\"lines\":[],\"skipped\":0}",
                "{\"mutationId\":\"00000000-0000-0000-0000-000000000103\",\"recipes\":[null],\"lines\":[{\"articleId\":"
                        + "\"00000000-0000-0000-0000-000000000102\",\"quantity\":1}],\"skipped\":0}",
                "{\"mutationId\":\"00000000-0000-0000-0000-000000000103\",\"recipes\":[],\"lines\":[null],\"skipped\":0}"
            })
    void refusesAnAdditionThatIsNotValid(String body) throws Exception {
        send(member(), "POST", "/list/additions", body).andExpect(status().isBadRequest());
        verifyNoInteractions(addingSeveral);
    }
}
