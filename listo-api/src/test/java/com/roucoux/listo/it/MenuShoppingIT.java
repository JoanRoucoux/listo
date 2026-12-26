package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManagerFactory;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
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

@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class MenuShoppingIT extends ApplicationSupport {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Europe/Paris"));

    private static final LocalDate MONDAY = TODAY.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

    @LocalServerPort
    int port;

    @Autowired
    EntityManagerFactory entityManagers;

    private final List<EventStream> streams = new ArrayList<>();

    @AfterEach
    void hangUp() {
        streams.forEach(EventStream::close);
    }

    private String recipe(Person person, String name) throws Exception {
        var created = person.browser()
                .post_(
                        "/recipes",
                        ("{\"name\":\"%s\",\"servings\":4,\"labels\":[],\"ingredients\":[{\"articleId\":\"%s\","
                                        + "\"measure\":\"piece\"}],\"steps\":[]}")
                                .formatted(name, articleId(person, "Lait")));
        return Browser.read(created, "$.id");
    }

    private MockHttpServletResponse list(Person person, String store, String recipe) throws Exception {
        String query = store == null ? "" : "?storeId=" + store;
        return person.browser()
                .post_(
                        "/list/additions" + query,
                        ("{\"mutationId\":\"%s\",\"recipes\":[{\"recipeId\":\"%s\",\"servings\":4}],"
                                        + "\"lines\":[{\"articleId\":\"%s\",\"quantity\":50,\"recipeId\":\"%s\"}],"
                                        + "\"skipped\":0}")
                                .formatted(UUID.randomUUID(), recipe, articleId(person, "Lait"), recipe));
    }

    private void buy(Person person) throws Exception {
        take(person, itemId(person, "Lait"), true);
        assertThat(person.browser()
                        .post_("/list/completion", completion(listId(person)))
                        .getStatus())
                .isEqualTo(200);
    }

    private static MockHttpServletResponse plan(Person person, String recipe, LocalDate day, String slot)
            throws Exception {
        return person.browser()
                .post_(
                        "/menu/meals",
                        "{\"mutationId\":\"%s\",\"recipeId\":\"%s\",\"day\":\"%s\",\"slot\":\"%s\",\"meals\":1}"
                                .formatted(UUID.randomUUID(), recipe, day, slot));
    }

    private static MockHttpServletResponse menu(Person person, LocalDate week) throws Exception {
        return person.browser().get_("/menu?week=" + week);
    }

    private static List<String> shopping(MockHttpServletResponse menu, LocalDate day, String slot) throws Exception {
        return Browser.read(menu, "$.meals[?(@.day == '" + day + "' && @.slot == '" + slot + "')].shopping");
    }

    private static List<String> unplanned(MockHttpServletResponse menu) throws Exception {
        List<String> names = Browser.read(menu, "$.unplanned[*].name");
        List<String> stages = Browser.read(menu, "$.unplanned[*].shopping");
        List<String> found = new ArrayList<>();
        for (int index = 0; index < names.size(); index++) {
            found.add(names.get(index) + " " + stages.get(index));
        }
        return found;
    }

    private static String type(EventStream events) throws Exception {
        return JsonPath.read(events.next().data(), "$.type");
    }

    @Test
    void followsARecipeFromTheListOfAnotherStoreToTheTable() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String soup = recipe(alex, "Soupe");
        plan(alex, soup, TODAY, "noon");
        String halles = Browser.read(alex.browser().post_("/stores", "{\"name\":\"Halles\"}"), "$.id");
        assertThat(shopping(menu(alex, MONDAY), TODAY, "noon")).isEmpty();

        assertThat(list(alex, halles, soup).getStatus()).isEqualTo(200);
        assertThat(shopping(menu(alex, MONDAY), TODAY, "noon")).containsExactly("listed");

        assertThat(alex.browser()
                        .delete_("/list/recipes/" + soup + "?storeId=" + halles)
                        .getStatus())
                .isEqualTo(200);
        list(alex, null, soup);
        buy(alex);
        assertThat(shopping(menu(alex, MONDAY), TODAY, "noon")).containsExactly("bought");

        plan(alex, soup, TODAY, "evening");
        plan(alex, soup, MONDAY.plusWeeks(1), "noon");
        assertThat(shopping(menu(alex, MONDAY), TODAY, "noon")).containsExactly("bought");
        assertThat(shopping(menu(alex, MONDAY), TODAY, "evening")).isEmpty();
        assertThat(shopping(menu(alex, MONDAY.plusWeeks(1)), MONDAY.plusWeeks(1), "noon"))
                .isEmpty();

        assertThat(alex.browser()
                        .post_("/recipes/" + soup + "/cookings", "{\"mutationId\":\"" + UUID.randomUUID() + "\"}")
                        .getStatus())
                .isEqualTo(200);
        var cooked = menu(alex, MONDAY);
        assertThat(Browser.<List<String>>read(cooked, "$.meals[?(@.cookedAt)].shopping"))
                .isEmpty();
        assertThat(unplanned(cooked)).isEmpty();
    }

    @Test
    void showsTheRecipesShoppedForWithoutAMeal() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String tart = recipe(alex, "Épinards en tarte");
        String soup = recipe(alex, "Soupe");
        String rice = recipe(alex, "Riz");
        list(alex, null, tart);
        buy(alex);
        list(alex, null, soup);
        list(alex, null, rice);
        plan(alex, rice, TODAY.plusWeeks(2), "noon");

        assertThat(unplanned(menu(alex, MONDAY))).containsExactly("Épinards en tarte bought", "Soupe listed");
        assertThat(unplanned(menu(alex, MONDAY.plusWeeks(1)))).isEmpty();
        var planned = plan(alex, soup, TODAY, "noon");
        assertThat(unplanned(planned)).containsExactly("Épinards en tarte bought");
    }

    @Test
    void tellsTheHouseholdOnceWhenTheStageOfARecipeChanges() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String soup = recipe(alex, "Soupe");
        EventStream events = EventStream.open(port, sam.browser());
        streams.add(events);

        list(alex, null, soup);
        assertThat(type(events)).isEqualTo("list-changed");
        assertThat(type(events)).isEqualTo("menu-changed");

        list(alex, null, soup);
        assertThat(alex.browser().delete_("/list/recipes/" + soup).getStatus()).isEqualTo(200);
        assertThat(type(events)).isEqualTo("list-changed");
        assertThat(type(events)).isEqualTo("menu-changed");

        list(alex, null, soup);
        assertThat(type(events)).isEqualTo("list-changed");
        assertThat(type(events)).isEqualTo("menu-changed");
        alex.browser().post_("/list/completion", completion(listId(alex)));
        assertThat(type(events)).isEqualTo("list-finished");
        assertThat(type(events)).isEqualTo("menu-changed");
    }

    @Test
    void tellsTheHouseholdWhenARemovedStoreHeldRecipes() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String soup = recipe(alex, "Soupe");
        String halles = Browser.read(alex.browser().post_("/stores", "{\"name\":\"Halles\"}"), "$.id");
        list(alex, halles, soup);
        EventStream events = EventStream.open(port, sam.browser());
        streams.add(events);

        assertThat(alex.browser().delete_("/stores/" + halles).getStatus()).isEqualTo(204);

        assertThat(type(events)).isEqualTo("store-changed");
        assertThat(type(events)).isEqualTo("menu-changed");
        assertThat(unplanned(menu(alex, MONDAY))).isEmpty();
    }

    @Test
    void readsAMenuWithAsManyQueriesForOneRecipeAsForMany() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String first = recipe(alex, "Soupe");
        plan(alex, first, TODAY, "noon");
        list(alex, null, first);
        buy(alex);
        long one = queries(alex);

        for (String name : List.of("Riz", "Tarte", "Gratin")) {
            list(alex, null, recipe(alex, name));
        }
        buy(alex);
        for (String name : List.of("Curry", "Flan", "Salade")) {
            list(alex, null, recipe(alex, name));
        }

        assertThat(queries(alex)).isEqualTo(one);
    }

    private long queries(Person person) throws Exception {
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        assertThat(menu(person, MONDAY).getStatus()).isEqualTo(200);
        return statistics.getPrepareStatementCount();
    }
}
