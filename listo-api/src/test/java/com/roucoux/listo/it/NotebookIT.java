package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManagerFactory;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class NotebookIT extends ApplicationSupport {

    private static final LocalDate MONDAY =
            LocalDate.now(ZoneId.of("Europe/Paris")).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

    @Autowired
    EntityManagerFactory entityManagers;

    private String recipe(Person person, String name, String source) throws Exception {
        var created = person.browser().post_("/recipes", draft(person, name, source));
        assertThat(created.getStatus()).isEqualTo(201);
        return Browser.read(created, "$.id");
    }

    private String draft(Person person, String name, String source) throws Exception {
        String from = source == null ? "" : "\"sourceUrl\":\"" + source + "\",";
        return ("{\"name\":\"%s\",\"servings\":4,\"labels\":[],%s\"ingredients\":[{\"articleId\":\"%s\","
                        + "\"measure\":\"piece\"}],\"steps\":[]}")
                .formatted(name, from, articleId(person, "Lait"));
    }

    private String planned(Person person, String recipe, LocalDate day, String slot) throws Exception {
        var menu = person.browser()
                .post_(
                        "/menu/meals",
                        "{\"mutationId\":\"%s\",\"recipeId\":\"%s\",\"day\":\"%s\",\"slot\":\"%s\",\"meals\":1}"
                                .formatted(UUID.randomUUID(), recipe, day, slot));
        assertThat(menu.getStatus()).isEqualTo(200);
        List<String> ids = Browser.read(menu, "$.meals[?(@.day == '" + day + "' && @.slot == '" + slot + "')].id");
        return ids.getFirst();
    }

    private static MockHttpServletResponse notebook(Person person) throws Exception {
        var response = person.browser().get_("/notebook");
        assertThat(response.getStatus()).isEqualTo(200);
        return response;
    }

    private static String earnedAt(MockHttpServletResponse notebook, String code) throws Exception {
        List<String> found = Browser.read(notebook, "$.stickers[?(@.code == '" + code + "')].earnedAt");
        return found.isEmpty() ? null : found.getFirst();
    }

    private static int progress(MockHttpServletResponse notebook, String code) throws Exception {
        List<Integer> found = Browser.read(notebook, "$.stickers[?(@.code == '" + code + "')].progress");
        return found.getFirst();
    }

    @Test
    void collectsTheStickersOfAHouseholdFromWhatItDid() throws Exception {
        Person alex = founderWithHousehold("Alex");
        var empty = notebook(alex);
        assertThat(Browser.<List<String>>read(empty, "$.stickers[*].code"))
                .hasSize(24)
                .startsWith("first-list", "together")
                .endsWith("full-menu", "as-a-team");
        assertThat(progress(empty, "together")).isEqualTo(1);
        Person sam = enrol(invitationOf(alex), "Sam");
        String soup = recipe(alex, "Soupe", "https://example.org/soupe");

        add(alex, "Pain", 1);
        take(sam, itemId(alex, "Pain"), true);
        String list = listId(alex);
        alex.browser().post_("/list/completion", completion(list));
        String meal = planned(alex, soup, MONDAY, "noon");
        var cooked = sam.browser()
                .post_(
                        "/recipes/" + soup + "/cookings",
                        "{\"mutationId\":\"" + UUID.randomUUID() + "\",\"mealId\":\"" + meal + "\"}");

        var notebook = notebook(sam);
        assertThat(Browser.<Integer>read(notebook, "$.streak")).isEqualTo(1);
        assertThat(Browser.<Boolean>read(notebook, "$.weekListDone")).isTrue();
        assertThat(Browser.<Boolean>read(notebook, "$.weekMenuDone")).isTrue();
        assertThat(earnedAt(notebook, "first-list"))
                .isEqualTo(Browser.<String>read(alex.browser().get_("/lists/" + list), "$.finishedAt"));
        assertThat(earnedAt(notebook, "menu-kept")).isEqualTo(Browser.<String>read(cooked, "$.lastCookedAt"));
        assertThat(earnedAt(notebook, "together")).isNotNull();
        assertThat(earnedAt(notebook, "nothing-forgotten")).isNull();
        assertThat(progress(notebook, "five-weeks")).isEqualTo(1);
        assertThat(notebook.getContentAsString()).doesNotContain("Alex", "Sam");

        String firstImport = earnedAt(notebook, "first-import");
        assertThat(firstImport).isNotNull();
        assertThat(alex.browser()
                        .put_("/recipes/" + soup, draft(alex, "Soupe", null))
                        .getStatus())
                .isEqualTo(200);
        assertThat(alex.browser().delete_("/recipes/" + soup).getStatus()).isEqualTo(204);
        assertThat(alex.browser().delete_("/menu/meals/" + meal).getStatus()).isEqualTo(204);
        var later = notebook(alex);
        assertThat(earnedAt(later, "first-import")).isEqualTo(firstImport);
        assertThat(earnedAt(later, "menu-kept")).isEqualTo(earnedAt(notebook, "menu-kept"));
    }

    @Test
    void remembersTheStretchThatFilledTheWeekAndTheFirstChangeOfOrder() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String soup = recipe(alex, "Soupe", null);
        String meal = null;
        for (int day = 0; day < 6; day++) {
            meal = planned(alex, soup, MONDAY.plusDays(day), "evening");
        }
        assertThat(alex.browser().patch_("/menu/meals/" + meal, "{\"meals\":2}").getStatus())
                .isEqualTo(200);
        String full = earnedAt(notebook(alex), "full-menu");
        assertThat(full).isNotNull();
        alex.browser().patch_("/menu/meals/" + meal, "{\"meals\":1}");

        assertThat(earnedAt(notebook(alex), "full-menu")).isEqualTo(full);
        assertThat(count("select count(*) from meal where removed_at is null")).isEqualTo(6);
        assertThat(Browser.<List<Object>>read(alex.browser().get_("/menu?week=" + MONDAY), "$.meals"))
                .hasSize(6);

        assertThat(earnedAt(notebook(alex), "well-ordered")).isNull();
        alex.browser().put_("/store/aisles", "{\"aisles\":[\"fresh\",\"bakery\"]}");
        String ordered = earnedAt(notebook(alex), "well-ordered");
        assertThat(ordered).isNotNull();
        alex.browser().put_("/store/aisles", "{\"aisles\":[\"bakery\",\"fresh\"]}");
        assertThat(earnedAt(notebook(alex), "well-ordered")).isEqualTo(ordered);
    }

    @Test
    void readsFiveHundredListsInAsManyQueriesAsTwo() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String soup = recipe(alex, "Soupe", null);
        planned(alex, soup, MONDAY, "noon");
        for (int number = 0; number < 2; number++) {
            add(alex, "Pain", 1);
            take(alex, itemId(alex, "Pain"), true);
            alex.browser().post_("/list/completion", completion(listId(alex)));
        }
        long few = queries(alex);

        jdbc.sql("insert into shopping_list (id, store_id, revision, created_at, started_at, finished_at, carried,"
                        + " carried_again)"
                        + " select gen_random_uuid(), s.id, 1, now() - n * interval '1 day',"
                        + " now() - n * interval '1 day', now() - n * interval '1 day' + interval '12 minutes', 0, 0"
                        + " from store s, generate_series(1, 498) n")
                .update();
        jdbc.sql("insert into list_item (id, list_id, article_id, quantity, added_by, added_at, taken_by, taken_at)"
                        + " select gen_random_uuid(), l.id, a.id, 1, m.id, l.created_at, m.id, l.created_at"
                        + " from shopping_list l, member m,"
                        + " (select id from article order by uses desc, folded_name limit 8) a"
                        + " where l.finished_at < now() - interval '1 hour'")
                .update();
        jdbc.sql("insert into meal (id, household_id, recipe_id, day, slot, meals, mutation_id, planned_at, cooked_at)"
                        + " select gen_random_uuid(), r.household_id, r.id, current_date - n, 'evening', 1,"
                        + " gen_random_uuid(), now() - (n + 1) * interval '1 day', now() - n * interval '1 day'"
                        + " from recipe r, generate_series(8, 505) n")
                .update();
        jdbc.sql("insert into cooking (id, household_id, recipe_id, cooked_by, cooked_at, mutation_id)"
                        + " select gen_random_uuid(), r.household_id, r.id, r.author,"
                        + " now() - n * interval '1 day', gen_random_uuid()"
                        + " from recipe r, generate_series(1, 498) n")
                .update();
        jdbc.sql("insert into recipe (id, household_id, name, servings, labels, author, created_at)"
                        + " select gen_random_uuid(), r.household_id, 'Recette ' || n, 4, '', r.author, r.created_at"
                        + " from recipe r, generate_series(1, 200) n")
                .update();
        jdbc.sql("analyze").update();

        assertThat(count("select count(*) from recipe")).isEqualTo(201);
        assertThat(count("select count(*) from shopping_list where finished_at is not null"))
                .isEqualTo(500);
        assertThat(queries(alex)).isEqualTo(few).isBetween(1L, 12L);
        var notebook = notebook(alex);
        assertThat(earnedAt(notebook, "fifty-lists")).isNotNull();
        assertThat(earnedAt(notebook, "ten-weeks")).isNotNull();
        assertThat(earnedAt(notebook, "express")).isNotNull();
    }

    private long queries(Person person) throws Exception {
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        notebook(person);
        return statistics.getPrepareStatementCount();
    }

    @Test
    void showsNothingOfAnotherHousehold() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String soup = recipe(alex, "Soupe", "https://example.org/soupe");
        planned(alex, soup, MONDAY, "noon");
        add(alex, "Pain", 1);
        alex.browser().post_("/list/completion", completion(listId(alex)));
        Person sam = enrol(invitationOf(alex), "Sam");
        UUID household = UUID.randomUUID();
        jdbc.sql("insert into household values (?, 'Voisins', now())")
                .param(household)
                .update();
        jdbc.sql("update member set household_id = ? where username = 'Sam'")
                .param(household)
                .update();

        var notebook = notebook(sam);
        assertThat(Browser.<List<String>>read(notebook, "$.stickers[?(@.earnedAt)].code"))
                .isEmpty();
        assertThat(progress(notebook, "full-menu")).isZero();
        assertThat(progress(notebook, "twenty-recipes")).isZero();
        assertThat(Browser.<Boolean>read(notebook, "$.weekListDone")).isFalse();
        assertThat(browser().get_("/notebook").getStatus()).isEqualTo(401);
    }
}
