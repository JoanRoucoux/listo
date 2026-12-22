package com.roucoux.listo.application.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.roucoux.listo.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest
@Import(SecurityConfig.class)
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void refusesTheSessionToASignedOutClient() throws Exception {
        expectNoSession(expectProblem(mockMvc.perform(get("/session")), HttpStatus.UNAUTHORIZED));
    }

    @Test
    void refusesAnUnknownPathToASignedOutClient() throws Exception {
        expectProblem(mockMvc.perform(get("/does-not-exist")), HttpStatus.UNAUTHORIZED);
    }

    @Test
    void refusesAnUnsafeRequestWithoutCsrfToken() throws Exception {
        expectNoSession(expectProblem(mockMvc.perform(post("/session")), HttpStatus.FORBIDDEN));
    }

    @Test
    void offersNoHttpBasicChallenge() throws Exception {
        mockMvc.perform(get("/session").header(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNzd29yZA=="))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE));
    }

    private static ResultActions expectProblem(ResultActions response, HttpStatus expected) throws Exception {
        return response.andExpect(status().is(expected.value()))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(expected.value()))
                .andExpect(jsonPath("$.title").value(expected.getReasonPhrase()))
                .andExpect(jsonPath("$.properties").doesNotExist());
    }

    private static void expectNoSession(ResultActions response) {
        assertThat(response.andReturn().getRequest().getSession(false)).isNull();
    }
}
