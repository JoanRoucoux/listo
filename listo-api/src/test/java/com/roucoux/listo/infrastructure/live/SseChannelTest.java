package com.roucoux.listo.infrastructure.live;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter.DataWithMediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class SseChannelTest {

    private final List<String> written = new ArrayList<>();

    private final SseChannel channel = new SseChannel(new SseEmitter() {
        @Override
        public void send(SseEventBuilder builder) throws IOException {
            written.add(builder.build().stream()
                    .map(DataWithMediaType::getData)
                    .map(String::valueOf)
                    .collect(Collectors.joining()));
        }
    });

    @Test
    void writesAMessageAsAPlainEvent() throws IOException {
        channel.message("{\"type\":\"item-taken\"}");

        assertThat(written).containsExactly("data: {\"type\":\"item-taken\"}\n\n");
    }

    @Test
    void namesThePingSoThatAPageCanHearIt() throws IOException {
        channel.ping();

        assertThat(written).containsExactly("event:ping\ndata: \n\n");
    }
}
