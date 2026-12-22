package com.roucoux.listo.application.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.roucoux.listo.domain.model.EnrolmentKind;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.RecoveryEntry;
import com.roucoux.listo.domain.model.SessionDescription;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;

@WebMvcTest(SessionController.class)
class SessionControllerTest extends ControllerSupport {

    @Test
    void describesAMemberWithoutHouseholdAndRenewsTheCookie() throws Exception {
        var session = member();
        var alex = enrolledAlex();
        when(sessions.describe(ALEX_ID, false, null, null)).thenReturn(new SessionDescription(alex, null, null));

        mockMvc.perform(get("/session").with(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("without-household"))
                .andExpect(jsonPath("$.member.id").value(ALEX_ID.toString()))
                .andExpect(jsonPath("$.member.firstName").value("Alex"))
                .andExpect(jsonPath("$.household").doesNotExist())
                .andExpect(jsonPath("$.enrolment").doesNotExist());

        verify(access).renewCookie(any(), any());
    }

    @Test
    void describesAReadyMember() throws Exception {
        var session = member();
        UUID home = UUID.randomUUID();
        var alex = enrolledAlex();
        when(sessions.describe(ALEX_ID, false, null, null))
                .thenReturn(new SessionDescription(alex, new Household(home, "Maison", NOW), null));

        mockMvc.perform(get("/session").with(session))
                .andExpect(jsonPath("$.state").value("ready"))
                .andExpect(jsonPath("$.household.id").value(home.toString()))
                .andExpect(jsonPath("$.household.name").value("Maison"));
    }

    @Test
    void describesARecoveryWithoutRenewingTheCookie() throws Exception {
        RecoveryEntry entry = new RecoveryEntry("a".repeat(64));
        var session = recovering(entry);
        var alex = enrolledAlex();
        when(sessions.describe(ALEX_ID, true, entry, null))
                .thenReturn(new SessionDescription(
                        alex, null, new SessionDescription.Enrolment(EnrolmentKind.RECOVERY, true)));

        mockMvc.perform(get("/session").with(session))
                .andExpect(jsonPath("$.state").value("enrolling"))
                .andExpect(jsonPath("$.enrolment.kind").value("recovery"))
                .andExpect(jsonPath("$.enrolment.passkeyCreated").value(true));

        verify(access, never()).renewCookie(any(), any());
    }

    @Test
    void refusesAnEnrollingSessionWhoseMemberHasSinceBeenEnrolled() throws Exception {
        var session = enrolling();
        when(registrations.isOpen(any())).thenReturn(false);

        mockMvc.perform(get("/session").with(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void refusesARecoverySessionOnceTheCodeChanged() throws Exception {
        var session = recovering(new RecoveryEntry("b".repeat(64)));
        when(registrations.isOpen(any())).thenReturn(false);

        mockMvc.perform(get("/session").with(session)).andExpect(status().isUnauthorized());
    }
}
