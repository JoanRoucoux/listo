package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import com.jayway.jsonpath.JsonPath;
import com.roucoux.listo.domain.port.out.RecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import jakarta.persistence.EntityManagerFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class RecipesIT extends ApplicationSupport {

    @Autowired
    EntityManagerFactory entityManagers;

    @LocalServerPort
    int port;

    @MockitoSpyBean
    ShoppingListRepositoryPort lists;

    @MockitoSpyBean
    RecipeRepositoryPort recipes;

    private final List<EventStream> streams = new ArrayList<>();

    @AfterEach
    void hangUp() {
        streams.forEach(EventStream::close);
    }

    private static String draft(String name, String... ingredients) {
        return ("{\"name\":\"%s\",\"servings\":4,\"minutes\":20,\"labels\":[\"vegetarian\",\"oven\"],"
                        + "\"sourceUrl\":\"https://example.org/r\",\"ingredients\":[%s],"
                        + "\"steps\":[\"Couper.\",\"Cuire.\"]}")
                .formatted(name, String.join(",", ingredients));
    }

    private static String sent(UUID mutation, String draft) {
        return "{\"mutationId\":\"" + mutation + "\"," + draft.substring(1);
    }

    private static String known(String articleId, String amount) {
        return "{\"articleId\":\"%s\",\"measure\":\"weight\",\"amount\":%s}".formatted(articleId, amount);
    }

    private static String fresh(String name) {
        return "{\"article\":{\"name\":\"%s\",\"aisle\":\"grocery\",\"unit\":\"piece\"},\"measure\":\"piece\"}"
                .formatted(name);
    }

    private static String line(String articleId, int quantity, String recipeId) {
        return "{\"articleId\":\"%s\",\"quantity\":%d%s}"
                .formatted(articleId, quantity, recipeId == null ? "" : ",\"recipeId\":\"" + recipeId + "\"");
    }

    private static String addition(UUID mutation, List<String> recipeIds, String... lines) {
        var named = recipeIds.stream()
                .map(id -> "{\"recipeId\":\"" + id + "\",\"servings\":4}")
                .toList();
        return "{\"mutationId\":\"%s\",\"recipes\":[%s],\"lines\":[%s],\"skipped\":1}"
                .formatted(mutation, String.join(",", named), String.join(",", lines));
    }

    private static String report(UUID mutation) {
        return "{\"mutationId\":\"" + mutation + "\"}";
    }

    private String create(Person person, String name, String... ingredients) throws Exception {
        MockHttpServletResponse created = person.browser().post_("/recipes", draft(name, ingredients));
        assertThat(created.getStatus()).isEqualTo(201);
        return Browser.read(created, "$.id");
    }

    private MockHttpServletResponse bring(Person person, List<String> recipeIds, String... lines) throws Exception {
        MockHttpServletResponse added =
                person.browser().post_("/list/additions", addition(UUID.randomUUID(), recipeIds, lines));
        assertThat(added.getStatus()).isEqualTo(200);
        return added;
    }

    private static List<Integer> quantities(MockHttpServletResponse list, String name) throws Exception {
        return Browser.read(list, "$.items[?(@.name == '" + name + "')].quantity");
    }

    @Test
    void keepsARecipeFromItsCreationToItsRemoval() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String milk = articleId(alex, "Lait");
        EventStream events = EventStream.open(port, sam.browser());
        streams.add(events);

        String recipe = create(alex, "Riz au lait", known(milk, "12.5"), fresh("Vanille"), fresh("lait"));

        var message = events.next().data();
        assertThat(JsonPath.<String>read(message, "$.type")).isEqualTo("recipes-changed");
        assertThat(message).doesNotContain("storeId", "listId", "revision");
        var all = sam.browser().get_("/recipes");
        assertThat(Browser.<List<String>>read(all, "$[0].ingredients[*].name"))
                .containsExactly("Lait", "Vanille", "Lait");
        assertThat(Browser.<Double>read(all, "$[0].ingredients[0].amount")).isEqualTo(12.5);
        assertThat(Browser.<List<String>>read(all, "$[0].labels")).containsExactly("vegetarian", "oven");
        assertThat(Browser.<List<String>>read(all, "$[0].steps")).containsExactly("Couper.", "Cuire.");
        assertThat(Browser.<String>read(all, "$[0].author.firstName")).isEqualTo("Alex");
        assertThat(count("select usual_quantity from article where name = 'Vanille'"))
                .isEqualTo(1);

        var replaced = sam.browser().put_("/recipes/" + recipe, draft("Riz", fresh("Riz"), known(milk, "1")));
        assertThat(replaced.getStatus()).isEqualTo(200);
        assertThat(Browser.<List<String>>read(replaced, "$.ingredients[*].name"))
                .containsExactly("Riz", "Lait");
        assertThat(count("select count(*) from recipe_ingredient")).isEqualTo(2);

        UUID mutation = UUID.randomUUID();
        sam.browser().post_("/recipes/" + recipe + "/cookings", report(mutation));
        var again = sam.browser().post_("/recipes/" + recipe + "/cookings", report(mutation));
        assertThat(Browser.<Integer>read(again, "$.cookedCount")).isEqualTo(1);
        assertThat(Browser.<String>read(again, "$.lastCookedAt")).isNotBlank();

        assertThat(alex.browser().delete_("/recipes/" + recipe).getStatus()).isEqualTo(204);
        assertThat(alex.browser().delete_("/recipes/" + recipe).getStatus()).isEqualTo(204);
        assertThat(Browser.<List<String>>read(sam.browser().get_("/recipes"), "$[*].id"))
                .isEmpty();
        assertThat(count("select count(*) from recipe where removed_at is not null"))
                .isEqualTo(1);
    }

    @Test
    void refusesAScriptAsTheSourceOfARecipe() throws Exception {
        Person alex = founderWithHousehold("Alex");

        var refused = alex.browser()
                .post_("/recipes", draft("A", fresh("Sel")).replace("https://example.org/r", "javascript:alert(1)"));

        assertThat(refused.getStatus()).isEqualTo(400);
        assertThat(count("select count(*) from article where name = 'Sel' and unit = 'piece'"))
                .isZero();
    }

    @Test
    void readsAllTheRecipesInAsManyQueriesAsOne() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        List<Long> queries = new ArrayList<>();

        for (int number = 1; number <= 3; number++) {
            String recipe = create(alex, "R" + number, fresh("A" + number), fresh("B" + number));
            alex.browser().post_("/recipes/" + recipe + "/cookings", report(UUID.randomUUID()));
            statistics.clear();
            assertThat(Browser.<List<String>>read(alex.browser().get_("/recipes"), "$[*].name"))
                    .hasSize(number);
            queries.add(statistics.getPrepareStatementCount());
        }

        assertThat(queries.getFirst()).isPositive();
        assertThat(queries).containsOnly(queries.getFirst());
    }

    @Test
    void bringsChangesWithdrawsAndFinishesWithoutTouchingWhatMembersAdded() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String milk = articleId(alex, "Lait");
        String bread = articleId(alex, "Pain");
        String eggs = articleId(alex, "Œufs");
        String rice = create(alex, "Riz au lait", known(milk, "1"));
        String toast = create(alex, "Pain perdu", known(bread, "1"));
        add(alex, "Lait", 100);

        var added = bring(alex, List.of(rice), line(milk, 50, rice), line(eggs, 3, rice), line(bread, 1, null));
        assertThat(quantities(added, "Lait")).containsExactly(150);
        assertThat(Browser.<List<String>>read(added, "$.recipes[*].name")).containsExactly("Riz au lait");
        assertThat(Browser.<List<List<String>>>read(added, "$.items[?(@.name == 'Lait')].recipeIds"))
                .containsExactly(List.of(rice));
        String eggItem = Browser.<List<String>>read(added, "$.items[?(@.name == 'Œufs')].id")
                .getFirst();

        var more = bring(alex, List.of(rice), line(milk, 80, rice), line(eggs, 6, rice));
        assertThat(quantities(more, "Lait")).containsExactly(180);
        assertThat(Browser.<List<String>>read(more, "$.items[?(@.name == 'Œufs')].id"))
                .containsExactly(eggItem);
        assertThat(Browser.<Integer>read(more, "$.revision")).isEqualTo(Browser.<Integer>read(added, "$.revision") + 1);

        bring(alex, List.of(toast), line(bread, 2, toast));
        var changed = alex.browser().patch_("/list/items/" + eggItem, "{\"quantity\":10}");
        assertThat(Browser.<List<String>>read(changed, "$.item.recipeIds")).containsExactly(rice);

        var withdrawn = alex.browser().delete_("/list/recipes/" + rice);
        assertThat(quantities(withdrawn, "Lait")).containsExactly(100);
        assertThat(quantities(withdrawn, "Œufs")).containsExactly(4);
        assertThat(quantities(withdrawn, "Pain")).containsExactly(3);
        assertThat(Browser.<List<String>>read(withdrawn, "$.recipes[*].name")).containsExactly("Pain perdu");

        bring(alex, List.of(rice), line(milk, 80, rice), line(eggs, 3, rice));
        take(alex, itemId(alex, "Lait"), true);
        var finished = alex.browser().post_("/list/completion", completion(listId(alex)));

        assertThat(Browser.<List<String>>read(finished, "$.items[*].name")).containsExactlyInAnyOrder("Pain", "Œufs");
        assertThat(Browser.<List<String>>read(finished, "$.recipes[*].name"))
                .containsExactlyInAnyOrder("Riz au lait", "Pain perdu");
        assertThat(count("select count(*) from list_recipe")).isEqualTo(4);

        String breadItem = itemId(alex, "Pain");
        assertThat(alex.browser().delete_("/list/items/" + breadItem).getStatus())
                .isEqualTo(200);
        assertThat(count("select count(*) from list_item_recipe where item_id = '" + breadItem + "'"))
                .isZero();
        assertThat(alex.browser().delete_("/list/recipes/" + rice).getStatus()).isEqualTo(200);
        assertThat(quantities(alex.browser().get_("/list"), "Œufs")).containsExactly(4);
        assertThat(count("select count(*) from cupboard_check where skipped = 1"))
                .isEqualTo(4);
    }

    @Test
    void lowersTheSharesWithAQuantityChangedByHand() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String milk = articleId(alex, "Lait");
        String rice = create(alex, "Riz", known(milk, "1"));
        String flan = create(alex, "Flan", known(milk, "1"));
        bring(alex, List.of(rice, flan), line(milk, 3, rice), line(milk, 2, flan));

        alex.browser().patch_("/list/items/" + itemId(alex, "Lait"), "{\"quantity\":3}");
        var withdrawn = alex.browser().delete_("/list/recipes/" + rice);

        assertThat(quantities(withdrawn, "Lait")).containsExactly(1);
        assertThat(Browser.<List<String>>read(withdrawn, "$.recipes[*].name")).containsExactly("Flan");
        assertThat(count("select quantity from list_item_recipe")).isEqualTo(1);
    }

    @Test
    void removesAnItemOfTheRecipeAloneAndForgetsItsLinksForTheOlderWebApp() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String milk = articleId(alex, "Lait");
        String rice = create(alex, "Riz", known(milk, "1"));
        bring(alex, List.of(rice), line(milk, 50, rice));

        jdbc.sql("delete from list_item").update();

        assertThat(count("select count(*) from list_item_recipe")).isZero();
        assertThat(Browser.<List<String>>read(alex.browser().get_("/list"), "$.recipes[*].name"))
                .isEmpty();
    }

    @Test
    void appliesAnAdditionOnceEvenSentTwiceAtOnce() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String milk = articleId(alex, "Lait");
        String rice = create(alex, "Riz", known(milk, "1"));
        String body = addition(UUID.randomUUID(), List.of(rice), line(milk, 50, rice));
        doAnswer(Race.meeting()).when(lists).hasMutation(any(), any());

        var answers = Race.between(
                () -> alex.browser().post_("/list/additions", body),
                () -> sam.browser().post_("/list/additions", body));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactly(200, 200);
        assertThat(count("select quantity from list_item")).isEqualTo(50);
        assertThat(count("select count(*) from cupboard_check")).isEqualTo(1);
    }

    @Test
    void keepsOneRecipeWhenTwoPhonesAddItAtOnce() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String milk = articleId(alex, "Lait");
        String rice = create(alex, "Riz", known(milk, "1"));
        doAnswer(Race.meeting()).when(lists).findItems(any());

        var answers = Race.between(
                () -> alex.browser()
                        .post_("/list/additions", addition(UUID.randomUUID(), List.of(rice), line(milk, 50, rice))),
                () -> sam.browser()
                        .post_("/list/additions", addition(UUID.randomUUID(), List.of(rice), line(milk, 50, rice))));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactly(200, 200);
        assertThat(count("select quantity from list_item")).isEqualTo(50);
        assertThat(count("select quantity from list_item_recipe")).isEqualTo(50);
    }

    @Test
    void createsARecipeSentTwiceAtOnceOnlyOnce() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String body = sent(UUID.randomUUID(), draft("Riz", fresh("Safran")));
        doAnswer(Race.meeting()).when(recipes).findCreatedBy(any(), any());

        var answers = Race.between(
                () -> alex.browser().post_("/recipes", body),
                () -> sam.browser().post_("/recipes", body));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactly(201, 201);
        assertThat(Browser.<String>read(answers.getFirst(), "$.id"))
                .isEqualTo(Browser.<String>read(answers.getLast(), "$.id"));
        assertThat(count("select count(*) from recipe")).isEqualTo(1);
        assertThat(count("select count(*) from article where name = 'Safran'")).isEqualTo(1);
    }

    @Test
    void answersARecipeSentAgainAsItIsNowAndNotAtAllOnceRemoved() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String body = sent(UUID.randomUUID(), draft("Riz", fresh("Riz")));
        String recipe = Browser.read(alex.browser().post_("/recipes", body), "$.id");
        alex.browser().put_("/recipes/" + recipe, sent(UUID.randomUUID(), draft("Riz coco", fresh("Riz"))));

        var again = alex.browser().post_("/recipes", body);

        assertThat(again.getStatus()).isEqualTo(201);
        assertThat(Browser.<String>read(again, "$.id")).isEqualTo(recipe);
        assertThat(Browser.<String>read(again, "$.name")).isEqualTo("Riz coco");

        alex.browser().delete_("/recipes/" + recipe);
        var gone = alex.browser().post_("/recipes", body);

        assertThat(gone.getStatus()).isEqualTo(404);
        assertThat(Browser.<String>read(gone, "$.code")).isEqualTo("recipe-not-found");
        assertThat(count("select count(*) from recipe")).isEqualTo(1);
    }

    @Test
    void countsACookingSentTwiceAtOnce() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String rice = create(alex, "Riz", fresh("Riz"));
        String body = report(UUID.randomUUID());
        doAnswer(Race.meeting()).when(recipes).hasCooking(any(), any());

        var answers = Race.between(
                () -> alex.browser().post_("/recipes/" + rice + "/cookings", body),
                () -> sam.browser().post_("/recipes/" + rice + "/cookings", body));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactly(200, 200);
        assertThat(count("select count(*) from cooking")).isEqualTo(1);
    }

    @Test
    void reachesNothingOfAnotherHousehold() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String milk = articleId(alex, "Lait");
        String rice = create(alex, "Riz", known(milk, "1"));
        bring(alex, List.of(rice), line(milk, 50, rice));
        Person sam = enrol(invitationOf(alex), "Sam");
        UUID household = UUID.randomUUID();
        UUID store = UUID.randomUUID();
        jdbc.sql("insert into household values (?, 'Voisins', now())")
                .param(household)
                .update();
        jdbc.sql("insert into store (id, household_id, name, folded_name, created_at)"
                        + " values (?, ?, 'Halles', 'halles', now())")
                .params(store, household)
                .update();
        jdbc.sql("insert into shopping_list (id, store_id, revision, created_at) values (?, ?, 0, now())")
                .params(UUID.randomUUID(), store)
                .update();
        jdbc.sql("update member set household_id = ? where username = 'Sam'")
                .param(household)
                .update();
        var browser = sam.browser();

        assertThat(Browser.<List<String>>read(browser.get_("/recipes"), "$[*].id"))
                .isEmpty();
        assertThat(browser.put_("/recipes/" + rice, draft("X", fresh("Sel"))).getStatus())
                .isEqualTo(404);
        assertThat(browser.delete_("/recipes/" + rice).getStatus()).isEqualTo(404);
        assertThat(browser.post_("/recipes/" + rice + "/cookings", report(UUID.randomUUID()))
                        .getStatus())
                .isEqualTo(404);
        assertThat(browser.post_("/recipes", draft("X", known(milk, "1"))).getStatus())
                .isEqualTo(404);
        assertThat(browser.post_("/list/additions", addition(UUID.randomUUID(), List.of(rice), line(milk, 1, rice)))
                        .getStatus())
                .isEqualTo(404);
        assertThat(browser.post_("/list/additions", addition(UUID.randomUUID(), List.of(), line(milk, 1, null)))
                        .getStatus())
                .isEqualTo(404);
        assertThat(Browser.<List<String>>read(browser.delete_("/list/recipes/" + rice), "$.items[*].id"))
                .isEmpty();
        assertThat(count("select quantity from list_item")).isEqualTo(50);
        assertThat(count("select count(*) from recipe where removed_at is null"))
                .isEqualTo(1);
    }

    @Test
    void readsNoPageFromTheServerItself() throws Exception {
        Person alex = founderWithHousehold("Alex");

        var refused = alex.browser().post_("/recipes/imports", "{\"url\":\"http://localhost/actuator/health\"}");

        assertThat(refused.getStatus()).isEqualTo(422);
        assertThat(Browser.<String>read(refused, "$.code")).isEqualTo("page-unreachable");
        assertThat(refused.getContentAsString()).doesNotContain("localhost");
    }
}
