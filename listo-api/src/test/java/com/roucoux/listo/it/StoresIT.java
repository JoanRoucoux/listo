package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManagerFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class StoresIT extends ApplicationSupport {

    @Autowired
    EntityManagerFactory entityManagers;

    @LocalServerPort
    int port;

    private static String named(String name) {
        return "{\"name\":\"" + name + "\"}";
    }

    private String create(Person person, String name) throws Exception {
        MockHttpServletResponse created = person.browser().post_("/stores", named(name));
        assertThat(created.getStatus()).isEqualTo(201);
        return Browser.read(created, "$.id");
    }

    private List<String> names(Person person) throws Exception {
        return Browser.read(person.browser().get_("/stores"), "$[*].name");
    }

    private String oldest(Person person) throws Exception {
        return Browser.read(person.browser().get_("/stores"), "$[0].id");
    }

    private MockHttpServletResponse addTo(Person person, String storeId, String article) throws Exception {
        return person.browser()
                .post_("/list/items?storeId=" + storeId, addition(UUID.randomUUID(), articleId(person, article), 1));
    }

    @Test
    void keepsOneListPerStoreFromItsCreationToItsRemoval() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String market = oldest(alex);

        String lidl = create(alex, "Lidl");
        assertThat(names(sam)).containsExactly("Marché", "Lidl");
        assertThat(Browser.<List<String>>read(sam.browser().get_("/store?storeId=" + lidl), "$.aisles"))
                .containsExactly("bakery", "fresh");
        sam.browser().put_("/store/aisles?storeId=" + lidl, "{\"aisles\":[\"drinks\",\"fresh\"]}");
        assertThat(Browser.<List<String>>read(sam.browser().get_("/store"), "$.aisles"))
                .containsExactly("bakery", "fresh");

        add(alex, "Lait", 100);
        var added = addTo(alex, lidl, "Pain");
        String bread = Browser.read(added, "$.item.id");
        String breadList = Browser.read(added, "$.listId");
        assertThat(breadList).isNotEqualTo(listId(alex));
        addTo(alex, lidl, "Œufs");
        assertThat(Browser.<List<Integer>>read(sam.browser().get_("/stores"), "$[*].left"))
                .containsExactly(1, 2);

        assertThat(Browser.<String>read(take(sam, bread, true), "$.listId")).isEqualTo(breadList);
        assertThat(Browser.<String>read(sam.browser().patch_("/list/items/" + bread, "{\"quantity\":3}"), "$.listId"))
                .isEqualTo(breadList);
        var next = sam.browser().post_("/list/completion", completion(breadList));
        assertThat(Browser.<List<String>>read(next, "$.items[*].name")).containsExactly("Œufs");
        assertThat(Browser.<Boolean>read(next, "$.first")).isFalse();
        assertThat(Browser.<Boolean>read(alex.browser().get_("/list"), "$.first"))
                .isFalse();
        assertThat(Browser.<String>read(alex.browser().post_("/list/completion", completion(breadList)), "$.id"))
                .isEqualTo(Browser.<String>read(next, "$.id"));
        assertThat(Browser.<List<String>>read(alex.browser().get_("/list"), "$.items[*].name"))
                .containsExactly("Lait");

        var renamed = alex.browser().patch_("/stores/" + lidl, named("Lidl gare"));
        assertThat(Browser.<String>read(renamed, "$.name")).isEqualTo("Lidl gare");

        assertThat(alex.browser().delete_("/stores/" + market).getStatus()).isEqualTo(204);
        assertThat(alex.browser().delete_("/stores/" + market).getStatus()).isEqualTo(204);
        assertThat(names(alex)).containsExactly("Lidl gare");
        assertThat(Browser.<List<String>>read(alex.browser().get_("/list"), "$.items[*].name"))
                .containsExactly("Œufs");
        assertThat(Browser.<String>read(alex.browser().get_("/store"), "$.name"))
                .isEqualTo("Lidl gare");
        assertThat(count("select count(*) from list_item li join shopping_list l on l.id = li.list_id"
                        + " join store s on s.id = l.store_id where s.removed_at is not null"))
                .isEqualTo(1);
        var last = alex.browser().delete_("/stores/" + lidl);
        assertThat(last.getStatus()).isEqualTo(422);
        assertThat(Browser.<String>read(last, "$.code")).isEqualTo("last-store");
        assertThat(alex.browser().delete_("/stores/" + market).getStatus()).isEqualTo(204);
        create(alex, "Marché");
    }

    @Test
    void refusesWhatIsGoneTakenOrTooMuch() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String market = oldest(alex);
        String lidl = create(alex, "Lidl");
        alex.browser().delete_("/stores/" + lidl);

        for (var answer : List.of(
                alex.browser().get_("/store?storeId=" + lidl),
                alex.browser().get_("/list?storeId=" + lidl),
                alex.browser().put_("/store/aisles?storeId=" + lidl, "{\"aisles\":[\"fresh\"]}"),
                addTo(alex, lidl, "Lait"),
                alex.browser().patch_("/stores/" + lidl, named("Autre")),
                alex.browser().post_("/stores", "{\"name\":\"Autre\",\"copyFrom\":\"" + lidl + "\"}"))) {
            assertThat(answer.getStatus()).isEqualTo(404);
            assertThat(Browser.<String>read(answer, "$.code")).isEqualTo("store-not-found");
        }
        assertThat(Browser.<String>read(alex.browser().post_("/stores", named("MARCHE")), "$.code"))
                .isEqualTo("store-exists");
        for (int number = 2; number <= 20; number++) {
            create(alex, "Magasin " + number);
        }
        var twentyFirst = alex.browser().post_("/stores", named("De trop"));
        assertThat(twentyFirst.getStatus()).isEqualTo(422);
        assertThat(Browser.<String>read(twentyFirst, "$.code")).isEqualTo("store-limit");
        assertThat(alex.browser().delete_("/stores/" + market).getStatus()).isEqualTo(204);
        create(alex, "De trop");
    }

    @Test
    void finishesNothingInARemovedStoreOrAnUnknownList() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String lidl = create(alex, "Lidl");
        String archived = Browser.read(addTo(alex, lidl, "Pain"), "$.listId");
        var next = alex.browser().post_("/list/completion", completion(archived));
        String active = Browser.read(next, "$.id");
        assertThat(Browser.<String>read(alex.browser().post_("/list/completion", completion(archived)), "$.id"))
                .isEqualTo(active);
        String market = listId(alex);
        alex.browser().delete_("/stores/" + lidl);

        for (String list : List.of(archived, active, UUID.randomUUID().toString())) {
            var answer = alex.browser().post_("/list/completion", completion(list));
            assertThat(answer.getStatus()).isEqualTo(404);
            assertThat(Browser.<String>read(answer, "$.code")).isEqualTo("store-not-found");
        }
        assertThat(listId(alex)).isEqualTo(market);
        assertThat(count("select count(*) from shopping_list where finished_at is null"))
                .isEqualTo(2);
    }

    @Test
    void refusesTheNameOfAStoreWrittenWithoutItsFoldedName() throws Exception {
        Person alex = founderWithHousehold("Alex");
        jdbc.sql("update store set folded_name = null").update();

        var created = alex.browser().post_("/stores", named("MARCHE"));

        assertThat(created.getStatus()).isEqualTo(422);
        assertThat(Browser.<String>read(created, "$.code")).isEqualTo("store-exists");
    }

    @Test
    void tellsTheStoreOfEveryChangeToTheOtherPhone() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String market = oldest(alex);
        try (EventStream events = EventStream.open(port, sam.browser())) {
            assertThat(events.status()).isEqualTo(200);

            String lidl = create(alex, "Lidl");
            String list = Browser.read(alex.browser().get_("/list?storeId=" + lidl), "$.id");
            assertEvent(events, "store-changed", lidl, list);

            addTo(alex, lidl, "Lait");
            assertEvent(events, "item-added", lidl, list);
            add(alex, "Pain", 1);
            assertEvent(events, "item-added", market, listId(alex));

            alex.browser().patch_("/stores/" + lidl, named("Lidl gare"));
            assertEvent(events, "store-changed", lidl, list);
            alex.browser().patch_("/stores/" + lidl, named("Lidl gare"));
            alex.browser().delete_("/stores/" + lidl);
            assertEvent(events, "store-changed", lidl, list);
            alex.browser().delete_("/stores/" + lidl);
            events.assertNothingReceived();
        }
    }

    private static void assertEvent(EventStream events, String type, String store, String list) throws Exception {
        String data = events.next().data();
        assertThat(JsonPath.<String>read(data, "$.type")).isEqualTo(type);
        assertThat(JsonPath.<String>read(data, "$.storeId")).isEqualTo(store);
        assertThat(JsonPath.<String>read(data, "$.listId")).isEqualTo(list);
    }

    @Test
    void listsAnyNumberOfStoresWithTheSameNumberOfQueries() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        List<Long> queries = new ArrayList<>();

        for (int number = 1; number <= 3; number++) {
            statistics.clear();
            assertThat(names(alex)).hasSize(number == 1 ? 1 : number * 2 - 1);
            queries.add(statistics.getPrepareStatementCount());
            create(alex, "Lidl " + number);
            create(alex, "Monoprix " + number);
        }

        assertThat(queries.getFirst()).isPositive();
        assertThat(queries).containsOnly(queries.getFirst());
    }
}
