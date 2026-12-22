package com.roucoux.listo.adapter.events.adapter;

import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.port.out.ListEventPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class ListEventPublisherAdapter implements ListEventPort {

    private final ApplicationEventPublisher publisher;

    public ListEventPublisherAdapter(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void publish(ListEvent event) {
        publisher.publishEvent(event);
    }
}
