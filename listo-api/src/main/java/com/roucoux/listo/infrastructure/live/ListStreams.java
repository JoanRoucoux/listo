package com.roucoux.listo.infrastructure.live;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class ListStreams {

    static final int CAPACITY = 64;

    private static final int PER_MEMBER = 10;

    private final Duration pingInterval;
    private final Map<UUID, List<ListStream>> households = new HashMap<>();
    private boolean shuttingDown;

    @Autowired
    ListStreams() {
        this(Duration.ofSeconds(25));
    }

    ListStreams(Duration pingInterval) {
        this.pingInterval = pingInterval;
    }

    public synchronized Optional<ListStream> open(
            UUID householdId, UUID memberId, BooleanSupplier sessionOpen, ListChannel channel) {
        if (shuttingDown) {
            return Optional.empty();
        }
        List<ListStream> ofMember = of(householdId).stream()
                .filter(stream -> stream.memberId().equals(memberId))
                .toList();
        if (ofMember.size() == PER_MEMBER) {
            ofMember.getFirst().close();
        }
        ListStream stream = new ListStream(householdId, memberId, sessionOpen, channel, pingInterval, this::forget);
        households.computeIfAbsent(householdId, key -> new ArrayList<>()).add(stream);
        Thread.ofVirtual().name("list-stream").start(stream::write);
        return Optional.of(stream);
    }

    public synchronized void publish(UUID householdId, String message) {
        of(householdId).forEach(stream -> stream.offer(message));
    }

    @EventListener(ContextClosedEvent.class)
    public synchronized void shutDown() {
        shuttingDown = true;
        households.values().stream().flatMap(List::stream).toList().forEach(ListStream::close);
    }

    private List<ListStream> of(UUID householdId) {
        return List.copyOf(households.getOrDefault(householdId, List.of()));
    }

    private synchronized void forget(ListStream stream) {
        households.computeIfPresent(stream.householdId(), (key, streams) -> {
            streams.remove(stream);
            return streams.isEmpty() ? null : streams;
        });
    }
}
