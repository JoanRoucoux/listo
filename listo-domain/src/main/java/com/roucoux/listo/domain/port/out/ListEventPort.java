package com.roucoux.listo.domain.port.out;

import com.roucoux.listo.domain.model.ListEvent;

public interface ListEventPort {

    void publish(ListEvent event);
}
