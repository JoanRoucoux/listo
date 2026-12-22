package com.roucoux.listo.application.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.roucoux.listo.domain.exception.business.HouseholdExistsException;
import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.IssuedInvitation;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.SecretToken;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(HouseholdController.class)
class HouseholdControllerTest extends ControllerSupport {

    private static final String CREATION =
            "{\"name\":\"Maison\",\"storeName\":\"Grand marché\",\"aisles\":[\"bakery\",\"fruits-vegetables\"]}";

    @Test
    void createsTheHouseholdWithTheAislesInOrder() throws Exception {
        var session = member();
        UUID home = UUID.randomUUID();
        when(creating.create(ALEX_ID, "Maison", "Grand marché", List.of(Aisle.BAKERY, Aisle.FRUITS_VEGETABLES)))
                .thenReturn(new Household(home, "Maison", NOW));

        mockMvc.perform(creation(CREATION).with(session))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(home.toString()));
    }

    @Test
    void refusesASecondHouseholdWithItsCode() throws Exception {
        var session = member();
        when(creating.create(ALEX_ID, "Maison", "Grand marché", List.of(Aisle.BAKERY, Aisle.FRUITS_VEGETABLES)))
                .thenThrow(new HouseholdExistsException());

        mockMvc.perform(creation(CREATION).with(session))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("household-exists"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"name\":\" \",\"storeName\":\"Marché\",\"aisles\":[\"bakery\"]}",
                "{\"name\":\"Maison\",\"storeName\":\"Marché\",\"aisles\":[]}",
                "{\"name\":\"Maison\",\"storeName\":\"Marché\",\"aisles\":[\"garden\"]}",
                "{\"name\":\"Maison\",\"storeName\":\"Marché\",\"aisles\":[null]}",
                "{\"name\":\"Maison\",\"storeName\":\"Marché\",\"aisles\":[\"fresh\",null]}"
            })
    void refusesAnInvalidCreation(String body) throws Exception {
        mockMvc.perform(creation(body).with(member())).andExpect(status().isBadRequest());

        verifyNoInteractions(creating);
    }

    @Test
    void listsTheMembersAndMarksTheCaller() throws Exception {
        var session = member();
        var alex = enrolledAlex();
        when(listing.members(ALEX_ID))
                .thenReturn(List.of(alex, new Member(UUID.randomUUID(), "Sam", "Sam", null, null, NOW, NOW)));

        mockMvc.perform(get("/household/members").with(session))
                .andExpect(jsonPath("$[0].self").value(true))
                .andExpect(jsonPath("$[1].firstName").value("Sam"))
                .andExpect(jsonPath("$[1].self").value(false))
                .andExpect(jsonPath("$[1].joinedAt").value("2026-12-22T10:00:00Z"));
    }

    @Test
    void showsAnInvitationTokenOnce() throws Exception {
        var session = member();
        when(inviting.invite(ALEX_ID)).thenReturn(new IssuedInvitation(new SecretToken("token"), NOW));

        mockMvc.perform(post("/household/invitations").with(csrf()).with(session))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").value("token"))
                .andExpect(jsonPath("$.expiresAt").value("2026-12-22T10:00:00Z"));
    }

    @Test
    void forbidsTheMembersToSomeoneWithoutHousehold() throws Exception {
        var session = member();
        when(listing.members(ALEX_ID)).thenThrow(new HouseholdMissingException());

        mockMvc.perform(get("/household/members").with(session)).andExpect(status().isForbidden());
    }

    private static MockHttpServletRequestBuilder creation(String body) {
        return post("/household")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }
}
