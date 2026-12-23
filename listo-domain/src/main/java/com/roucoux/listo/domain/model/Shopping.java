package com.roucoux.listo.domain.model;

import java.time.Duration;
import java.time.Instant;

public record Shopping(Instant startedAt, Instant finishedAt) {

    private static final Duration SHORTEST = Duration.ofMinutes(5);

    private static final Duration LONGEST = Duration.ofHours(4);

    public Integer minutes() {
        if (startedAt == null) {
            return null;
        }
        Duration spent = Duration.between(startedAt, finishedAt);
        return spent.compareTo(SHORTEST) < 0 || spent.compareTo(LONGEST) > 0
                ? null
                : Math.toIntExact(spent.toMinutes());
    }
}
