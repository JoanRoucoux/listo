package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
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

    int count(String sql) {
        return jdbc.sql(sql).query(Integer.class).single();
    }
}
