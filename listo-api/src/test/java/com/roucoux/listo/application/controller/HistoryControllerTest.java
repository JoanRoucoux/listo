package com.roucoux.listo.application.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.roucoux.listo.domain.exception.business.ListNotFoundException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.PastItem;
import com.roucoux.listo.domain.model.PastList;
import com.roucoux.listo.domain.model.Recap;
import com.roucoux.listo.domain.model.Unit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;

@WebMvcTest
class HistoryControllerTest extends ControllerSupport {

    private static final UUID LIST = UUID.fromString("00000000-0000-0000-0000-000000000301");
    private static final UUID STORE = UUID.fromString("00000000-0000-0000-0000-000000000302");
    private static final UUID ARTICLE = UUID.fromString("00000000-0000-0000-0000-000000000303");

    private static Article beer() {
        return new Article(ARTICLE, UUID.randomUUID(), "Bière", Aisle.DRINKS, Unit.PACK, "pack", 2, 5);
    }

    private static PastList past(Integer minutes) {
        return new PastList(LIST, STORE, NOW, minutes, List.of(new PastItem(beer(), 3)));
    }

    @Test
    void showsThePastListsOfAStore() throws Exception {
        var session = member();
        when(pastLists.pastLists(ALEX_ID, STORE)).thenReturn(List.of(past(12), past(null)));

        mockMvc.perform(get("/lists?storeId=" + STORE).with(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(LIST.toString()))
                .andExpect(jsonPath("$[0].storeId").value(STORE.toString()))
                .andExpect(jsonPath("$[0].finishedAt").value("2026-12-22T10:00:00Z"))
                .andExpect(jsonPath("$[0].minutes").value(12))
                .andExpect(jsonPath("$[0].items[0].articleId").value(ARTICLE.toString()))
                .andExpect(jsonPath("$[0].items[0].name").value("Bière"))
                .andExpect(jsonPath("$[0].items[0].aisle").value("drinks"))
                .andExpect(jsonPath("$[0].items[0].unit").value("pack"))
                .andExpect(jsonPath("$[0].items[0].packWord").value("pack"))
                .andExpect(jsonPath("$[0].items[0].quantity").value(3))
                .andExpect(jsonPath("$[1].minutes").doesNotExist());
    }

    @Test
    void showsARecap() throws Exception {
        var session = member();
        when(recaps.recap(ALEX_ID, LIST)).thenReturn(new Recap(past(12), 9, 2, 1));

        mockMvc.perform(get("/lists/" + LIST).with(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(LIST.toString()))
                .andExpect(jsonPath("$.minutes").value(12))
                .andExpect(jsonPath("$.recordMinutes").value(9))
                .andExpect(jsonPath("$.carried").value(2))
                .andExpect(jsonPath("$.completeRecipes").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Bière"));
    }

    @Test
    void leavesOutTheTimesThatThereAreNot() throws Exception {
        var session = member();
        when(recaps.recap(ALEX_ID, LIST)).thenReturn(new Recap(past(null), null, 0, 0));

        mockMvc.perform(get("/lists/" + LIST).with(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minutes").doesNotExist())
                .andExpect(jsonPath("$.recordMinutes").doesNotExist())
                .andExpect(jsonPath("$.carried").value(0));
    }

    @Test
    void showsTheUsualArticles() throws Exception {
        var session = member();
        when(usualArticles.usualArticles(ALEX_ID, null)).thenReturn(List.of(beer()));

        mockMvc.perform(get("/articles/usual").with(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(ARTICLE.toString()))
                .andExpect(jsonPath("$[0].usualQuantity").value(2));
    }

    @Test
    void tellsAnUnknownList() throws Exception {
        var session = member();
        when(recaps.recap(ALEX_ID, LIST)).thenThrow(new ListNotFoundException());

        mockMvc.perform(get("/lists/" + LIST).with(session))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("list-not-found"));
    }

    @Test
    void isForMembersOnly() throws Exception {
        var session = enrolling();

        for (String path : List.of("/lists", "/lists/" + LIST, "/articles/usual")) {
            mockMvc.perform(get(path).with(session)).andExpect(status().isForbidden());
        }
        verifyNoInteractions(pastLists, recaps, usualArticles);
    }
}
