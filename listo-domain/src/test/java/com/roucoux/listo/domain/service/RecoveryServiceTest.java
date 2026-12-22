package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.EnrolmentLinkUnusableException;
import com.roucoux.listo.domain.exception.business.PasskeyMissingException;
import com.roucoux.listo.domain.exception.business.RecoveryCodeRefusedException;
import com.roucoux.listo.domain.model.Completion;
import com.roucoux.listo.domain.model.RecoveryCode;
import com.roucoux.listo.domain.model.RecoveryStart;
import java.util.Locale;
import org.junit.jupiter.api.Test;

class RecoveryServiceTest {

    private final Scenario world = new Scenario();

    @Test
    void acceptsTheCodeHoweverItIsTyped() {
        Completion alex = world.founder("Alex");
        String typed = alex.recoveryCode().formatted().toLowerCase(Locale.ROOT).replace("-", " ");

        RecoveryStart start = world.recovery.recover(typed);

        assertThat(start.member().id()).isEqualTo(alex.member().id());
        assertThat(start.entry().codeHash()).isEqualTo(alex.recoveryCode().hash());
    }

    @Test
    void refusesAnythingElseTheSameWay() {
        world.founder("Alex");

        for (String typed : new String[] {"2222-2222-2222", "short", "----", "O0O0-1111-LLLL"}) {
            assertThatThrownBy(() -> world.recovery.recover(typed))
                    .isInstanceOf(RecoveryCodeRefusedException.class)
                    .hasMessage("This recovery code is refused");
        }
    }

    @Test
    void keepsTheCodeUntilTheNewPasskeyIsStored() {
        Completion alex = world.founder("Alex");
        String code = alex.recoveryCode().formatted();
        RecoveryStart start = world.recovery.recover(code);

        assertThatThrownBy(() -> world.enrolment.complete(alex.member().id(), start.entry(), null))
                .isInstanceOf(PasskeyMissingException.class);
        assertThat(world.recovery.recover(code)).isNotNull();

        world.store.addPasskey("Alex", "key-new");
        world.registrations.registered(alex.member().id(), start.entry());

        assertThatThrownBy(() -> world.recovery.recover(code)).isInstanceOf(RecoveryCodeRefusedException.class);
        assertThatThrownBy(() -> world.enrolment.complete(alex.member().id(), start.entry(), null))
                .isInstanceOf(PasskeyMissingException.class);
        Completion recovered = world.enrolment.complete(alex.member().id(), start.entry(), "key-new");
        assertThat(recovered.recoveryCode()).isNotEqualTo(alex.recoveryCode());
        assertThat(world.store.passkeyIds("Alex")).containsExactly("key-Alex", "key-new");
        assertThatThrownBy(() -> world.enrolment.complete(alex.member().id(), start.entry(), "key-new"))
                .isInstanceOf(EnrolmentLinkUnusableException.class);
    }

    @Test
    void replacesTheCodeOfAMember() {
        Completion alex = world.founder("Alex");

        RecoveryCode replacement = world.recovery.replace(alex.member().id());

        assertThat(world.recovery.recover(replacement.formatted()).member().id())
                .isEqualTo(alex.member().id());
        assertThatThrownBy(() -> world.recovery.recover(alex.recoveryCode().formatted()))
                .isInstanceOf(RecoveryCodeRefusedException.class);
    }
}
