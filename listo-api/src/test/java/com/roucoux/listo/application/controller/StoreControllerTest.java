package com.roucoux.listo.application.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Store;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;

@WebMvcTest(StoreController.class)
class StoreControllerTest extends ControllerSupport {

    @Test
    void showsTheAislesInWalkingOrder() throws Exception {
        var session = member();
        when(stores.store(ALEX_ID))
                .thenReturn(new Store(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "Marché",
                        NOW,
                        List.of(Aisle.FROZEN, Aisle.BAKERY, Aisle.FRESH)));

        mockMvc.perform(get("/store").with(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Marché"))
                .andExpect(jsonPath("$.aisles[0]").value("frozen"))
                .andExpect(jsonPath("$.aisles[1]").value("bakery"))
                .andExpect(jsonPath("$.aisles[2]").value("fresh"));
    }

    @Test
    void replacesTheAislesInTheOrderGiven() throws Exception {
        var session = member();
        List<Aisle> wanted = List.of(Aisle.DRINKS, Aisle.FRUITS_VEGETABLES, Aisle.BAKERY);
        when(ordering.order(ALEX_ID, wanted))
                .thenReturn(new Store(UUID.randomUUID(), UUID.randomUUID(), "Marché", NOW, wanted));

        mockMvc.perform(put("/store/aisles")
                        .with(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aisles\":[\"drinks\",\"fruits-vegetables\",\"bakery\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aisles[0]").value("drinks"))
                .andExpect(jsonPath("$.aisles[2]").value("bakery"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"aisles\":[]}", "{\"aisles\":[\"garden\"]}", "{\"aisles\":[null]}"})
    void refusesAnOrderThatIsNotOne(String body) throws Exception {
        mockMvc.perform(put("/store/aisles")
                        .with(member())
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        verifyNoInteractions(ordering);
    }

    @Test
    void refusesAMemberWithoutHousehold() throws Exception {
        var session = member();
        when(ordering.order(ALEX_ID, List.of(Aisle.FRESH))).thenThrow(new HouseholdMissingException());

        mockMvc.perform(put("/store/aisles")
                        .with(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aisles\":[\"fresh\"]}"))
                .andExpect(status().isForbidden());
    }
}
