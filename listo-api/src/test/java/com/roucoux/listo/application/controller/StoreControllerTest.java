package com.roucoux.listo.application.controller;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.exception.business.LastStoreException;
import com.roucoux.listo.domain.exception.business.StoreExistsException;
import com.roucoux.listo.domain.exception.business.StoreLimitException;
import com.roucoux.listo.domain.exception.business.StoreNotFoundException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.model.StoreOverview;
import java.net.URI;
import java.util.List;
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

@WebMvcTest(StoreController.class)
class StoreControllerTest extends ControllerSupport {

    private static final UUID STORE = UUID.fromString("00000000-0000-0000-0000-000000000005");

    @Test
    void showsTheAislesInWalkingOrder() throws Exception {
        var session = member();
        when(stores.store(ALEX_ID, null))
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
        when(ordering.order(ALEX_ID, null, wanted))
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
        when(ordering.order(ALEX_ID, null, List.of(Aisle.FRESH))).thenThrow(new HouseholdMissingException());

        mockMvc.perform(put("/store/aisles")
                        .with(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aisles\":[\"fresh\"]}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void worksOnTheStoreNamedByTheQuery() throws Exception {
        var session = member();
        when(stores.store(ALEX_ID, STORE)).thenReturn(store("Lidl"));
        when(ordering.order(ALEX_ID, STORE, List.of(Aisle.FRESH))).thenReturn(store("Lidl"));

        send(session, "GET", "/store?storeId=" + STORE, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Lidl"));
        send(session, "PUT", "/store/aisles?storeId=" + STORE, "{\"aisles\":[\"fresh\"]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(STORE.toString()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "%20"})
    void refusesABlankStoreIdRatherThanWorkingOnTheOldestStore(String blank) throws Exception {
        var session = member();

        for (var answer : List.of(
                mockMvc.perform(get(URI.create("/store?storeId=" + blank)).with(session)),
                mockMvc.perform(put(URI.create("/store/aisles?storeId=" + blank))
                        .with(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aisles\":[\"fresh\"]}")))) {
            answer.andExpect(status().isBadRequest())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }
        verifyNoInteractions(stores, ordering);
    }

    @Test
    void listsTheStoresWithWhatIsLeftToTake() throws Exception {
        var session = member();
        when(listingStores.stores(ALEX_ID)).thenReturn(List.of(new StoreOverview(store("Lidl"), 13)));

        send(session, "GET", "/stores", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(STORE.toString()))
                .andExpect(jsonPath("$[0].name").value("Lidl"))
                .andExpect(jsonPath("$[0].aisles[0]").value("fresh"))
                .andExpect(jsonPath("$[0].left").value(13));
    }

    @Test
    void createsRenamesAndRemovesAStore() throws Exception {
        var session = member();
        when(creatingStores.create(ALEX_ID, "Lidl", null)).thenReturn(store("Lidl"));
        when(creatingStores.create(ALEX_ID, "Lidl", STORE)).thenReturn(store("Lidl"));
        when(renaming.rename(ALEX_ID, STORE, "Monoprix")).thenReturn(store("Monoprix"));

        send(session, "POST", "/stores", "{\"name\":\"Lidl\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(STORE.toString()));
        send(session, "POST", "/stores", "{\"name\":\"Lidl\",\"copyFrom\":\"" + STORE + "\"}")
                .andExpect(status().isCreated());
        send(session, "PATCH", "/stores/" + STORE, "{\"name\":\"Monoprix\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Monoprix"));
        send(session, "DELETE", "/stores/" + STORE, null)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(removingStores).remove(ALEX_ID, STORE);
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "POST|/stores|{}",
                "POST|/stores|{\"name\":\"  \"}",
                "POST|/stores|{\"name\":\"Un nom de magasin bien trop long pour tenir\"}",
                "POST|/stores|{\"name\":\"Lidl\",\"copyFrom\":\"nope\"}",
                "PATCH|/stores/00000000-0000-0000-0000-000000000005|{}",
                "PATCH|/stores/00000000-0000-0000-0000-000000000005|{\"name\":\"\"}",
                "PATCH|/stores/nope|{\"name\":\"Lidl\"}",
                "DELETE|/stores/nope|"
            })
    void refusesAStoreRequestThatIsNotValid(String method, String path, String body) throws Exception {
        send(member(), method, path, body)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        verifyNoInteractions(creatingStores, renaming, removingStores);
    }

    @Test
    void wordsEveryRefusal() throws Exception {
        var session = member();
        when(creatingStores.create(ALEX_ID, "Lidl", null))
                .thenThrow(new StoreNotFoundException())
                .thenThrow(new StoreExistsException())
                .thenThrow(new StoreLimitException());
        when(renaming.rename(ALEX_ID, STORE, "Lidl"))
                .thenThrow(new StoreNotFoundException())
                .thenThrow(new StoreExistsException());
        doThrow(new StoreNotFoundException())
                .doThrow(new LastStoreException())
                .when(removingStores)
                .remove(ALEX_ID, STORE);
        when(stores.store(ALEX_ID, STORE)).thenThrow(new StoreNotFoundException());
        when(ordering.order(ALEX_ID, STORE, List.of(Aisle.FRESH))).thenThrow(new StoreNotFoundException());
        String name = "{\"name\":\"Lidl\"}";

        refused(send(session, "POST", "/stores", name), 404, "store-not-found");
        refused(send(session, "POST", "/stores", name), 422, "store-exists");
        refused(send(session, "POST", "/stores", name), 422, "store-limit");
        refused(send(session, "PATCH", "/stores/" + STORE, name), 404, "store-not-found");
        refused(send(session, "PATCH", "/stores/" + STORE, name), 422, "store-exists");
        refused(send(session, "DELETE", "/stores/" + STORE, null), 404, "store-not-found");
        refused(send(session, "DELETE", "/stores/" + STORE, null), 422, "last-store");
        refused(send(session, "GET", "/store?storeId=" + STORE, null), 404, "store-not-found");
        refused(
                send(session, "PUT", "/store/aisles?storeId=" + STORE, "{\"aisles\":[\"fresh\"]}"),
                404,
                "store-not-found");
    }

    private static Store store(String name) {
        return new Store(STORE, UUID.randomUUID(), name, NOW, List.of(Aisle.FRESH));
    }

    private ResultActions send(RequestPostProcessor session, String method, String path, String body) throws Exception {
        var request = request(HttpMethod.valueOf(method), path).with(session).with(csrf());
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    private static void refused(ResultActions response, int status, String code) throws Exception {
        response.andExpect(status().is(status))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value(code));
    }
}
