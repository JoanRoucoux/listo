package com.roucoux.listo.application.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.infrastructure.live.ListStream;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(ListEventsController.class)
class ListEventsControllerTest extends ControllerSupport {

    private static final UUID HOUSEHOLD = UUID.fromString("00000000-0000-0000-0000-000000000005");

    private RequestPostProcessor housedMember() {
        var session = member();
        when(members.findByUsername("Alex"))
                .thenReturn(Optional.of(new Member(ALEX_ID, "Alex", "Alex", HOUSEHOLD, "a".repeat(64), NOW, NOW)));
        return session;
    }

    @Test
    void opensAStreamOfTheHouseholdAndSendsSomethingAtOnce() throws Exception {
        var session = housedMember();
        when(listStreams.open(eq(HOUSEHOLD), eq(ALEX_ID), any(), any()))
                .thenReturn(Optional.of(Mockito.mock(ListStream.class)));

        var response = mockMvc.perform(get("/list/events").with(session))
                .andExpect(status().isOk())
                .andExpect(request().asyncStarted())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-cache, no-transform"))
                .andReturn();

        assertThat(response.getResponse().getContentAsString()).startsWith(":");
        verify(watch).watch(any(), any());
    }

    @Test
    void answersAMemberWithoutHouseholdAsTheListDoes() throws Exception {
        mockMvc.perform(get("/list/events").with(member()).accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

        verifyNoInteractions(listStreams);
    }

    @Test
    void opensNoStreamForAHeadRequest() throws Exception {
        mockMvc.perform(head("/list/events").with(housedMember()))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string(HttpHeaders.ALLOW, "GET"))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

        verifyNoInteractions(listStreams);
    }

    @Test
    void refusesANewStreamWhileShuttingDown() throws Exception {
        var session = housedMember();
        when(listStreams.open(eq(HOUSEHOLD), eq(ALEX_ID), any(), any())).thenReturn(Optional.empty());

        mockMvc.perform(get("/list/events").with(session).accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }
}
