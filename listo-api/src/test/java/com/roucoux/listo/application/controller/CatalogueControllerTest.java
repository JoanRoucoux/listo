package com.roucoux.listo.application.controller;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.roucoux.listo.domain.exception.business.ArticleNotFoundException;
import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ArticleCorrection;
import com.roucoux.listo.domain.model.PackWord;
import com.roucoux.listo.domain.model.Unit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;

@WebMvcTest(CatalogueController.class)
@DirtiesContext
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

    @Test
    void answersTheCorrectedArticle() throws Exception {
        var session = member();
        UUID id = UUID.randomUUID();
        when(editingArticles.edit(ALEX_ID, id, new ArticleCorrection("Cola", Aisle.GROCERY, null, null)))
                .thenReturn(new Article(id, UUID.randomUUID(), "Cola", Aisle.GROCERY, Unit.PACK, "paquet", 2, 7));

        mockMvc.perform(patch("/articles/" + id)
                        .with(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Cola\",\"aisle\":\"grocery\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.name").value("Cola"))
                .andExpect(jsonPath("$.aisle").value("grocery"));
    }

    @Test
    void passesAChangeOfUnitAndOfWord() throws Exception {
        var session = member();
        UUID id = UUID.randomUUID();
        ArticleCorrection correction = new ArticleCorrection(null, null, Unit.PACK, PackWord.BOITE);
        when(editingArticles.edit(ALEX_ID, id, correction))
                .thenReturn(new Article(id, UUID.randomUUID(), "Maïs", Aisle.GROCERY, Unit.PACK, "boîte", 1, 0));

        mockMvc.perform(patch("/articles/" + id)
                        .with(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"unit\":\"pack\",\"packWord\":\"boîte\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unit").value("pack"))
                .andExpect(jsonPath("$.packWord").value("boîte"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{}",
                "{\"unit\":\"crate\"}",
                "{\"packWord\":\"bocal\"}",
                "{\"name\":null,\"aisle\":null}",
                "{\"name\":\"\"}",
                "{\"name\":\"   \"}",
                "{\"aisle\":\"cellar\"}",
                "{\"aisle\":\"\"}",
                "{\"name\":\"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa\"}"
            })
    void refusesAChangeThatIsNotValid(String body) throws Exception {
        var session = member();

        mockMvc.perform(patch("/articles/" + UUID.randomUUID())
                        .with(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(editingArticles);
    }

    @Test
    void removesAnArticle() throws Exception {
        var session = member();
        UUID id = UUID.randomUUID();

        mockMvc.perform(delete("/articles/" + id).with(session).with(csrf())).andExpect(status().isNoContent());

        verify(removingArticles).removeArticle(ALEX_ID, id);
    }

    @Test
    void answersNotFoundForAnUnknownArticle() throws Exception {
        var session = member();
        UUID id = UUID.randomUUID();
        doThrow(new ArticleNotFoundException()).when(removingArticles).removeArticle(ALEX_ID, id);

        mockMvc.perform(delete("/articles/" + id).with(session).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("article-not-found"));
    }
}
