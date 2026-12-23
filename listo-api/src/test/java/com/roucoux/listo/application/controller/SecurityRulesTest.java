package com.roucoux.listo.application.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest
@DirtiesContext
class SecurityRulesTest extends ControllerSupport {

    @ParameterizedTest
    @CsvSource({
        "GET, /session",
        "POST, /enrolments/completion",
        "POST, /recovery-code",
        "GET, /passkeys",
        "DELETE, /passkeys/key",
        "POST, /household",
        "GET, /household/members",
        "POST, /household/invitations",
        "GET, /store",
        "PUT, /store/aisles",
        "GET, /stores",
        "POST, /stores",
        "PATCH, /stores/00000000-0000-0000-0000-000000000001",
        "DELETE, /stores/00000000-0000-0000-0000-000000000001",
        "GET, /articles",
        "PATCH, /articles/00000000-0000-0000-0000-000000000001",
        "DELETE, /articles/00000000-0000-0000-0000-000000000001",
        "GET, /list",
        "GET, /list/events",
        "POST, /list/items",
        "PATCH, /list/items/00000000-0000-0000-0000-000000000001",
        "DELETE, /list/items/00000000-0000-0000-0000-000000000001",
        "PUT, /list/items/00000000-0000-0000-0000-000000000001/taken",
        "POST, /list/completion",
        "POST, /webauthn/register/options",
        "POST, /webauthn/register",
        "DELETE, /webauthn/register/key",
        "GET, /webauthn/register",
        "GET, /login",
        "POST, /logout",
        "GET, /logout",
        "GET, /does-not-exist"
    })
    void refusesASignedOutClientWithAProblem(String method, String path) throws Exception {
        var response = mockMvc.perform(request(HttpMethod.valueOf(method), path).with(csrf()))
                .andReturn();

        assertThat(response.getResponse().getStatus()).isEqualTo(401);
        assertThat(response.getResponse().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getRequest().getSession(false)).isNull();
    }

    @ParameterizedTest
    @CsvSource({
        "POST, /recovery-code",
        "GET, /passkeys",
        "DELETE, /passkeys/key",
        "POST, /household",
        "GET, /household/members",
        "POST, /household/invitations",
        "GET, /store",
        "PUT, /store/aisles",
        "GET, /stores",
        "POST, /stores",
        "PATCH, /stores/00000000-0000-0000-0000-000000000001",
        "DELETE, /stores/00000000-0000-0000-0000-000000000001",
        "GET, /articles",
        "PATCH, /articles/00000000-0000-0000-0000-000000000001",
        "DELETE, /articles/00000000-0000-0000-0000-000000000001",
        "GET, /list",
        "GET, /list/events",
        "POST, /list/items",
        "PATCH, /list/items/00000000-0000-0000-0000-000000000001",
        "DELETE, /list/items/00000000-0000-0000-0000-000000000001",
        "PUT, /list/items/00000000-0000-0000-0000-000000000001/taken",
        "POST, /list/completion",
        "DELETE, /webauthn/register/key",
        "GET, /webauthn/register",
        "GET, /login",
        "GET, /does-not-exist"
    })
    void refusesAnEnrollingSessionEverythingButTheRegistration(String method, String path) throws Exception {
        expectForbidden(mockMvc.perform(
                request(HttpMethod.valueOf(method), path).with(csrf()).with(enrolling())));
    }

    @ParameterizedTest
    @CsvSource({"DELETE, /webauthn/register/key", "POST, /enrolments/completion"})
    void refusesAMemberTheCompletionAndSpringsPasskeyDeletion(String method, String path) throws Exception {
        expectForbidden(mockMvc.perform(
                request(HttpMethod.valueOf(method), path).with(csrf()).with(member())));
    }

    @ParameterizedTest
    @CsvSource({"/webauthn/register", "/login"})
    void servesNoGeneratedPageToAMember(String path) throws Exception {
        var response = mockMvc.perform(request(HttpMethod.GET, path).with(member()))
                .andReturn()
                .getResponse();

        assertThat(response.getStatus()).isIn(Set.of(404, 405));
        assertThat(response.getContentAsString()).doesNotContain("<html");
    }

    @ParameterizedTest
    @CsvSource({"/enrolments/preview", "/enrolments", "/recovery"})
    void opensTheEnrolmentDoorsToEverybody(String path) throws Exception {
        mockMvc.perform(request(HttpMethod.POST, path)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @ParameterizedTest
    @CsvSource({"/enrolments/preview", "/enrolments", "/recovery", "/session", "/logout"})
    void refusesAnUnsafeRequestWithoutCsrfToken(String path) throws Exception {
        expectForbidden(mockMvc.perform(request(HttpMethod.POST, path)));
    }

    private static void expectForbidden(ResultActions response) throws Exception {
        response.andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403));
    }
}
