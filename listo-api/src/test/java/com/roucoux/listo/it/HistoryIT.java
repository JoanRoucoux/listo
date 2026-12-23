package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class HistoryIT extends ApplicationSupport {

    @Autowired
    EntityManagerFactory entityManagers;

    private String finish(Person person, String... forgotten) throws Exception {
        String list = listId(person);
        assertThat(person.browser()
                        .post_("/list/completion", completion(list, forgotten))
                        .getStatus())
                .isEqualTo(200);
        return list;
    }

    private String bought(Person person, String... names) throws Exception {
        for (String name : names) {
            add(person, name, 2);
            take(person, itemId(person, name), true);
        }
        return finish(person);
    }

    private static List<String> names(MockHttpServletResponse response, String path) throws Exception {
        return Browser.read(response, path);
    }

    @Test
    void looksBackOnTheListsOfAStore() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String milk = articleId(alex, "Lait");
        var recipe = alex.browser()
                .post_(
                        "/recipes",
                        "{\"name\":\"Flan\",\"servings\":4,\"labels\":[],\"ingredients\":[{\"articleId\":\"%s\","
                                        .formatted(milk)
                                + "\"measure\":\"volume\",\"amount\":1}],\"steps\":[]}");
        String flan = Browser.read(recipe, "$.id");
        alex.browser()
                .post_(
                        "/list/additions",
                        "{\"mutationId\":\"%s\",\"recipes\":[{\"recipeId\":\"%s\",\"servings\":4}],"
                                        .formatted(UUID.randomUUID(), flan)
                                + "\"lines\":[{\"articleId\":\"%s\",\"quantity\":50,\"recipeId\":\"%s\"}],\"skipped\":0}"
                                        .formatted(milk, flan));
        take(sam, itemId(alex, "Lait"), true);
        add(alex, "Pain", 1);
        add(alex, "Œufs", 6);
        jdbc.sql("update shopping_list set started_at = now() - interval '12 minutes' where finished_at is null")
                .update();
        String first = finish(alex, itemId(alex, "Œufs"));

        var recap = sam.browser().get_("/lists/" + first);
        assertThat(recap.getStatus()).isEqualTo(200);
        assertThat(Browser.<Integer>read(recap, "$.minutes")).isEqualTo(12);
        assertThat(Browser.<Integer>read(recap, "$.carried")).isEqualTo(1);
        assertThat(Browser.<Integer>read(recap, "$.completeRecipes")).isEqualTo(1);
        assertThat(recap.getContentAsString()).doesNotContain("recordMinutes", "Alex", "Sam", "takenBy");
        assertThat(names(recap, "$.items[*].name")).containsExactly("Lait");
        assertThat(count("select carried from list_item where taken_at is null and carried > 0"))
                .isEqualTo(1);

        String second = bought(alex, "Pain", "Lait", "Riz", "Œufs", "Beurre");
        var past = sam.browser().get_("/lists");
        assertThat(names(past, "$[*].id")).containsExactly(second, first);
        assertThat(names(past, "$[0].items[*].name"))
                .containsExactlyInAnyOrder("Pain", "Lait", "Riz", "Œufs", "Beurre");
        assertThat(sam.browser().get_("/lists/" + second).getContentAsString())
                .doesNotContain("minutes", "recordMinutes", "Minutes");
        assertThat(names(sam.browser().get_("/articles/usual"), "$[*].name")).containsExactly("Lait");

        String store = Browser.read(alex.browser().get_("/stores"), "$[0].id");
        alex.browser().post_("/stores", "{\"name\":\"Halles\"}");
        assertThat(alex.browser().delete_("/stores/" + store).getStatus()).isEqualTo(204);
        for (String path : List.of("/lists?storeId=" + store, "/articles/usual?storeId=" + store)) {
            var removed = alex.browser().get_(path);
            assertThat(removed.getStatus()).isEqualTo(404);
            assertThat(Browser.<String>read(removed, "$.code")).isEqualTo("store-not-found");
        }
        assertThat(alex.browser().get_("/lists/" + first).getStatus()).isEqualTo(200);
        assertThat(names(alex.browser().get_("/lists"), "$[*].id")).isEmpty();
        var active = alex.browser().get_("/lists/" + listId(alex));
        assertThat(active.getStatus()).isEqualTo(404);
        assertThat(Browser.<String>read(active, "$.code")).isEqualTo("list-not-found");
    }

    @Test
    void readsFiveHundredListsInAsManyQueriesAsTwo() throws Exception {
        Person alex = founderWithHousehold("Alex");
        bought(alex, "Pain", "Lait", "Riz", "Œufs", "Beurre");
        String latest = bought(alex, "Pain", "Lait", "Riz", "Œufs", "Beurre");
        List<String> paths = List.of("/lists", "/lists/" + latest, "/articles/usual");
        List<Long> few = paths.stream().map(path -> queries(alex, path)).toList();

        jdbc.sql("insert into shopping_list (id, store_id, revision, created_at, started_at, finished_at, carried)"
                        + " select gen_random_uuid(), s.id, 1, now() - n * interval '1 day',"
                        + " now() - n * interval '1 day', now() - n * interval '1 day' + interval '20 minutes', 0"
                        + " from store s, generate_series(1, 498) n")
                .update();
        jdbc.sql("insert into list_item (id, list_id, article_id, quantity, added_by, added_at, taken_by, taken_at)"
                        + " select gen_random_uuid(), l.id, a.id, 1, m.id, l.created_at, m.id, l.created_at"
                        + " from shopping_list l, member m,"
                        + " (select id from article order by uses desc, folded_name limit 8) a"
                        + " where l.finished_at < now() - interval '1 hour'")
                .update();
        jdbc.sql("analyze").update();

        assertThat(count("select count(*) from shopping_list where finished_at is not null"))
                .isEqualTo(500);
        assertThat(paths.stream().map(path -> queries(alex, path)).toList()).isEqualTo(few);
        assertThat(few).allSatisfy(number -> assertThat(number).isBetween(1L, 12L));
        assertThat(names(alex.browser().get_("/lists"), "$[*].id")).hasSize(20);
    }

    private long queries(Person person, String path) {
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        try {
            assertThat(person.browser().get_(path).getStatus()).isEqualTo(200);
        } catch (Exception failed) {
            throw new AssertionError(failed);
        }
        return statistics.getPrepareStatementCount();
    }

    @Test
    void reachesNoListOfAnotherHousehold() throws Exception {
        Person alex = founderWithHousehold("Alex");
        bought(alex, "Pain");
        String list = bought(alex, "Pain");
        String store = Browser.read(alex.browser().get_("/stores"), "$[0].id");
        Person sam = enrol(invitationOf(alex), "Sam");
        UUID household = UUID.randomUUID();
        UUID halls = UUID.randomUUID();
        jdbc.sql("insert into household values (?, 'Voisins', now())")
                .param(household)
                .update();
        jdbc.sql("insert into store (id, household_id, name, folded_name, created_at)"
                        + " values (?, ?, 'Halles', 'halles', now())")
                .params(halls, household)
                .update();
        jdbc.sql("insert into shopping_list (id, store_id, revision, created_at) values (?, ?, 0, now())")
                .params(UUID.randomUUID(), halls)
                .update();
        jdbc.sql("update member set household_id = ? where username = 'Sam'")
                .param(household)
                .update();

        assertThat(sam.browser().get_("/lists/" + list).getStatus()).isEqualTo(404);
        assertThat(sam.browser().get_("/lists?storeId=" + store).getStatus()).isEqualTo(404);
        assertThat(sam.browser().get_("/articles/usual?storeId=" + store).getStatus())
                .isEqualTo(404);
        assertThat(names(sam.browser().get_("/lists"), "$[*].id")).isEmpty();
        assertThat(names(sam.browser().get_("/articles/usual"), "$[*].id")).isEmpty();
    }
}
