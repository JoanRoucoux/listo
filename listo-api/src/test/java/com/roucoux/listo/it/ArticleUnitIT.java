package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.mock.web.MockHttpServletResponse;

class ArticleUnitIT extends ApplicationSupport {

    @LocalServerPort
    int port;

    private final List<EventStream> streams = new ArrayList<>();

    @AfterEach
    void hangUp() {
        streams.forEach(EventStream::close);
    }

    private static <T> T first(MockHttpServletResponse response, String path) throws Exception {
        return Browser.<List<T>>read(response, path).getFirst();
    }

    private static MockHttpServletResponse list(Person person, String store) throws Exception {
        return person.browser().get_("/list?storeId=" + store);
    }

    private MockHttpServletResponse edit(Person person, String article, String body) throws Exception {
        return person.browser().patch_("/articles/" + article, body);
    }

    private static String type(EventStream events) throws Exception {
        return JsonPath.read(events.next().data(), "$.type");
    }

    @Test
    void rewritesTheOpenListsAndLeavesTheFinishedOnesAsTheyWereBought() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String rice = articleId(alex, "Riz");
        add(alex, "Riz", 800);
        take(alex, itemId(alex, "Riz"), true);
        String finished = listId(alex);
        assertThat(alex.browser()
                        .post_("/list/completion", completion(finished))
                        .getStatus())
                .isEqualTo(200);
        String market = Browser.read(alex.browser().get_("/stores"), "$[0].id");
        String halles = Browser.read(alex.browser().post_("/stores", "{\"name\":\"Halles\"}"), "$.id");
        add(alex, "Riz", 600);
        take(sam, itemId(alex, "Riz"), true);
        alex.browser().post_("/list/items?storeId=" + halles, addition(UUID.randomUUID(), rice, 300));
        int marketRevision = Browser.read(list(alex, market), "$.revision");
        int hallesRevision = Browser.read(list(alex, halles), "$.revision");
        EventStream events = EventStream.open(port, sam.browser());
        streams.add(events);

        var edited = edit(alex, rice, "{\"unit\":\"pack\",\"packWord\":\"sachet\"}");

        assertThat(edited.getStatus()).isEqualTo(200);
        assertThat(Browser.<String>read(edited, "$.packWord")).isEqualTo("sachet");
        assertThat(Browser.<Integer>read(edited, "$.usualQuantity")).isEqualTo(1);
        assertThat(type(events)).isEqualTo("catalogue-changed");
        assertThat(type(events)).isEqualTo("list-changed");
        assertThat(type(events)).isEqualTo("list-changed");
        assertThat(ArticleUnitIT.<Integer>first(list(alex, market), "$.items[*].quantity"))
                .isEqualTo(1);
        assertThat(ArticleUnitIT.<String>first(list(alex, market), "$.items[*].takenBy.firstName"))
                .isEqualTo("Sam");
        assertThat(ArticleUnitIT.<Integer>first(list(alex, halles), "$.items[*].quantity"))
                .isEqualTo(1);
        assertThat(Browser.<Integer>read(list(alex, market), "$.revision")).isEqualTo(marketRevision + 1);
        assertThat(Browser.<Integer>read(list(alex, halles), "$.revision")).isEqualTo(hallesRevision + 1);

        for (MockHttpServletResponse past : List.of(
                alex.browser().get_("/lists?storeId=" + market), alex.browser().get_("/lists/" + finished))) {
            assertThat(past.getContentAsString())
                    .contains("\"unit\":\"weight\"", "\"quantity\":800")
                    .doesNotContain("sachet");
        }
    }

    @Test
    void rescalesWhatARecipeBroughtSoThatWithdrawingItRemovesTheLine() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String eggs = articleId(alex, "Œufs");
        var recipe = alex.browser()
                .post_(
                        "/recipes",
                        "{\"name\":\"Omelette\",\"servings\":2,\"labels\":[],\"steps\":[],\"ingredients\":"
                                + "[{\"articleId\":\"%s\",\"measure\":\"piece\",\"amount\":4}]}".formatted(eggs));
        String omelette = Browser.read(recipe, "$.id");
        alex.browser()
                .post_(
                        "/list/additions",
                        ("{\"mutationId\":\"%s\",\"recipes\":[{\"recipeId\":\"%s\",\"servings\":2}],"
                                        + "\"lines\":[{\"articleId\":\"%s\",\"quantity\":4,\"recipeId\":\"%s\"}],"
                                        + "\"skipped\":0}")
                                .formatted(UUID.randomUUID(), omelette, eggs, omelette));

        assertThat(edit(alex, eggs, "{\"unit\":\"weight\"}").getStatus()).isEqualTo(200);

        assertThat(count("select quantity from list_item")).isEqualTo(250);
        assertThat(count("select quantity from list_item_recipe")).isEqualTo(250);
        var withdrawn = alex.browser().delete_("/list/recipes/" + omelette);
        assertThat(withdrawn.getStatus()).isEqualTo(200);
        assertThat(Browser.<List<String>>read(withdrawn, "$.items[*].id")).isEmpty();
    }

    @Test
    void refusesAWordThatDoesNotFitAndTheArticlesOfOthers() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String rice = articleId(alex, "Riz");
        add(alex, "Riz", 800);

        assertThat(edit(alex, rice, "{\"packWord\":\"pot\"}").getStatus()).isEqualTo(400);
        var creation = alex.browser()
                .post_(
                        "/list/items",
                        "{\"mutationId\":\"%s\",\"quantity\":1,\"article\":{\"name\":\"Miso\",\"aisle\":\"grocery\","
                                        .formatted(UUID.randomUUID())
                                + "\"unit\":\"weight\",\"packWord\":\"pot\"}}");
        assertThat(creation.getStatus()).isEqualTo(400);
        assertThat(edit(alex, UUID.randomUUID().toString(), "{\"unit\":\"pack\"}")
                        .getStatus())
                .isEqualTo(404);
        assertThat(count("select count(*) from article where unit = 'weight' and folded_name = 'riz'"))
                .isEqualTo(1);
        assertThat(count("select quantity from list_item")).isEqualTo(800);
    }

    @Test
    void keepsTheWordOfAnArticleCreatedOrBroughtBack() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String body = "{\"mutationId\":\"%s\",\"quantity\":2,\"article\":{\"name\":\"Kombucha\",\"aisle\":\"drinks\","
                + "\"unit\":\"pack\",\"packWord\":\"%s\"}}";

        var added = alex.browser().post_("/list/items", body.formatted(UUID.randomUUID(), "bouteille"));
        assertThat(Browser.<String>read(added, "$.item.packWord")).isEqualTo("bouteille");

        String kombucha = articleId(alex, "Kombucha");
        assertThat(alex.browser().delete_("/articles/" + kombucha).getStatus()).isEqualTo(204);
        assertThat(alex.browser()
                        .delete_("/list/items/" + itemId(alex, "Kombucha"))
                        .getStatus())
                .isEqualTo(200);
        var back = alex.browser().post_("/list/items", body.formatted(UUID.randomUUID(), "pot"));
        assertThat(Browser.<String>read(back, "$.item.articleId")).isEqualTo(kombucha);
        assertThat(Browser.<String>read(back, "$.item.packWord")).isEqualTo("pot");

        var recipe = alex.browser()
                .post_(
                        "/recipes",
                        "{\"name\":\"Bol\",\"servings\":2,\"labels\":[],\"steps\":[],\"ingredients\":[{\"article\":"
                                + "{\"name\":\"Granola\",\"aisle\":\"grocery\",\"unit\":\"pack\",\"packWord\":\"sachet\"},"
                                + "\"measure\":\"pack\",\"amount\":1}]}");
        assertThat(recipe.getStatus()).isEqualTo(201);
        assertThat(Browser.<String>read(recipe, "$.ingredients[0].packWord")).isEqualTo("sachet");
    }
}
