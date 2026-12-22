package com.roucoux.listo.application.controller;

import java.util.Collection;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class Bodies {

    private Bodies() {}

    static <T extends Collection<?>> T withoutNull(T values) {
        if (values.stream().anyMatch(Objects::isNull)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A list cannot hold null");
        }
        return values;
    }
}
