package com.roucoux.listo.application.controller;

import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class TooManyImports extends ResponseStatusException {

    private static final long NANOS_PER_SECOND = 1_000_000_000L;

    private final long seconds;

    TooManyImports(Duration wait) {
        super(HttpStatus.TOO_MANY_REQUESTS);
        this.seconds = (wait.toNanos() + NANOS_PER_SECOND - 1) / NANOS_PER_SECOND;
    }

    @Override
    public HttpHeaders getHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.RETRY_AFTER, Long.toString(seconds));
        return headers;
    }
}
