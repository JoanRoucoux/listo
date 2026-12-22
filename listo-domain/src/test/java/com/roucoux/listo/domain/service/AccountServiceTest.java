package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.LastPasskeyException;
import com.roucoux.listo.domain.exception.business.PasskeyNotFoundException;
import com.roucoux.listo.domain.model.Completion;
import com.roucoux.listo.domain.model.EnrolmentKind;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.RecoveryStart;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class AccountServiceTest {

    private final Scenario world = new Scenario();

    @Test
    void listsAndDeletesThePasskeysOfTheMemberOnly() {
        Completion alex = world.founder("Alex");
        world.store.clock.advance(Duration.ofMinutes(1));
        world.store.addPasskey("Alex", "key-2");
        world.store.addPasskey("Sam", "key-sam");

        assertThat(world.passkeys.list("Alex")).extracting("id").containsExactly("key-Alex", "key-2");
        assertThatThrownBy(() -> world.passkeys.delete(alex.member().id(), "key-sam"))
                .isInstanceOf(PasskeyNotFoundException.class);

        world.passkeys.delete(alex.member().id(), "key-Alex");

        assertThatThrownBy(() -> world.passkeys.delete(alex.member().id(), "key-2"))
                .isInstanceOf(LastPasskeyException.class);
        assertThat(world.store.passkeyIds("Alex")).containsExactly("key-2");
    }

    @Test
    void describesAnUnfinishedEnrolmentFromTheStoredState() {
        Member alex = world.enrolment.start(Scenario.FOUNDER, "Alex");

        var before = world.sessions.describe(alex.id(), true, null, null);
        assertThat(before.enrolment().kind()).isEqualTo(EnrolmentKind.FOUNDER);
        assertThat(before.enrolment().passkeyCreated()).isFalse();

        world.store.addPasskey("Alex", "key-1");

        assertThat(world.sessions
                        .describe(alex.id(), true, null, null)
                        .enrolment()
                        .passkeyCreated())
                .isFalse();
        assertThat(world.sessions
                        .describe(alex.id(), true, null, "key-1")
                        .enrolment()
                        .passkeyCreated())
                .isTrue();
    }

    @Test
    void describesAnInvitationAndARecovery() {
        Completion alex = world.founderWithHousehold("Alex");
        Member sam = world.enrolment.start(world.invite(alex).token().value(), "Sam");
        assertThat(world.sessions
                        .describe(sam.id(), true, null, null)
                        .enrolment()
                        .kind())
                .isEqualTo(EnrolmentKind.INVITATION);

        RecoveryStart start = world.recovery.recover(alex.recoveryCode().formatted());
        var recovering = world.sessions.describe(alex.member().id(), true, start.entry(), null);
        assertThat(recovering.enrolment().kind()).isEqualTo(EnrolmentKind.RECOVERY);
        assertThat(recovering.enrolment().passkeyCreated()).isFalse();
        assertThat(recovering.household().name()).isEqualTo("Maison");

        world.store.addPasskey("Alex", "key-new");
        assertThat(world.sessions
                        .describe(alex.member().id(), true, start.entry(), "key-new")
                        .enrolment()
                        .passkeyCreated())
                .isTrue();
    }

    @Test
    void describesAFullSessionWithoutEnrolment() {
        Completion alex = world.founder("Alex");

        var session = world.sessions.describe(alex.member().id(), false, null, null);

        assertThat(session.enrolment()).isNull();
        assertThat(session.household()).isNull();
        assertThat(world.members.findByUsername("Alex")).contains(alex.member());
        assertThat(world.members.findByUsername("Sam")).isEmpty();
    }
}
