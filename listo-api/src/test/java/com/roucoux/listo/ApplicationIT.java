package com.roucoux.listo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@TestPropertySource(properties = "spring.liquibase.change-log=classpath:db/changelog/changelog-master.xml")
@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
class ApplicationIT {
    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Autowired
    private RestTestClient client;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void exposesTheHealthProbeWithoutAuthentication() {
        client.get().uri("/actuator/health").exchange().expectStatus().isOk();
    }

    @Test
    void refusesTheSessionToASignedOutClient() {
        client.get()
                .uri("/session")
                .exchange()
                .expectStatus()
                .isUnauthorized()
                .expectHeader()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo(401)
                .jsonPath("$.title")
                .isEqualTo("Unauthorized");
    }

    @Test
    void refusesAnUnsafeRequestWithoutAllocatingASession() {
        var cookies = client.post()
                .uri("/session")
                .exchange()
                .expectStatus()
                .isForbidden()
                .returnResult()
                .getResponseCookies();

        assertThat(cookies)
                .doesNotContainKey("JSESSIONID")
                .doesNotContainKey("__Host-SESSION")
                .containsKey("XSRF-TOKEN");
        assertThat(cookies.getFirst("XSRF-TOKEN").isHttpOnly()).isFalse();
    }

    @Test
    void migratesTheSessionTables() {
        assertThat(jdbc.sql("select table_name from information_schema.tables where table_schema = 'public'")
                        .query(String.class)
                        .list())
                .contains("spring_session", "spring_session_attributes");
    }

    @Test
    void migratesThePasskeyAndHouseholdTables() {
        assertThat(jdbc.sql("select table_name from information_schema.tables where table_schema = 'public'")
                        .query(String.class)
                        .list())
                .contains(
                        "user_entities",
                        "user_credentials",
                        "household",
                        "member",
                        "invitation",
                        "store",
                        "store_aisle");
    }

    @Test
    void createsNoDefaultUser(CapturedOutput output) {
        assertThat(output.getAll()).contains("Started ApplicationIT").doesNotContain("generated security password");
    }
}
