package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

final class EventStream implements AutoCloseable {

    record Message(String event, String data) {}

    private static final Message END = new Message("end", "");

    private final HttpClient client;
    private final HttpResponse<InputStream> response;
    private final BlockingQueue<Message> messages = new LinkedBlockingQueue<>();

    private EventStream(HttpClient client, HttpResponse<InputStream> response) {
        this.client = client;
        this.response = response;
        Thread.ofVirtual().start(this::read);
    }

    static EventStream open(int port, Browser browser) throws IOException, InterruptedException {
        HttpClient client =
                HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/list/events"))
                .header("Accept", "text/event-stream")
                .header("Cookie", browser.cookieHeader())
                .timeout(Duration.ofSeconds(5))
                .build();
        return new EventStream(client, client.send(request, HttpResponse.BodyHandlers.ofInputStream()));
    }

    int status() {
        return response.statusCode();
    }

    String header(String name) {
        return response.headers().firstValue(name).orElse("");
    }

    Message next() throws InterruptedException {
        Message message = messages.poll(5, TimeUnit.SECONDS);
        assertThat(message).as("a message on the stream").isNotNull();
        return message;
    }

    void endsWithoutAnotherMessage() throws InterruptedException {
        assertThat(next()).isEqualTo(END);
    }

    void assertNothingReceived() throws InterruptedException {
        Message message = messages.poll(500, TimeUnit.MILLISECONDS);
        assertThat(message).isIn(null, END);
    }

    String body() throws IOException {
        return new String(response.body().readAllBytes(), StandardCharsets.UTF_8);
    }

    private void read() {
        if (response.statusCode() != 200) {
            return;
        }
        try (BufferedReader lines =
                new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
            String event = "message";
            String data = null;
            String line;
            while ((line = lines.readLine()) != null) {
                if (line.startsWith("event:")) {
                    event = line.substring(6).strip();
                } else if (line.startsWith("data:")) {
                    data = line.substring(5).strip();
                } else if (line.isEmpty() && data != null) {
                    messages.add(new Message(event, data));
                    event = "message";
                    data = null;
                }
            }
        } catch (IOException cut) {
            messages.add(END);
            return;
        }
        messages.add(END);
    }

    @Override
    public void close() {
        client.shutdownNow();
    }
}
