package com.roucoux.listo.infrastructure.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ImportThrottleTest {

    private static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");

    private final Clock clock = mock();
    private final ImportThrottle throttle = new ImportThrottle(clock);
    private final UUID alex = UUID.randomUUID();

    private Duration at(Duration elapsed, UUID member) {
        when(clock.instant()).thenReturn(NOW.plus(elapsed));
        return throttle.admit(member);
    }

    @Test
    void admitsTwentyImportsPerMemberInAnyHour() {
        for (int attempt = 0; attempt < 20; attempt++) {
            assertThat(at(Duration.ofMinutes(attempt), alex)).isZero();
        }

        assertThat(at(Duration.ofMinutes(30), alex)).isEqualTo(Duration.ofMinutes(30));
        assertThat(at(Duration.ofMinutes(30), UUID.randomUUID())).isZero();
        assertThat(at(Duration.ofMinutes(60), alex)).isZero();
        assertThat(at(Duration.ofMinutes(60), alex)).isEqualTo(Duration.ofMinutes(1));
    }
}
