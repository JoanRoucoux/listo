package com.roucoux.listo.application.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.roucoux.listo.domain.exception.business.ArticleExistsException;
import com.roucoux.listo.domain.exception.business.ArticleNotFoundException;
import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.exception.business.ItemNotFoundException;
import com.roucoux.listo.domain.exception.business.StoreNotFoundException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ItemChange;
import com.roucoux.listo.domain.model.ListContent;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.ListLine;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.NewArticle;
import com.roucoux.listo.domain.model.PackWord;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.model.Unit;
import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(ListController.class)
class ListControllerTest extends ControllerSupport {

    private static final UUID LIST = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID ITEM = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID ARTICLE = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID MUTATION = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final UUID STORE = UUID.fromString("00000000-0000-0000-0000-000000000005");

    private static final String ADDITION =
            "{\"mutationId\":\"" + MUTATION + "\",\"articleId\":\"" + ARTICLE + "\",\"quantity\":2}";

    private static final ShoppingList ACTIVE =
            new ShoppingList(LIST, UUID.randomUUID(), 3, NOW, NOW, null, null, null, null);

    private ResultActions send(RequestPostProcessor session, String method, String path, String body) throws Exception {
        var request = request(HttpMethod.valueOf(method), path).with(session).with(csrf());
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    private static ListLine line(boolean taken) {
        Member alex = new Member(ALEX_ID, "Alex", "Alex", null, null, NOW, NOW);
        Article soda = new Article(ARTICLE, UUID.randomUUID(), "Soda", Aisle.DRINKS, Unit.PACK, "paquet", 2, 1);
        ListItem item =
                new ListItem(ITEM, LIST, ARTICLE, 2, ALEX_ID, NOW, taken ? ALEX_ID : null, taken ? NOW : null, 0, null);
        return new ListLine(item, soda, alex, taken ? alex : null, List.of());
    }

    @Test
    void showsTheActiveList() throws Exception {
        var session = member();
        when(reading.list(ALEX_ID, null)).thenReturn(new ListContent(ACTIVE, true, List.of(line(true)), List.of()));

        send(session, "GET", "/list", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(LIST.toString()))
                .andExpect(jsonPath("$.revision").value(3))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.startedAt").value("2026-12-22T10:00:00Z"))
                .andExpect(jsonPath("$.items[0].id").value(ITEM.toString()))
                .andExpect(jsonPath("$.items[0].articleId").value(ARTICLE.toString()))
                .andExpect(jsonPath("$.items[0].name").value("Soda"))
                .andExpect(jsonPath("$.items[0].aisle").value("drinks"))
                .andExpect(jsonPath("$.items[0].unit").value("pack"))
                .andExpect(jsonPath("$.items[0].packWord").value("paquet"))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].addedBy.firstName").value("Alex"))
                .andExpect(jsonPath("$.items[0].addedAt").value("2026-12-22T10:00:00Z"))
                .andExpect(jsonPath("$.items[0].takenBy.id").value(ALEX_ID.toString()))
                .andExpect(jsonPath("$.items[0].takenAt").value("2026-12-22T10:00:00Z"));
    }

    @Test
    void leavesOutWhatIsAbsent() throws Exception {
        var session = member();
        when(reading.list(ALEX_ID, null))
                .thenReturn(new ListContent(
                        new ShoppingList(LIST, UUID.randomUUID(), 0, NOW, null, null, null, null, null),
                        false,
                        List.of(line(false)),
                        List.of()));

        send(session, "GET", "/list", null)
                .andExpect(jsonPath("$.startedAt").doesNotExist())
                .andExpect(jsonPath("$.items[0].takenBy").doesNotExist())
                .andExpect(jsonPath("$.items[0].takenAt").doesNotExist());
    }

    @Test
    void addsAKnownArticle() throws Exception {
        var session = member();
        when(adding.add(ALEX_ID, null, MUTATION, ARTICLE, 2)).thenReturn(new ItemChange(ACTIVE, line(false)));

        send(session, "POST", "/list/items", ADDITION)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.listId").value(LIST.toString()))
                .andExpect(jsonPath("$.revision").value(3))
                .andExpect(jsonPath("$.item.name").value("Soda"));
    }

    @Test
    void worksOnTheStoreNamedByTheQuery() throws Exception {
        var session = member();
        when(reading.list(ALEX_ID, STORE)).thenReturn(new ListContent(ACTIVE, false, List.of(), List.of()));
        when(adding.add(ALEX_ID, STORE, MUTATION, ARTICLE, 2)).thenReturn(new ItemChange(ACTIVE, line(false)));

        send(session, "GET", "/list?storeId=" + STORE, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(LIST.toString()));
        send(session, "POST", "/list/items?storeId=" + STORE, ADDITION)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.item.name").value("Soda"));
    }

    @Test
    void answersNotFoundForAStoreThatIsNotThere() throws Exception {
        var session = member();
        when(reading.list(ALEX_ID, STORE)).thenThrow(new StoreNotFoundException());
        when(adding.add(ALEX_ID, STORE, MUTATION, ARTICLE, 2)).thenThrow(new StoreNotFoundException());

        send(session, "GET", "/list?storeId=" + STORE, null)
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("store-not-found"));
        send(session, "POST", "/list/items?storeId=" + STORE, ADDITION)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("store-not-found"));
        send(session, "GET", "/list?storeId=nope", null).andExpect(status().isBadRequest());
    }

    @Test
    void addsANewArticle() throws Exception {
        var session = member();
        NewArticle soda = new NewArticle("soda", Aisle.DRINKS, Unit.PACK);
        when(adding.add(ALEX_ID, null, MUTATION, soda, 2)).thenReturn(new ItemChange(ACTIVE, null));

        send(
                        session,
                        "POST",
                        "/list/items",
                        "{\"mutationId\":\"" + MUTATION + "\",\"quantity\":2,"
                                + "\"article\":{\"name\":\"soda\",\"aisle\":\"drinks\",\"unit\":\"pack\"}}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.item").doesNotExist());
    }

    @Test
    void addsANewArticleWithItsWordAndRefusesAWordForWhatIsNotAPack() throws Exception {
        var session = member();
        NewArticle cider = new NewArticle("Cidre", Aisle.DRINKS, Unit.PACK, PackWord.BOUTEILLE);
        when(adding.add(ALEX_ID, null, MUTATION, cider, 2)).thenReturn(new ItemChange(ACTIVE, null));
        String body = "{\"mutationId\":\"" + MUTATION + "\",\"quantity\":2,\"article\":{\"name\":\"Cidre\","
                + "\"aisle\":\"drinks\",\"unit\":\"pack\",\"packWord\":\"bouteille\"}}";

        send(session, "POST", "/list/items", body).andExpect(status().isOk());
        send(session, "POST", "/list/items", body.replace("\"unit\":\"pack\"", "\"unit\":\"volume\""))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"mutationId\":\"00000000-0000-0000-0000-000000000004\",\"quantity\":1}",
                "{\"mutationId\":\"00000000-0000-0000-0000-000000000004\",\"quantity\":1,"
                        + "\"articleId\":\"00000000-0000-0000-0000-000000000003\","
                        + "\"article\":{\"name\":\"Soda\",\"aisle\":\"drinks\",\"unit\":\"pack\"}}",
                "{\"articleId\":\"00000000-0000-0000-0000-000000000003\",\"quantity\":1}",
                "{\"mutationId\":\"00000000-0000-0000-0000-000000000004\","
                        + "\"articleId\":\"00000000-0000-0000-0000-000000000003\",\"quantity\":0}",
                "{\"mutationId\":\"00000000-0000-0000-0000-000000000004\","
                        + "\"articleId\":\"00000000-0000-0000-0000-000000000003\",\"quantity\":100000}",
                "{\"mutationId\":\"00000000-0000-0000-0000-000000000004\",\"quantity\":1,"
                        + "\"article\":{\"name\":\"  \",\"aisle\":\"drinks\",\"unit\":\"pack\"}}",
                "{\"mutationId\":\"00000000-0000-0000-0000-000000000004\",\"quantity\":1,"
                        + "\"article\":{\"name\":\"Soda\",\"aisle\":\"garden\",\"unit\":\"pack\"}}"
            })
    void refusesAnAdditionThatIsNotValid(String body) throws Exception {
        send(member(), "POST", "/list/items", body)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        verifyNoInteractions(adding);
    }

    @Test
    void wordsTheRefusalsOfAnAddition() throws Exception {
        var session = member();
        when(adding.add(ALEX_ID, null, MUTATION, ARTICLE, 2))
                .thenThrow(new ArticleNotFoundException())
                .thenThrow(new ArticleExistsException());

        send(session, "POST", "/list/items", ADDITION)
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("article-not-found"));
        send(session, "POST", "/list/items", ADDITION)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("article-exists"));
    }

    @Test
    void changesTakesAndRemovesAnItem() throws Exception {
        var session = member();
        when(changing.change(ALEX_ID, ITEM, 4)).thenReturn(new ItemChange(ACTIVE, line(false)));
        when(taking.take(ALEX_ID, ITEM, true)).thenReturn(new ItemChange(ACTIVE, line(true)));
        when(removing.remove(ALEX_ID, ITEM)).thenReturn(new ItemChange(ACTIVE, null));

        send(session, "PATCH", "/list/items/" + ITEM, "{\"quantity\":4}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.item.quantity").value(2));
        send(session, "PUT", "/list/items/" + ITEM + "/taken", "{\"taken\":true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.item.takenBy.firstName").value("Alex"));
        send(session, "DELETE", "/list/items/" + ITEM, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startedAt").value("2026-12-22T10:00:00Z"))
                .andExpect(jsonPath("$.item").doesNotExist());
    }

    @Test
    void wordsAMissingItem() throws Exception {
        var session = member();
        when(changing.change(ALEX_ID, ITEM, 4)).thenThrow(new ItemNotFoundException());
        when(taking.take(ALEX_ID, ITEM, false)).thenThrow(new ItemNotFoundException());

        send(session, "PATCH", "/list/items/" + ITEM, "{\"quantity\":4}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("item-not-found"));
        send(session, "PUT", "/list/items/" + ITEM + "/taken", "{\"taken\":false}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("item-not-found"));
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "PATCH|/list/items/00000000-0000-0000-0000-000000000002|{}",
                "PATCH|/list/items/00000000-0000-0000-0000-000000000002|{\"quantity\":0}",
                "PATCH|/list/items/nope|{\"quantity\":1}",
                "PUT|/list/items/00000000-0000-0000-0000-000000000002/taken|{}",
                "POST|/list/completion|{\"forgottenItemIds\":[]}",
                "POST|/list/completion|{\"listId\":\"00000000-0000-0000-0000-000000000001\","
                        + "\"forgottenItemIds\":[null]}",
                "POST|/list/completion|{\"listId\":\"00000000-0000-0000-0000-000000000001\","
                        + "\"forgottenItemIds\":[\"\"]}"
            })
    void refusesARequestThatIsNotValid(String method, String path, String body) throws Exception {
        send(member(), method, path, body).andExpect(status().isBadRequest());
        verifyNoInteractions(changing, taking, finishing);
    }

    @Test
    void finishesTheList() throws Exception {
        var session = member();
        when(finishing.finish(ALEX_ID, LIST, Set.of(ITEM)))
                .thenReturn(new ListContent(ACTIVE, false, List.of(), List.of()));

        send(
                        session,
                        "POST",
                        "/list/completion",
                        "{\"listId\":\"" + LIST + "\",\"forgottenItemIds\":[\"" + ITEM + "\"]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.items").isEmpty());
        verify(finishing).finish(ALEX_ID, LIST, Set.of(ITEM));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "%20"})
    void refusesABlankStoreIdRatherThanWorkingOnTheOldestStore(String blank) throws Exception {
        var session = member();

        for (var answer : List.of(
                mockMvc.perform(get(URI.create("/list?storeId=" + blank)).with(session)),
                mockMvc.perform(post(URI.create("/list/items?storeId=" + blank))
                        .with(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ADDITION)))) {
            answer.andExpect(status().isBadRequest())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }
        verifyNoInteractions(reading, adding);
    }

    @Test
    void answersNotFoundWhenTheListToFinishIsNotThere() throws Exception {
        var session = member();
        when(finishing.finish(ALEX_ID, LIST, Set.of())).thenThrow(new StoreNotFoundException());

        send(session, "POST", "/list/completion", "{\"listId\":\"" + LIST + "\",\"forgottenItemIds\":[]}")
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("store-not-found"));
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "GET|/list|",
                "POST|/list/items|{\"mutationId\":\"00000000-0000-0000-0000-000000000004\","
                        + "\"articleId\":\"00000000-0000-0000-0000-000000000003\",\"quantity\":2}",
                "PATCH|/list/items/00000000-0000-0000-0000-000000000002|{\"quantity\":1}",
                "DELETE|/list/items/00000000-0000-0000-0000-000000000002|",
                "PUT|/list/items/00000000-0000-0000-0000-000000000002/taken|{\"taken\":true}",
                "POST|/list/completion|{\"listId\":\"00000000-0000-0000-0000-000000000001\","
                        + "\"forgottenItemIds\":[]}"
            })
    void refusesAMemberWithoutHousehold(String method, String path, String body) throws Exception {
        var session = member();
        var missing = new HouseholdMissingException();
        when(reading.list(any(), any())).thenThrow(missing);
        when(adding.add(any(), any(), any(), any(UUID.class), anyInt())).thenThrow(missing);
        when(changing.change(any(), any(), anyInt())).thenThrow(missing);
        when(removing.remove(any(), any())).thenThrow(missing);
        when(taking.take(any(), any(), anyBoolean())).thenThrow(missing);
        when(finishing.finish(any(), any(), any())).thenThrow(missing);

        send(session, method, path, body)
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }
}
