package com.roucoux.listo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.roucoux.listo.domain.port.in.GreetUseCase;
import com.roucoux.listo.domain.service.GreetingService;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(
        properties = {
            "spring.liquibase.change-log=classpath:db/changelog/changelog-master.xml",
            "logging.structured.format.console=ecs"
        })
@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
@Import(StructuredLoggingIT.GreetingSlice.class)
class StructuredLoggingIT {

    static {
        LoggingSystem.get(StructuredLoggingIT.class.getClassLoader()).cleanUp();
    }

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Environment environment;

    @Test
    void writesTheUseCaseLineAsEcsJsonWithATraceId(CapturedOutput output) throws Exception {
        String traceHeader = mockMvc.perform(
                        get("/test/greeting").with(user("alex").authorities(new SimpleGrantedAuthority("MEMBER"))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getHeader("X-Trace-Id");

        JsonNode line = Arrays.stream(output.getOut().split("\\R"))
                .filter(candidate -> candidate.contains("\"useCase\":\"Greet\""))
                .map(candidate -> JsonMapper.shared().readTree(candidate))
                .findFirst()
                .orElseThrow();

        assertThat(line.path("log").path("logger").asString()).isEqualTo("com.roucoux.listo.usecase");
        assertThat(line.path("outcome").asString()).isEqualTo("success");
        assertThat(line.path("durationMs").isNumber()).isTrue();
        assertThat(line.path("service").path("name").asString())
                .isEqualTo(environment.getProperty("spring.application.name"));
        assertThat(line.path("traceId").asString()).hasSize(32).isEqualTo(traceHeader);
    }

    @Test
    void answersARefusedRequestWithItsTraceId() throws Exception {
        mockMvc.perform(get("/session"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("X-Trace-Id", matchesPattern("[0-9a-f]{32}")));
    }

    @TestConfiguration(proxyBeanMethods = false)
    @Import(GreetingController.class)
    static class GreetingSlice {

        @Bean
        GreetingService greetingService() {
            return new GreetingService();
        }
    }

    @RestController
    static class GreetingController {

        private final GreetUseCase greet;

        GreetingController(GreetUseCase greet) {
            this.greet = greet;
        }

        @GetMapping("/test/greeting")
        String greeting() {
            return greet.greet("alex");
        }
    }
}
