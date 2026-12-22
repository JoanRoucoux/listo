package com.roucoux.listo.application.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.roucoux.listo.domain.exception.business.EnrolmentLinkUnusableException;
import com.roucoux.listo.domain.exception.business.PasskeyMissingException;
import com.roucoux.listo.domain.exception.business.RecoveryCodeRefusedException;
import com.roucoux.listo.domain.model.Completion;
import com.roucoux.listo.domain.model.EnrolmentKind;
import com.roucoux.listo.domain.model.EnrolmentPreview;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.RecoveryCode;
import com.roucoux.listo.domain.model.RecoveryEntry;
import com.roucoux.listo.domain.model.RecoveryStart;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(EnrolmentController.class)
class EnrolmentControllerTest extends ControllerSupport {

    @Test
    void previewsALinkWithoutTheFieldsItDoesNotHave() throws Exception {
        when(previews.preview("token")).thenReturn(new EnrolmentPreview(EnrolmentKind.FOUNDER, null, null, null));

        mockMvc.perform(json("/enrolments/preview", "{\"token\":\"token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kind").value("founder"))
                .andExpect(jsonPath("$.inviterFirstName").doesNotExist())
                .andExpect(jsonPath("$.firstName").doesNotExist());
    }

    @Test
    void answersAnUnusableLinkWithItsCode() throws Exception {
        when(previews.preview("token")).thenThrow(new EnrolmentLinkUnusableException());

        mockMvc.perform(json("/enrolments/preview", "{\"token\":\"token\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("enrolment-link-unusable"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Alex", " Alex ", "Alex Sam", "É"})
    void opensALimitedSessionForAnyFirstNameThatIsNotBlank(String firstName) throws Exception {
        Member alex = unenrolledAlex();
        when(starting.start("token", firstName)).thenReturn(alex);

        mockMvc.perform(json("/enrolments", "{\"token\":\"token\",\"firstName\":\"" + firstName + "\"}"))
                .andExpect(status().isNoContent());

        verify(access).openLimited(eq(alex), isNull(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "01234567890123456789012345678901234567890"})
    void refusesABlankOrTooLongFirstName(String firstName) throws Exception {
        mockMvc.perform(json("/enrolments", "{\"token\":\"token\",\"firstName\":\"" + firstName + "\"}"))
                .andExpect(status().isBadRequest());

        verify(access, never()).openLimited(any(), any(), any(), any());
    }

    @Test
    void opensARecoverySessionAndForgivesTheAddress() throws Exception {
        RecoveryEntry entry = new RecoveryEntry("a".repeat(64));
        Member alex = enrolledAlex();
        when(recoveries.recover("4f7k 2qmd9xht")).thenReturn(new RecoveryStart(alex, entry));

        mockMvc.perform(json("/recovery", "{\"code\":\"4f7k 2qmd9xht\"}")).andExpect(status().isNoContent());

        verify(access).openLimited(eq(alex), eq(entry), any(), any());
    }

    @Test
    void refusesAWrongCodeAndThenThrottlesTheAddress() throws Exception {
        when(recoveries.recover("nope")).thenThrow(new RecoveryCodeRefusedException());
        MockHttpServletRequestBuilder attempt = json("/recovery", "{\"code\":\"nope\"}")
                .with(request -> {
                    request.setRemoteAddr("203.0.113.9");
                    return request;
                });

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(attempt)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("recovery-code-refused"));
        }

        mockMvc.perform(attempt)
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(result -> org.assertj.core.api.Assertions.assertThat(
                                result.getResponse().getHeader("Retry-After"))
                        .isEqualTo("1"));
    }

    @Test
    void completesEndingTheOtherSessionsBeforeUpgradingThisOne() throws Exception {
        var session = enrolling();
        Member alex = enrolledAlex();
        when(access.ownPasskey(any(), any())).thenReturn("new-key");
        when(completing.complete(ALEX_ID, null, "new-key"))
                .thenReturn(new Completion(alex, RecoveryCode.parse("4F7K2QMD9XHT")));

        mockMvc.perform(post("/enrolments/completion").with(csrf()).with(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("4F7K-2QMD-9XHT"));

        var order = inOrder(access);
        order.verify(access).endOtherSessions(eq("Alex"), any());
        order.verify(access).openFull(eq(alex), eq("new-key"), any(), any());
    }

    @Test
    void answersAMissingPasskeyWithItsCode() throws Exception {
        var session = enrolling();
        when(completing.complete(ALEX_ID, null, null)).thenThrow(new PasskeyMissingException());

        mockMvc.perform(post("/enrolments/completion").with(csrf()).with(session))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("passkey-missing"));

        verify(access, never()).openFull(any(), any(), any(), any());
    }

    private static MockHttpServletRequestBuilder json(String path, String body) {
        return post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
