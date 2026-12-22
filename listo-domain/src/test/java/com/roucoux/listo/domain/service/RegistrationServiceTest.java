package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.roucoux.listo.domain.model.Completion;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.RecoveryEntry;
import com.roucoux.listo.domain.model.SessionClaim;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RegistrationServiceTest {

    private final Scenario world = new Scenario();

    @Test
    void keepsAnEnrolmentOpenUntilItsCompletion() {
        Member alex = world.enrolment.start(Scenario.FOUNDER, "Alex");

        assertThat(world.registrations.isOpen(limited(alex.id(), "Alex", null, null)))
                .isTrue();
        assertThat(world.registrations.isOpen(limited(alex.id(), "Sam", null, null)))
                .isFalse();
        assertThat(world.registrations.isOpen(limited(UUID.randomUUID(), "Alex", null, null)))
                .isFalse();

        world.store.addPasskey("Alex", "key-1");
        world.enrolment.complete(alex.id(), null, "key-1");

        assertThat(world.registrations.isOpen(limited(alex.id(), "Alex", null, "key-1")))
                .isFalse();
        assertThat(world.registrations.lockIfOpen(new SessionClaim(alex.id(), "Alex", true, null, null, "key-1")))
                .isFalse();
        assertThat(world.registrations.lockIfOpen(new SessionClaim(alex.id(), "Alex", false, null, null, null)))
                .isTrue();
    }

    @Test
    void keepsARecoveryOpenForTheSessionThatStoredItsPasskey() {
        Completion alex = world.founder("Alex");
        UUID id = alex.member().id();
        RecoveryEntry entry =
                world.recovery.recover(alex.recoveryCode().formatted()).entry();
        assertThat(world.registrations.isOpen(limited(id, "Alex", entry, null))).isTrue();

        world.store.addPasskey("Alex", "key-new");
        world.registrations.registered(id, entry);

        assertThat(world.registrations.isOpen(limited(id, "Alex", entry, "key-new")))
                .isTrue();
        assertThat(world.registrations.isOpen(limited(id, "Alex", entry, null))).isFalse();

        world.recovery.replace(id);

        assertThat(world.registrations.isOpen(limited(id, "Alex", entry, "key-new")))
                .isFalse();
    }

    @Test
    void leavesTheCodeAloneOutsideARecovery() {
        Completion alex = world.founder("Alex");

        world.registrations.registered(alex.member().id(), null);

        assertThat(world.recovery.recover(alex.recoveryCode().formatted())).isNotNull();
    }

    @Test
    void keepsASessionOnlyWhileThePasskeyThatOpenedItExists() {
        Completion alex = world.founder("Alex");
        SessionClaim opened = new SessionClaim(alex.member().id(), "Alex", false, null, "key-Alex", "key-Alex");
        assertThat(world.registrations.isOpen(opened)).isTrue();

        world.store.addPasskey("Alex", "key-second");
        world.passkeys.delete(alex.member().id(), "key-Alex");

        assertThat(world.registrations.isOpen(opened)).isFalse();
        assertThat(world.registrations.lockIfOpen(opened)).isFalse();
    }

    private static SessionClaim limited(UUID memberId, String username, RecoveryEntry recovery, String ownPasskeyId) {
        return new SessionClaim(memberId, username, true, recovery, null, ownPasskeyId);
    }
}
