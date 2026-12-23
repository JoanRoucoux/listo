package com.roucoux.listo.infrastructure.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class ImportThrottle {

    static final int PER_WINDOW = 20;

    static final Duration WINDOW = Duration.ofHours(1);

    private final Clock clock;
    private final Map<UUID, Deque<Instant>> byMember = new HashMap<>();

    public ImportThrottle(Clock clock) {
        this.clock = clock;
    }

    public synchronized Duration admit(UUID memberId) {
        Instant now = clock.instant();
        Deque<Instant> attempts = byMember.computeIfAbsent(memberId, key -> new ArrayDeque<>());
        while (!attempts.isEmpty() && !attempts.peekFirst().plus(WINDOW).isAfter(now)) {
            attempts.removeFirst();
        }
        if (attempts.size() >= PER_WINDOW) {
            return Duration.between(now, attempts.peekFirst().plus(WINDOW));
        }
        attempts.addLast(now);
        return Duration.ZERO;
    }
}
