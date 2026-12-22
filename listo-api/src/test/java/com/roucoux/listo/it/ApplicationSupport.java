package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.liquibase.change-log=classpath:db/changelog/changelog-master.xml")
abstract class ApplicationSupport {

    static final String FOUNDER = "local-founder-token";

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    static {
        POSTGRES.start();
    }

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcClient jdbc;

    private static int addresses;

    @BeforeEach
    void emptyTheDatabase() {
        jdbc.sql("truncate spring_session, user_entities, user_credentials, store_aisle, store, invitation, member,"
                        + " household cascade")
                .update();
    }

    Browser browser() {
        return new Browser(mockMvc, "198.51.100." + ++addresses);
    }

    record Person(Browser browser, SoftwareAuthenticator authenticator, String recoveryCode) {}

    Person enrol(String token, String firstName) throws Exception {
        Browser browser = browser();
        SoftwareAuthenticator authenticator = new SoftwareAuthenticator();
        assertThat(browser.start(token, firstName).getStatus()).isEqualTo(204);
        assertThat(browser.register(authenticator).getStatus()).isEqualTo(200);
        return new Person(browser, authenticator, browser.complete());
    }

    Person founder(String firstName) throws Exception {
        return enrol(FOUNDER, firstName);
    }

    Person founderWithHousehold(String firstName) throws Exception {
        Person person = founder(firstName);
        assertThat(person.browser()
                        .post_(
                                "/household",
                                "{\"name\":\"Maison\",\"storeName\":\"Marché\",\"aisles\":[\"bakery\",\"fresh\"]}")
                        .getStatus())
                .isEqualTo(201);
        return person;
    }

    String invitationOf(Person person) throws Exception {
        return Browser.read(person.browser().post_("/household/invitations"), "$.token");
    }

    String articleId(Person person, String name) throws Exception {
        List<String> ids = Browser.read(person.browser().get_("/articles"), "$[?(@.name == '" + name + "')].id");
        return ids.getFirst();
    }

    MockHttpServletResponse add(Person person, String name, int quantity) throws Exception {
        return person.browser().post_("/list/items", addition(UUID.randomUUID(), articleId(person, name), quantity));
    }

    static String addition(UUID mutation, String articleId, int quantity) {
        return "{\"mutationId\":\"%s\",\"articleId\":\"%s\",\"quantity\":%d}".formatted(mutation, articleId, quantity);
    }

    static String newAddition(UUID mutation, String name, String aisle, String unit, int quantity) {
        return "{\"mutationId\":\"%s\",\"article\":{\"name\":\"%s\",\"aisle\":\"%s\",\"unit\":\"%s\"},\"quantity\":%d}"
                .formatted(mutation, name, aisle, unit, quantity);
    }

    static String completion(String listId, String... forgotten) {
        String ids = Arrays.stream(forgotten).map(id -> "\"" + id + "\"").collect(Collectors.joining(","));
        return "{\"listId\":\"%s\",\"forgottenItemIds\":[%s]}".formatted(listId, ids);
    }

    String itemId(Person person, String name) throws Exception {
        List<String> ids = Browser.read(person.browser().get_("/list"), "$.items[?(@.name == '" + name + "')].id");
        return ids.getFirst();
    }

    String listId(Person person) throws Exception {
        return Browser.read(person.browser().get_("/list"), "$.id");
    }

    int revision(Person person) throws Exception {
        return Browser.read(person.browser().get_("/list"), "$.revision");
    }

    MockHttpServletResponse take(Person person, String itemId, boolean taken) throws Exception {
        return person.browser().put_("/list/items/" + itemId + "/taken", "{\"taken\":" + taken + "}");
    }

    int count(String sql) {
        return jdbc.sql(sql).query(Integer.class).single();
    }
}
