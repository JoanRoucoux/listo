package com.roucoux.listo.application.controller;

import com.roucoux.listo.application.mapper.ShoppingListRestMapper;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.infrastructure.live.ListStreams;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

@Component
class ListEventRelay {

    private final ListStreams streams;
    private final ShoppingListRestMapper mapper;
    private final JsonMapper json;

    ListEventRelay(ListStreams streams, ShoppingListRestMapper mapper, JsonMapper json) {
        this.streams = streams;
        this.mapper = mapper;
        this.json = json;
    }

    @TransactionalEventListener
    void relay(ListEvent event) {
        streams.publish(event.householdId(), json.writeValueAsString(mapper.toEvent(event)));
    }
}
