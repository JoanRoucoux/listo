package com.roucoux.listo.infrastructure.live;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public class SseChannel implements ListChannel {

    private static final MediaType TEXT = new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8);

    private final SseEmitter emitter;

    public SseChannel(SseEmitter emitter) {
        this.emitter = emitter;
    }

    @Override
    public void message(String message) throws IOException {
        emitter.send(SseEmitter.event().data(message, TEXT));
    }

    @Override
    public void ping() throws IOException {
        emitter.send(SseEmitter.event().name("ping").data("", TEXT));
    }

    @Override
    public void close() {
        emitter.complete();
    }
}
