package com.roucoux.listo.application.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Store;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;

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
}
