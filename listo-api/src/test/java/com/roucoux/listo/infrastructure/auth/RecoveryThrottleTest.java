package com.roucoux.listo.infrastructure.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class RecoveryThrottleTest {

    private static final class MovingClock extends Clock {
        private Instant now = Instant.parse("2026-12-22T10:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final MovingClock clock = new MovingClock();
    private final RecoveryThrottle throttle = new RecoveryThrottle(clock, 3);

    @Test
    void doublesTheDelayFromTheFifthAttemptAndCapsIt() {
        for (int i = 0; i < RecoveryThrottle.FREE_ATTEMPTS; i++) {
            assertThat(throttle.admit("a")).isZero();
        }
        assertThat(throttle.admit("a")).isEqualTo(Duration.ofSeconds(1));

        clock.now = clock.now.plusSeconds(1);
        assertThat(throttle.admit("a")).isZero();
        assertThat(throttle.admit("a")).isEqualTo(Duration.ofSeconds(2));

        for (int i = 0; i < 20; i++) {
            clock.now = clock.now.plus(throttle.admit("a"));
            throttle.admit("a");
        }
        assertThat(throttle.admit("a")).isEqualTo(RecoveryThrottle.MAX_DELAY);
    }

    @Test
    void forgetsAQuietAddressAndASuccessfulOne() {
        for (int i = 0; i < RecoveryThrottle.FREE_ATTEMPTS; i++) {
            throttle.admit("a");
            throttle.admit("b");
        }
        throttle.recordSuccess("a");
        assertThat(throttle.admit("a")).isZero();

        clock.now = clock.now.plus(RecoveryThrottle.MAX_DELAY).plusSeconds(1);
        assertThat(throttle.admit("b")).isZero();
        assertThat(throttle.admit("b")).isZero();
    }

    @Test
    void neverTracksMoreAddressesThanItsBound() {
        for (String address : new String[] {"a", "b", "c", "d", "e"}) {
            throttle.admit(address);
        }

        assertThat(throttle.trackedAddresses()).isEqualTo(3);
    }
}
