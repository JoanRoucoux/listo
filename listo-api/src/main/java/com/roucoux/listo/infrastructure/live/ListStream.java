package com.roucoux.listo.infrastructure.live;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ListStream {

    private static final Logger log = LoggerFactory.getLogger(ListStream.class);

    private static final String WAKE_UP = "";

    private final UUID householdId;
    private final UUID memberId;
    private final BooleanSupplier sessionOpen;
    private final ListChannel channel;
    private final Duration pingInterval;
    private final Consumer<ListStream> forget;
    private final BlockingQueue<String> queue = new ArrayBlockingQueue<>(ListStreams.CAPACITY);
    private volatile boolean closed;
    private volatile boolean gone;

    ListStream(
            UUID householdId,
            UUID memberId,
            BooleanSupplier sessionOpen,
            ListChannel channel,
            Duration pingInterval,
            Consumer<ListStream> forget) {
        this.householdId = householdId;
        this.memberId = memberId;
        this.sessionOpen = sessionOpen;
        this.channel = channel;
        this.pingInterval = pingInterval;
        this.forget = forget;
    }

    UUID householdId() {
        return householdId;
    }

    UUID memberId() {
        return memberId;
    }

    void offer(String message) {
        if (!queue.offer(message)) {
            close();
        }
    }

    public void close() {
        closed = true;
        forget.accept(this);
        queue.clear();
        queue.offer(WAKE_UP);
    }

    public void gone() {
        gone = true;
        close();
    }

    private List<String> nextBatch() throws InterruptedException {
        List<String> batch = new ArrayList<>();
        String message = queue.poll(pingInterval.toNanos(), TimeUnit.NANOSECONDS);
        if (message != null) {
            batch.add(message);
            queue.drainTo(batch);
        }
        return batch;
    }

    private void send(List<String> batch) throws IOException {
        if (batch.isEmpty()) {
            channel.ping();
            return;
        }
        for (String message : batch) {
            if (closed) {
                return;
            }
            channel.message(message);
        }
    }

    void write() {
        try {
            while (!closed) {
                List<String> batch = nextBatch();
                if (closed || !sessionOpen.getAsBoolean()) {
                    break;
                }
                send(batch);
            }
        } catch (IOException broken) {
            gone = true;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException failure) {
            log.warn("list stream closed: {}", failure.getClass().getSimpleName());
        } finally {
            closed = true;
            forget.accept(this);
            if (!gone) {
                channel.close();
            }
        }
    }
}
