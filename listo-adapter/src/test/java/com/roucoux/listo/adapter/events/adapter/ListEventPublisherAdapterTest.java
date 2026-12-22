package com.roucoux.listo.adapter.events.adapter;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.roucoux.listo.domain.model.ListEvent;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class ListEventPublisherAdapterTest {

    @Test
    void handsTheEventToSpring() {
        ApplicationEventPublisher publisher = mock();
        ListEvent event = new ListEvent(ListEvent.Type.STORE_CHANGED, UUID.randomUUID(), null, null, null, null, null);

        new ListEventPublisherAdapter(publisher).publish(event);

        verify(publisher).publishEvent(event);
    }
}
