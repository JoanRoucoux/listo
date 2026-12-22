package com.roucoux.listo.application.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.Unit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;

@WebMvcTest(CatalogueController.class)
class CatalogueControllerTest extends ControllerSupport {

    @Test
    void listsTheArticlesAsTheUseCaseOrdersThem() throws Exception {
        var session = member();
        UUID soda = UUID.randomUUID();
        when(articles.articles(ALEX_ID))
                .thenReturn(List.of(
                        new Article(soda, UUID.randomUUID(), "Soda", Aisle.DRINKS, Unit.PACK, "paquet", 2, 7),
                        new Article(
                                UUID.randomUUID(), UUID.randomUUID(), "Lait", Aisle.FRESH, Unit.VOLUME, null, 100, 1)));

        mockMvc.perform(get("/articles").with(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(soda.toString()))
                .andExpect(jsonPath("$[0].aisle").value("drinks"))
                .andExpect(jsonPath("$[0].unit").value("pack"))
                .andExpect(jsonPath("$[0].packWord").value("paquet"))
                .andExpect(jsonPath("$[0].usualQuantity").value(2))
                .andExpect(jsonPath("$[0].uses").value(7))
                .andExpect(jsonPath("$[1].name").value("Lait"))
                .andExpect(jsonPath("$[1].packWord").doesNotExist());
    }

    @Test
    void refusesAMemberWithoutHousehold() throws Exception {
        var session = member();
        when(articles.articles(ALEX_ID)).thenThrow(new HouseholdMissingException());

        mockMvc.perform(get("/articles").with(session)).andExpect(status().isForbidden());
    }
}
