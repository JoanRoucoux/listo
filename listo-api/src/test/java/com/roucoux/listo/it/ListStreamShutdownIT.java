package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import com.roucoux.listo.Application;
import com.roucoux.listo.infrastructure.live.ListStreams;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.webmvc.test.autoconfigure.SpringBootMockMvcBuilderCustomizer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

class ListStreamShutdownIT {

    @Test
    void stopsAtOnceWithStreamsOpen() throws Exception {
        try (ConfigurableApplicationContext application = start()) {
            ApplicationSupport household = support(application);
            ApplicationSupport.Person alex = household.founderWithHousehold("Alex");
            int port = application.getEnvironment().getRequiredProperty("local.server.port", Integer.class);
            try (EventStream open = EventStream.open(port, alex.browser());
                    EventStream left = EventStream.open(port, alex.browser())) {
                assertThat(open.status()).isEqualTo(200);
                assertThat(left.status()).isEqualTo(200);
                left.close();
                household.add(alex, "Lait", 100);
                open.next();

                long before = System.nanoTime();
                application.close();

                assertThat(Duration.ofNanos(System.nanoTime() - before)).isLessThan(Duration.ofSeconds(5));
                open.endsWithoutAnotherMessage();
            }
        }
    }

    @Test
    void stopsBeforeDockerKillsItEvenWithABlockedStream() throws Exception {
        try (ConfigurableApplicationContext application = start();
                Socket silent = new Socket()) {
            ApplicationSupport household = support(application);
            ApplicationSupport.Person alex = household.founderWithHousehold("Alex");
            int port = application.getEnvironment().getRequiredProperty("local.server.port", Integer.class);
            silent.setReceiveBufferSize(4096);
            silent.connect(new InetSocketAddress("localhost", port));
            silent.getOutputStream()
                    .write(("GET /list/events HTTP/1.1\r\nHost: localhost\r\nCookie: "
                                    + alex.browser().cookieHeader() + "\r\n\r\n")
                            .getBytes(StandardCharsets.US_ASCII));
            assertThat(new String(silent.getInputStream().readNBytes(12), StandardCharsets.US_ASCII))
                    .isEqualTo("HTTP/1.1 200");
            UUID id = household
                    .jdbc
                    .sql("select household_id from member where username = 'Alex'")
                    .query(UUID.class)
                    .single();
            application.getBean(ListStreams.class).publish(id, "x".repeat(8 * 1024 * 1024));
            Thread.sleep(1000);

            long before = System.nanoTime();
            application.close();

            assertThat(Duration.ofNanos(System.nanoTime() - before)).isLessThan(Duration.ofSeconds(10));
        }
    }

    private static ConfigurableApplicationContext start() {
        return new SpringApplicationBuilder(Application.class)
                .run(
                        "--server.port=0",
                        "--spring.datasource.url=" + ApplicationSupport.POSTGRES.getJdbcUrl(),
                        "--spring.datasource.username=" + ApplicationSupport.POSTGRES.getUsername(),
                        "--spring.datasource.password=" + ApplicationSupport.POSTGRES.getPassword(),
                        "--spring.liquibase.change-log=classpath:db/changelog/changelog-master.xml",
                        "--spring.docker.compose.enabled=false");
    }

    private static ApplicationSupport support(ConfigurableApplicationContext application) {
        WebApplicationContext web = (WebApplicationContext) application;
        DefaultMockMvcBuilder builder = MockMvcBuilders.webAppContextSetup(web);
        new SpringBootMockMvcBuilderCustomizer(web).customize(builder);
        MockMvc mockMvc = builder.build();
        ApplicationSupport support = new ApplicationSupport() {};
        support.mockMvc = mockMvc;
        support.jdbc = application.getBean(JdbcClient.class);
        support.emptyTheDatabase();
        return support;
    }
}
